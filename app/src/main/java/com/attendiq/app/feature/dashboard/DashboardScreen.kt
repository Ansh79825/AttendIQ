package com.attendiq.app.feature.dashboard

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.FreeBreakfast
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.attendiq.app.AttendIQUiState
import com.attendiq.app.R
import com.attendiq.core.common.AttendanceCalculationEngine
import com.attendiq.core.common.CampusClock
import com.attendiq.core.designsystem.AnimatedAttendanceRing
import com.attendiq.core.designsystem.AttendIQColors
import com.attendiq.core.designsystem.AttendanceStatusChip
import com.attendiq.core.designsystem.EmptyStateCard
import com.attendiq.core.designsystem.HealthStatusBadge
import com.attendiq.core.designsystem.SectionHeader
import com.attendiq.core.model.AttendanceStatus
import com.attendiq.core.model.LectureInstanceModel
import java.time.LocalTime

@Composable
fun DashboardScreen(
    state: AttendIQUiState,
    onLectureClick: (LectureInstanceModel) -> Unit,
    onQuickMark: (LectureInstanceModel, AttendanceStatus) -> Unit,
    onOpenSubject: (String) -> Unit,
    onOpenNotes: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenCalendar: () -> Unit
) {
    val profile = state.profile
    val hour = CampusClock.nowTime().hour
    val greeting = when {
        hour < 12 -> "Good morning"
        hour < 17 -> "Good afternoon"
        else -> "Good evening"
    }
    val today = CampusClock.today()
    val academicWeek = profile?.let { CampusClock.academicWeekNumber(it.sessionStartDate, today) } ?: 1
    val nextHoliday = state.holidays.firstOrNull { !CampusClock.parseDate(it.date).isBefore(today) }
    val nextExam = state.exams.firstOrNull { !CampusClock.parseDate(it.examDate).isBefore(today) }
    val pendingAssignments = state.assignments.filter { it.status != "COMPLETED" }.take(2)
    val holidayDates = remember(state.holidays) { state.holidays.map { it.date }.toSet() }
    var showTomorrow by remember { mutableStateOf(false) }
    val displayedClasses = if (showTomorrow) state.tomorrowClasses else state.todayClasses

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Greeting & date header with AttendIQ portrait branding
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(R.drawable.attendiq_logo),
                    contentDescription = "AttendIQ",
                    modifier = Modifier.size(44.dp).clip(CircleShape)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "$greeting, ${profile?.fullName?.substringBefore(" ") ?: "Student"} 👋",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "${today.format(CampusClock.DISPLAY_DATE_FMT)} • Week $academicWeek • ${state.remainingTeachingDays} teaching days left",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (state.attendanceStreak > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = AttendIQColors.WarningAmberContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = AttendIQColors.WarningAmber, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("${state.attendanceStreak}", style = MaterialTheme.typography.labelLarge, color = Color(0xFF92400E), fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }

        // Friendly Holiday Banner on DTU official holidays
        if (state.todayHolidayTitles.isNotEmpty()) {
            item {
                val names = state.todayHolidayTitles.joinToString(" & ")
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Celebration, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Happy $names! 🎉", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                            Text("You have no regular scheduled classes today.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        // Hero Attendance Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        AnimatedAttendanceRing(
                            percentage = state.overallSummary.percentage,
                            targetPercentage = profile?.targetPercentage ?: 75.0,
                            health = state.overallSummary.health,
                            size = 122.dp,
                            centerLabel = "Target ${(profile?.targetPercentage ?: 75.0).toInt()}%"
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HealthStatusBadge(health = state.overallSummary.health)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                MiniStat("Attended", state.overallSummary.totalAttended.toString(), AttendIQColors.SafeGreen)
                                MiniStat("Missed", state.overallSummary.totalMissed.toString(), AttendIQColors.DangerRed)
                                MiniStat("Pending", state.pendingLectures.size.toString(), AttendIQColors.WarningAmber)
                            }
                            state.overallPrediction?.let { pred ->
                                Text(
                                    pred.insightMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        "Self-reported tracker • Cancelled & rescheduled classes are excluded from denominator.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                    )
                }
            }
        }

        // Next Upcoming Lecture Countdown Card
        state.nextLecture?.let { next ->
            item {
                val mins = state.minutesToNextLecture
                val countdownLabel = when {
                    mins == null -> CampusClock.formatShortDate(next.date)
                    mins <= 0 -> "In progress now"
                    mins < 60 -> "Starts in ${mins}m"
                    mins < 24 * 60 -> "Starts in ${mins / 60}h ${mins % 60}m"
                    else -> "${CampusClock.formatShortDate(next.date)}"
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(AttendIQColors.IndigoDark, AttendIQColors.IndigoPrimary, Color(0xFF4F46E5))
                            )
                        )
                        .clickable { onLectureClick(next) }
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(color = Color.White.copy(alpha = 0.18f), shape = RoundedCornerShape(999.dp)) {
                                Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = Color(0xFF5EEAD4), modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(countdownLabel, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(next.lectureType.label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFC7D2FE))
                        }
                        Text("${next.subjectCode} • ${next.subjectName}", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.MeetingRoom, contentDescription = null, tint = Color(0xFFE0E7FF), modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(next.room, style = MaterialTheme.typography.bodySmall, color = Color(0xFFE0E7FF))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = Color(0xFFE0E7FF), modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(next.facultyName.substringBefore("+"), style = MaterialTheme.typography.bodySmall, color = Color(0xFFE0E7FF))
                            }
                        }
                    }
                }
            }
        }

        // Quick Actions Row
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    AssistChip(
                        onClick = onOpenAnalytics,
                        label = { Text("Bunk Simulator") },
                        leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
                item {
                    AssistChip(
                        onClick = onOpenNotes,
                        label = { Text("Notes Library (${state.notes.size})") },
                        leadingIcon = { Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
                item {
                    AssistChip(
                        onClick = onOpenCalendar,
                        label = { Text("Full Timetable") },
                        leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
            }
        }

        // Smart Insights & Low Attendance Alerts
        if (state.pendingLectures.isNotEmpty() || state.lowAttendanceSubjects.isNotEmpty()) {
            item {
                SectionHeader("Needs Attention", subtitle = "Actionable alerts calculated from your records")
            }
            if (state.pendingLectures.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = AttendIQColors.WarningAmberContainer,
                        modifier = Modifier.fillMaxWidth().clickable { onLectureClick(state.pendingLectures.first()) }
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.HourglassEmpty, contentDescription = null, tint = AttendIQColors.WarningAmber)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${state.pendingLectures.size} Pending Confirmation(s)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFF78350F))
                                Text("Tap to confirm ${state.pendingLectures.first().subjectCode} — unconfirmed classes are never counted as absent.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF92400E))
                            }
                        }
                    }
                }
            }
            items(state.lowAttendanceSubjects.take(2), key = { "low_${it.subject.code}" }) { row ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AttendIQColors.DangerRedContainer,
                    modifier = Modifier.fillMaxWidth().clickable { onOpenSubject(row.subject.code) }
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AttendIQColors.DangerRed)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${row.subject.code} at ${String.format("%.1f%%", row.summary.percentage)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFF7F1D1D))
                            Text(row.prediction.insightMessage, style = MaterialTheme.typography.bodySmall, color = Color(0xFF991B1B))
                        }
                    }
                }
            }
        }

        // Today / Tomorrow Schedule toggle
        item {
            SectionHeader(
                title = if (showTomorrow) "Tomorrow's Classes (${state.tomorrowClasses.size})" else "Today's Schedule (${state.todayClasses.size})",
                subtitle = if (!showTomorrow && state.freePeriodsToday.isNotEmpty())
                    "Next free gap: ${state.freePeriodsToday.first().startTime}–${state.freePeriodsToday.first().endTime} (${state.freePeriodsToday.first().durationMinutes}m)"
                else "Tap any class for details, notes, or rescheduling",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = !showTomorrow, onClick = { showTomorrow = false }, label = { Text("Today") })
                        FilterChip(selected = showTomorrow, onClick = { showTomorrow = true }, label = { Text("Tmrw") })
                    }
                }
            )
        }

        if (displayedClasses.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.EventBusy,
                    title = if (showTomorrow) "No Classes Tomorrow" else "No Classes Today",
                    description = "Use this free day to revise notes, work on assignments, or plan upcoming exams!"
                )
            }
        } else {
            items(displayedClasses, key = { it.id }) { lecture ->
                LectureRowCard(
                    lecture = lecture,
                    now = state.nowDateTime,
                    holidayDates = holidayDates,
                    onClick = { onLectureClick(lecture) },
                    onQuickAttended = { onQuickMark(lecture, AttendanceStatus.ATTENDED) },
                    onQuickBunked = { onQuickMark(lecture, AttendanceStatus.BUNKED) }
                )
            }
        }

        // Upcoming Holiday / Exam / Assignments Strip
        if (nextHoliday != null || nextExam != null || pendingAssignments.isNotEmpty()) {
            item { SectionHeader("Upcoming Milestones") }
            nextHoliday?.let { hol ->
                item {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Celebration, contentDescription = null, tint = AttendIQColors.TealAccent)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(hol.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${CampusClock.formatDisplayDate(hol.date)} • ${hol.note}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            nextExam?.let { ex ->
                item {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("${ex.subjectCode} • ${ex.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${CampusClock.formatDisplayDate(ex.examDate)} • ${ex.room}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            items(pendingAssignments, key = { "asg_${it.id}" }) { asg ->
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FreeBreakfast, contentDescription = null, tint = AttendIQColors.AmberAccent)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Due: ${asg.title} (${asg.subjectCode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Deadline: ${CampusClock.formatDisplayDate(asg.dueDate)} • Priority: ${asg.priority}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color) {
    Column {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun LectureRowCard(
    lecture: LectureInstanceModel,
    now: java.time.LocalDateTime = CampusClock.nowDateTime(),
    holidayDates: Set<String> = emptySet(),
    onClick: () -> Unit,
    onQuickAttended: () -> Unit,
    onQuickBunked: () -> Unit
) {
    val lockInfo = remember(lecture, now, holidayDates) {
        AttendanceCalculationEngine.getLockInfo(lecture, now, holidayDates)
    }
    val unlocked = !lockInfo.isAttendanceLocked

    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize().clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(60.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(lecture.colorHex))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(lecture.subjectCode, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    Text("• ${lecture.lectureType.shortCode}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    if (lecture.batchGroup != null) {
                        Text("(${lecture.batchGroup})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (lecture.isExtraClass) {
                        Text("EXTRA", style = MaterialTheme.typography.labelSmall, color = AttendIQColors.TealAccent, fontWeight = FontWeight.Bold)
                    }
                }
                Text(lecture.subjectName, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                Text(
                    "${CampusClock.formatTimeRange(lecture.startTime, lecture.endTime)} • ${lecture.room}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AttendanceStatusChip(status = lecture.status)
                    if (lecture.status == AttendanceStatus.NOT_CONFIRMED && !unlocked) {
                        Text(
                            if (lecture.lifecycle == com.attendiq.core.model.LectureLifecycle.IN_PROGRESS)
                                "Unlocks in ${lockInfo.minutesUntilUnlock}m"
                            else "Locked",
                            style = MaterialTheme.typography.labelSmall,
                            color = AttendIQColors.WarningAmber,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            if (lecture.status == AttendanceStatus.NOT_CONFIRMED) {
                if (unlocked) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilledTonalIconButton(
                            onClick = onQuickAttended,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = AttendIQColors.SafeGreenContainer,
                                contentColor = AttendIQColors.SafeGreen
                            ),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Mark Attended", modifier = Modifier.size(20.dp))
                        }
                        FilledTonalIconButton(
                            onClick = onQuickBunked,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = AttendIQColors.DangerRedContainer,
                                contentColor = AttendIQColors.DangerRed
                            ),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Mark Bunked", modifier = Modifier.size(20.dp))
                        }
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Lock, contentDescription = "Attendance Locked", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
