package com.attendiq.app.feature.dashboard

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.attendiq.core.common.FreePeriodFinder
import com.attendiq.core.designsystem.AnimatedAttendanceRing
import com.attendiq.core.designsystem.AnimatedSegmentedControl
import com.attendiq.core.designsystem.AttendIQColors
import com.attendiq.core.designsystem.AttendanceStatusChip
import com.attendiq.core.designsystem.CleanCard
import com.attendiq.core.designsystem.EmptyStateCard
import com.attendiq.core.designsystem.HealthStatusBadge
import com.attendiq.core.designsystem.SectionHeader
import com.attendiq.core.designsystem.SemesterProgressStrip
import com.attendiq.core.designsystem.ShortcutCard
import com.attendiq.core.model.AttendanceStatus
import com.attendiq.core.model.DashboardCardId
import com.attendiq.core.model.HeatmapIntensity
import com.attendiq.core.model.LectureInstanceModel
import com.attendiq.core.model.LectureLifecycle
import androidx.compose.runtime.mutableStateOf
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    state: AttendIQUiState,
    onLectureClick: (LectureInstanceModel) -> Unit,
    onQuickMark: (LectureInstanceModel, AttendanceStatus) -> Unit,
    onOpenSubject: (String) -> Unit,
    onOpenNotes: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenBunkPlanner: () -> Unit = {},
    onOpenAi: () -> Unit = {},
    onOpenTools: (Int) -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenWrapped: () -> Unit = {},
    onUpdateHiddenCards: (Set<String>) -> Unit = {}
) {
    val profile = state.profile
    val hour = state.nowDateTime.hour
    val greeting = when {
        hour < 12 -> "Good morning"
        hour < 17 -> "Good afternoon"
        else -> "Good evening"
    }
    val today = state.nowDateTime.toLocalDate()
    val academicWeek = profile?.let { CampusClock.academicWeekNumber(it.sessionStartDate, today) } ?: 1
    val semesterProgress = remember(profile, today) {
        if (profile == null) 0f else runCatching {
            val s = CampusClock.parseDate(profile.sessionStartDate)
            val e = CampusClock.parseDate(profile.sessionEndDate)
            val total = ChronoUnit.DAYS.between(s, e).coerceAtLeast(1)
            val elapsed = ChronoUnit.DAYS.between(s, today).coerceIn(0, total)
            elapsed.toFloat() / total.toFloat()
        }.getOrDefault(0f)
    }

    val holidayDates = remember(state.holidays) { state.holidays.map { it.date }.toSet() }
    val nextHoliday = state.holidays.firstOrNull { !CampusClock.parseDate(it.date).isBefore(today) }
    val nextExam = state.exams.firstOrNull { !CampusClock.parseDate(it.examDate).isBefore(today) }
    var scheduleTab by remember { mutableIntStateOf(0) } // 0 = Today, 1 = Tomorrow
    var showCustomizeSheet by remember { mutableStateOf(false) }
    val hiddenCards = remember(state.preferences.hiddenDashboardCardsCsv) {
        state.preferences.hiddenDashboardCardsCsv.split(",").filter { it.isNotBlank() }.toSet()
    }
    fun isVisible(id: DashboardCardId): Boolean = id.essential || id.name !in hiddenCards
    val displayedClasses = if (scheduleTab == 0) state.todayClasses else state.tomorrowClasses

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Clean Greeting Header + Avatar + Streak
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(R.drawable.attendiq_logo),
                    contentDescription = "Profile",
                    modifier = Modifier.size(46.dp).clip(CircleShape)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "$greeting, ${profile?.fullName?.substringBefore(" ") ?: "Student"}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "${today.format(CampusClock.DISPLAY_DATE_FMT)} • ${profile?.branchCode ?: "IT"} ${profile?.semesterNumber ?: 6}${profile?.sectionName ?: "A"} (${profile?.labBatch ?: "G1"})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (state.attendanceStreak > 0) {
                    Surface(shape = RoundedCornerShape(999.dp), color = AttendIQColors.WarningAmberContainer) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = AttendIQColors.WarningAmber, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("${state.attendanceStreak}", style = MaterialTheme.typography.labelMedium, color = Color(0xFF92400E), fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
                IconButton(onClick = onOpenNotifications, modifier = Modifier.size(38.dp)) {
                    BadgedBox(badge = {
                        if (state.unreadNotificationCount > 0) {
                            Badge { Text(state.unreadNotificationCount.coerceAtMost(9).toString()) }
                        }
                    }) {
                        Icon(Icons.Rounded.Notifications, contentDescription = "Notifications")
                    }
                }
                IconButton(onClick = { showCustomizeSheet = true }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Tune, contentDescription = "Customize Dashboard")
                }
            }
        }

        // 2. Friendly Holiday Banner (only on DTU holidays)
        if (state.todayHolidayTitles.isNotEmpty()) {
            item {
                val names = state.todayHolidayTitles.joinToString(" & ")
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Celebration, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Happy $names! 🎉", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                            Text("No regular classes today.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        // 3. Compact Animated Attendance Overview Card
        item {
            val hasData = state.overallSummary.totalConducted > 0
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        AnimatedAttendanceRing(
                            percentage = state.overallSummary.percentage,
                            targetPercentage = profile?.targetPercentage ?: 75.0,
                            health = state.overallSummary.health,
                            size = 106.dp,
                            strokeWidth = 10.dp,
                            centerLabel = "Goal ${(profile?.targetPercentage ?: 75.0).toInt()}%",
                            hasData = hasData
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HealthStatusBadge(health = state.overallSummary.health)
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                MiniStat("Attended", state.overallSummary.totalAttended.toString(), AttendIQColors.SafeGreen)
                                MiniStat("Missed", state.overallSummary.totalMissed.toString(), AttendIQColors.DangerRed)
                                MiniStat("Pending", state.pendingLectures.size.toString(), AttendIQColors.WarningAmber)
                            }
                            if (hasData) {
                                state.overallPrediction?.let { pred ->
                                    Text(pred.insightMessage, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                }
                            } else {
                                Text(
                                    "Mark your first completed class to track progress.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    SemesterProgressStrip(
                        label = "Semester Week $academicWeek",
                        daysLeftText = "${state.remainingTeachingDays} teaching days left",
                        progress = semesterProgress
                    )
                }
            }
        }

        // 4. Next Upcoming Lecture Hero Card
        state.nextLecture?.let { next ->
            item {
                val mins = state.minutesToNextLecture
                val badge = when {
                    mins == null -> CampusClock.formatShortDate(next.date)
                    mins <= 0 -> "In progress"
                    mins < 60 -> "In ${mins}m"
                    mins < 24 * 60 -> "In ${mins / 60}h ${mins % 60}m"
                    else -> CampusClock.formatShortDate(next.date)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF1A237E), Color(0xFF3949AB), Color(0xFF4F46E5))))
                        .clickable { onLectureClick(next) }
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Surface(color = Color.White.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                                Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = Color(0xFF5EEAD4), modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(badge, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text("${CampusClock.formatShortDate(next.date)} • ${next.startTime}–${next.endTime}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFC7D2FE))
                        }
                        Text("${next.subjectCode}  •  ${next.subjectName}", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.MeetingRoom, contentDescription = null, tint = Color(0xFFE0E7FF), modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(next.room, style = MaterialTheme.typography.labelMedium, color = Color(0xFFE0E7FF))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = Color(0xFFE0E7FF), modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(next.facultyName.substringBefore("+").trim(), style = MaterialTheme.typography.labelMedium, color = Color(0xFFE0E7FF), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // 5. Bento Quick Actions Grid (2 clean rows of 3)
        if (isVisible(DashboardCardId.QUICK_ACTIONS)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ShortcutCard(
                            icon = Icons.Rounded.TrendingUp,
                            title = "Bunk Plan",
                            subtitle = "Can I skip?",
                            accent = Color(0xFF6366F1),
                            onClick = onOpenBunkPlanner,
                            modifier = Modifier.weight(1f)
                        )
                        ShortcutCard(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Bunkify AI",
                            subtitle = "Ask anything",
                            accent = Color(0xFF8B5CF6),
                            onClick = onOpenAi,
                            modifier = Modifier.weight(1f)
                        )
                        ShortcutCard(
                            icon = Icons.Rounded.EditNote,
                            title = "Notes",
                            subtitle = "${state.notes.size} saved",
                            accent = AttendIQColors.TealAccent,
                            onClick = onOpenNotes,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ShortcutCard(
                            icon = Icons.Rounded.School,
                            title = "Tools",
                            subtitle = "Exams & GPA",
                            accent = AttendIQColors.AmberAccent,
                            onClick = { onOpenTools(0) },
                            modifier = Modifier.weight(1f)
                        )
                        ShortcutCard(
                            icon = Icons.Rounded.Groups,
                            title = "Updates",
                            subtitle = "${state.classUpdates.size} live",
                            accent = Color(0xFF0EA5E9),
                            onClick = { onOpenTools(5) },
                            modifier = Modifier.weight(1f)
                        )
                        ShortcutCard(
                            icon = Icons.Rounded.Celebration,
                            title = "Wrapped",
                            subtitle = "Term recap",
                            accent = Color(0xFFEC4899),
                            onClick = onOpenWrapped,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 5b. Smart Heatmap Preview Strip
        if (isVisible(DashboardCardId.HEATMAP_PREVIEW)) {
            state.heatmapAnalytics?.let { hm ->
                val recentCells = hm.cells.takeLast(14)
                if (recentCells.isNotEmpty()) {
                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenAnalytics) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Attendance Heatmap", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text("Streak ${hm.currentStreakDays}d • View all →", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    recentCells.forEach { c ->
                                        val col = when (c.intensity) {
                                            HeatmapIntensity.FULL_ATTENDED -> AttendIQColors.SafeGreen
                                            HeatmapIntensity.PARTIAL -> AttendIQColors.SafeGreenLight
                                            HeatmapIntensity.MISSED -> AttendIQColors.DangerRed
                                            HeatmapIntensity.PENDING_ONLY -> AttendIQColors.WarningAmber
                                            HeatmapIntensity.HOLIDAY -> Color(0xFF94A3B8)
                                            HeatmapIntensity.NONE -> MaterialTheme.colorScheme.surfaceVariant
                                        }
                                        Box(modifier = Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(col))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5c. Free-Period Radar Card
        if (isVisible(DashboardCardId.FREE_PERIOD)) {
            state.freePeriodAnalysis?.let { fp ->
                if (fp.currentFreePeriod != null || fp.nextFreePeriod != null) {
                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenTools(3) }) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = AttendIQColors.TealAccent, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    val label = if (fp.currentFreePeriod != null) "Free period right now!"
                                    else "Next free period: ${fp.nextFreePeriod!!.startTime}–${fp.nextFreePeriod!!.endTime}"
                                    Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text("Total free time today: ${FreePeriodFinder.formatDuration(fp.totalFreeMinutes)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5d. Community Updates Preview
        if (isVisible(DashboardCardId.COMMUNITY_PREVIEW) && state.classUpdates.isNotEmpty()) {
            val latest = state.classUpdates.first()
            item {
                CleanCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenTools(5) }) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Groups, contentDescription = null, tint = Color(0xFF0EA5E9), modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Section update • ${latest.subjectCode}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(latest.message.ifBlank { latest.updateType }, style = MaterialTheme.typography.bodySmall, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // 6. Alerts (Pending & Low Attendance — compact, no clutter)
        if (state.pendingLectures.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AttendIQColors.WarningAmberContainer,
                    modifier = Modifier.fillMaxWidth().clickable { onLectureClick(state.pendingLectures.first()) }
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.HourglassEmpty, contentDescription = null, tint = AttendIQColors.WarningAmber, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            "${state.pendingLectures.size} lecture(s) awaiting confirmation — tap to mark",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF78350F)
                        )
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
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AttendIQColors.DangerRed, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "${row.subject.code} at ${String.format("%.1f%%", row.summary.percentage)} • Attend next ${row.prediction.classesNeededToReachTarget}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF7F1D1D)
                    )
                }
            }
        }

        // 7. Animated Today / Tomorrow Segmented Selector
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AnimatedSegmentedControl(
                    options = listOf("Today (${state.todayClasses.size})", "Tomorrow (${state.tomorrowClasses.size})"),
                    selectedIndex = scheduleTab,
                    onSelect = { scheduleTab = it },
                    modifier = Modifier.fillMaxWidth()
                )
                if (scheduleTab == 0 && state.freePeriodsToday.isNotEmpty()) {
                    Text(
                        "Next free period: ${state.freePeriodsToday.first().startTime} – ${state.freePeriodsToday.first().endTime}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AttendIQColors.TealAccent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }

        if (displayedClasses.isEmpty()) {
            item {
                AnimatedContent(targetState = scheduleTab, label = "emptyDay") { tab ->
                    EmptyStateCard(
                        icon = Icons.Rounded.EventBusy,
                        title = if (tab == 0) "No classes today" else "No classes tomorrow",
                        description = "Enjoy the free day or catch up on notes and assignments."
                    )
                }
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

        // 8. Compact Upcoming Milestone
        if (nextHoliday != null || nextExam != null) {
            item { SectionHeader("Coming Up") }
            nextHoliday?.let { hol ->
                item {
                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Celebration, contentDescription = null, tint = AttendIQColors.TealAccent)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(hol.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(CampusClock.formatDisplayDate(hol.date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            nextExam?.let { ex ->
                item {
                    CleanCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenTools(0) }) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("${ex.subjectCode} • ${ex.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${CampusClock.formatDisplayDate(ex.examDate)} • ${ex.room}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomizeSheet) {
        ModalBottomSheet(onDismissRequest = { showCustomizeSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Customize Dashboard", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text("Show or hide optional bento cards. Core attendance & class cards stay pinned.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DashboardCardId.entries.filter { !it.essential }.forEach { cardId ->
                    val shown = cardId.name !in hiddenCards
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(cardId.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Switch(checked = shown, onCheckedChange = { checked ->
                            val next = if (checked) hiddenCards - cardId.name else hiddenCards + cardId.name
                            onUpdateHiddenCards(next)
                        })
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
    now: LocalDateTime = CampusClock.nowDateTime(),
    holidayDates: Set<String> = emptySet(),
    onClick: () -> Unit,
    onQuickAttended: () -> Unit,
    onQuickBunked: () -> Unit
) {
    val lockInfo = remember(lecture, now, holidayDates) {
        AttendanceCalculationEngine.getLockInfo(lecture, now, holidayDates)
    }
    val unlocked = !lockInfo.isAttendanceLocked

    CleanCard(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(54.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(lecture.colorHex))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(lecture.subjectCode, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    Text("• ${lecture.lectureType.shortCode}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    if (lecture.batchGroup != null) {
                        Text(lecture.batchGroup!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            if (lecture.lifecycle == LectureLifecycle.IN_PROGRESS)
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
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Attended", modifier = Modifier.size(20.dp))
                        }
                        FilledTonalIconButton(
                            onClick = onQuickBunked,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = AttendIQColors.DangerRedContainer,
                                contentColor = AttendIQColors.DangerRed
                            ),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Bunked", modifier = Modifier.size(20.dp))
                        }
                    }
                } else {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(36.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }
    }
}
