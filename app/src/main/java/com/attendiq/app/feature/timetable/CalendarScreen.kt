package com.attendiq.app.feature.timetable

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.attendiq.app.AttendIQUiState
import com.attendiq.app.feature.dashboard.LectureRowCard
import com.attendiq.core.common.CampusClock
import com.attendiq.core.designsystem.AttendIQColors
import com.attendiq.core.designsystem.EmptyStateCard
import com.attendiq.core.designsystem.SectionHeader
import com.attendiq.core.model.AttendanceStatus
import com.attendiq.core.model.LectureInstanceModel
import com.attendiq.core.model.LectureType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    state: AttendIQUiState,
    onLectureClick: (LectureInstanceModel) -> Unit,
    onQuickMark: (LectureInstanceModel, AttendanceStatus) -> Unit,
    onAddExtraClass: (subjectCode: String, type: LectureType, date: String, start: String, end: String, room: String, faculty: String) -> Unit,
    onMessage: (String) -> Unit
) {
    var mode by remember { mutableStateOf("DAILY") } // DAILY, WEEKLY, MONTHLY, AGENDA
    var selectedDate by remember { mutableStateOf(CampusClock.today()) }
    var visibleMonth by remember { mutableStateOf(YearMonth.from(selectedDate)) }
    var showExtraDialog by remember { mutableStateOf(false) }
    var showExportPdfSheet by remember { mutableStateOf(false) }

    val selectedIso = selectedDate.format(CampusClock.DATE_FMT)
    val instancesByDate = remember(state.allInstances) { state.allInstances.groupBy { it.date } }
    val holidaysByDate = remember(state.holidays) { state.holidays.groupBy { it.date } }
    val holidayDates = remember(state.holidays) { state.holidays.map { it.date }.toSet() }
    val examsByDate = remember(state.exams) { state.exams.groupBy { it.examDate } }
    val dayClasses = instancesByDate[selectedIso].orEmpty().sortedBy { it.startTime }
    val sessionHolidays = remember(state.holidays, state.profile) {
        val p = state.profile
        if (p == null) state.holidays
        else state.holidays.filter { it.date >= p.sessionStartDate && it.date <= p.sessionEndDate }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Timetable & Calendar", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    Text("${state.remainingTeachingDays} teaching days left • ${sessionHolidays.size} DTU holidays in term", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { showExtraDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Extra Class", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            FilledTonalButton(
                onClick = { showExportPdfSheet = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Export Personalized Timetable PDF", fontWeight = FontWeight.Bold)
            }
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("DAILY" to "Daily", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly", "AGENDA" to "Agenda").forEach { (key, label) ->
                    FilterChip(selected = mode == key, onClick = { mode = key }, label = { Text(label) })
                }
            }
        }

        when (mode) {
            "DAILY" -> {
                item {
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { selectedDate = selectedDate.minusDays(1) }) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Prev day")
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(selectedDate.format(CampusClock.DISPLAY_DATE_FMT), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(if (selectedDate == CampusClock.today()) "Today" else "${dayClasses.size} classes", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { selectedDate = selectedDate.plusDays(1) }) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next day")
                            }
                        }
                    }
                }
                holidaysByDate[selectedIso]?.let { hols ->
                    item {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Celebration, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Holiday: ${hols.joinToString(" & ") { it.title }}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(hols.first().note, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                if (dayClasses.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.CalendarMonth,
                            title = "No Scheduled Lectures",
                            description = "No classes on ${selectedDate.format(CampusClock.SHORT_DATE_FMT)}. Tap '+' to add a makeup or extra class."
                        )
                    }
                } else {
                    items(dayClasses, key = { it.id }) { lec ->
                        LectureRowCard(
                            lecture = lec,
                            now = state.nowDateTime,
                            holidayDates = holidayDates,
                            onClick = { onLectureClick(lec) },
                            onQuickAttended = { onQuickMark(lec, AttendanceStatus.ATTENDED) },
                            onQuickBunked = { onQuickMark(lec, AttendanceStatus.BUNKED) }
                        )
                    }
                }
            }

            "WEEKLY" -> {
                val weekStart = selectedDate.with(DayOfWeek.MONDAY)
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { selectedDate = selectedDate.minusWeeks(1) }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Prev week")
                        }
                        Text(
                            "${weekStart.format(CampusClock.SHORT_DATE_FMT)} – ${weekStart.plusDays(5).format(CampusClock.SHORT_DATE_FMT)}",
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { selectedDate = selectedDate.plusWeeks(1) }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next week")
                        }
                    }
                }
                for (offset in 0..5) {
                    val day = weekStart.plusDays(offset.toLong())
                    val iso = day.format(CampusClock.DATE_FMT)
                    val list = instancesByDate[iso].orEmpty().sortedBy { it.startTime }
                    val hol = holidaysByDate[iso]
                    item(key = "wk_$iso") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (day == CampusClock.today()) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(day.format(CampusClock.DISPLAY_DATE_FMT), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(hol?.joinToString(" & ") { it.title } ?: "${list.size} classes", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                if (list.isEmpty()) {
                                    Text(if (hol != null) "Holiday" else "Free day", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    list.forEach { lec ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color(lec.colorHex).copy(alpha = 0.14f))
                                                .clickable { onLectureClick(lec) }
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("${lec.startTime}–${lec.endTime}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.width(84.dp))
                                            Text("${lec.subjectCode} (${lec.lectureType.shortCode})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                            Text(lec.room.substringBefore(" ("), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "MONTHLY" -> {
                item {
                    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { visibleMonth = visibleMonth.minusMonths(1) }) {
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Prev month")
                                }
                                Text("${visibleMonth.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${visibleMonth.year}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                IconButton(onClick = { visibleMonth = visibleMonth.plusMonths(1) }) {
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth()) {
                                listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                                    Text(d, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            val firstDay = visibleMonth.atDay(1)
                            val leadingBlanks = firstDay.dayOfWeek.value - 1
                            val totalDays = visibleMonth.lengthOfMonth()
                            val cells = leadingBlanks + totalDays
                            val rows = (cells + 6) / 7
                            for (r in 0 until rows) {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    for (c in 0..6) {
                                        val idx = r * 7 + c - leadingBlanks + 1
                                        if (idx in 1..totalDays) {
                                            val d = visibleMonth.atDay(idx)
                                            val iso = d.format(CampusClock.DATE_FMT)
                                            val dayList = instancesByDate[iso].orEmpty()
                                            val isSelected = d == selectedDate
                                            val isToday = d == CampusClock.today()
                                            val dotColor = when {
                                                holidaysByDate.containsKey(iso) -> AttendIQColors.TealAccent
                                                dayList.any { it.status == AttendanceStatus.BUNKED || it.status == AttendanceStatus.ABSENT } -> AttendIQColors.DangerRed
                                                dayList.any { it.status == AttendanceStatus.ATTENDED } -> AttendIQColors.SafeGreen
                                                dayList.isNotEmpty() -> MaterialTheme.colorScheme.primary
                                                else -> Color.Transparent
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .padding(2.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            isSelected -> MaterialTheme.colorScheme.primary
                                                            isToday -> MaterialTheme.colorScheme.primaryContainer
                                                            else -> Color.Transparent
                                                        }
                                                    )
                                                    .clickable { selectedDate = d },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text(
                                                        idx.toString(),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                                    )
                                                    if (dotColor != Color.Transparent) {
                                                        Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(if (isSelected) Color.White else dotColor))
                                                    }
                                                }
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    SectionHeader(
                        "Classes on ${selectedDate.format(CampusClock.DISPLAY_DATE_FMT)}",
                        subtitle = holidaysByDate[selectedIso]?.joinToString(" & ") { it.title } ?: examsByDate[selectedIso]?.joinToString { it.title }
                    )
                }
                items(dayClasses, key = { "m_${it.id}" }) { lec ->
                    LectureRowCard(
                        lecture = lec,
                        now = state.nowDateTime,
                        holidayDates = holidayDates,
                        onClick = { onLectureClick(lec) },
                        onQuickAttended = { onQuickMark(lec, AttendanceStatus.ATTENDED) },
                        onQuickBunked = { onQuickMark(lec, AttendanceStatus.BUNKED) }
                    )
                }
                if (state.longWeekends.isNotEmpty()) {
                    item { SectionHeader("Upcoming Long Weekends") }
                    items(state.longWeekends.take(4), key = { "lw_${it.startDate}" }) { lw ->
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("${lw.title} (${lw.totalDays}-day weekend)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${CampusClock.formatShortDate(lw.startDate)} – ${CampusClock.formatShortDate(lw.endDate)}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            "AGENDA" -> {
                val upcoming = state.allInstances
                    .filter { !CampusClock.parseDate(it.date).isBefore(CampusClock.today()) }
                    .take(40)
                item { SectionHeader("Upcoming Agenda", subtitle = "Next ${upcoming.size} scheduled sessions") }
                items(upcoming, key = { "ag_${it.id}" }) { lec ->
                    Column {
                        Text(CampusClock.formatDisplayDate(lec.date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, bottom = 3.dp))
                        LectureRowCard(
                            lecture = lec,
                            now = state.nowDateTime,
                            holidayDates = holidayDates,
                            onClick = { onLectureClick(lec) },
                            onQuickAttended = { onQuickMark(lec, AttendanceStatus.ATTENDED) },
                            onQuickBunked = { onQuickMark(lec, AttendanceStatus.BUNKED) }
                        )
                    }
                }
            }
        }
    }

    if (showExtraDialog) {
        var subjectCode by remember { mutableStateOf(state.subjectRows.firstOrNull()?.subject?.code ?: "IT302n") }
        var date by remember { mutableStateOf(selectedIso) }
        var start by remember { mutableStateOf("14:00") }
        var end by remember { mutableStateOf("15:00") }
        var room by remember { mutableStateOf("AB3-007") }
        var faculty by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(LectureType.THEORY) }

        AlertDialog(
            onDismissRequest = { showExtraDialog = false },
            title = { Text("Add Extra / Makeup Class") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = subjectCode, onValueChange = { subjectCode = it }, label = { Text("Subject Code") }, singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LectureType.entries.forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.shortCode) })
                        }
                    }
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = start, onValueChange = { start = it }, label = { Text("Start") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = end, onValueChange = { end = it }, label = { Text("End") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(value = room, onValueChange = { room = it }, label = { Text("Room / Lab") }, singleLine = true)
                    OutlinedTextField(value = faculty, onValueChange = { faculty = it }, label = { Text("Faculty (optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddExtraClass(subjectCode.trim(), type, date.trim(), start.trim(), end.trim(), room.trim(), faculty.trim())
                    showExtraDialog = false
                }) { Text("Add Class") }
            },
            dismissButton = { TextButton(onClick = { showExtraDialog = false }) { Text("Cancel") } }
        )
    }

    if (showExportPdfSheet && state.profile != null) {
        TimetableExportSheet(
            profile = state.profile,
            slots = state.filteredSlots,
            subjectColors = state.subjectColors,
            holidaysInSession = sessionHolidays,
            onMessage = onMessage,
            onDismiss = { showExportPdfSheet = false }
        )
    }
}
