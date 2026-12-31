package com.attendiq.core.common

import com.attendiq.core.model.AttendanceStatus
import com.attendiq.core.model.ConflictSeverity
import com.attendiq.core.model.LectureInstanceModel
import com.attendiq.core.model.TimetableConflictItem

/**
 * Clean timetable conflict detector. Surfaces ONLY genuine, actionable scheduling issues
 * affecting the student — never raw internal parser or developer flags.
 */
object TimetableConflictDetector {

    fun detect(instances: List<LectureInstanceModel>): List<TimetableConflictItem> {
        val conflicts = mutableListOf<TimetableConflictItem>()
        val activeByDate = instances
            .filter { it.status != AttendanceStatus.CANCELLED && it.status != AttendanceStatus.RESCHEDULED }
            .groupBy { it.date }

        for ((date, dayList) in activeByDate) {
            val sorted = dayList.sortedBy { it.startTime }
            for (i in sorted.indices) {
                val a = sorted[i]
                val aStart = runCatching { CampusClock.parseTime(a.startTime) }.getOrNull()
                val aEnd = runCatching { CampusClock.parseTime(a.endTime) }.getOrNull()
                if (aStart == null || aEnd == null || !aEnd.isAfter(aStart)) {
                    conflicts.add(
                        TimetableConflictItem(
                            id = "dur_${a.id}",
                            date = date,
                            title = "Unusual class timing",
                            message = "${a.subjectCode} on ${CampusClock.formatShortDate(date)} has an invalid time range (${a.startTime}–${a.endTime}).",
                            suggestedAction = "Tap the lecture to update its timing.",
                            severity = ConflictSeverity.ACTION_NEEDED
                        )
                    )
                    continue
                }
                for (j in i + 1 until sorted.size) {
                    val b = sorted[j]
                    val bStart = runCatching { CampusClock.parseTime(b.startTime) }.getOrNull() ?: continue
                    val bEnd = runCatching { CampusClock.parseTime(b.endTime) }.getOrNull() ?: continue
                    if (bStart.isBefore(aEnd) && bEnd.isAfter(aStart)) {
                        val isDup = a.subjectCode == b.subjectCode && a.startTime == b.startTime && a.endTime == b.endTime
                        conflicts.add(
                            TimetableConflictItem(
                                id = "ov_${a.id}_${b.id}",
                                date = date,
                                title = if (isDup) "Duplicate lecture entry" else "Overlapping classes",
                                message = if (isDup)
                                    "${a.subjectCode} appears twice at ${a.startTime}–${a.endTime} on ${CampusClock.formatShortDate(date)}."
                                else
                                    "${a.subjectCode} (${a.startTime}–${a.endTime}) overlaps with ${b.subjectCode} (${b.startTime}–${b.endTime}) on ${CampusClock.formatShortDate(date)}.",
                                suggestedAction = if (isDup) "Cancel the duplicate entry if not applicable."
                                else "Check your electives/lab batch or reschedule the extra class.",
                                severity = if (isDup) ConflictSeverity.WARNING else ConflictSeverity.ACTION_NEEDED
                            )
                        )
                    }
                }
            }
        }
        return conflicts.distinctBy { it.title + it.message }.take(15)
    }
}
