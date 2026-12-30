package com.attendiq.app.feature.notes

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.attendiq.core.data.firebase.CommunityNote
import com.attendiq.core.data.firebase.CommunityNotesRepository
import com.attendiq.core.data.firebase.CommunityUser
import com.attendiq.core.data.firebase.FirebaseAuthManager
import com.attendiq.core.data.firebase.NoteFilterQuery
import com.attendiq.core.data.firebase.NoteSortOrder
import com.attendiq.core.data.firebase.NoteUploadRequest
import com.attendiq.core.database.NoteDownloadEntity
import com.attendiq.core.database.PendingNoteUploadEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CommunityNotesUiState(
    val isFirebaseConfigured: Boolean = false,
    val currentUser: CommunityUser? = null,
    val communityNotes: List<CommunityNote> = emptyList(),
    val myCloudNotes: List<CommunityNote> = emptyList(),
    val bookmarkedNotes: List<CommunityNote> = emptyList(),
    val downloads: List<NoteDownloadEntity> = emptyList(),
    val pendingUploads: List<PendingNoteUploadEntity> = emptyList(),
    val filter: NoteFilterQuery = NoteFilterQuery(),
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMoreCommunity: Boolean = false,
    val hasMoreMyNotes: Boolean = false,
    val isSigningIn: Boolean = false,
    val downloadingNoteId: String? = null,
    val message: String? = null
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class CommunityNotesViewModel @Inject constructor(
    private val authManager: FirebaseAuthManager,
    private val notesRepo: CommunityNotesRepository
) : ViewModel() {

    private val _filter = MutableStateFlow(NoteFilterQuery())
    private val _flags = MutableStateFlow(LocalFlags())

    private val _myCloudNotes = authManager.currentUser.flatMapLatest { user ->
        notesRepo.observeMyCachedNotes(user?.uid)
    }

    val uiState: StateFlow<CommunityNotesUiState> = combine(
        authManager.currentUser,
        notesRepo.observeCachedCommunityNotes(),
        _myCloudNotes,
        notesRepo.observeBookmarkedNotes(),
        combine(
            notesRepo.observeDownloads(),
            notesRepo.observePendingUploads(),
            _filter,
            _flags
        ) { dl, upl, f, fl -> ExtraBundle(dl, upl, f, fl) }
    ) { user, comm, mine, bm, ex ->
        CommunityNotesUiState(
            isFirebaseConfigured = authManager.isFirebaseConfigured,
            currentUser = user,
            communityNotes = applyLocalFilter(comm, ex.filter),
            myCloudNotes = mine,
            bookmarkedNotes = bm,
            downloads = ex.downloads,
            pendingUploads = ex.pendingUploads,
            filter = ex.filter,
            isRefreshing = ex.flags.isRefreshing,
            isLoadingMore = ex.flags.isLoadingMore,
            hasMoreCommunity = ex.flags.hasMoreCommunity,
            hasMoreMyNotes = ex.flags.hasMoreMyNotes,
            isSigningIn = ex.flags.isSigningIn,
            downloadingNoteId = ex.flags.downloadingNoteId,
            message = ex.flags.message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CommunityNotesUiState(isFirebaseConfigured = authManager.isFirebaseConfigured)
    )

    private fun applyLocalFilter(notes: List<CommunityNote>, f: NoteFilterQuery): List<CommunityNote> {
        val filtered = notes.filter { n ->
            (f.branchCode.isNullOrBlank() || n.branchCode.equals(f.branchCode, true)) &&
                (f.semesterNumber == null || n.semesterNumber == f.semesterNumber) &&
                (f.subjectCode.isNullOrBlank() || n.subjectCode.equals(f.subjectCode, true)) &&
                (f.category == null || n.category == f.category) &&
                (f.searchQuery.isBlank() ||
                    n.title.contains(f.searchQuery, true) ||
                    n.subjectCode.contains(f.searchQuery, true) ||
                    n.subjectName.contains(f.searchQuery, true) ||
                    n.description.contains(f.searchQuery, true) ||
                    n.uploaderName.contains(f.searchQuery, true))
        }
        return when (f.sortOrder) {
            NoteSortOrder.LATEST -> filtered.sortedByDescending { it.uploadTimestamp }
            NoteSortOrder.MOST_LIKED -> filtered.sortedByDescending { it.likeCount }
            NoteSortOrder.MOST_DOWNLOADED -> filtered.sortedByDescending { it.downloadCount }
        }
    }

    fun clearMessage() {
        _flags.value = _flags.value.copy(message = null)
    }

    fun updateFilter(filter: NoteFilterQuery, fetchRemote: Boolean = false) {
        _filter.value = filter
        if (fetchRemote) refreshCommunity()
    }

    fun signInWithGoogle(activity: Activity, branch: String, semester: Int, section: String) {
        viewModelScope.launch {
            _flags.value = _flags.value.copy(isSigningIn = true, message = null)
            val res = authManager.signInWithGoogle(activity, branch, semester, section)
            _flags.value = _flags.value.copy(
                isSigningIn = false,
                message = res.fold(
                    onSuccess = { "Welcome to Bunkify Community, ${it.displayName.substringBefore(" ")}!" },
                    onFailure = { it.message ?: "Google Sign-In failed." }
                )
            )
            if (res.isSuccess) {
                refreshCommunity()
                refreshMyNotes()
            }
        }
    }

    fun sendEmailVerification() {
        viewModelScope.launch {
            val res = authManager.sendEmailVerification()
            _flags.value = _flags.value.copy(
                message = res.fold(
                    onSuccess = { "Verification email sent. Check your inbox!" },
                    onFailure = { it.message ?: "Couldn't send verification email." }
                )
            )
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authManager.signOut()
            _flags.value = _flags.value.copy(message = "Signed out of Bunkify Community. Offline attendance is untouched.")
        }
    }

    fun deleteCloudAccount() {
        viewModelScope.launch {
            val res = authManager.deleteAccount()
            _flags.value = _flags.value.copy(
                message = res.fold(
                    onSuccess = { "Cloud account and uploaded notes deleted." },
                    onFailure = { it.message ?: "Account deletion failed." }
                )
            )
        }
    }

    fun refreshCommunity() {
        viewModelScope.launch {
            _flags.value = _flags.value.copy(isRefreshing = true)
            val res = notesRepo.fetchCommunityNotes(_filter.value, loadMore = false)
            _flags.value = _flags.value.copy(
                isRefreshing = false,
                hasMoreCommunity = res.getOrNull()?.hasMore ?: false,
                message = res.exceptionOrNull()?.message
            )
        }
    }

    fun loadMoreCommunity() {
        if (_flags.value.isLoadingMore || !_flags.value.hasMoreCommunity) return
        viewModelScope.launch {
            _flags.value = _flags.value.copy(isLoadingMore = true)
            val res = notesRepo.fetchCommunityNotes(_filter.value, loadMore = true)
            _flags.value = _flags.value.copy(
                isLoadingMore = false,
                hasMoreCommunity = res.getOrNull()?.hasMore ?: false,
                message = res.exceptionOrNull()?.message
            )
        }
    }

    fun refreshMyNotes() {
        viewModelScope.launch {
            val res = notesRepo.fetchMyNotes(loadMore = false)
            _flags.value = _flags.value.copy(
                hasMoreMyNotes = res.getOrNull()?.hasMore ?: false
            )
        }
    }

    fun uploadNote(request: NoteUploadRequest) {
        viewModelScope.launch {
            val res = notesRepo.enqueueUpload(request)
            _flags.value = _flags.value.copy(
                message = res.fold(
                    onSuccess = { "Upload queued in background (${it.fileName})." },
                    onFailure = { it.message ?: "Could not queue upload." }
                )
            )
        }
    }

    fun retryUpload(uploadId: String) {
        notesRepo.retryUpload(uploadId)
        _flags.value = _flags.value.copy(message = "Retrying upload...")
    }

    fun cancelUpload(uploadId: String) {
        viewModelScope.launch {
            notesRepo.cancelUpload(uploadId)
            _flags.value = _flags.value.copy(message = "Upload cancelled.")
        }
    }

    fun toggleLike(note: CommunityNote) {
        viewModelScope.launch {
            val res = notesRepo.toggleLike(note)
            res.onFailure { _flags.value = _flags.value.copy(message = it.message) }
        }
    }

    fun toggleBookmark(note: CommunityNote) {
        viewModelScope.launch {
            val res = notesRepo.toggleBookmark(note)
            res.onFailure { _flags.value = _flags.value.copy(message = it.message) }
        }
    }

    fun reportNote(note: CommunityNote, reason: String) {
        viewModelScope.launch {
            val res = notesRepo.reportNote(note, reason)
            _flags.value = _flags.value.copy(
                message = res.fold(
                    onSuccess = { "Thanks! Report submitted for moderator review." },
                    onFailure = { it.message ?: "Failed to submit report." }
                )
            )
        }
    }

    fun deleteNote(note: CommunityNote) {
        viewModelScope.launch {
            val res = notesRepo.deleteOwnedNote(note)
            _flags.value = _flags.value.copy(
                message = res.fold(
                    onSuccess = { "Note removed from Bunkify cloud." },
                    onFailure = { it.message ?: "Could not delete note." }
                )
            )
        }
    }

    fun downloadNote(note: CommunityNote, onDownloaded: ((NoteDownloadEntity) -> Unit)? = null) {
        viewModelScope.launch {
            _flags.value = _flags.value.copy(downloadingNoteId = note.noteId)
            val res = notesRepo.downloadForOffline(note)
            _flags.value = _flags.value.copy(
                downloadingNoteId = null,
                message = res.fold(
                    onSuccess = { "Saved '${it.fileName}' for offline reading!" },
                    onFailure = { it.message ?: "Download failed." }
                )
            )
            res.getOrNull()?.let { onDownloaded?.invoke(it) }
        }
    }

    fun shareDownload(dl: NoteDownloadEntity) {
        notesRepo.shareDownloadedFile(dl)
    }

    fun deleteDownload(dl: NoteDownloadEntity) {
        viewModelScope.launch {
            notesRepo.deleteOfflineDownload(dl)
            _flags.value = _flags.value.copy(message = "Removed offline copy.")
        }
    }

    private data class LocalFlags(
        val isRefreshing: Boolean = false,
        val isLoadingMore: Boolean = false,
        val hasMoreCommunity: Boolean = false,
        val hasMoreMyNotes: Boolean = false,
        val isSigningIn: Boolean = false,
        val downloadingNoteId: String? = null,
        val message: String? = null
    )

    private data class ExtraBundle(
        val downloads: List<NoteDownloadEntity>,
        val pendingUploads: List<PendingNoteUploadEntity>,
        val filter: NoteFilterQuery,
        val flags: LocalFlags
    )
}
