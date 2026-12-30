package com.attendiq.core.common

import com.attendiq.core.model.AttendanceHealth
import com.attendiq.core.model.AttendanceStatus
import com.attendiq.core.model.LectureInstanceModel
import com.attendiq.core.model.LectureType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AttendanceCalculationEngineTest {

    private fun instance(
        id: String,
        status: AttendanceStatus,
        date: String = "2027-01-10",
        start: String = "10:00",
        type: LectureType = LectureType.THEORY
    ) = LectureInstanceModel(
        id = id,
        timetableSlotId = "slot",
        sectionKey = "IT_S6_A",
        subjectCode = "IT302n",
        subjectName = "Data Engineering & Analytics",
        lectureType = type,
        date = date,
        startTime = start,
        endTime = "11:00",
        room = "AB3-007",
        facultyName = "Prof. Seba Susan",
        status = status
    )

    @Test
    fun cancelledRescheduledAndPendingExcludedFromDenominator() {
        val list = listOf(
            instance("1", AttendanceStatus.ATTENDED),
            instance("2", AttendanceStatus.ATTENDED),
            instance("3", AttendanceStatus.BUNKED),
            instance("4", AttendanceStatus.ABSENT),
            instance("5", AttendanceStatus.CANCELLED),
            instance("6", AttendanceStatus.RESCHEDULED),
            instance("7", AttendanceStatus.NOT_CONFIRMED)
        )
        val summary = AttendanceCalculationEngine.summarize(list, "IT302n", targetPercentage = 75.0)
        assertEquals(2, summary.attended)
        assertEquals(1, summary.bunked)
        assertEquals(1, summary.absent)
        assertEquals(1, summary.cancelled)
        assertEquals(1, summary.rescheduled)
        assertEquals(1, summary.pending)
        assertEquals(4, summary.totalConducted)
        assertEquals(50.0, summary.percentage, 0.001)
        assertEquals(AttendanceHealth.DANGER, summary.health)
    }

    @Test
    fun zeroConductedReturnsNoDataGracefully() {
        val summary = AttendanceCalculationEngine.summarize(
            listOf(instance("1", AttendanceStatus.CANCELLED), instance("2", AttendanceStatus.NOT_CONFIRMED)),
            "IT304"
        )
        assertEquals(0, summary.totalConducted)
        assertEquals(0.0, summary.percentage, 0.001)
        assertEquals(AttendanceHealth.NO_DATA, summary.health)

        val pred = AttendanceCalculationEngine.predict(0, 0, 75.0, remainingScheduledClasses = 20)
        assertEquals(0, pred.classesNeededToReachTarget)
        assertEquals(0, pred.classesCanSafelyMiss)
        assertTrue(pred.isTargetAchievable)
    }

    @Test
    fun recoveryPredictionExactMath() {
        // 6/10 = 60%, need 75% => (6+x)/(10+x) >= 0.75 => x >= 6 (12/16 = 75%)
        val pred = AttendanceCalculationEngine.predict(attended = 6, conducted = 10, targetPercentage = 75.0, remainingScheduledClasses = 10)
        assertEquals(6, pred.classesNeededToReachTarget)
        assertEquals(0, pred.classesCanSafelyMiss)
        assertTrue(pred.isTargetAchievable)
    }

    @Test
    fun safeBunkCountExactMath() {
        // 16/20 = 80%, target 75% => 16 / 0.75 = 21.33 => can miss 1 (16/21 = 76.19%)
        val pred = AttendanceCalculationEngine.predict(attended = 16, conducted = 20, targetPercentage = 75.0, remainingScheduledClasses = 10)
        assertEquals(0, pred.classesNeededToReachTarget)
        assertEquals(1, pred.classesCanSafelyMiss)
    }

    @Test
    fun unachievableTargetDetected() {
        // 2/10 = 20%, need 75% => need 22 consecutive classes, only 5 left
        val pred = AttendanceCalculationEngine.predict(attended = 2, conducted = 10, targetPercentage = 75.0, remainingScheduledClasses = 5)
        assertEquals(22, pred.classesNeededToReachTarget)
        assertFalse(pred.isTargetAchievable)
    }

    @Test
    fun whatIfSimulatorComputesCorrectly() {
        assertEquals(75.0, AttendanceCalculationEngine.simulateWhatIf(6, 10, futureAttend = 6, futureMiss = 0), 0.001)
        assertEquals(50.0, AttendanceCalculationEngine.simulateWhatIf(6, 10, futureAttend = 0, futureMiss = 2), 0.001)
    }

    @Test
    fun baselineTotalsIncludedInPercentage() {
        val summary = AttendanceCalculationEngine.summarize(
            instances = listOf(instance("1", AttendanceStatus.ATTENDED)),
            subjectCode = "IT302n",
            baselineAttended = 9,
            baselineConducted = 11,
            targetPercentage = 75.0
        )
        assertEquals(10, summary.totalAttended)
        assertEquals(12, summary.totalConducted)
        assertEquals(83.333, summary.percentage, 0.01)
    }

    @Test
    fun streakCountsRecentConsecutiveAttendedOnly() {
        val list = listOf(
            instance("1", AttendanceStatus.ATTENDED, date = "2027-01-05"),
            instance("2", AttendanceStatus.BUNKED, date = "2027-01-06"),
            instance("3", AttendanceStatus.ATTENDED, date = "2027-01-07"),
            instance("4", AttendanceStatus.CANCELLED, date = "2027-01-08"),
            instance("5", AttendanceStatus.ATTENDED, date = "2027-01-09"),
            instance("6", AttendanceStatus.ATTENDED, date = "2027-01-10")
        )
        assertEquals(3, AttendanceCalculationEngine.calculateAttendanceStreak(list))
    }

    @Test
    fun timeBasedAttendanceLockingEnforcedStrictly() {
        val lec = instance("L1", AttendanceStatus.NOT_CONFIRMED, date = "2027-02-01", start = "10:00") // 10:00 - 11:00
        val beforeStart = java.time.LocalDateTime.of(2027, 2, 1, 9, 30)
        val inProgress = java.time.LocalDateTime.of(2027, 2, 1, 10, 35)
        val exactEnd = java.time.LocalDateTime.of(2027, 2, 1, 11, 0)
        val afterEnd = java.time.LocalDateTime.of(2027, 2, 1, 11, 15)

        // Before start: locked for Attended/Bunked/Absent, unlocked for Cancelled
        assertFalse(AttendanceCalculationEngine.canMarkStatus(lec, AttendanceStatus.ATTENDED, beforeStart))
        assertFalse(AttendanceCalculationEngine.canMarkStatus(lec, AttendanceStatus.BUNKED, beforeStart))
        assertFalse(AttendanceCalculationEngine.canMarkStatus(lec, AttendanceStatus.ABSENT, beforeStart))
        assertTrue(AttendanceCalculationEngine.canMarkStatus(lec, AttendanceStatus.CANCELLED, beforeStart))
        assertTrue(AttendanceCalculationEngine.canMarkStatus(lec, AttendanceStatus.RESCHEDULED, beforeStart))
        assertEquals("Attendance unlocks after the lecture ends.", AttendanceCalculationEngine.getLockInfo(lec, beforeStart).lockMessage)

        // During class (10:35): locked with exact 25-minute countdown
        assertFalse(AttendanceCalculationEngine.canMarkStatus(lec, AttendanceStatus.ATTENDED, inProgress))
        val infoMid = AttendanceCalculationEngine.getLockInfo(lec, inProgress)
        assertTrue(infoMid.isAttendanceLocked)
        assertEquals(25L, infoMid.minutesUntilUnlock)
        assertEquals("Class in progress — attendance unlocks in 25 minutes.", infoMid.lockMessage)

        // Exact end-time boundary (11:00): UNLOCKED!
        assertTrue(AttendanceCalculationEngine.canMarkStatus(lec, AttendanceStatus.ATTENDED, exactEnd))
        assertTrue(AttendanceCalculationEngine.canMarkStatus(lec, AttendanceStatus.BUNKED, exactEnd))
        assertTrue(AttendanceCalculationEngine.canMarkStatus(lec, AttendanceStatus.ABSENT, afterEnd))
        assertFalse(AttendanceCalculationEngine.getLockInfo(lec, exactEnd).isAttendanceLocked)
    }

    @Test
    fun holidayLocksRegularClassAndExcludesDuplicateDateDoubleCount() {
        val holi = "2027-03-23"
        val lec = instance("H1", AttendanceStatus.NOT_CONFIRMED, date = holi, start = "10:00")
        val after = java.time.LocalDateTime.of(2027, 3, 23, 12, 0)
        assertFalse(AttendanceCalculationEngine.canMarkStatus(lec, AttendanceStatus.ATTENDED, after, setOf(holi)))
        assertEquals(com.attendiq.core.model.LectureLifecycle.HOLIDAY, AttendanceCalculationEngine.resolveLifecycle(lec, after, setOf(holi)))

        // Extra/makeup class explicitly scheduled on holiday IS allowed after end time
        val makeup = lec.copy(isExtraClass = true)
        assertTrue(AttendanceCalculationEngine.canMarkStatus(makeup, AttendanceStatus.ATTENDED, after, setOf(holi)))

        // Two holidays on 2027-08-15 must not double count in remaining teaching days
        val days = CampusClock.remainingTeachingDays(
            fromDate = java.time.LocalDate.of(2027, 1, 1),
            endDateIso = "2027-04-22",
            holidayDates = setOf("2027-01-26", "2027-03-10", "2027-03-23", "2027-03-26", "2027-04-15", "2027-04-19")
        )
        // Jan 1 (Fri) to Apr 22 (Thu) 2027 has 80 weekdays minus 6 holidays = 74 teaching days
        assertEquals(74, days)

        val longWeekends = AttendanceCalculationEngine.detectLongWeekends(
            listOf("2027-03-26" to "Good Friday", "2027-04-19" to "Mahavir Jayanti"),
            fromDate = java.time.LocalDate.of(2027, 1, 1)
        )
        assertEquals(2, longWeekends.size)
    }

    @Test
    fun timeConflictDetectorCatchesOverlappingClasses() {
        val existing = listOf(instance("1", AttendanceStatus.NOT_CONFIRMED, date = "2027-01-12", start = "10:00"))
        val overlap = AttendanceCalculationEngine.hasTimeConflict(existing, "2027-01-12", "10:30", "11:30")
        assertEquals("1", overlap?.id)
        val noOverlap = AttendanceCalculationEngine.hasTimeConflict(existing, "2027-01-12", "11:00", "12:00")
        assertEquals(null, noOverlap)
    }
}
