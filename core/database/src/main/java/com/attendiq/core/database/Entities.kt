package com.attendiq.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "students")
data class StudentEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val rollNumber: String = "",
    val email: String = "",
    val cloudUid: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "branches")
data class BranchEntity(
    @PrimaryKey val code: String,
    val name: String,
    val department: String = "Department of Information Technology"
)

@Entity(tableName = "semesters")
data class SemesterEntity(
    @PrimaryKey val id: String,
    val number: Int,
    val yearLabel: String
)

@Entity(
    tableName = "sections",
    indices = [Index("branchCode"), Index("semesterId")]
)
data class SectionEntity(
    @PrimaryKey val key: String,
    val branchCode: String,
    val semesterId: String,
    val semesterNumber: Int,
    val sectionName: String
)

@Entity(
    tableName = "lab_batches",
    indices = [Index("sectionKey")]
)
data class LabBatchEntity(
    @PrimaryKey val id: String,
    val sectionKey: String,
    val batchName: String
)

@Entity(tableName = "academic_sessions")
data class AcademicSessionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val startDate: String,
    val endDate: String,
    val effectiveFrom: String,
    val isActive: Boolean = true
)

@Entity(
    tableName = "academic_profiles",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("studentId"), Index("sectionKey")]
)
data class AcademicProfileEntity(
    @PrimaryKey val id: String,
    val studentId: String,
    val branchCode: String,
    val academicYear: String,
    val semesterNumber: Int,
    val sectionName: String,
    val sectionKey: String,
    val labBatch: String,
    val selectedElectivesCsv: String,
    val sessionId: String,
    val sessionName: String,
    val sessionStartDate: String,
    val sessionEndDate: String,
    val targetPercentage: Double = 75.0,
    val policyMode: String = "COMBINED",
    val cloudSyncEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey val id: String,
    val code: String,
    val name: String,
    val shortName: String,
    val branchCode: String,
    val semesterNumber: Int,
    val isElective: Boolean,
    val electiveGroup: String?,
    val colorHex: Long,
    val targetPercentage: Double,
    val credits: Double,
    val notes: String?
)

@Entity(tableName = "faculties")
data class FacultyEntity(
    @PrimaryKey val code: String,
    val fullName: String,
    val isPhdScholar: Boolean,
    val isTba: Boolean
)

@Entity(tableName = "timetable_versions")
data class TimetableVersionEntity(
    @PrimaryKey val id: String,
    val versionCode: String,
    val sessionId: String,
    val effectiveFrom: String,
    val sourceSummary: String,
    val importedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "timetable_slots",
    indices = [Index("sectionKey"), Index("subjectCode"), Index("dayOfWeek")]
)
data class TimetableSlotEntity(
    @PrimaryKey val id: String,
    val versionId: String,
    val sectionKey: String,
    val branchCode: String,
    val semesterNumber: Int,
    val sectionName: String,
    val subjectCode: String,
    val subjectName: String,
    val lectureType: String,
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
    val room: String,
    val facultyCodesCsv: String,
    val facultyNamesCsv: String,
    val batchGroup: String?,
    val electiveGroup: String?,
    val alternateWeekParity: Int?,
    val ambiguityFlag: String?,
    val sourceRef: String
)

@Entity(
    tableName = "lecture_instances",
    indices = [
        Index("date"),
        Index("subjectCode"),
        Index("sectionKey"),
        Index(value = ["timetableSlotId", "date", "startTime"], unique = true)
    ]
)
data class LectureInstanceEntity(
    @PrimaryKey val id: String,
    val timetableSlotId: String?,
    val sectionKey: String,
    val subjectCode: String,
    val subjectName: String,
    val lectureType: String,
    val date: String,
    val startTime: String,
    val endTime: String,
    val room: String,
    val facultyName: String,
    val batchGroup: String?,
    val electiveGroup: String?,
    val isExtraClass: Boolean = false,
    val rescheduledToInstanceId: String? = null,
    val rescheduledFromInstanceId: String? = null,
    val ambiguityNote: String? = null,
    val colorHex: Long = 0xFF3B82F6L
)

