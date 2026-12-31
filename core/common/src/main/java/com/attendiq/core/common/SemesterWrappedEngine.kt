package com.attendiq.core.common

import com.attendiq.core.model.AttendanceStatus
import com.attendiq.core.model.AttendanceSummary
import com.attendiq.core.model.LectureInstanceModel
import com.attendiq.core.model.SemesterWrappedStats
import java.time.Duration
import java.time.YearMonth

object SemesterWrappedEngine {

    fun generate(
        studentName: String,
        branchSemSec: String,
        sessionName: String,
        instances: List<LectureInstanceModel>,
        overallSummary: AttendanceSummary,
        subjectSummaries: Map<String, AttendanceSummary>,
        totalHolidays: Int,
        notesCreated: Int,
        assignmentsCompleted: Int
    ): SemesterWrappedStats {
        val attendedInstances = instances.filter { it.status == AttendanceStatus.ATTENDED }
        val totalHours = attendedInstances.sumOf { lec ->
            val s = runCatching { CampusClock.parseTime(lec.startTime) }.getOrNull()
            val e = runCatching { CampusClock.parseTime(lec.endTime) }.getOrNull()
            if (s != null && e != null && e.isAfter(s)) Duration.between(s, e).toMinutes() / 60.0 else 1.0
        }

        val activeSubjects = subjectSummaries.filterValues { it.totalConducted > 0 }
        val highest = activeSubjects.maxByOrNull { it.value.percentage }
        val lowest = activeSubjects.minByOrNull { it.value.percentage }

        // Longest streak of consecutive attended conducted lectures
        val conductedSorted = instances
            .filter { it.status.countsAsConducted }
            .sortedWith(compareBy<LectureInstanceModel> { it.date }.thenBy { it.startTime })
        var longest = 0
        var cur = 0
        for (item in conductedSorted) {
            if (item.status == AttendanceStatus.ATTENDED) {
                cur++
                if (cur > longest) longest = cur
            } else cur = 0
        }

        // Most consistent weekday
        val mostConsistentDay = conductedSorted
            .groupBy { CampusClock.parseDate(it.date).dayOfWeek }
            .mapValues { (_, list) ->
                list.count { it.status == AttendanceStatus.ATTENDED }.toDouble() / list.size
            }
            .maxByOrNull { it.value }
            ?.key?.name?.lowercase()?.replaceFirstChar { it.uppercase() }

        // Monthly trend delta (last month minus first month)
        val monthly = conductedSorted
            .groupBy { YearMonth.from(CampusClock.parseDate(it.date)) }
            .toSortedMap()
            .values
            .map { list -> list.count { it.status == AttendanceStatus.ATTENDED }.toDouble() / list.size * 100.0 }
        val delta = if (monthly.size >= 2) monthly.last() - monthly.first() else null

        val (persona, tagline) = when {
            overallSummary.totalConducted == 0 -> "Fresh Semester Explorer" to "Mark your first classes to unlock your full Bunkify Wrapped!"
            overallSummary.percentage >= 90 -> "Front-Bench Legend" to "Faculty probably double-check the room when you miss a class."
            overallSummary.percentage >= 80 -> "Strategic Scholar" to "High attendance, smart bunks, zero panic before exams."
            overallSummary.percentage >= 75 -> "Edge-of-Glory Tactician" to "Living dangerously right above the 75% safe zone."
            else -> "Comeback Kid in Progress" to "Time to lock in — every upcoming class counts!"
        }

        return SemesterWrappedStats(
            studentName = studentName,
            branchSemSec = branchSemSec,
            sessionName = sessionName,
            totalAttended = overallSummary.totalAttended,
            totalBunked = overallSummary.bunked,
            totalAbsent = overallSummary.absent,
            totalCancelled = overallSummary.cancelled,
            overallPct = overallSummary.percentage,
            totalLectureHoursAttended = totalHours,
            highestSubjectCode = highest?.key,
            highestSubjectPct = highest?.value?.percentage ?: 0.0,
            lowestSubjectCode = lowest?.key,
            lowestSubjectPct = lowest?.value?.percentage ?: 0.0,
            longestStreakLectures = longest,
            mostConsistentWeekday = mostConsistentDay,
            totalHolidays = totalHolidays,
            notesCreated = notesCreated,
            assignmentsCompleted = assignmentsCompleted,
            monthlyTrendDeltaPct = delta,
            personaTitle = persona,
            personaTagline = tagline
        )
    }
}
