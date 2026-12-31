package com.attendiq.core.common

import com.attendiq.core.model.AttendanceStatus
import com.attendiq.core.model.AttendanceSummary
import com.attendiq.core.model.BunkVerdict
import com.attendiq.core.model.DateRangeBunkPlan
import com.attendiq.core.model.EndOfSemesterPrediction
import com.attendiq.core.model.LectureInstanceModel
import com.attendiq.core.model.SubjectBunkProjection
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/**
 * Deterministic smart bunk planning & end-of-semester prediction engine.
 * Always distinguishes confirmed records from projected scenarios and excludes
 * holidays, cancelled, and rescheduled classes.
 */
object SmartBunkPlannerEngine {

    fun nextWeekday(from: LocalDate, targetDay: DayOfWeek): LocalDate {
        var cur = from.plusDays(1)
        while (cur.dayOfWeek != targetDay) cur = cur.plusDays(1)
        return cur
    }

    fun planDay(
        label: String,
        date: LocalDate,
        instances: List<LectureInstanceModel>,
        summariesBySubject: Map<String, AttendanceSummary>,
        overallSummary: AttendanceSummary,
        subjectMeta: Map<String, Pair<String, Long>>, // code -> (name, colorHex)
        holidayDates: Set<String>
    ): DateRangeBunkPlan = planDateRange(
        label = label,
        startDate = date,
        endDate = date,
        instances = instances,
        summariesBySubject = summariesBySubject,
        overallSummary = overallSummary,
        subjectMeta = subjectMeta,
        holidayDates = holidayDates
    )

    fun planDateRange(
        label: String,
        startDate: LocalDate,
        endDate: LocalDate,
        instances: List<LectureInstanceModel>,
        summariesBySubject: Map<String, AttendanceSummary>,
        overallSummary: AttendanceSummary,
        subjectMeta: Map<String, Pair<String, Long>>,
        holidayDates: Set<String>
    ): DateRangeBunkPlan {
        val safeStart = if (endDate.isBefore(startDate)) endDate else startDate
        val safeEnd = if (endDate.isBefore(startDate)) startDate else endDate
        val startIso = safeStart.format(CampusClock.DATE_FMT)
        val endIso = safeEnd.format(CampusClock.DATE_FMT)

        val excludedHolidays = mutableListOf<String>()
        var teachingDays = 0
        var cursor = safeStart
        while (!cursor.isAfter(safeEnd)) {
            val iso = cursor.format(CampusClock.DATE_FMT)
            if (iso in holidayDates) {
                excludedHolidays.add(iso)
            } else if (cursor.dayOfWeek.value in 1..5) {
                teachingDays++
            }
            cursor = cursor.plusDays(1)
        }

        val plannedClasses = instances.filter { item ->
            item.date in startIso..endIso &&
                item.status != AttendanceStatus.CANCELLED &&
                item.status != AttendanceStatus.RESCHEDULED &&
                (item.isExtraClass || item.date !in holidayDates) &&
                item.status == AttendanceStatus.NOT_CONFIRMED
        }

        val overallBefore = overallSummary.percentage
        val totalToSkip = plannedClasses.size
        val overallAfter = if (overallSummary.totalConducted + totalToSkip == 0) 0.0
        else overallSummary.totalAttended.toDouble() / (overallSummary.totalConducted + totalToSkip) * 100.0

        if (totalToSkip == 0) {
            val reason = when {
                excludedHolidays.isNotEmpty() -> "No regular lectures scheduled — university holiday is excluded automatically."
                else -> "You have no unconfirmed scheduled classes in this range. Take it easy!"
            }
            return DateRangeBunkPlan(
                label = label,
                startDate = startIso,
                endDate = endIso,
                teachingDaysSkipped = teachingDays,
                excludedHolidayDates = excludedHolidays,
                totalClassesToSkip = 0,
                overallBeforePct = overallBefore,
                overallAfterPct = overallBefore,
                overallVerdict = BunkVerdict.HOLIDAY,
                recommendation = reason,
                subjectProjections = emptyList()
            )
        }

        val grouped = plannedClasses.groupBy { it.subjectCode }
        val projections = grouped.map { (code, list) ->
            val sum = summariesBySubject[code] ?: AttendanceSummary(code, 0, 0, 0, 0, 0, 0, targetPercentage = overallSummary.targetPercentage)
            val meta = subjectMeta[code] ?: (list.first().subjectName to list.first().colorHex)
            val target = sum.targetPercentage.coerceIn(1.0, 99.9)
            val t = target / 100.0

            val remainingAfterPlan = instances.count { inst ->
                inst.subjectCode == code &&
                    inst.date > endIso &&
                    inst.status == AttendanceStatus.NOT_CONFIRMED &&
                    (inst.isExtraClass || inst.date !in holidayDates)
            }

            val curA = sum.totalAttended
            val curC = sum.totalConducted
            val afterC = curC + list.size
            val afterPct = if (afterC == 0) 0.0 else curA.toDouble() / afterC * 100.0
            val endIfAttendRest = if (afterC + remainingAfterPlan == 0) 0.0
            else (curA + remainingAfterPlan).toDouble() / (afterC + remainingAfterPlan) * 100.0

            val predNow = AttendanceCalculationEngine.predict(curA, curC, target, remainingAfterPlan + list.size)
            val recoveryAfter = if (afterPct + 1e-9 >= target) 0
            else max(0, ceil(((t * afterC) - curA) / (1.0 - t) - 1e-9).toInt())
            val achievableAfter = recoveryAfter <= remainingAfterPlan || afterPct + 1e-9 >= target

            val verdict = when {
                !achievableAfter -> BunkVerdict.UNACHIEVABLE
                afterPct >= target + 4.0 -> BunkVerdict.SAFE
                afterPct >= target -> BunkVerdict.CAUTION
                else -> BunkVerdict.RISKY
            }

            SubjectBunkProjection(
                subjectCode = code,
                subjectName = meta.first,
                colorHex = meta.second,
                targetPercentage = target,
                currentAttended = curA,
                currentConducted = curC,
                classesInPlan = list.size,
                remainingAfterPlan = remainingAfterPlan,
                currentPercentage = sum.percentage,
                projectedAfterMissPercentage = afterPct,
                projectedEndIfAttendRest = endIfAttendRest,
                safeBunksLeft = predNow.classesCanSafelyMiss,
                recoveryNeededAfterMiss = recoveryAfter,
                isTargetAchievableNow = predNow.isTargetAchievable,
                isTargetAchievableAfterMiss = achievableAfter,
                verdict = verdict
            )
        }.sortedWith(compareBy<SubjectBunkProjection> { it.verdict.ordinal }.thenBy { it.projectedAfterMissPercentage })

        val overallVerdict = when {
            projections.any { it.verdict == BunkVerdict.UNACHIEVABLE } -> BunkVerdict.UNACHIEVABLE
            projections.any { it.verdict == BunkVerdict.RISKY } -> BunkVerdict.RISKY
            projections.any { it.verdict == BunkVerdict.CAUTION } -> BunkVerdict.CAUTION
            overallAfter + 1e-9 < overallSummary.targetPercentage -> BunkVerdict.RISKY
            else -> BunkVerdict.SAFE
        }

        val riskyCodes = projections.filter { it.verdict == BunkVerdict.RISKY || it.verdict == BunkVerdict.UNACHIEVABLE }
            .joinToString { it.subjectCode }
        val recommendation = when (overallVerdict) {
            BunkVerdict.SAFE -> "Looks good! Skipping $totalToSkip ${if (totalToSkip == 1) "class" else "classes"} keeps every subject comfortably above target (predicted, not official ERP)."
            BunkVerdict.CAUTION -> "Possible, but tight! One or more subjects will sit right near your attendance threshold after skipping $totalToSkip classes."
            BunkVerdict.RISKY -> "Not recommended — skipping drops $riskyCodes below target. Attend those or plan a shorter break."
            BunkVerdict.UNACHIEVABLE -> "Warning: Skipping makes the target mathematically unachievable this semester in $riskyCodes."
            BunkVerdict.HOLIDAY -> "No classes scheduled in this range."
        }

        return DateRangeBunkPlan(
            label = label,
            startDate = startIso,
            endDate = endIso,
            teachingDaysSkipped = teachingDays,
            excludedHolidayDates = excludedHolidays,
            totalClassesToSkip = totalToSkip,
            overallBeforePct = overallBefore,
            overallAfterPct = overallAfter,
            overallVerdict = overallVerdict,
            recommendation = recommendation,
            subjectProjections = projections
        )
    }

