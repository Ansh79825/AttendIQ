package com.attendiq.core.common

import com.attendiq.core.model.AttendancePolicyMode
import com.attendiq.core.model.AttendanceStatus
import com.attendiq.core.model.AttendanceSummary
import com.attendiq.core.model.LectureInstanceModel
import com.attendiq.core.model.LectureLifecycle
import com.attendiq.core.model.LectureType
import com.attendiq.core.model.RecoveryPrediction
import java.time.LocalDateTime
import java.time.YearMonth
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/**
 * Pure, deterministic attendance calculation & bunk planning engine.
 *
 * Formulas:
 * - Attendance % = (Attended + BaselineAttended) / (Attended + Bunked + Absent + BaselineConducted) * 100
 * - Cancelled, Rescheduled, and Not Confirmed lectures are strictly excluded from the denominator.
 * - Classes needed to reach target T (0 < T < 100): smallest integer x >= 0 such that (A + x) / (C + x) >= T/100
 *   => x >= (T/100 * C - A) / (1 - T/100)
 * - Classes can safely miss while staying >= T: largest integer y >= 0 such that A / (C + y) >= T/100
 *   => y <= (A / (T/100)) - C
 */
object AttendanceCalculationEngine {

    fun summarize(
        instances: List<LectureInstanceModel>,
        subjectCode: String? = null,
        baselineAttended: Int = 0,
        baselineConducted: Int = 0,
        targetPercentage: Double = 75.0
    ): AttendanceSummary {
        var attended = 0
        var bunked = 0
        var absent = 0
        var cancelled = 0
        var rescheduled = 0
        var pending = 0

        for (item in instances) {
            when (item.status) {
                AttendanceStatus.ATTENDED -> attended++
                AttendanceStatus.BUNKED -> bunked++
                AttendanceStatus.ABSENT -> absent++
                AttendanceStatus.CANCELLED -> cancelled++
                AttendanceStatus.RESCHEDULED -> rescheduled++
                AttendanceStatus.NOT_CONFIRMED -> pending++
            }
        }

        return AttendanceSummary(
            subjectCode = subjectCode,
            attended = attended,
            bunked = bunked,
            absent = absent,
            cancelled = cancelled,
            rescheduled = rescheduled,
            pending = pending,
            baselineAttended = max(0, baselineAttended),
            baselineConducted = max(0, baselineConducted),
            targetPercentage = targetPercentage.coerceIn(1.0, 100.0)
        )
    }

    fun summarizeByType(
        instances: List<LectureInstanceModel>,
        targetPercentage: Double = 75.0
    ): Map<LectureType, AttendanceSummary> =
        LectureType.entries.associateWith { type ->
            summarize(
                instances = instances.filter { it.lectureType == type },
                targetPercentage = targetPercentage
            )
        }

    fun summarizeByMonth(
        instances: List<LectureInstanceModel>,
        targetPercentage: Double = 75.0
    ): List<Pair<YearMonth, AttendanceSummary>> =
        instances
            .groupBy { YearMonth.from(CampusClock.parseDate(it.date)) }
            .toSortedMap()
            .map { (month, list) -> month to summarize(list, targetPercentage = targetPercentage) }

    fun calculateEffectivePercentage(
        summaries: List<AttendanceSummary>,
        policyMode: AttendancePolicyMode
    ): Double {
        return when (policyMode) {
            AttendancePolicyMode.COMBINED -> {
                val totalA = summaries.sumOf { it.totalAttended }
                val totalC = summaries.sumOf { it.totalConducted }
                if (totalC == 0) 0.0 else (totalA.toDouble() / totalC) * 100.0
            }
            AttendancePolicyMode.SEPARATE_THEORY_PRACTICAL -> {
                val active = summaries.filter { it.totalConducted > 0 }
                if (active.isEmpty()) 0.0 else active.map { it.percentage }.average()
            }
        }
    }

