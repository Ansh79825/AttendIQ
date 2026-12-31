package com.attendiq.core.common

import com.attendiq.core.model.AttendanceStatus
import com.attendiq.core.model.AttendanceSummary
import com.attendiq.core.model.BunkVerdict
import com.attendiq.core.model.LectureInstanceModel
import com.attendiq.core.model.LectureType
import com.attendiq.core.model.SemesterGpaRecord
import com.attendiq.core.model.SubjectGradeInput
import com.attendiq.core.model.TimetableSlotModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class AdvancedEnginesTest {

    private fun sampleLecture(
        id: String,
        code: String,
        date: String,
        start: String,
        end: String,
        status: AttendanceStatus = AttendanceStatus.NOT_CONFIRMED
    ) = LectureInstanceModel(
        id = id,
        timetableSlotId = null,
        sectionKey = "IT_S6_A",
        subjectCode = code,
        subjectName = "Subject $code",
        lectureType = LectureType.THEORY,
        date = date,
        startTime = start,
        endTime = end,
        room = "AB3-007",
        facultyName = "Dr. X",
        status = status
    )

    @Test
    fun bunkPlannerExcludesHolidaysAndPredictsAccurately() {
        val instances = listOf(
            sampleLecture("1", "IT302n", "2027-01-12", "09:00", "10:00", AttendanceStatus.NOT_CONFIRMED),
            sampleLecture("2", "IT302n", "2027-01-26", "09:00", "10:00", AttendanceStatus.NOT_CONFIRMED) // Republic Day
        )
        val summary = AttendanceSummary("IT302n", attended = 9, bunked = 1, absent = 0, cancelled = 0, rescheduled = 0, pending = 0, targetPercentage = 75.0)
        val holPlan = SmartBunkPlannerEngine.planDay(
            label = "Republic Day",
            date = LocalDate.parse("2027-01-26"),
            instances = instances,
            summariesBySubject = mapOf("IT302n" to summary),
            overallSummary = summary,
            subjectMeta = mapOf("IT302n" to ("ML" to 0xFF3949ABL)),
            holidayDates = setOf("2027-01-26")
        )
        assertEquals(BunkVerdict.HOLIDAY, holPlan.overallVerdict)
        assertEquals(0, holPlan.totalClassesToSkip)

        val dayPlan = SmartBunkPlannerEngine.planDay(
            label = "Tue",
            date = LocalDate.parse("2027-01-12"),
            instances = instances,
            summariesBySubject = mapOf("IT302n" to summary),
            overallSummary = summary,
            subjectMeta = mapOf("IT302n" to ("ML" to 0xFF3949ABL)),
            holidayDates = setOf("2027-01-26")
        )
        assertEquals(BunkVerdict.SAFE, dayPlan.overallVerdict)
        assertEquals(90.0, dayPlan.overallBeforePct, 0.01)
        assertEquals(9.0 / 11.0 * 100.0, dayPlan.overallAfterPct, 0.01)
    }

    @Test
    fun endOfSemesterFlagsUnachievableTarget() {
        val summary = AttendanceSummary("IT304", attended = 2, bunked = 18, absent = 0, cancelled = 0, rescheduled = 0, pending = 0, targetPercentage = 75.0)
        val pred = SmartBunkPlannerEngine.predictEndOfSemester("IT304", "Cyber Forensics", summary, remainingLectures = 10)
        assertFalse(pred.isMathematicallyAchievable)
        assertEquals(40.0, pred.bestPossiblePct, 0.01)
    }

    @Test
    fun freePeriodFinderDetectsCurrentAndNextGap() {
        val classes = listOf(
            sampleLecture("a", "IT302n", "2027-01-12", "09:00", "10:00"),
            sampleLecture("b", "IT304", "2027-01-12", "12:00", "13:00"),
            sampleLecture("c", "MG302", "2027-01-12", "14:00", "15:00")
        )
        val analysis = FreePeriodFinder.analyzeDay("2027-01-12", classes, LocalTime.of(10, 30))
        assertNotNull(analysis.currentFreePeriod)
        assertEquals("10:00", analysis.currentFreePeriod?.startTime)
        assertEquals(180L, analysis.totalFreeMinutes)
    }

    @Test
    fun cgpaCalculatorComputesSgpaAndTargetCorrectly() {
        val sgpa = CgpaCalculatorEngine.calculateSgpa(
            listOf(
                SubjectGradeInput("1", "IT302n", "ML", 4.0, "O"),
                SubjectGradeInput("2", "IT304", "CF", 4.0, "A")
            )
        )
        assertEquals(9.0, sgpa, 0.001)

        val target = CgpaCalculatorEngine.calculateTargetCgpa(
            previousSemesters = listOf(SemesterGpaRecord("s1", "Sem 1", 20.0, 8.0)),
            targetCgpa = 8.5,
            nextSemesterCredits = 20.0
        )
        assertTrue(target.isAchievableOnTenScale)
        assertEquals(9.0, target.requiredNextSgpa, 0.001)
    }

    @Test
    fun friendTimetableRoundTripAndComparison() {
        val mySlots = listOf(
            TimetableSlotModel("1", "IT_S6_A", "IT", 6, "A", "IT302n", "ML", LectureType.THEORY, 1, "09:00", "10:00", "AB3-007", listOf("F1"), listOf("Dr. A")),
            TimetableSlotModel("2", "IT_S6_A", "IT", 6, "A", "IT304", "CF", LectureType.THEORY, 1, "14:00", "15:00", "AB3-007", listOf("F2"), listOf("Dr. B"))
        )
        val code = FriendTimetableComparer.encodeShareCode("Riya", "IT S6 B", mySlots)
        val decoded = FriendTimetableComparer.decodeShareCode(code).getOrThrow()
        assertEquals("Riya", decoded.displayLabel)
        val cmp = FriendTimetableComparer.compare(mySlots, decoded)
        assertEquals(2, cmp.commonLectures.size)
        assertTrue(cmp.commonFreePeriods.any { it.startTime == "10:00" && it.endTime == "14:00" })
    }

    @Test
    fun conflictDetectorFindsOverlap() {
        val list = listOf(
            sampleLecture("1", "IT302n", "2027-01-12", "10:00", "12:00"),
            sampleLecture("2", "IT304", "2027-01-12", "11:00", "13:00")
        )
        val conflicts = TimetableConflictDetector.detect(list)
        assertEquals(1, conflicts.size)
        assertEquals("Overlapping classes", conflicts.first().title)
    }

    @Test
    fun bunkifyAiReturnsDeterministicLowestSubject() {
        val s1 = AttendanceSummary("IT302n", 8, 2, 0, 0, 0, 0, targetPercentage = 75.0)
        val s2 = AttendanceSummary("IT304", 5, 5, 0, 0, 0, 0, targetPercentage = 75.0)
        val ctx = BunkifyAiContext(
            studentName = "Ansh",
            nowDate = LocalDate.parse("2027-01-12"),
            overallSummary = AttendanceSummary(null, 13, 7, 0, 0, 0, 0, targetPercentage = 75.0),
            subjectSummaries = mapOf("IT302n" to s1, "IT304" to s2),
            subjectNames = mapOf("IT302n" to "ML", "IT304" to "CF"),
            allInstances = emptyList(),
            holidayMap = emptyMap(),
            pendingAssignments = emptyList(),
            upcomingExams = emptyList(),
            importantNoteTopics = emptyList(),
            noteSummaries = emptyList(),
            remainingTeachingDays = 50
        )
        val reply = BunkifyAiEngine.answer("Which subject has my lowest attendance?", ctx)
        assertTrue(reply.text.contains("IT304"))
        assertTrue(reply.text.contains("50.0%"))
    }
}