    fun predictEndOfSemester(
        subjectCode: String,
        subjectName: String,
        summary: AttendanceSummary,
        remainingLectures: Int
    ): EndOfSemesterPrediction {
        val safeRem = max(0, remainingLectures)
        val curA = summary.totalAttended
        val curC = summary.totalConducted
        val target = summary.targetPercentage.coerceIn(1.0, 99.9)
        val t = target / 100.0

        val bestPossible = if (curC + safeRem == 0) 0.0
        else (curA + safeRem).toDouble() / (curC + safeRem) * 100.0
        val currentRate = if (curC == 0) 0.0 else curA.toDouble() / curC
        val atCurrentRate = if (curC + safeRem == 0) 0.0
        else (curA + currentRate * safeRem) / (curC + safeRem) * 100.0

        val minNeeded = if (curC == 0) {
            ceil(t * safeRem - 1e-9).toInt().coerceAtLeast(0)
        } else if (summary.percentage + 1e-9 >= target) {
            0
        } else {
            max(0, ceil((t * curC - curA) / (1.0 - t) - 1e-9).toInt())
        }

        // Max total future classes that can be missed out of remaining while ending >= target
        val maxFinalAttendedNeeded = ceil(t * (curC + safeRem) - 1e-9).toInt()
        val maxSafeSkipsFromNow = max(0, (curA + safeRem) - maxFinalAttendedNeeded)
        val achievable = curC == 0 || bestPossible + 1e-9 >= target

        return EndOfSemesterPrediction(
            subjectCode = subjectCode,
            subjectName = subjectName,
            currentPct = summary.percentage,
            targetPct = target,
            remainingLectures = safeRem,
            bestPossiblePct = bestPossible,
            projectedAtCurrentRatePct = atCurrentRate,
            maxSafeSkipsFromNow = if (achievable) maxSafeSkipsFromNow else 0,
            minLecturesNeededToHitTarget = minNeeded,
            isMathematicallyAchievable = achievable
        )
    }

    fun maxSafeSkipsForCurrentStanding(attended: Int, conducted: Int, targetPercentage: Double): Int {
        if (conducted <= 0) return 0
        val t = targetPercentage.coerceIn(1.0, 99.9) / 100.0
        val raw = (attended / t) - conducted
        return max(0, floor(raw + 1e-9).toInt())
    }
}
