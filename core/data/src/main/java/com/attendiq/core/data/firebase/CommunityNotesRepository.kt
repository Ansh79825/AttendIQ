package com.attendiq.core.data.firebase

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.attendiq.core.database.CommunityNoteCacheEntity
import com.attendiq.core.database.CommunityNotesDao
import com.attendiq.core.database.NoteDownloadEntity
import com.attendiq.core.database.PendingNoteUploadEntity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.StorageMetadata
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Real Firebase Community Notes repository built for offline-first resilience and low Firebase cost:
 * - Firestore pagination (20 docs/page) with startAfter cursor
 * - One-shot targeted queries (no expensive permanent realtime listeners!)
 * - Room metadata caching + persistent offline file downloads (never auto-downloads PDFs in feed)
 * - SHA-256 duplicate detection + 10 MB configurable size guard + image compression
 * - Atomic batch updates for likes/bookmarks + server timestamps
 */
@Singleton
class CommunityNotesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: CommunityNotesDao,
    private val authManager: FirebaseAuthManager
) {
    private var lastCommunityCursor: DocumentSnapshot? = null
    private var lastMyNotesCursor: DocumentSnapshot? = null

    fun observeCachedCommunityNotes(): Flow<List<CommunityNote>> =
        combine(dao.observeAllCachedNotes(), dao.observeDownloads()) { cached, downloads ->
            val downloadedIds = downloads.map { it.noteId }.toSet()
            cached.filter { it.visibility == NoteVisibility.COMMUNITY.name }
                .map { it.toModel(isDownloaded = it.noteId in downloadedIds) }
        }

    fun observeMyCachedNotes(uid: String?): Flow<List<CommunityNote>> =
        combine(
            if (uid != null) dao.observeMyCachedNotes(uid) else dao.observeAllCachedNotes(),
            dao.observeDownloads()
        ) { cached, downloads ->
            val downloadedIds = downloads.map { it.noteId }.toSet()
            val list = if (uid != null) cached else emptyList()
            list.map { it.toModel(isDownloaded = it.noteId in downloadedIds) }
        }

    fun observeBookmarkedNotes(): Flow<List<CommunityNote>> =
        combine(dao.observeBookmarkedNotes(), dao.observeDownloads()) { cached, downloads ->
            val downloadedIds = downloads.map { it.noteId }.toSet()
            cached.map { it.toModel(isDownloaded = it.noteId in downloadedIds) }
        }

    fun observeDownloads(): Flow<List<NoteDownloadEntity>> = dao.observeDownloads()

    fun observePendingUploads(): Flow<List<PendingNoteUploadEntity>> = dao.observePendingUploads()

    suspend fun fetchCommunityNotes(
        filter: NoteFilterQuery,
        loadMore: Boolean = false
    ): Result<PagedNotesResult> = withContext(Dispatchers.IO) {
        val db = FirebaseConfigGuard.firestoreOrNull(context)
            ?: return@withContext Result.failure(FirebaseNotConfiguredException())
        val auth = FirebaseConfigGuard.authOrNull(context)
        val uid = auth?.currentUser?.uid ?: return@withContext Result.failure(
            IllegalStateException("Sign in with Google to browse and share Community Notes.")
        )

        runCatching {
            if (!loadMore) lastCommunityCursor = null

            var query: Query = db.collection("notes")
                .whereEqualTo("visibility", NoteVisibility.COMMUNITY.name)
                .whereEqualTo("moderationStatus", "ACTIVE")

            if (!filter.branchCode.isNullOrBlank()) {
                query = query.whereEqualTo("branchCode", filter.branchCode)
            }
            if (filter.semesterNumber != null) {
                query = query.whereEqualTo("semesterNumber", filter.semesterNumber)
            }
            if (!filter.subjectCode.isNullOrBlank()) {
                query = query.whereEqualTo("subjectCode", filter.subjectCode)
            }
            if (filter.category != null) {
                query = query.whereEqualTo("category", filter.category.name)
            }

            query = query.orderBy(filter.sortOrder.field, Query.Direction.DESCENDING)
                .limit(FirebaseConfigGuard.NOTES_PAGE_SIZE)

            if (loadMore && lastCommunityCursor != null) {
                query = query.startAfter(lastCommunityCursor!!)
            }

            val snap = query.get().await()
            val docs = snap.documents
            if (docs.isNotEmpty()) lastCommunityCursor = docs.last()

            // Batch-fetch current user's likes & bookmarks only for returned note IDs (cost-saving)
            val noteIds = docs.map { it.id }
            val likedSet = fetchFlaggedIds(db, "likes", uid, noteIds)
            val bookmarkedSet = fetchFlaggedIds(db, "bookmarks", uid, noteIds)

            val entities = docs.mapNotNull { it.toCacheEntity(likedSet, bookmarkedSet) }
            if (entities.isNotEmpty()) {
                dao.upsertCachedNotes(entities)
            }
            val downloadedIds = mutableSetOf<String>()
            entities.forEach { if (dao.getDownload(it.noteId) != null) downloadedIds.add(it.noteId) }

            PagedNotesResult(
                notes = entities.map { it.toModel(isDownloaded = it.noteId in downloadedIds) },
                hasMore = docs.size.toLong() >= FirebaseConfigGuard.NOTES_PAGE_SIZE
            )
        }.onFailure { FirebaseConfigGuard.recordNonFatal(context, it) }
    }

    suspend fun fetchMyNotes(loadMore: Boolean = false): Result<PagedNotesResult> = withContext(Dispatchers.IO) {
        val db = FirebaseConfigGuard.firestoreOrNull(context)
            ?: return@withContext Result.failure(FirebaseNotConfiguredException())
        val uid = FirebaseConfigGuard.authOrNull(context)?.currentUser?.uid
            ?: return@withContext Result.failure(IllegalStateException("Sign in with Google to view your cloud notes."))

        runCatching {
            if (!loadMore) lastMyNotesCursor = null
            var q: Query = db.collection("notes")
                .whereEqualTo("uploaderId", uid)
                .orderBy("uploadTimestamp", Query.Direction.DESCENDING)
                .limit(FirebaseConfigGuard.NOTES_PAGE_SIZE)
            if (loadMore && lastMyNotesCursor != null) {
                q = q.startAfter(lastMyNotesCursor!!)
            }
            val snap = q.get().await()
            val docs = snap.documents
            if (docs.isNotEmpty()) lastMyNotesCursor = docs.last()

            val ids = docs.map { it.id }
            val likedSet = fetchFlaggedIds(db, "likes", uid, ids)
            val bookmarkedSet = fetchFlaggedIds(db, "bookmarks", uid, ids)
            val entities = docs.mapNotNull { it.toCacheEntity(likedSet, bookmarkedSet) }
            if (entities.isNotEmpty()) dao.upsertCachedNotes(entities)
            PagedNotesResult(
                notes = entities.map { it.toModel(isDownloaded = dao.getDownload(it.noteId) != null) },
                hasMore = docs.size.toLong() >= FirebaseConfigGuard.NOTES_PAGE_SIZE
            )
        }.onFailure { FirebaseConfigGuard.recordNonFatal(context, it) }
    }

    suspend fun enqueueUpload(request: NoteUploadRequest): Result<PendingNoteUploadEntity> = withContext(Dispatchers.IO) {
        runCatching {
            if (!FirebaseConfigGuard.isConfigured(context)) throw FirebaseNotConfiguredException()
            val user = authManager.currentUser.value
                ?: error("Please sign in with Google before uploading notes.")

            if (!NoteFileUtils.isSupportedFile(request.fileName, request.mimeType)) {
                error("Unsupported file type. Allowed: PDF, Images (JPG/PNG/WEBP), DOC/DOCX, PPT/PPTX, TXT.")
            }
            if (!NoteFileUtils.isWithinSizeLimit(request.fileSizeBytes)) {
                error("File exceeds the ${NoteFileUtils.formatSize(FirebaseConfigGuard.DEFAULT_MAX_FILE_BYTES)} limit.")
            }

            val uri = Uri.parse(request.uriString)
            val hash = NoteFileUtils.computeUriSha256(context, uri)
                ?: error("Unable to read the selected file.")

            // Local SHA-256 duplicate prevention
            val dupLocal = dao.findUploadByHash(hash)
            if (dupLocal != null && dupLocal.status == "COMPLETED") {
                error("Duplicate file detected: you already uploaded '${dupLocal.title}'.")
            }
            val dupCache = dao.findCachedByHash(hash)
            if (dupCache != null && dupCache.visibility == request.visibility.name) {
                error("This exact file already exists as '${dupCache.title}'.")
            }

            // Daily per-user quota guard (server rules/functions enforce hard limits)
            val db = FirebaseConfigGuard.firestoreOrNull(context)
            if (db != null) {
                val remoteDup = runCatching {
                    db.collection("notes")
                        .whereEqualTo("fileHash", hash)
                        .whereEqualTo("uploaderId", user.uid)
                        .limit(1)
                        .get()
                        .await()
                }.getOrNull()
                if (remoteDup != null && !remoteDup.isEmpty) {
                    error("Duplicate upload prevented: this file is already in your Bunkify cloud notes.")
                }
            }

            val uploadId = "upl_${UUID.randomUUID().toString().take(10)}"
            val noteId = "note_${UUID.randomUUID().toString().take(12)}"
            val pending = PendingNoteUploadEntity(
                uploadId = uploadId,
                noteId = noteId,
                uriString = request.uriString,
                fileName = NoteFileUtils.sanitizeFileName(request.fileName),
                mimeType = request.mimeType,
                fileSizeBytes = request.fileSizeBytes,
                sha256Hash = hash,
                title = request.title.trim().ifBlank { request.fileName.substringBeforeLast('.') },
                description = request.description.trim(),
                subjectCode = request.subjectCode.trim().uppercase(),
                subjectName = request.subjectName.trim(),
                branchCode = request.branchCode.trim().uppercase(),
                semesterNumber = request.semesterNumber,
                unitNumber = request.unitNumber.coerceIn(1, 10),
                category = request.category.name,
                visibility = request.visibility.name,
                progressPercent = 0,
                status = "QUEUED"
            )
            dao.upsertPendingUpload(pending)
            scheduleUploadWork(uploadId)
            pending
        }
    }

    fun retryUpload(uploadId: String) {
        scheduleUploadWork(uploadId)
    }

    suspend fun cancelUpload(uploadId: String) = withContext(Dispatchers.IO) {
        WorkManager.getInstance(context).cancelAllWorkByTag(uploadId)
        dao.updateUploadProgress(uploadId, "CANCELLED", 0, "Cancelled by user")
    }

    private fun scheduleUploadWork(uploadId: String) {
        val work = OneTimeWorkRequestBuilder<NoteUploadWorker>()
            .setInputData(workDataOf(NoteUploadWorker.KEY_UPLOAD_ID to uploadId))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .addTag(uploadId)
            .build()
        WorkManager.getInstance(context).enqueue(work)
    }

    /**
     * Executes actual Firebase Storage upload + Firestore metadata creation. Called by NoteUploadWorker.
     */
    internal suspend fun performUpload(
        pending: PendingNoteUploadEntity,
        onProgress: suspend (Int) -> Unit
    ): Result<CommunityNote> = withContext(Dispatchers.IO) {
        val db = FirebaseConfigGuard.firestoreOrNull(context)
            ?: return@withContext Result.failure(FirebaseNotConfiguredException())
        val storage = FirebaseConfigGuard.storageOrNull(context)
            ?: return@withContext Result.failure(FirebaseNotConfiguredException())
        val user = FirebaseConfigGuard.authOrNull(context)?.currentUser
            ?: return@withContext Result.failure(IllegalStateException("Sign in required to complete upload."))

        runCatching {
            val visibility = runCatching { NoteVisibility.valueOf(pending.visibility) }
                .getOrDefault(NoteVisibility.COMMUNITY)
            val storagePath = NoteFileUtils.buildStoragePath(visibility, user.uid, pending.noteId, pending.fileName)
            val ref = storage.reference.child(storagePath)
            val uri = Uri.parse(pending.uriString)

            val metadata = StorageMetadata.Builder()
                .setContentType(pending.mimeType)
                .setCustomMetadata("uploaderId", user.uid)
                .setCustomMetadata("noteId", pending.noteId)
                .setCustomMetadata("sha256", pending.sha256Hash)
                .build()

            // Compress images transparently to save Storage & egress cost while keeping handwriting sharp
            val compressedBytes = NoteFileUtils.compressImageIfApplicable(context, uri, pending.mimeType)
            val uploadTask = if (compressedBytes != null) {
                ref.putBytes(compressedBytes, metadata)
            } else {
                ref.putFile(uri, metadata)
            }

            uploadTask.addOnProgressListener { snap ->
                val pct = if (snap.totalByteCount > 0) {
                    ((snap.bytesTransferred * 100L) / snap.totalByteCount).toInt().coerceIn(0, 99)
                } else 0
                kotlinx.coroutines.runBlocking {
                    dao.updateUploadProgress(pending.uploadId, "UPLOADING", pct, null)
                    onProgress(pct)
                }
            }
            uploadTask.await()

            val finalSize = compressedBytes?.size?.toLong() ?: pending.fileSizeBytes
            val noteData = hashMapOf(
                "noteId" to pending.noteId,
                "uploaderId" to user.uid,
                "uploaderName" to (user.displayName?.ifBlank { "DTU Student" } ?: "DTU Student"),
                "title" to pending.title,
                "description" to pending.description,
                "subjectName" to pending.subjectName,
                "subjectCode" to pending.subjectCode,
                "branchCode" to pending.branchCode,
                "semesterNumber" to pending.semesterNumber,
                "unitNumber" to pending.unitNumber,
                "category" to pending.category,
                "storagePath" to storagePath,
                "fileName" to pending.fileName,
                "mimeType" to if (compressedBytes != null) "image/jpeg" else pending.mimeType,
                "fileSizeBytes" to finalSize,
                "fileHash" to pending.sha256Hash,
                "visibility" to pending.visibility,
                "uploadTimestamp" to FieldValue.serverTimestamp(),
                "updatedTimestamp" to FieldValue.serverTimestamp(),
                "likeCount" to 0L,
                "downloadCount" to 0L,
                "moderationStatus" to "ACTIVE"
            )

            db.collection("notes").document(pending.noteId).set(noteData).await()
            val now = System.currentTimeMillis()
            val cached = CommunityNoteCacheEntity(
                noteId = pending.noteId,
                uploaderId = user.uid,
                uploaderName = user.displayName?.ifBlank { "DTU Student" } ?: "DTU Student",
                title = pending.title,
                description = pending.description,
                subjectName = pending.subjectName,
                subjectCode = pending.subjectCode,
                branchCode = pending.branchCode,
                semesterNumber = pending.semesterNumber,
                unitNumber = pending.unitNumber,
                category = pending.category,
                storagePath = storagePath,
                fileName = pending.fileName,
                mimeType = if (compressedBytes != null) "image/jpeg" else pending.mimeType,
                fileSizeBytes = finalSize,
                fileHash = pending.sha256Hash,
                visibility = pending.visibility,
                uploadTimestamp = now,
                updatedTimestamp = now,
                likeCount = 0L,
                downloadCount = 0L,
                moderationStatus = "ACTIVE"
            )
            dao.upsertCachedNote(cached)
            dao.updateUploadProgress(pending.uploadId, "COMPLETED", 100, null)
            onProgress(100)
            cached.toModel(isDownloaded = false)
        }.onFailure { err ->
            dao.updateUploadProgress(pending.uploadId, "FAILED", 0, err.message ?: "Upload failed")
            FirebaseConfigGuard.recordNonFatal(context, err)
        }
    }

    suspend fun toggleLike(note: CommunityNote): Result<Boolean> = withContext(Dispatchers.IO) {
        val db = FirebaseConfigGuard.firestoreOrNull(context)
            ?: return@withContext Result.failure(FirebaseNotConfiguredException())
        val uid = FirebaseConfigGuard.authOrNull(context)?.currentUser?.uid
            ?: return@withContext Result.failure(IllegalStateException("Sign in to like notes."))

        runCatching {
            val newLiked = !note.isLikedByMe
            val delta = if (newLiked) 1L else -1L
            val batch = db.batch()
            val likeRef = db.collection("likes").document("${uid}_${note.noteId}")
            val noteRef = db.collection("notes").document(note.noteId)
            if (newLiked) {
                batch.set(likeRef, mapOf("userId" to uid, "noteId" to note.noteId, "createdAt" to FieldValue.serverTimestamp()))
            } else {
                batch.delete(likeRef)
            }
            batch.update(noteRef, "likeCount", FieldValue.increment(delta))
            batch.commit().await()
            dao.updateLocalLike(note.noteId, newLiked, delta)
            newLiked
        }.onFailure { FirebaseConfigGuard.recordNonFatal(context, it) }
    }

    suspend fun toggleBookmark(note: CommunityNote): Result<Boolean> = withContext(Dispatchers.IO) {
        val db = FirebaseConfigGuard.firestoreOrNull(context)
            ?: return@withContext Result.failure(FirebaseNotConfiguredException())
        val uid = FirebaseConfigGuard.authOrNull(context)?.currentUser?.uid
            ?: return@withContext Result.failure(IllegalStateException("Sign in to bookmark notes."))

        runCatching {
            val newBookmarked = !note.isBookmarkedByMe
            val ref = db.collection("bookmarks").document("${uid}_${note.noteId}")
            if (newBookmarked) {
                ref.set(mapOf("userId" to uid, "noteId" to note.noteId, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                ref.delete().await()
            }
            dao.updateLocalBookmark(note.noteId, newBookmarked)
            newBookmarked
        }.onFailure { FirebaseConfigGuard.recordNonFatal(context, it) }
    }

    suspend fun reportNote(note: CommunityNote, reason: String): Result<Unit> = withContext(Dispatchers.IO) {
        val db = FirebaseConfigGuard.firestoreOrNull(context)
            ?: return@withContext Result.failure(FirebaseNotConfiguredException())
        val uid = FirebaseConfigGuard.authOrNull(context)?.currentUser?.uid
            ?: return@withContext Result.failure(IllegalStateException("Sign in to report a note."))

        runCatching {
            val reportId = "rep_${uid}_${note.noteId}"
            db.collection("reports").document(reportId).set(
                mapOf(
                    "reportId" to reportId,
                    "noteId" to note.noteId,
                    "reporterId" to uid,
                    "reason" to reason.trim().take(500),
                    "status" to "PENDING_REVIEW",
                    "createdAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Unit
        }.onFailure { FirebaseConfigGuard.recordNonFatal(context, it) }
    }

    suspend fun deleteOwnedNote(note: CommunityNote): Result<Unit> = withContext(Dispatchers.IO) {
        val db = FirebaseConfigGuard.firestoreOrNull(context)
            ?: return@withContext Result.failure(FirebaseNotConfiguredException())
        val storage = FirebaseConfigGuard.storageOrNull(context)
        val uid = FirebaseConfigGuard.authOrNull(context)?.currentUser?.uid
            ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (note.uploaderId != uid) {
            return@withContext Result.failure(SecurityException("You can only delete your own notes."))
        }
        runCatching {
            if (storage != null && note.storagePath.isNotBlank()) {
                runCatching { storage.reference.child(note.storagePath).delete().await() }
            }
            db.collection("notes").document(note.noteId).delete().await()
            dao.deleteCachedNote(note.noteId)
        }.onFailure { FirebaseConfigGuard.recordNonFatal(context, it) }
    }

    suspend fun downloadForOffline(note: CommunityNote): Result<NoteDownloadEntity> = withContext(Dispatchers.IO) {
        // Never re-download already cached files!
        dao.getDownload(note.noteId)?.let { existing ->
            if (File(existing.localPath).exists()) {
                return@withContext Result.success(existing)
            }
        }
        val storage = FirebaseConfigGuard.storageOrNull(context)
            ?: return@withContext Result.failure(FirebaseNotConfiguredException())
        val db = FirebaseConfigGuard.firestoreOrNull(context)

        runCatching {
            val dir = File(context.filesDir, "community_notes").apply { mkdirs() }
            val safe = "${note.noteId}_${NoteFileUtils.sanitizeFileName(note.fileName)}"
            val dest = File(dir, safe)
            storage.reference.child(note.storagePath).getFile(dest).await()

            val dl = NoteDownloadEntity(
                noteId = note.noteId,
                title = note.title,
                subjectCode = note.subjectCode,
                subjectName = note.subjectName,
                fileName = note.fileName,
                mimeType = note.mimeType,
                localPath = dest.absolutePath,
                fileSizeBytes = dest.length(),
                sha256Hash = note.fileHash
            )
            dao.upsertDownload(dl)
            dao.incrementLocalDownloadCount(note.noteId)
            // Atomic server-side download increment (best-effort)
            runCatching {
                db?.collection("notes")?.document(note.noteId)
                    ?.update("downloadCount", FieldValue.increment(1L))
                    ?.await()
            }
            dl
        }.onFailure { FirebaseConfigGuard.recordNonFatal(context, it) }
    }

    suspend fun deleteOfflineDownload(download: NoteDownloadEntity) = withContext(Dispatchers.IO) {
        runCatching { File(download.localPath).delete() }
        dao.deleteDownload(download.noteId)
    }

    fun shareDownloadedFile(download: NoteDownloadEntity) {
        val file = File(download.localPath)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = download.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${download.title} (${download.subjectCode})")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share Note").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private suspend fun fetchFlaggedIds(
        db: com.google.firebase.firestore.FirebaseFirestore,
        collection: String,
        uid: String,
        noteIds: List<String>
    ): Set<String> {
        if (noteIds.isEmpty()) return emptySet()
        return runCatching {
            val found = mutableSetOf<String>()
            // Firestore whereIn supports up to 30 values; our page size is 20
            db.collection(collection)
                .whereEqualTo("userId", uid)
                .whereIn("noteId", noteIds.take(30))
                .get()
                .await()
                .documents
                .mapNotNullTo(found) { it.getString("noteId") }
            found
        }.getOrDefault(emptySet())
    }

    private fun DocumentSnapshot.toCacheEntity(
        likedSet: Set<String>,
        bookmarkedSet: Set<String>
    ): CommunityNoteCacheEntity? {
        val id = getString("noteId") ?: id
        val uploaderId = getString("uploaderId") ?: return null
        val uploadMs = (get("uploadTimestamp") as? Timestamp)?.toDate()?.time ?: System.currentTimeMillis()
        val updatedMs = (get("updatedTimestamp") as? Timestamp)?.toDate()?.time ?: uploadMs
        return CommunityNoteCacheEntity(
            noteId = id,
            uploaderId = uploaderId,
            uploaderName = getString("uploaderName") ?: "DTU Student",
            title = getString("title") ?: "Untitled Note",
            description = getString("description") ?: "",
            subjectName = getString("subjectName") ?: "",
            subjectCode = getString("subjectCode") ?: "",
            branchCode = getString("branchCode") ?: "IT",
            semesterNumber = (getLong("semesterNumber") ?: 6L).toInt(),
            unitNumber = (getLong("unitNumber") ?: 1L).toInt(),
            category = getString("category") ?: NoteCategory.LECTURE_NOTES.name,
            storagePath = getString("storagePath") ?: "",
            fileName = getString("fileName") ?: "document.pdf",
            mimeType = getString("mimeType") ?: "application/pdf",
            fileSizeBytes = getLong("fileSizeBytes") ?: 0L,
            fileHash = getString("fileHash") ?: "",
            visibility = getString("visibility") ?: NoteVisibility.COMMUNITY.name,
            uploadTimestamp = uploadMs,
            updatedTimestamp = updatedMs,
            likeCount = getLong("likeCount") ?: 0L,
            downloadCount = getLong("downloadCount") ?: 0L,
            moderationStatus = getString("moderationStatus") ?: "ACTIVE",
            isLikedByMe = id in likedSet,
            isBookmarkedByMe = id in bookmarkedSet
        )
    }

    private fun CommunityNoteCacheEntity.toModel(isDownloaded: Boolean) = CommunityNote(
        noteId = noteId,
        uploaderId = uploaderId,
        uploaderName = uploaderName,
        title = title,
        description = description,
        subjectName = subjectName,
        subjectCode = subjectCode,
        branchCode = branchCode,
        semesterNumber = semesterNumber,
        unitNumber = unitNumber,
        category = runCatching { NoteCategory.valueOf(category) }.getOrDefault(NoteCategory.LECTURE_NOTES),
        storagePath = storagePath,
        fileName = fileName,
        mimeType = mimeType,
        fileSizeBytes = fileSizeBytes,
        fileHash = fileHash,
        visibility = runCatching { NoteVisibility.valueOf(visibility) }.getOrDefault(NoteVisibility.COMMUNITY),
        uploadTimestamp = uploadTimestamp,
        updatedTimestamp = updatedTimestamp,
        likeCount = likeCount,
        downloadCount = downloadCount,
        moderationStatus = moderationStatus,
        isLikedByMe = isLikedByMe,
        isBookmarkedByMe = isBookmarkedByMe,
        isDownloaded = isDownloaded
    )
}
