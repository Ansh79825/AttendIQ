package com.attendiq.core.data

import com.attendiq.core.model.HolidayType
import com.attendiq.core.model.LectureType
import com.attendiq.core.model.StudentProfileModel
import com.attendiq.core.model.TimetableSlotModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LectureInstanceGeneratorTest {

    private val slots = listOf(
        TimetableSlotModel(
            id = "CORE_MON", sectionKey = "IT_S6_A", branchCode = "IT", semesterNumber = 6, sectionName = "A",
            subjectCode = "IT302n", subjectName = "DEA", lectureType = LectureType.THEORY,
            dayOfWeek = 1, startTime = "10:00", endTime = "12:00", room = "AB3-007",
            facultyCodes = listOf("SS"), facultyNames = listOf("Prof. Seba Susan")
        ),
        TimetableSlotModel(
            id = "LAB_G1", sectionKey = "IT_S6_A", branchCode = "IT", semesterNumber = 6, sectionName = "A",
            subjectCode = "IT302n", subjectName = "DEA", lectureType = LectureType.PRACTICAL,
            dayOfWeek = 5, startTime = "12:00", endTime = "14:00", room = "DSA LAB",
            facultyCodes = listOf("KS"), facultyNames = listOf("Prof. Kapil Sharma"), batchGroup = "G1"
        ),
        TimetableSlotModel(
            id = "LAB_G2", sectionKey = "IT_S6_A", branchCode = "IT", semesterNumber = 6, sectionName = "A",
            subjectCode = "IT302n", subjectName = "DEA", lectureType = LectureType.PRACTICAL,
            dayOfWeek = 5, startTime = "12:00", endTime = "14:00", room = "PR LAB",
            facultyCodes = listOf("PHD-BW"), facultyNames = listOf("Bhawna"), batchGroup = "G2"
        ),
        TimetableSlotModel(
            id = "EL_IT308", sectionKey = "IT_S6_A", branchCode = "IT", semesterNumber = 6, sectionName = "A",
            subjectCode = "IT308", subjectName = "PRA", lectureType = LectureType.THEORY,
            dayOfWeek = 3, startTime = "08:00", endTime = "09:00", room = "AB3-216",
            facultyCodes = listOf("GL"), facultyNames = listOf("Mr. Gurbaksh Lal"), electiveGroup = "E1 A"
        ),
        TimetableSlotModel(
            id = "EL_IT320", sectionKey = "IT_S6_A", branchCode = "IT", semesterNumber = 6, sectionName = "A",
            subjectCode = "IT320", subjectName = "Cyber Security", lectureType = LectureType.THEORY,
            dayOfWeek = 3, startTime = "08:00", endTime = "09:00", room = "AB3-218",
            facultyCodes = listOf("KS"), facultyNames = listOf("Prof. Kapil Sharma"), electiveGroup = "E1 A"
        )
    )

    @Test
    fun filtersStrictlyByBatchAndSelectedElective() {
        val profile = StudentProfileModel(
            fullName = "Test", branchCode = "IT", academicYear = "3rd Year",
            semesterNumber = 6, sectionName = "A", labBatch = "G1",
            selectedElectives = listOf("E1 A|IT308"),
            sessionStartDate = "2027-01-04", sessionEndDate = "2027-01-10"
        )
        val filtered = LectureInstanceGenerator.filterSlotsForProfile(slots, profile)
        assertEquals(3, filtered.size)
        assertTrue(filtered.none { it.batchGroup == "G2" })
        assertTrue(filtered.none { it.subjectCode == "IT320" })
    }

    @Test
    fun skipsPublicHolidaysAndGeneratesUniqueIds() {
        val profile = StudentProfileModel(
            fullName = "Test", branchCode = "IT", academicYear = "3rd Year",
            semesterNumber = 6, sectionName = "A", labBatch = "G2",
            selectedElectives = listOf("E1 A|IT320"),
            sessionStartDate = "2027-01-04", sessionEndDate = "2027-01-17"
        )
        // 2027-01-04 is Monday — skip it as a public holiday
        val generated = LectureInstanceGenerator.generate(
            slots = slots,
            profile = profile,
            subjectColors = mapOf("IT302n" to 0xFF0000L),
            holidays = listOf("2027-01-04" to HolidayType.PUBLIC)
        )
        assertTrue(generated.none { it.date == "2027-01-04" })
        assertEquals(generated.size, generated.map { it.id }.toSet().size)
        // Two weeks (14 days) minus 1 skipped Monday = 5 lectures (1 Mon + 2 Wed + 2 Fri)
        assertEquals(5, generated.size)
    }

    @Test
    fun emptyElectivesExcludesAllElectivesAndStopsAtTeachingEndDate() {
        val profile = StudentProfileModel(
            fullName = "SkipAll", branchCode = "IT", academicYear = "3rd Year",
            semesterNumber = 6, sectionName = "A", labBatch = "G1",
            selectedElectives = emptyList(),
            sessionStartDate = "2027-01-01", sessionEndDate = "2027-04-22"
        )
        val filtered = LectureInstanceGenerator.filterSlotsForProfile(slots, profile)
        // Only CORE_MON and LAB_G1 survive (no electives, no G2!)
        assertEquals(2, filtered.size)
        assertTrue(filtered.all { it.electiveGroup == null })

        val generated = LectureInstanceGenerator.generate(
            slots = slots,
            profile = profile,
            subjectColors = emptyMap(),
            holidays = listOf("2027-01-26" to HolidayType.PUBLIC, "2027-03-23" to HolidayType.PUBLIC)
        )
        assertTrue(generated.all { it.date <= "2027-04-22" })
        assertTrue(generated.none { it.electiveGroup != null })
    }
}
