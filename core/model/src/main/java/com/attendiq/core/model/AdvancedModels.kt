package com.attendiq.core.model

import kotlinx.serialization.Serializable

// --- Smart Bunk Planner Models ---

@Serializable
enum class BunkVerdict(val label: String) {
    SAFE("Safe to Bunk"),
    CAUTION("Tight Margin"),
    RISKY("Below Target"),
    UNACHIEVABLE("Target Unachievable"),
    HOLIDAY("Holiday / No Classes")
}

@Serializable
data class SubjectBunkProjection(
    val subjectCode: String,
    val subjectName: String,
    val colorHex: Long,
    val targetPercentage: Double,
    val currentAttended: Int,
    val currentConducted: Int,
    val classesInPlan: Int,
    val remainingAfterPlan: Int,
    val currentPercentage: Double,
    val projectedAfterMissPercentage: Double,
    val projectedEndIfAttendRest: Double,
    val safeBunksLeft: Int,
    val recoveryNeededAfterMiss: Int,
    val isTargetAchievableNow: Boolean,
    val isTargetAchievableAfterMiss: Boolean,
    val verdict: BunkVerdict
)

@Serializable
data class DateRangeBunkPlan(
    val label: String,
    val startDate: String,
    val endDate: String,
    val teachingDaysSkipped: Int,
    val excludedHolidayDates: List<String>,
    val totalClassesToSkip: Int,
    val overallBeforePct: Double,
    val overallAfterPct: Double,
    val overallVerdict: BunkVerdict,
    val recommendation: String,
    val subjectProjections: List<SubjectBunkProjection>
)

@Serializable
data class EndOfSemesterPrediction(
    val subjectCode: String,
    val subjectName: String,
    val currentPct: Double,
    val targetPct: Double,
    val remainingLectures: Int,
    val bestPossiblePct: Double,
    val projectedAtCurrentRatePct: Double,
    val maxSafeSkipsFromNow: Int,
    val minLecturesNeededToHitTarget: Int,
    val isMathematicallyAchievable: Boolean
)

// --- Interactive Attendance Heatmap Models ---

@Serializable
enum class HeatmapIntensity {
    NONE,           // No scheduled class (weekend / empty)
    HOLIDAY,        // DTU holiday or academic break
    PENDING_ONLY,   // Classes happened/awaiting confirmation, none marked yet
    FULL_ATTENDED,  // 100% of marked classes attended
    PARTIAL,        // Mix of attended and missed
    MISSED          // All marked classes missed/bunked
}

@Serializable
data class HeatmapDayCell(
    val date: String,
    val attended: Int,
    val missed: Int,
    val cancelled: Int,
    val pending: Int,
    val isHoliday: Boolean,
    val holidayTitle: String? = null,
    val intensity: HeatmapIntensity,
    val lectures: List<LectureInstanceModel> = emptyList()
)

@Serializable
data class HeatmapWeekSummary(
    val weekStartIso: String,
    val weekEndIso: String,
    val attended: Int,
    val conducted: Int,
    val consistencyPct: Double
)

@Serializable
data class HeatmapAnalytics(
    val cells: List<HeatmapDayCell>,
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val bestWeek: HeatmapWeekSummary?,
    val worstWeek: HeatmapWeekSummary?,
    val monthlyConsistencyPct: Map<String, Double>,
    val totalActiveDays: Int,
    val fullyAttendedDays: Int
)

// --- Intelligent Free-Period Finder ---

@Serializable
data class FreePeriodSlot(
    val startTime: String,
    val endTime: String,
    val durationMinutes: Long,
    val previousSubject: String?,
    val nextSubject: String?,
    val nextRoom: String?,
    val isLongGap: Boolean
)

@Serializable
data class FreePeriodAnalysis(
    val dateIso: String,
    val firstClassStart: String?,
    val lastClassEnd: String?,
    val totalFreeMinutes: Long,
    val currentFreePeriod: FreePeriodSlot?,
    val nextFreePeriod: FreePeriodSlot?,
    val allGaps: List<FreePeriodSlot>
)

// --- SGPA / CGPA Calculator ---

@Serializable
data class GradePointRule(
    val grade: String,
    val points: Double,
    val label: String
)

@Serializable
data class SubjectGradeInput(
    val id: String,
    val subjectCode: String,
    val subjectName: String,
    val credits: Double,
    val grade: String
)

@Serializable
data class SemesterGpaRecord(
    val id: String,
    val semesterLabel: String,
    val totalCredits: Double,
    val sgpa: Double,
    val isCurrent: Boolean = false
)