    fun predict(
        attended: Int,
        conducted: Int,
        targetPercentage: Double = 75.0,
        remainingScheduledClasses: Int = 0
    ): RecoveryPrediction {
        val safeA = max(0, attended)
        val safeC = max(safeA, conducted)
        val safeTarget = targetPercentage.coerceIn(1.0, 99.9)
        val t = safeTarget / 100.0
        val safeRemaining = max(0, remainingScheduledClasses)

        if (safeC == 0) {
            return RecoveryPrediction(
                currentPercentage = 0.0,
                targetPercentage = safeTarget,
                totalAttended = 0,
                totalConducted = 0,
                classesNeededToReachTarget = 0,
                classesCanSafelyMiss = 0,
                remainingScheduledClasses = safeRemaining,
                projectedEndPercentageIfAllAttended = if (safeRemaining > 0) 100.0 else 0.0,
                isTargetAchievable = true,
                insightMessage = "No confirmed lectures recorded yet. Mark your first class to unlock predictions."
            )
        }

        val currentPct = (safeA.toDouble() / safeC.toDouble()) * 100.0
        val projectedIfAllAttended = ((safeA + safeRemaining).toDouble() / (safeC + safeRemaining).toDouble()) * 100.0

        val needed = if (currentPct + 1e-9 >= safeTarget) {
            0
        } else {
            val raw = (t * safeC - safeA) / (1.0 - t)
            max(0, ceil(raw - 1e-9).toInt())
        }

        val canMiss = if (currentPct + 1e-9 < safeTarget) {
            0
        } else {
            val raw = (safeA / t) - safeC
            max(0, floor(raw + 1e-9).toInt())
        }

        val achievable = needed <= safeRemaining || safeRemaining == 0 && needed == 0 || currentPct >= safeTarget
        val message = when {
            needed > 0 && safeRemaining > 0 && needed > safeRemaining ->
                "Target ${formatPct(safeTarget)} is not mathematically achievable with $safeRemaining classes left (need $needed). Best possible: ${formatPct(projectedIfAllAttended)}."
            needed > 0 ->
                "You need to attend the next $needed consecutive ${if (needed == 1) "lecture" else "lectures"} to reach ${formatPct(safeTarget)}."
            canMiss > 0 ->
                "You can safely miss up to $canMiss upcoming ${if (canMiss == 1) "lecture" else "lectures"} and stay at or above ${formatPct(safeTarget)}."
            else ->
                "You are right on the ${formatPct(safeTarget)} edge. Attend your next lecture to stay safe."
        }

        return RecoveryPrediction(
            currentPercentage = currentPct,
            targetPercentage = safeTarget,
            totalAttended = safeA,
            totalConducted = safeC,
            classesNeededToReachTarget = needed,
            classesCanSafelyMiss = canMiss,
            remainingScheduledClasses = safeRemaining,
            projectedEndPercentageIfAllAttended = projectedIfAllAttended,
            isTargetAchievable = achievable,
            insightMessage = message
        )
    }

    fun simulateWhatIf(
        currentAttended: Int,
        currentConducted: Int,
        futureAttend: Int,
        futureMiss: Int
    ): Double {
        val totalA = max(0, currentAttended) + max(0, futureAttend)
        val totalC = max(0, currentConducted) + max(0, futureAttend) + max(0, futureMiss)
        return if (totalC == 0) 0.0 else (totalA.toDouble() / totalC.toDouble()) * 100.0
    }

    fun resolveLifecycle(
        instance: LectureInstanceModel,
        now: LocalDateTime = CampusClock.nowDateTime()
    ): LectureLifecycle {
        return when (instance.status) {
            AttendanceStatus.ATTENDED, AttendanceStatus.BUNKED, AttendanceStatus.ABSENT -> LectureLifecycle.RECORDED
            AttendanceStatus.CANCELLED -> LectureLifecycle.CANCELLED
            AttendanceStatus.RESCHEDULED -> LectureLifecycle.RESCHEDULED
            AttendanceStatus.NOT_CONFIRMED -> {
                val date = CampusClock.parseDate(instance.date)
                val start = LocalDateTime.of(date, CampusClock.parseTime(instance.startTime))
                val end = LocalDateTime.of(date, CampusClock.parseTime(instance.endTime))
                when {
                    now.isAfter(end) -> LectureLifecycle.AWAITING_CONFIRMATION
                    !now.isBefore(start) && !now.isAfter(end) -> LectureLifecycle.IN_PROGRESS
                    now.isBefore(start) && java.time.Duration.between(now, start).toMinutes() <= 60 -> LectureLifecycle.UPCOMING
                    else -> LectureLifecycle.SCHEDULED
                }
            }
        }
    }

    fun calculateAttendanceStreak(instances: List<LectureInstanceModel>): Int {
        val recorded = instances
            .filter { it.status.countsAsConducted }
            .sortedWith(compareByDescending<LectureInstanceModel> { it.date }.thenByDescending { it.startTime })
        var streak = 0
        for (item in recorded) {
            if (item.status == AttendanceStatus.ATTENDED) streak++ else break
        }
        return streak
    }

    fun formatPct(value: Double): String = String.format("%.1f%%", value)
}
