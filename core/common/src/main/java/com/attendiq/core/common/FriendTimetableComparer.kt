package com.attendiq.core.common

import com.attendiq.core.model.CommonPeriodItem
import com.attendiq.core.model.FriendComparisonResult
import com.attendiq.core.model.SharedSlotCompact
import com.attendiq.core.model.SharedTimetablePayload
import com.attendiq.core.model.TimetableSlotModel
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Duration
import java.time.LocalTime
import java.util.Base64

/**
 * Privacy-first, opt-in timetable sharing & comparison engine.
 * Invite codes encode ONLY timetable slot timings, subject codes, and rooms —
 * NEVER attendance percentages, personal notes, roll numbers, or email addresses.
 */
object FriendTimetableComparer {
    private const val PREFIX = "BKFY1:"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    fun encodeShareCode(
        displayLabel: String,
        branchSemSec: String,
        slots: List<TimetableSlotModel>
    ): String {
        val compact = SharedTimetablePayload(
            version = 1,
            displayLabel = displayLabel.take(28).ifBlank { "Friend" },
            branchSemSec = branchSemSec.take(24),
            slots = slots.map {
                SharedSlotCompact(
                    dayOfWeek = it.dayOfWeek,
                    startTime = it.startTime,
                    endTime = it.endTime,
                    subjectCode = it.subjectCode,
                    room = it.room.substringBefore(" (").take(14)
                )
            }
        )
        val raw = json.encodeToString(compact).toByteArray(Charsets.UTF_8)
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(raw)
    }

    fun decodeShareCode(code: String): Result<SharedTimetablePayload> = runCatching {
        val cleaned = code.trim()
        require(cleaned.startsWith(PREFIX)) { "Invalid Bunkify timetable code." }
        val b64 = cleaned.removePrefix(PREFIX)
        val decoded = String(Base64.getUrlDecoder().decode(b64), Charsets.UTF_8)
        val payload = json.decodeFromString<SharedTimetablePayload>(decoded)
        require(payload.slots.isNotEmpty()) { "This timetable code contains no scheduled classes." }
        payload
    }

    fun compare(
        mySlots: List<TimetableSlotModel>,
        friend: SharedTimetablePayload,
        dayStart: LocalTime = LocalTime.of(9, 0),
        dayEnd: LocalTime = LocalTime.of(17, 0)
    ): FriendComparisonResult {
        val commonFree = mutableListOf<CommonPeriodItem>()
        val commonLectures = mutableListOf<CommonPeriodItem>()

        for (day in 1..5) {
            val myDay = mySlots.filter { it.dayOfWeek == day }.sortedBy { it.startTime }
            val frDay = friend.slots.filter { it.dayOfWeek == day }.sortedBy { it.startTime }

            // Common lectures (same subject & overlapping time)
            for (m in myDay) {
                for (f in frDay) {
                    if (m.subjectCode.equals(f.subjectCode, ignoreCase = true) && overlaps(m.startTime, m.endTime, f.startTime, f.endTime)) {
                        val ms = CampusClock.parseTime(m.startTime)
                        val me = CampusClock.parseTime(m.endTime)
                        commonLectures.add(
                            CommonPeriodItem(
                                dayOfWeek = day,
                                startTime = m.startTime,
                                endTime = m.endTime,
                                durationMinutes = Duration.between(ms, me).toMinutes().coerceAtLeast(0),
                                label = "${m.subjectCode} (${m.room.substringBefore(" (")})"
                            )
                        )
                    }
                }
            }

            // Common free slots across 09:00..17:00
            val busy = (myDay.map { it.startTime to it.endTime } + frDay.map { it.startTime to it.endTime })
                .mapNotNull { (s, e) ->
                    val st = runCatching { CampusClock.parseTime(s) }.getOrNull() ?: return@mapNotNull null
                    val et = runCatching { CampusClock.parseTime(e) }.getOrNull() ?: return@mapNotNull null
                    if (et.isAfter(st)) st to et else null
                }
                .sortedBy { it.first }

            val merged = mutableListOf<Pair<LocalTime, LocalTime>>()
            for (interval in busy) {
                if (merged.isEmpty() || interval.first.isAfter(merged.last().second)) {
                    merged.add(interval)
                } else {
                    val last = merged.removeAt(merged.lastIndex)
                    merged.add(last.first to maxOf(last.second, interval.second))
                }
            }

            var cursor = dayStart
            for ((bStart, bEnd) in merged) {
                if (bStart.isAfter(cursor)) {
                    val gapEnd = minOf(bStart, dayEnd)
                    val mins = Duration.between(cursor, gapEnd).toMinutes()
                    if (mins >= 45) {
                        commonFree.add(
                            CommonPeriodItem(
                                dayOfWeek = day,
                                startTime = cursor.format(CampusClock.TIME_FMT),
                                endTime = gapEnd.format(CampusClock.TIME_FMT),
                                durationMinutes = mins,
                                label = "Common free slot"
                            )
                        )
                    }
                }
                if (bEnd.isAfter(cursor)) cursor = bEnd
                if (!cursor.isBefore(dayEnd)) break
            }
            if (cursor.isBefore(dayEnd) && merged.isNotEmpty()) {
                val mins = Duration.between(cursor, dayEnd).toMinutes()
                if (mins >= 45) {
                    commonFree.add(
                        CommonPeriodItem(
                            dayOfWeek = day,
                            startTime = cursor.format(CampusClock.TIME_FMT),
                            endTime = dayEnd.format(CampusClock.TIME_FMT),
                            durationMinutes = mins,
                            label = "Common free slot"
                        )
                    )
                }
            }
        }

        return FriendComparisonResult(
            friendLabel = friend.displayLabel,
            commonFreePeriods = commonFree,
            commonLectures = commonLectures.distinctBy { "${it.dayOfWeek}_${it.startTime}_${it.label}" }
        )
    }

    private fun overlaps(s1: String, e1: String, s2: String, e2: String): Boolean {
        val a = runCatching { CampusClock.parseTime(s1) }.getOrNull() ?: return false
        val b = runCatching { CampusClock.parseTime(e1) }.getOrNull() ?: return false
        val c = runCatching { CampusClock.parseTime(s2) }.getOrNull() ?: return false
        val d = runCatching { CampusClock.parseTime(e2) }.getOrNull() ?: return false
        return a.isBefore(d) && b.isAfter(c)
    }
}
