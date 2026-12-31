package com.attendiq.core.data

import com.attendiq.core.model.AttendanceSummary
import com.attendiq.core.model.LectureInstanceModel
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Serializable
data class LocalBackupPayload(
    val appVersion: String = "5.0.0",
    val exportedAt: String,
    val profileJson: String,
    val attendanceRecords: List<BackupAttendanceItem>,
    val notes: List<BackupNoteItem>,
    val holidays: List<BackupHolidayItem>
)

@Serializable
data class BackupAttendanceItem(
    val lectureInstanceId: String,
    val subjectCode: String,
    val status: String,
    val reason: String?,
    val markedAt: Long
)

@Serializable
data class BackupNoteItem(
    val id: String,
    val lectureInstanceId: String?,
    val subjectCode: String,
    val subjectName: String,
    val facultyName: String,
    val date: String,
    val title: String,
    val content: String,
    val understandingRating: Int,
    val doubts: String,
    val importantTopics: String,
    val homeworkAssigned: String,
    val isBookmarked: Boolean
)

@Serializable
data class BackupHolidayItem(
    val id: String,
    val date: String,
    val title: String,
    val type: String,
    val note: String
)

object ExportFormatter {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private val icsFmt = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")

    fun buildAttendanceCsv(
        studentName: String,
        rollNumber: String,
        summaries: List<AttendanceSummary>,
        subjectNames: Map<String, String>
    ): String = buildString {
        appendLine("Bunkify Attendance Report — Bunk Smart. Stay on Track. (Self-Reported)")
        appendLine("Student,\"${studentName.replace("\"", "\"\"")}\",Roll,\"$rollNumber\"")
        appendLine("Note,\"Calculated locally from self-reported records; may differ from official DTU records.\"")
        appendLine()
        appendLine("Subject Code,Subject Name,Attended,Bunked,Absent,Cancelled,Pending,Baseline Attended,Baseline Conducted,Total Conducted,Percentage,Target %,Status")
        for (s in summaries) {
            val code = s.subjectCode ?: "OVERALL"
            val name = (subjectNames[code] ?: code).replace("\"", "\"\"")
            appendLine(
                "$code,\"$name\",${s.attended},${s.bunked},${s.absent},${s.cancelled},${s.pending}," +
                    "${s.baselineAttended},${s.baselineConducted},${s.totalConducted}," +
                    "${String.format("%.2f", s.percentage)},${String.format("%.1f", s.targetPercentage)},${s.health.label}"
            )
        }
    }

    fun buildIcsCalendar(
        instances: List<LectureInstanceModel>,
        holidayPairs: List<Pair<String, String>> = emptyList(),
        examItems: List<Triple<String, String, String>> = emptyList() // (date, title, room)
    ): String = buildString {
        appendLine("BEGIN:VCALENDAR")
        appendLine("VERSION:2.0")
        appendLine("PRODID:-//Bunkify//Bunk Smart Stay on Track//EN")
        appendLine("CALSCALE:GREGORIAN")
        appendLine("X-WR-TIMEZONE:Asia/Kolkata")
        for (item in instances) {
            val dateClean = item.date.replace("-", "")
            val startClean = item.startTime.replace(":", "") + "00"
            val endClean = item.endTime.replace(":", "") + "00"
            appendLine("BEGIN:VEVENT")
            appendLine("UID:${item.id}@bunkify.local")
            appendLine("DTSTART;TZID=Asia/Kolkata:${dateClean}T$startClean")
            appendLine("DTEND;TZID=Asia/Kolkata:${dateClean}T$endClean")
            appendLine("SUMMARY:${item.subjectCode} (${item.lectureType.shortCode}) - ${item.subjectName}")
            appendLine("LOCATION:${item.room}")
            appendLine("DESCRIPTION:Faculty: ${item.facultyName} | Status: ${item.status.label}")
            appendLine("END:VEVENT")
        }
        for ((date, title) in holidayPairs) {
            val dateClean = date.replace("-", "")
            appendLine("BEGIN:VEVENT")
            appendLine("UID:hol_${dateClean}_${title.hashCode()}@bunkify.local")
            appendLine("DTSTART;VALUE=DATE:$dateClean")
            appendLine("SUMMARY:Holiday: $title")
            appendLine("DESCRIPTION:University Holiday (DTU)")
            appendLine("END:VEVENT")
        }
        for ((date, title, room) in examItems) {
            val dateClean = date.replace("-", "")
            appendLine("BEGIN:VEVENT")
            appendLine("UID:exam_${dateClean}_${title.hashCode()}@bunkify.local")
            appendLine("DTSTART;TZID=Asia/Kolkata:${dateClean}T100000")
            appendLine("DTEND;TZID=Asia/Kolkata:${dateClean}T120000")
            appendLine("SUMMARY:Exam: $title")
            appendLine("LOCATION:$room")
            appendLine("END:VEVENT")
        }
        appendLine("END:VCALENDAR")
    }

    fun encodeBackup(payload: LocalBackupPayload): String = json.encodeToString(payload)
    fun decodeBackup(raw: String): LocalBackupPayload = json.decodeFromString(raw)

    fun nowIso(): String = LocalDateTime.now().format(icsFmt)
}
