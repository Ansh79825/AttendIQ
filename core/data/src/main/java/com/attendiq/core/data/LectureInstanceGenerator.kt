package com.attendiq.core.data

import com.attendiq.core.common.CampusClock
import com.attendiq.core.model.HolidayType
import com.attendiq.core.model.LectureInstanceModel
import com.attendiq.core.model.StudentProfileModel
import com.attendiq.core.model.TimetableSlotModel
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Pure Kotlin generator converting recurring timetable slots into dated lecture instances.
 * - Filters strictly by student's section, selected lab batch (G1/G2/G3), and chosen elective slots.
 * - Respects public holidays & academic breaks (while keeping SPECIAL_WORKING_DAY active).
 * - Prevents duplicate IDs deterministically via slotId + date + startTime.
 */
object LectureInstanceGenerator {

    fun filterSlotsForProfile(
        allSlots: List<TimetableSlotModel>,
        profile: StudentProfileModel
    ): List<TimetableSlotModel> {
        val selectedElectivePairs = profile.selectedElectives.toSet()
        val selectedElectiveCodes = profile.selectedElectives.map { it.substringAfter("|") }.toSet()

        return allSlots.filter { slot ->
            val matchesSection = slot.sectionKey == profile.sectionKey ||
                (profile.semesterNumber == 6 && slot.semesterNumber == 6 &&
                    slot.sectionKey == "IT_S6_A" && slot.electiveGroup != null)
            if (!matchesSection) return@filter false

            val matchesBatch = slot.batchGroup == null ||
                slot.batchGroup.equals(profile.labBatch, ignoreCase = true)
            if (!matchesBatch) return@filter false

            val matchesElective = if (slot.electiveGroup == null) {
                true
            } else {
                // If student skipped all electives, NEVER include any elective slot!
                if (selectedElectivePairs.isEmpty()) {
                    false
                } else {
                    val exactKey = "${slot.electiveGroup}|${slot.subjectCode}"
                    selectedElectivePairs.contains(exactKey) ||
                        (selectedElectivePairs.none { it.contains("|") } && selectedElectiveCodes.contains(slot.subjectCode))
                }
            }
            matchesElective
        }
    }

    fun generate(
        slots: List<TimetableSlotModel>,
        profile: StudentProfileModel,
        subjectColors: Map<String, Long>,
        holidays: List<Pair<String, HolidayType>>,
        fromDateIso: String = profile.sessionStartDate,
        toDateIso: String = profile.sessionEndDate
    ): List<LectureInstanceModel> {
        val start = runCatching { CampusClock.parseDate(fromDateIso) }.getOrElse { CampusClock.today() }
        val end = runCatching { CampusClock.parseDate(toDateIso) }.getOrElse { start.plusMonths(4) }
        if (end.isBefore(start)) return emptyList()

        val holidayDates = holidays
            .filter { it.second == HolidayType.PUBLIC || it.second == HolidayType.ACADEMIC_BREAK }
            .map { it.first }
            .toSet()

        val eligibleSlots = filterSlotsForProfile(slots, profile)
        val byDay = eligibleSlots.groupBy { it.dayOfWeek }

        val result = mutableListOf<LectureInstanceModel>()
        var current: LocalDate = start
        while (!current.isAfter(end)) {
            val isoDate = current.format(CampusClock.DATE_FMT)
            if (isoDate !in holidayDates) {
                val weekNumber = (ChronoUnit.DAYS.between(start, current) / 7).toInt() + 1
                val parity = if (weekNumber % 2 == 1) 1 else 2
                val daySlots = byDay[current.dayOfWeek.value].orEmpty()
                for (slot in daySlots) {
                    if (slot.alternateWeekParity != null && slot.alternateWeekParity != parity) continue
                    val id = "${slot.id}_${isoDate}_${slot.startTime.replace(":", "")}"
                    result.add(
                        LectureInstanceModel(
                            id = id,
                            timetableSlotId = slot.id,
                            sectionKey = profile.sectionKey,
                            subjectCode = slot.subjectCode,
                            subjectName = slot.subjectName,
                            lectureType = slot.lectureType,
                            date = isoDate,
                            startTime = slot.startTime,
                            endTime = slot.endTime,
                            room = slot.room,
                            facultyName = slot.facultyNames.joinToString(" + "),
                            batchGroup = slot.batchGroup,
                            electiveGroup = slot.electiveGroup,
                            ambiguityNote = slot.ambiguityFlag,
                            colorHex = subjectColors[slot.subjectCode] ?: 0xFF3B82F6L
                        )
                    )
                }
            }
            current = current.plusDays(1)
        }
        return result
    }
}
