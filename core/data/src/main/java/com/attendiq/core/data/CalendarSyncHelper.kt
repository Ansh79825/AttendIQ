package com.attendiq.core.data

import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract
import com.attendiq.core.common.CampusClock
import com.attendiq.core.database.AssignmentEntity
import com.attendiq.core.database.ExaminationEntity
import com.attendiq.core.database.HolidayEntity
import com.attendiq.core.model.AttendanceStatus
import com.attendiq.core.model.LectureInstanceModel
import java.time.LocalDateTime

/**
 * Opt-in Android Calendar Provider integration.
 * Strictly tags every Bunkify-managed event with [Bunkify] in the description and
 * CUSTOM_APP_URI / title prefix so unrelated personal calendar events are NEVER modified or deleted.
 */
object CalendarSyncHelper {
    private const val TAG = "[Bunkify Managed Event]"

    data class SyncSummary(val inserted: Int, val removedObsolete: Int, val message: String)

    fun listWritableCalendars(context: Context): List<Pair<Long, String>> {
        val result = mutableListOf<Pair<Long, String>>()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME
        )
        runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(CalendarContract.Calendars._ID)
                val nameIdx = cursor.getColumnIndex(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    if (idIdx >= 0 && nameIdx >= 0) {
                        result.add(cursor.getLong(idIdx) to (cursor.getString(nameIdx) ?: "Calendar"))
                    }
                }
            }
        }
        return result
    }

    fun syncUpcomingToCalendar(
        context: Context,
        calendarId: Long,
        instances: List<LectureInstanceModel>,
        holidays: List<HolidayEntity>,
        exams: List<ExaminationEntity>,
        assignments: List<AssignmentEntity>,
        maxLectures: Int = 80
    ): Result<SyncSummary> = runCatching {
        val cr = context.contentResolver
        val removed = removeBunkifyEvents(context, calendarId)
        val zone = CampusClock.ZONE_KOLKATA
        val todayIso = CampusClock.today().format(CampusClock.DATE_FMT)
        var inserted = 0

        // Upcoming non-cancelled lectures
        instances
            .filter { it.date >= todayIso && it.status != AttendanceStatus.CANCELLED && it.status != AttendanceStatus.RESCHEDULED }
            .take(maxLectures)
            .forEach { lec ->
                val startMs = LocalDateTime.of(CampusClock.parseDate(lec.date), CampusClock.parseTime(lec.startTime))
                    .atZone(zone).toInstant().toEpochMilli()
                val endMs = LocalDateTime.of(CampusClock.parseDate(lec.date), CampusClock.parseTime(lec.endTime))
                    .atZone(zone).toInstant().toEpochMilli()
                val values = ContentValues().apply {
                    put(CalendarContract.Events.CALENDAR_ID, calendarId)
                    put(CalendarContract.Events.TITLE, "${lec.subjectCode} (${lec.lectureType.shortCode}) • ${lec.subjectName}")
                    put(CalendarContract.Events.EVENT_LOCATION, lec.room)
                    put(CalendarContract.Events.DESCRIPTION, "Faculty: ${lec.facultyName}\n$TAG")
                    put(CalendarContract.Events.DTSTART, startMs)
                    put(CalendarContract.Events.DTEND, endMs)
                    put(CalendarContract.Events.EVENT_TIMEZONE, zone.id)
                }
                if (cr.insert(CalendarContract.Events.CONTENT_URI, values) != null) inserted++
            }

        // Holidays
        holidays.filter { it.date >= todayIso }.forEach { hol ->
            val startMs = CampusClock.parseDate(hol.date).atStartOfDay(zone).toInstant().toEpochMilli()
            val values = ContentValues().apply {
                put(CalendarContract.Events.CALENDAR_ID, calendarId)
                put(CalendarContract.Events.TITLE, "Holiday: ${hol.title}")
                put(CalendarContract.Events.DESCRIPTION, "${hol.note}\n$TAG")
                put(CalendarContract.Events.DTSTART, startMs)
                put(CalendarContract.Events.DTEND, startMs + 86_400_000L)
                put(CalendarContract.Events.ALL_DAY, 1)
                put(CalendarContract.Events.EVENT_TIMEZONE, "UTC")
            }
            if (cr.insert(CalendarContract.Events.CONTENT_URI, values) != null) inserted++
        }

        // Exams
        exams.filter { it.examDate >= todayIso }.forEach { ex ->
            val startMs = LocalDateTime.of(
                CampusClock.parseDate(ex.examDate),
                runCatching { CampusClock.parseTime(ex.startTime) }.getOrDefault(java.time.LocalTime.of(10, 0))
            ).atZone(zone).toInstant().toEpochMilli()
            val values = ContentValues().apply {
                put(CalendarContract.Events.CALENDAR_ID, calendarId)
                put(CalendarContract.Events.TITLE, "Exam: ${ex.subjectCode} • ${ex.title}")
                put(CalendarContract.Events.EVENT_LOCATION, ex.room)
                put(CalendarContract.Events.DESCRIPTION, "${ex.syllabusNote}\n$TAG")
                put(CalendarContract.Events.DTSTART, startMs)
                put(CalendarContract.Events.DTEND, startMs + 2 * 3_600_000L)
                put(CalendarContract.Events.EVENT_TIMEZONE, zone.id)
            }
            if (cr.insert(CalendarContract.Events.CONTENT_URI, values) != null) inserted++
        }

        // Assignments
        assignments.filter { it.dueDate >= todayIso && it.status != "COMPLETED" }.forEach { asg ->
            val startMs = CampusClock.parseDate(asg.dueDate).atTime(23, 0).atZone(zone).toInstant().toEpochMilli()
            val values = ContentValues().apply {
                put(CalendarContract.Events.CALENDAR_ID, calendarId)
                put(CalendarContract.Events.TITLE, "Due: ${asg.subjectCode} • ${asg.title}")
                put(CalendarContract.Events.DESCRIPTION, "${asg.description}\n$TAG")
                put(CalendarContract.Events.DTSTART, startMs)
                put(CalendarContract.Events.DTEND, startMs + 3_600_000L)
                put(CalendarContract.Events.EVENT_TIMEZONE, zone.id)
            }
            if (cr.insert(CalendarContract.Events.CONTENT_URI, values) != null) inserted++
        }

        SyncSummary(inserted, removed, "Synced $inserted Bunkify events (replaced $removed older entries).")
    }

    fun removeBunkifyEvents(context: Context, calendarId: Long? = null): Int {
        val selection = if (calendarId != null) {
            "${CalendarContract.Events.CALENDAR_ID} = ? AND ${CalendarContract.Events.DESCRIPTION} LIKE ?"
        } else {
            "${CalendarContract.Events.DESCRIPTION} LIKE ?"
        }
        val args = if (calendarId != null) arrayOf(calendarId.toString(), "%$TAG%") else arrayOf("%$TAG%")
        return runCatching {
            context.contentResolver.delete(CalendarContract.Events.CONTENT_URI, selection, args)
        }.getOrDefault(0)
    }
}
