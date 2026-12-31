package com.attendiq.core.common

import com.attendiq.core.model.AttendanceStatus
import com.attendiq.core.model.HeatmapAnalytics
import com.attendiq.core.model.HeatmapDayCell
import com.attendiq.core.model.HeatmapIntensity
import com.attendiq.core.model.HeatmapWeekSummary
import com.attendiq.core.model.LectureInstanceModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * Generates GitHub-style attendance contribution heatmap cells and consistency analytics
 * strictly from real recorded & scheduled attendance instances.
 */
object HeatmapAnalyzer {

    fun build(
        instances: List<LectureInstanceModel>,
        holidays: Map<String, String>, // dateIso -> title
        startDate: LocalDate,
        endDate: LocalDate,
        subjectFilter: String? = null
    ): HeatmapAnalytics {
        val filtered = if (subjectFilter.isNullOrBlank()) instances
        else instances.filter { it.subjectCode == subjectFilter }
        val byDate = filtered.groupBy { it.date }
        val today = CampusClock.today()

        val safeEnd = if (endDate.isBefore(startDate)) startDate else endDate
        val cells = mutableListOf<HeatmapDayCell>()
        var cursor = startDate
        while (!cursor.isAfter(safeEnd)) {
            val iso = cursor.format(CampusClock.DATE_FMT)
            val dayList = byDate[iso].orEmpty().sortedBy { it.startTime }
            val holidayTitle = holidays[iso]
            val attended = dayList.count { it.status == AttendanceStatus.ATTENDED }
            val missed = dayList.count { it.status == AttendanceStatus.BUNKED || it.status == AttendanceStatus.ABSENT }
            val cancelled = dayList.count { it.status == AttendanceStatus.CANCELLED || it.status == AttendanceStatus.RESCHEDULED }
            val pending = dayList.count { it.status == AttendanceStatus.NOT_CONFIRMED && !cursor.isAfter(today) }

            val intensity = when {
                holidayTitle != null -> HeatmapIntensity.HOLIDAY
                attended > 0 && missed == 0 -> HeatmapIntensity.FULL_ATTENDED
                attended > 0 && missed > 0 -> HeatmapIntensity.PARTIAL
                missed > 0 && attended == 0 -> HeatmapIntensity.MISSED
                pending > 0 -> HeatmapIntensity.PENDING_ONLY
                else -> HeatmapIntensity.NONE
            }

            cells.add(
                HeatmapDayCell(
                    date = iso,
                    attended = attended,
                    missed = missed,
                    cancelled = cancelled,
                    pending = pending,
                    isHoliday = holidayTitle != null,
                    holidayTitle = holidayTitle,
                    intensity = intensity,
                    lectures = dayList
                )
            )
            cursor = cursor.plusDays(1)
        }

        // Day-based streaks (days with >=1 conducted lecture and 0 missed)
        val markedDays = cells.filter { it.attended + it.missed > 0 }
        var longest = 0
        var run = 0
        for (cell in markedDays) {
            if (cell.missed == 0 && cell.attended > 0) {
                run++
                if (run > longest) longest = run
            } else {
                run = 0
            }
        }
        var current = 0
        for (cell in markedDays.reversed()) {
            if (cell.missed == 0 && cell.attended > 0) current++ else break
        }

        // Weekly consistency
        val weekSummaries = markedDays
            .groupBy { CampusClock.parseDate(it.date).with(DayOfWeek.MONDAY) }
            .map { (wkStart, list) ->
                val a = list.sumOf { it.attended }
                val c = list.sumOf { it.attended + it.missed }
                HeatmapWeekSummary(
                    weekStartIso = wkStart.format(CampusClock.DATE_FMT),
                    weekEndIso = wkStart.plusDays(6).format(CampusClock.DATE_FMT),
                    attended = a,
                    conducted = c,
                    consistencyPct = if (c == 0) 0.0 else a.toDouble() / c * 100.0
                )
            }
        val bestWeek = weekSummaries.maxByOrNull { it.consistencyPct }
        val worstWeek = weekSummaries.minByOrNull { it.consistencyPct }

        // Monthly consistency
        val monthly = markedDays
            .groupBy { YearMonth.from(CampusClock.parseDate(it.date)) }
            .toSortedMap()
            .entries
            .associate { (ym, list) ->
                val a = list.sumOf { it.attended }
                val c = list.sumOf { it.attended + it.missed }
                "${ym.month.name.take(3)} ${ym.year}" to (if (c == 0) 0.0 else a.toDouble() / c * 100.0)
            }

        return HeatmapAnalytics(
            cells = cells,
            currentStreakDays = current,
            longestStreakDays = longest,
            bestWeek = bestWeek,
            worstWeek = worstWeek,
            monthlyConsistencyPct = monthly,
            totalActiveDays = markedDays.size,
            fullyAttendedDays = markedDays.count { it.intensity == HeatmapIntensity.FULL_ATTENDED }
        )
    }
}
