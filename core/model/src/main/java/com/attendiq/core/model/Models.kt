package com.attendiq.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class LectureType(val label: String, val shortCode: String) {
    THEORY("Theory", "L"),
    TUTORIAL("Tutorial", "T"),
    PRACTICAL("Lab / Practical", "P")
}

@Serializable
enum class AttendanceStatus(
    val label: String,
    val countsAsConducted: Boolean,
    val countsAsAttended: Boolean,
    val countsAsMissed: Boolean
) {
    ATTENDED("Attended", true, true, false),
    BUNKED("Bunked", true, false, true),
    ABSENT("Absent", true, false, true),
    CANCELLED("Cancelled by faculty", false, false, false),
    RESCHEDULED("Rescheduled", false, false, false),
    NOT_CONFIRMED("Not confirmed", false, false, false)
}

@Serializable
enum class LectureLifecycle {
    SCHEDULED,
    UPCOMING,
    IN_PROGRESS,
    AWAITING_CONFIRMATION,
    RECORDED,
    CANCELLED,
    RESCHEDULED,
    HOLIDAY
}

@Serializable
data class AttendanceLockInfo(
    val isAttendanceLocked: Boolean,
    val minutesUntilUnlock: Long,
    val lockMessage: String
)

@Serializable
data class LongWeekendInfo(
    val title: String,
    val startDate: String,
    val endDate: String,
    val totalDays: Int
)

@Serializable
enum class AttendancePolicyMode(val label: String) {
    COMBINED("Combined (Theory + Tutorial + Lab)"),
    SEPARATE_THEORY_PRACTICAL("Separate Theory & Lab")
}

@Serializable
enum class AttendanceHealth(val label: String) {
    SAFE("Safe"),
    WARNING("Approaching Limit"),
    DANGER("Below Target"),
    NO_DATA("No Data")
}

@Serializable
enum class HolidayType {
    PUBLIC,
    ACADEMIC_BREAK,
    EXAM_PERIOD,
    SPECIAL_WORKING_DAY
}

@Serializable
enum class AssignmentStatus {
    PENDING,
    IN_PROGRESS,
    COMPLETED,
    OVERDUE
}

@Serializable
enum class CommunityReportStatus {
    UNVERIFIED,
    CONFIRMED_BY_USER,
    DISMISSED
}

@Serializable
data class SubjectModel(
    val id: String,
    val code: String,
    val name: String,
    val shortName: String,
    val branchCode: String,
    val semesterNumber: Int,
    val isElective: Boolean = false,
    val electiveGroup: String? = null,
    val electiveSubGroup: String? = null,
    val colorHex: Long,
    val targetPercentage: Double = 75.0,
    val credits: Double = 4.0,
    val notes: String? = null
)

@Serializable
data class FacultyModel(
    val code: String,
    val fullName: String,
    val isPhdScholar: Boolean = false,
    val isTba: Boolean = false
)

@Serializable
data class TimetableSlotModel(
    val id: String,
    val sectionKey: String,
    val branchCode: String,
    val semesterNumber: Int,
    val sectionName: String,
    val subjectCode: String,
    val subjectName: String,
    val lectureType: LectureType,
    val dayOfWeek: Int, // 1 = Monday .. 7 = Sunday
    val startTime: String, // "HH:mm"
    val endTime: String,   // "HH:mm"
    val room: String,
    val facultyCodes: List<String>,
    val facultyNames: List<String>,
    val batchGroup: String? = null, // null = whole section, or "G1"/"G2"/"G3"
    val electiveGroup: String? = null, // "E1 A", "E1 B", "E2", "E3", "E4", "E4 A", "E4 B", "E5", "E6"
    val alternateWeekParity: Int? = null, // null = every week, 1 = odd, 2 = even
    val ambiguityFlag: String? = null,
    val sourceRef: String = "DTU Even Sem 2026-27 V1"
)

@Serializable
data class AmbiguityFlagModel(
    val id: String,
    val title: String,
    val subjectCode: String,
    val sectionKey: String,
    val batchGroup: String? = null,
    val description: String,
    val sourceA: String,
    val sourceB: String,
    val recommendedResolution: String,
    val severity: String = "WARNING" // INFO, WARNING, HIGH
)