@Entity(
    tableName = "attendance_records",
    foreignKeys = [
        ForeignKey(
            entity = LectureInstanceEntity::class,
            parentColumns = ["id"],
            childColumns = ["lectureInstanceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["lectureInstanceId"], unique = true), Index("subjectCode"), Index("markedAt")]
)
data class AttendanceRecordEntity(
    @PrimaryKey val id: String,
    val lectureInstanceId: String,
    val subjectCode: String,
    val status: String, // AttendanceStatus.name
    val reason: String? = null,
    val source: String = "USER", // USER, NOTIFICATION, IMPORT, CORRECTION
    val markedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: String = "LOCAL_ONLY"
)

@Entity(tableName = "attendance_policies")
data class AttendancePolicyEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val subjectCode: String?, // null = global default
    val targetPercentage: Double,
    val policyMode: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "attendance_baselines",
    indices = [Index(value = ["profileId", "subjectCode"], unique = true)]
)
data class AttendanceBaselineEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val subjectCode: String,
    val attendedCount: Int,
    val conductedCount: Int,
    val asOfDate: String,
    val note: String? = null
)

@Entity(
    tableName = "lecture_notes",
    indices = [Index("subjectCode"), Index("date"), Index("lectureInstanceId")]
)
data class LectureNoteEntity(
    @PrimaryKey val id: String,
    val lectureInstanceId: String?,
    val subjectCode: String,
    val subjectName: String,
    val facultyName: String,
    val date: String,
    val title: String,
    val content: String,
    val understandingRating: Int = 3, // 1..5
    val doubts: String = "",
    val importantTopics: String = "",
    val homeworkAssigned: String = "",
    val isBookmarked: Boolean = false,
    val revisionReminderDate: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "attachments",
    foreignKeys = [
        ForeignKey(
            entity = LectureNoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("noteId")]
)
data class AttachmentEntity(
    @PrimaryKey val id: String,
    val noteId: String,
    val displayName: String,
    val mimeType: String,
    val uriString: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "assignments", indices = [Index("dueDate"), Index("subjectCode")])
data class AssignmentEntity(
    @PrimaryKey val id: String,
    val subjectCode: String,
    val title: String,
    val description: String = "",
    val dueDate: String,
    val priority: String = "MEDIUM",
    val status: String = "PENDING",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "examinations", indices = [Index("examDate"), Index("subjectCode")])
data class ExaminationEntity(
    @PrimaryKey val id: String,
    val subjectCode: String,
    val title: String,
    val examType: String = "MID_SEM",
    val examDate: String,
    val startTime: String = "10:00",
    val room: String = "TBA",
    val syllabusNote: String = ""
)

@Entity(tableName = "holidays", indices = [Index("date")])
data class HolidayEntity(
    @PrimaryKey val id: String,
    val date: String,
    val title: String,
    val type: String, // HolidayType.name
    val note: String = ""
)

@Entity(tableName = "notification_preferences")
data class NotificationPreferenceEntity(
    @PrimaryKey val id: String = "default",
    val preLectureEnabled: Boolean = true,
    val preLectureMinutesBefore: Int = 15,
    val postLectureEnabled: Boolean = true,
    val morningSummaryEnabled: Boolean = true,
    val morningSummaryHour: Int = 7,
    val morningSummaryMinute: Int = 30,
    val lowAttendanceWarningEnabled: Boolean = true,
    val pendingReminderEnabled: Boolean = true,
    val examAssignmentReminderEnabled: Boolean = true,
    val weeklyReportEnabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "community_reports", indices = [Index("lectureInstanceId")])
data class CommunityReportEntity(
    @PrimaryKey val id: String,
    val lectureInstanceId: String?,
    val sectionKey: String,
    val subjectCode: String,
    val date: String,
    val reportType: String, // CANCELLED, RESCHEDULED, ROOM_CHANGE, FACULTY_SUB
    val message: String,
    val status: String = "UNVERIFIED",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ambiguity_flags")
data class AmbiguityFlagEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subjectCode: String,
    val sectionKey: String,
    val batchGroup: String?,
    val description: String,
    val sourceA: String,
    val sourceB: String,
    val recommendedResolution: String,
    val severity: String,
    val isResolved: Boolean = false,
    val resolutionNote: String? = null
)

@Entity(tableName = "todo_items")
data class TodoItemEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subjectCode: String? = null,
    val dueDate: String? = null,
    val isDone: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "community_notes_cache",
    indices = [
        Index("subjectCode"),
        Index("branchCode"),
        Index("semesterNumber"),
        Index("uploaderId"),
        Index("visibility"),
        Index("fileHash")
    ]
)
data class CommunityNoteCacheEntity(
    @PrimaryKey val noteId: String,
    val uploaderId: String,
    val uploaderName: String,
    val title: String,
    val description: String,
    val subjectName: String,
    val subjectCode: String,
    val branchCode: String,
    val semesterNumber: Int,
    val unitNumber: Int,
    val category: String,
    val storagePath: String,
    val fileName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val fileHash: String,
    val visibility: String, // COMMUNITY | PRIVATE
    val uploadTimestamp: Long,
    val updatedTimestamp: Long,
    val likeCount: Long = 0,
    val downloadCount: Long = 0,
    val moderationStatus: String = "ACTIVE", // ACTIVE | FLAGGED | REMOVED
    val isLikedByMe: Boolean = false,
    val isBookmarkedByMe: Boolean = false,
    val cachedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "note_downloads",
    indices = [Index("sha256Hash"), Index("downloadedAt")]
)
data class NoteDownloadEntity(
    @PrimaryKey val noteId: String,
    val title: String,
    val subjectCode: String,
    val subjectName: String,
    val fileName: String,
    val mimeType: String,
    val localPath: String,
    val fileSizeBytes: Long,
    val sha256Hash: String,
    val downloadedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "pending_note_uploads",
    indices = [Index("status"), Index("sha256Hash")]
)
data class PendingNoteUploadEntity(
    @PrimaryKey val uploadId: String,
    val noteId: String,
    val uriString: String,
    val fileName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val sha256Hash: String,
    val title: String,
    val description: String,
    val subjectCode: String,
    val subjectName: String,
    val branchCode: String,
    val semesterNumber: Int,
    val unitNumber: Int,
    val category: String,
    val visibility: String,
    val progressPercent: Int = 0,
    val status: String = "QUEUED", // QUEUED | UPLOADING | PAUSED | FAILED | COMPLETED | CANCELLED
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

// ---- v4 Entities: Notification Center, CGPA, Community Updates, Friends, Subtasks ----

@Entity(
    tableName = "notification_history",
    indices = [Index("category"), Index("isRead"), Index("createdAt"), Index(value = ["dedupKey"], unique = true)]
)
data class NotificationHistoryEntity(
    @PrimaryKey val id: String,
    val category: String, // NotificationCategory.name
    val title: String,
    val body: String,
    val deepLinkRoute: String = "home",
    val dedupKey: String,
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "semester_grade_records", indices = [Index("createdAt")])
data class SemesterGradeRecordEntity(
    @PrimaryKey val id: String,
    val semesterLabel: String,
    val totalCredits: Double,
    val sgpa: Double,
    val isCurrent: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "community_class_updates",
    indices = [Index("sectionKey"), Index("subjectCode"), Index("eventDate"), Index("expiresAt"), Index(value = ["dedupKey"], unique = true)]
)
data class CommunityClassUpdateEntity(
    @PrimaryKey val id: String,
    val sectionKey: String,
    val subjectCode: String,
    val eventDate: String,
    val updateType: String, // ClassUpdateType.name
    val message: String,
    val authorName: String,
    val isMine: Boolean = true,
    val confirmVotes: Int = 1,
    val disputeVotes: Int = 0,
    val myVote: Int = 1, // 1 confirm, -1 dispute, 0 none
    val isVerifiedAdmin: Boolean = false,
    val isWithdrawn: Boolean = false,
    val dedupKey: String,
    val createdAt: Long = System.currentTimeMillis(),
    val expiresAt: Long = System.currentTimeMillis() + 72L * 3600_000L
)

@Entity(tableName = "friend_timetables")
data class FriendTimetableEntity(
    @PrimaryKey val id: String,
    val displayLabel: String,
    val branchSemSec: String,
    val shareCode: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "exam_revision_tasks",
    foreignKeys = [
        ForeignKey(
            entity = ExaminationEntity::class,
            parentColumns = ["id"],
            childColumns = ["examId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("examId")]
)
data class ExamRevisionTaskEntity(
    @PrimaryKey val id: String,
    val examId: String,
    val title: String,
    val isDone: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "assignment_subtasks",
    foreignKeys = [
        ForeignKey(
            entity = AssignmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["assignmentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("assignmentId")]
)
data class AssignmentSubtaskEntity(
    @PrimaryKey val id: String,
    val assignmentId: String,
    val title: String,
    val isDone: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
