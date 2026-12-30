package com.attendiq.core.data.firebase

import kotlinx.serialization.Serializable

@Serializable
enum class NoteVisibility(val label: String) {
    COMMUNITY("Share with Community"),
    PRIVATE("Only Me (Private)")
}

@Serializable
enum class NoteCategory(val label: String) {
    LECTURE_NOTES("Lecture Notes"),
    HANDWRITTEN("Handwritten Notes"),
    PYQ("Previous Year Paper"),
    ASSIGNMENT("Assignment"),
    SLIDES("Slides / PPT"),
    STUDY_MATERIAL("Study Material")
}

@Serializable
enum class NoteSortOrder(val label: String, val field: String) {
    LATEST("Latest Uploads", "uploadTimestamp"),
    MOST_LIKED("Most Liked", "likeCount"),
    MOST_DOWNLOADED("Most Downloaded", "downloadCount")
}

data class CommunityUser(
    val uid: String,
    val displayName: String,
    val email: String,
    val isEmailVerified: Boolean,
    val photoUrl: String?,
    val branchCode: String = "IT",
    val semesterNumber: Int = 6,
    val sectionName: String = "A",
    val isInstitutionalEmail: Boolean = email.endsWith(".ac.in", true) || email.endsWith(".edu", true)
)

data class CommunityNote(
    val noteId: String,
    val uploaderId: String,
    val uploaderName: String,
    val title: String,
    val description: String,
    val subjectName: String,
    val subjectCode: String,
    val branchCode: String,
    val semesterNumber: Int,
    val unitNumber: Int,
    val category: NoteCategory,
    val storagePath: String,
    val fileName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val fileHash: String,
    val visibility: NoteVisibility,
    val uploadTimestamp: Long,
    val updatedTimestamp: Long,
    val likeCount: Long,
    val downloadCount: Long,
    val moderationStatus: String,
    val isLikedByMe: Boolean = false,
    val isBookmarkedByMe: Boolean = false,
    val isDownloaded: Boolean = false
)

data class NoteFilterQuery(
    val searchQuery: String = "",
    val branchCode: String? = null,
    val semesterNumber: Int? = null,
    val subjectCode: String? = null,
    val category: NoteCategory? = null,
    val sortOrder: NoteSortOrder = NoteSortOrder.LATEST
)

data class NoteUploadRequest(
    val uriString: String,
    val fileName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val title: String,
    val description: String,
    val subjectCode: String,
    val subjectName: String,
    val branchCode: String,
    val semesterNumber: Int,
    val unitNumber: Int,
    val category: NoteCategory,
    val visibility: NoteVisibility
)

data class PagedNotesResult(
    val notes: List<CommunityNote>,
    val hasMore: Boolean,
    val fromCache: Boolean = false
)
