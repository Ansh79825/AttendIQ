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
}
