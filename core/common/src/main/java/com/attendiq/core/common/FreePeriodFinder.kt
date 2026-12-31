package com.attendiq.core.common

import com.attendiq.core.model.AttendanceStatus
import com.attendiq.core.model.FreePeriodAnalysis
import com.attendiq.core.model.FreePeriodSlot
import com.attendiq.core.model.LectureInstanceModel
import java.time.Duration
import java.time.LocalTime

/**
 * Detects gaps, current free period, next free period, total free minutes,
 * and first/last class timings for any given day.
 */
object FreePeriodFinder {

    fun analyzeDay(
        dateIso: String,
        dayInstances: List<LectureInstanceModel>,
        nowTime: LocalTime? = null,
        minGapMinutes: Long = 30L
    ): FreePeriodAnalysis {
        val active = dayInstances
            .filter {
                it.date == dateIso &&
                    it.status != AttendanceStatus.CANCELLED &&
                    it.status != AttendanceStatus.RESCHEDULED
            }
            .sortedBy { it.startTime }

        if (active.isEmpty()) {
            return FreePeriodAnalysis(
                dateIso = dateIso,
                firstClassStart = null,
                lastClassEnd = null,
                totalFreeMinutes = 0L,
                currentFreePeriod = null,
                nextFreePeriod = null,
                allGaps = emptyList()
            )
        }

        val gaps = mutableListOf<FreePeriodSlot>()
        for (i in 0 until active.lastIndex) {
            val cur = active[i]
            val next = active[i + 1]
            val curEnd = runCatching { CampusClock.parseTime(cur.endTime) }.getOrNull() ?: continue
            val nextStart = runCatching { CampusClock.parseTime(next.startTime) }.getOrNull() ?: continue
            val minutes = Duration.between(curEnd, nextStart).toMinutes()
            if (minutes >= minGapMinutes) {
                gaps.add(
                    FreePeriodSlot(
                        startTime = cur.endTime,
                        endTime = next.startTime,
                        durationMinutes = minutes,
                        previousSubject = cur.subjectCode,
                        nextSubject = next.subjectCode,
                        nextRoom = next.room,
                        isLongGap = minutes >= 90L
                    )
                )
            }
        }

        val currentFree = nowTime?.let { nt ->
            gaps.firstOrNull { g ->
                val s = runCatching { CampusClock.parseTime(g.startTime) }.getOrNull() ?: return@firstOrNull false
                val e = runCatching { CampusClock.parseTime(g.endTime) }.getOrNull() ?: return@firstOrNull false
                !nt.isBefore(s) && nt.isBefore(e)
            }
        }
        val nextFree = nowTime?.let { nt ->
            gaps.firstOrNull { g ->
                val s = runCatching { CampusClock.parseTime(g.startTime) }.getOrNull() ?: return@firstOrNull false
                s.isAfter(nt)
            }
        } ?: gaps.firstOrNull()

        return FreePeriodAnalysis(
            dateIso = dateIso,
            firstClassStart = active.first().startTime,
            lastClassEnd = active.last().endTime,
            totalFreeMinutes = gaps.sumOf { it.durationMinutes },
            currentFreePeriod = currentFree,
            nextFreePeriod = nextFree,
            allGaps = gaps
        )
    }

    fun formatDuration(minutes: Long): String {
        if (minutes <= 0) return "0m"
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0L -> "${m}m"
            m == 0L -> "${h}h"
            else -> "${h}h ${m}m"
        }
    }
}
