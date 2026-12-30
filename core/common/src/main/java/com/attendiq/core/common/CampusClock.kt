package com.attendiq.core.common

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object CampusClock {
    val ZONE_KOLKATA: ZoneId = ZoneId.of("Asia/Kolkata")
    val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    val DISPLAY_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a")
    val DISPLAY_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy")
    val SHORT_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM")

    fun today(): LocalDate = LocalDate.now(ZONE_KOLKATA)
    fun nowTime(): LocalTime = LocalTime.now(ZONE_KOLKATA)
    fun nowDateTime(): LocalDateTime = LocalDateTime.now(ZONE_KOLKATA)

    fun parseDate(iso: String): LocalDate = LocalDate.parse(iso, DATE_FMT)
    fun parseTime(hhmm: String): LocalTime = LocalTime.parse(hhmm, TIME_FMT)

    fun formatDisplayTime(hhmm: String): String =
        runCatching { parseTime(hhmm).format(DISPLAY_TIME_FMT) }.getOrDefault(hhmm)

    fun formatTimeRange(start: String, end: String): String =
        "${formatDisplayTime(start)} – ${formatDisplayTime(end)}"

    fun formatDisplayDate(iso: String): String =
        runCatching { parseDate(iso).format(DISPLAY_DATE_FMT) }.getOrDefault(iso)

    fun formatShortDate(iso: String): String =
        runCatching { parseDate(iso).format(SHORT_DATE_FMT) }.getOrDefault(iso)

    fun academicWeekNumber(sessionStartIso: String, date: LocalDate = today()): Int {
        val start = runCatching { parseDate(sessionStartIso) }.getOrDefault(date)
        val days = ChronoUnit.DAYS.between(start, date)
        return if (days < 0) 0 else (days / 7).toInt() + 1
    }

    fun minutesUntil(dateIso: String, startHhMm: String, now: LocalDateTime = nowDateTime()): Long {
        val target = LocalDateTime.of(parseDate(dateIso), parseTime(startHhMm))
        return Duration.between(now, target).toMinutes()
    }

    fun endDateTime(dateIso: String, endHhMm: String): LocalDateTime =
        LocalDateTime.of(parseDate(dateIso), parseTime(endHhMm))

    fun startDateTime(dateIso: String, startHhMm: String): LocalDateTime =
        LocalDateTime.of(parseDate(dateIso), parseTime(startHhMm))

    fun remainingTeachingDays(
        fromDate: LocalDate,
        endDateIso: String,
        holidayDates: Set<String>
    ): Int {
        val end = runCatching { parseDate(endDateIso) }.getOrNull() ?: return 0
        if (end.isBefore(fromDate)) return 0
        var count = 0
        var cur = fromDate
        while (!cur.isAfter(end)) {
            val isWeekday = cur.dayOfWeek.value in 1..5
            val iso = cur.format(DATE_FMT)
            if (isWeekday && iso !in holidayDates) count++
            cur = cur.plusDays(1)
        }
        return count
    }

    fun dayName(isoDay: Int): String = DayOfWeek.of(isoDay).name.lowercase().replaceFirstChar { it.uppercase() }
}