@Serializable
data class TargetCgpaProjection(
    val currentCgpa: Double,
    val completedCredits: Double,
    val targetCgpa: Double,
    val nextSemesterCredits: Double,
    val requiredNextSgpa: Double,
    val isAchievableOnTenScale: Boolean,
    val message: String
)

// --- Intelligent Timetable Conflict Detection ---

@Serializable
enum class ConflictSeverity { INFO, WARNING, ACTION_NEEDED }

@Serializable
data class TimetableConflictItem(
    val id: String,
    val date: String,
    val title: String,
    val message: String,
    val suggestedAction: String,
    val severity: ConflictSeverity
)

// --- Friend Timetable Comparison (Opt-In, Zero Private Data!) ---

@Serializable
data class SharedSlotCompact(
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
    val subjectCode: String,
    val room: String
)

@Serializable
data class SharedTimetablePayload(
    val version: Int = 1,
    val displayLabel: String,
    val branchSemSec: String,
    val slots: List<SharedSlotCompact>
)

@Serializable
data class CommonPeriodItem(
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
    val durationMinutes: Long,
    val label: String
)

@Serializable
data class FriendComparisonResult(
    val friendLabel: String,
    val commonFreePeriods: List<CommonPeriodItem>,
    val commonLectures: List<CommonPeriodItem>
)

// --- Bunkify Semester Wrapped ---

@Serializable
data class SemesterWrappedStats(
    val studentName: String,
    val branchSemSec: String,
    val sessionName: String,
    val totalAttended: Int,
    val totalBunked: Int,
    val totalAbsent: Int,
    val totalCancelled: Int,
    val overallPct: Double,
    val totalLectureHoursAttended: Double,
    val highestSubjectCode: String?,
    val highestSubjectPct: Double,
    val lowestSubjectCode: String?,
    val lowestSubjectPct: Double,
    val longestStreakLectures: Int,
    val mostConsistentWeekday: String?,
    val totalHolidays: Int,
    val notesCreated: Int,
    val assignmentsCompleted: Int,
    val monthlyTrendDeltaPct: Double?,
    val personaTitle: String,
    val personaTagline: String
)

// --- Bunkify AI Assistant ---

@Serializable
enum class AiCardType {
    NONE,
    ATTENDANCE_SUMMARY,
    BUNK_VERDICT,
    TIMETABLE_LIST,
    SUBJECT_RISK_LIST,
    FREE_PERIODS,
    REVISION_PLAN
}

@Serializable
data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val cardType: AiCardType = AiCardType.NONE,
    val cardTitle: String = "",
    val cardBullets: List<String> = emptyList(),
    val cardBadge: String = "",
    val isLocalDeterministic: Boolean = true
)

// --- Notification Center Categories ---

@Serializable
enum class NotificationCategory(val label: String) {
    LECTURE("Lectures"),
    ATTENDANCE("Attendance"),
    LOW_ALERT("Low Alerts"),
    COMMUNITY("Community"),
    DEADLINES("Assignments & Exams"),
    HOLIDAY("Holidays"),
    TIMETABLE("Timetable"),
    SUMMARY("Summaries")
}

// --- Customizable Dashboard Bento Card IDs ---

@Serializable
enum class DashboardCardId(val title: String, val essential: Boolean = false) {
    ATTENDANCE_RING("Attendance Overview", essential = true),
    NEXT_LECTURE("Next Lecture", essential = true),
    QUICK_ACTIONS("Quick Shortcuts"),
    ALERTS("Pending & Alerts", essential = true),
    SMART_BUNK("Smart Bunk Tip"),
    HEATMAP_PREVIEW("Heatmap Preview"),
    FREE_PERIOD("Free-Period Radar"),
    SCHEDULE_TIMELINE("Today / Tomorrow Classes", essential = true),
    COMMUNITY_PREVIEW("Community Updates"),
    UPCOMING_MILESTONES("Exams, Tasks & Holidays")
}

// --- Community Class Update Types ---

@Serializable
enum class ClassUpdateType(val label: String) {
    CANCELLED("Lecture Cancelled"),
    FACULTY_ABSENT("Faculty Not Arrived"),
    ROOM_CHANGED("Classroom Changed"),
    RESCHEDULED("Lecture Rescheduled"),
    EXTRA_CLASS("Extra Class"),
    ASSIGNMENT("Assignment Announced"),
    EXAM("Exam Announcement"),
    NOTES_AVAILABLE("Notes Available")
}