@Serializable
data class LectureInstanceModel(
    val id: String,
    val timetableSlotId: String?,
    val sectionKey: String,
    val subjectCode: String,
    val subjectName: String,
    val lectureType: LectureType,
    val date: String, // "yyyy-MM-dd"
    val startTime: String,
    val endTime: String,
    val room: String,
    val facultyName: String,
    val batchGroup: String? = null,
    val electiveGroup: String? = null,
    val status: AttendanceStatus = AttendanceStatus.NOT_CONFIRMED,
    val lifecycle: LectureLifecycle = LectureLifecycle.SCHEDULED,
    val isExtraClass: Boolean = false,
    val rescheduledToInstanceId: String? = null,
    val rescheduledFromInstanceId: String? = null,
    val ambiguityNote: String? = null,
    val colorHex: Long = 0xFF3B82F6,
    val markedAtEpochMillis: Long? = null,
    val noteCount: Int = 0
)

@Serializable
data class AttendanceSummary(
    val subjectCode: String?,
    val attended: Int,
    val bunked: Int,
    val absent: Int,
    val cancelled: Int,
    val rescheduled: Int,
    val pending: Int,
    val baselineAttended: Int = 0,
    val baselineConducted: Int = 0,
    val targetPercentage: Double = 75.0
) {
    val totalMissed: Int get() = bunked + absent
    val totalConducted: Int get() = attended + totalMissed + baselineConducted
    val totalAttended: Int get() = attended + baselineAttended
    val percentage: Double
        get() = if (totalConducted == 0) 0.0 else (totalAttended.toDouble() / totalConducted.toDouble()) * 100.0
    val health: AttendanceHealth
        get() = when {
            totalConducted == 0 -> AttendanceHealth.NO_DATA
            percentage >= targetPercentage + 5.0 -> AttendanceHealth.SAFE
            percentage >= targetPercentage -> AttendanceHealth.WARNING
            else -> AttendanceHealth.DANGER
        }
}

@Serializable
data class RecoveryPrediction(
    val currentPercentage: Double,
    val targetPercentage: Double,
    val totalAttended: Int,
    val totalConducted: Int,
    val classesNeededToReachTarget: Int, // 0 if already at/above target
    val classesCanSafelyMiss: Int,       // 0 if below target or cannot miss
    val remainingScheduledClasses: Int,
    val projectedEndPercentageIfAllAttended: Double,
    val isTargetAchievable: Boolean,
    val insightMessage: String
)

@Serializable
data class StudentProfileModel(
    val id: String = "local-student",
    val fullName: String,
    val rollNumber: String = "",
    val email: String = "",
    val branchCode: String,
    val academicYear: String,
    val semesterNumber: Int,
    val sectionName: String,
    val labBatch: String, // "G1", "G2", "G3"
    val selectedElectives: List<String>, // list of subject keys e.g. "E1 A:IT308" or subject codes
    val sessionName: String = "Even Semester 2026-27",
    val sessionStartDate: String = "2027-01-01",
    val sessionEndDate: String = "2027-04-22",
    val targetPercentage: Double = 75.0,
    val policyMode: AttendancePolicyMode = AttendancePolicyMode.COMBINED,
    val cloudSyncEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false
) {
    val sectionKey: String get() = "${branchCode}_S${semesterNumber}_${sectionName}"
}

@Serializable
data class TimetableDataset(
    val institution: String,
    val department: String,
    val sessionName: String,
    val effectiveFrom: String,
    val version: String,
    val sourceFiles: List<String>,
    val defaultStartDate: String,
    val defaultEndDate: String,
    val labRooms: Map<String, String>,
    val sections: List<SectionOption>,
    val faculties: List<FacultyModel>,
    val subjects: List<SubjectModel>,
    val slots: List<TimetableSlotModel>,
    val ambiguities: List<AmbiguityFlagModel>,
    val defaultHolidays: List<HolidaySeed>
)

@Serializable
data class SectionOption(
    val key: String,
    val branchCode: String,
    val branchName: String,
    val semesterNumber: Int,
    val sectionName: String,
    val yearLabel: String,
    val batches: List<String>,
    val electiveSlots: List<ElectiveSlotOption> = emptyList()
)

@Serializable
data class ElectiveSlotOption(
    val slotLabel: String, // e.g., "E1", "E2", "E3", "E4", "E5", "E6"
    val title: String,
    val options: List<ElectiveChoice>
)

@Serializable
data class ElectiveChoice(
    val key: String,        // unique e.g., "E1 A|IT308"
    val electiveGroup: String, // e.g., "E1 A"
    val subjectCode: String,
    val subjectName: String,
    val facultyHint: String
)

@Serializable
data class HolidaySeed(
    val date: String,
    val title: String,
    val type: HolidayType,
    val note: String
)
