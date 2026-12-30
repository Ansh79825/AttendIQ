package com.attendiq.core.data.firebase

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.attendiq.core.database.CommunityNotesDao
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface NoteUploadEntryPoint {
    fun communityNotesDao(): CommunityNotesDao
    fun communityNotesRepository(): CommunityNotesRepository
}

/**
 * WorkManager worker for resilient background uploads to Firebase Cloud Storage + Firestore.
 * Supports automatic retry on transient network failures and reports live progress percentage.
 */
class NoteUploadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val uploadId = inputData.getString(KEY_UPLOAD_ID) ?: return Result.failure()
        val entry = EntryPointAccessors.fromApplication(applicationContext, NoteUploadEntryPoint::class.java)
        val dao = entry.communityNotesDao()
        val repo = entry.communityNotesRepository()

        val pending = dao.getPendingUpload(uploadId) ?: return Result.failure()
        if (pending.status == "CANCELLED") return Result.success()

        dao.updateUploadProgress(uploadId, "UPLOADING", 5, null)
        val result = repo.performUpload(pending) { pct ->
            setProgress(workDataOf(KEY_PROGRESS to pct))
        }

        return if (result.isSuccess) {
            Result.success()
        } else {
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_UPLOAD_ID = "upload_id"
        const val KEY_PROGRESS = "progress"
    }
}
