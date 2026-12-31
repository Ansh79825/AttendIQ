package com.attendiq.app.feature.analytics

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.attendiq.app.AttendIQUiState
import com.attendiq.core.common.AttendanceCalculationEngine
import com.attendiq.core.common.CampusClock
import com.attendiq.core.common.HeatmapAnalyzer
import com.attendiq.core.designsystem.AttendIQColors
import com.attendiq.core.designsystem.AttendanceStatusChip
import com.attendiq.core.designsystem.CleanCard
import com.attendiq.core.designsystem.SectionHeader
import com.attendiq.core.designsystem.healthColor
import com.attendiq.core.model.AttendanceHealth
import com.attendiq.core.model.HeatmapDayCell
import com.attendiq.core.model.HeatmapIntensity
import java.time.YearMonth

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    state: AttendIQUiState,
    onOpenBunkPlanner: () -> Unit = {},
    onOpenWrapped: () -> Unit = {}
) {
    val target = state.profile?.targetPercentage ?: 75.0
    var simSubjectCode by remember { mutableStateOf<String?>(null) }
    var futureAttend by remember { mutableIntStateOf(4) }
    var futureMiss by remember { mutableIntStateOf(1) }

    var heatmapSubject by remember { mutableStateOf<String?>(null) }
    var heatmapMode by remember { mutableStateOf("MONTH") } // MONTH, SEMESTER
    var selectedCell by remember { mutableStateOf<HeatmapDayCell?>(null) }

    val baseSummary = remember(state.subjectRows, state.overallSummary, simSubjectCode) {
        if (simSubjectCode == null) state.overallSummary
        else state.subjectRows.firstOrNull { it.subject.code == simSubjectCode }?.summary ?: state.overallSummary
    }
    val simulatedPct = AttendanceCalculationEngine.simulateWhatIf(
        currentAttended = baseSummary.totalAttended,
        currentConducted = baseSummary.totalConducted,
        futureAttend = futureAttend,
        futureMiss = futureMiss
    )
    val simHealth = when {
        baseSummary.totalConducted + futureAttend + futureMiss == 0 -> AttendanceHealth.NO_DATA
        simulatedPct >= baseSummary.targetPercentage + 5 -> AttendanceHealth.SAFE
        simulatedPct >= baseSummary.targetPercentage -> AttendanceHealth.WARNING
        else -> AttendanceHealth.DANGER
    }

    val heatmap = remember(state.allInstances, state.holidays, state.profile, heatmapSubject, heatmapMode) {
        val today = state.nowDateTime.toLocalDate()
        val holMap = state.holidays.associate { it.date to it.title }
        val (sDate, eDate) = if (heatmapMode == "MONTH") {
            val ym = YearMonth.from(today)
            ym.atDay(1) to ym.atEndOfMonth()
        } else {
            val p = state.profile
            val start = runCatching { CampusClock.parseDate(p?.sessionStartDate ?: "") }.getOrDefault(today.minusDays(60))
            val end = maxOf(today, runCatching { CampusClock.parseDate(p?.sessionEndDate ?: "") }.getOrDefault(today))
            start to end
        }
        HeatmapAnalyzer.build(state.allInstances, holMap, sDate, eDate, heatmapSubject)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Analytics & Predictor", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                Text("GitHub-style heatmap, bunk planner & live attendance trends", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = onOpenBunkPlanner, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.TrendingUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bunk Planner", maxLines = 1)
                    }
                    FilledTonalButton(onClick = onOpenWrapped, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.Celebration, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Wrapped", maxLines = 1)
                    }
                }
            }
        }

        // Interactive GitHub-Style Attendance Contribution Heatmap
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        SectionHeader("Attendance Heatmap", subtitle = "Tap any date tile for lecture history")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = heatmapMode == "MONTH", onClick = { heatmapMode = "MONTH" }, label = { Text("This Month") })
                        FilterChip(selected = heatmapMode == "SEMESTER", onClick = { heatmapMode = "SEMESTER" }, label = { Text("Full Semester") })
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(selected = heatmapSubject == null, onClick = { heatmapSubject = null }, label = { Text("All") })
                        }
                        items(state.subjectRows) { row ->
                            FilterChip(selected = heatmapSubject == row.subject.code, onClick = { heatmapSubject = row.subject.code }, label = { Text(row.subject.code) })
                        }
                    }

                    // Tile grid
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        heatmap.cells.forEach { cell ->
                            val tileColor = when (cell.intensity) {
                                HeatmapIntensity.FULL_ATTENDED -> AttendIQColors.SafeGreen
                                HeatmapIntensity.PARTIAL -> AttendIQColors.SafeGreenLight
                                HeatmapIntensity.MISSED -> AttendIQColors.DangerRed
                                HeatmapIntensity.PENDING_ONLY -> AttendIQColors.WarningAmber
                                HeatmapIntensity.HOLIDAY -> Color(0xFF94A3B8)
                                HeatmapIntensity.NONE -> MaterialTheme.colorScheme.surfaceVariant
                            }
                            Box(
                                modifier = Modifier
                                    .size(if (heatmapMode == "MONTH") 28.dp else 18.dp)
                                    .clip(RoundedCornerShape(if (heatmapMode == "MONTH") 7.dp else 4.dp))
                                    .background(tileColor)
                                    .clickable { selectedCell = cell },
                                contentAlignment = Alignment.Center
                            ) {
                                if (heatmapMode == "MONTH") {
                                    Text(
                                        cell.date.takeLast(2).trimStart('0'),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (cell.intensity == HeatmapIntensity.NONE) MaterialTheme.colorScheme.onSurfaceVariant else Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Accessible legend
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LegendDot(AttendIQColors.SafeGreen, "Full")
                        LegendDot(AttendIQColors.SafeGreenLight, "Partial")
                        LegendDot(AttendIQColors.DangerRed, "Missed")
                        LegendDot(AttendIQColors.WarningAmber, "Pending")
                        LegendDot(Color(0xFF94A3B8), "Holiday")
                    }

                    // Streaks & best/worst week insights
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = AttendIQColors.WarningAmber, modifier = Modifier.size(16.dp))
                                Text("${heatmap.currentStreakDays}d", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                            }
                            Text("Streak", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${heatmap.longestStreakDays}d", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                            Text("Best Streak", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(heatmap.bestWeek?.let { String.format("%.0f%%", it.consistencyPct) } ?: "--", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = AttendIQColors.SafeGreen)
                            Text("Best Week", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(heatmap.worstWeek?.let { String.format("%.0f%%", it.consistencyPct) } ?: "--", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = AttendIQColors.DangerRed)
                            Text("Lowest Week", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Interactive What-If Bunk Simulator
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("What-If Bunk Simulator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = simSubjectCode == null, onClick = { simSubjectCode = null }, label = { Text("Overall") })
                        state.subjectRows.forEach { row ->
                            FilterChip(selected = simSubjectCode == row.subject.code, onClick = { simSubjectCode = row.subject.code }, label = { Text(row.subject.code) })
                        }
                    }
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("Predicted Attendance", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "${baseSummary.totalAttended + futureAttend}/${baseSummary.totalConducted + futureAttend + futureMiss} classes",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Text(
                                String.format("%.1f%%", simulatedPct),
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = healthColor(simHealth)
                            )
                        }
                    }
                    Text("Future classes I will attend: $futureAttend", style = MaterialTheme.typography.labelLarge)
                    Slider(value = futureAttend.toFloat(), onValueChange = { futureAttend = it.toInt() }, valueRange = 0f..25f)
                    Text("Future classes I might miss: $futureMiss", style = MaterialTheme.typography.labelLarge)
                    Slider(value = futureMiss.toFloat(), onValueChange = { futureMiss = it.toInt() }, valueRange = 0f..15f)
                }
            }
        }

        // Subject-Wise Bar Chart
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Subject-wise Attendance", subtitle = "Dashed line marks ${target.toInt()}% goal")
                    if (state.subjectRows.isEmpty()) {
                        Text("No enrolled subjects yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        val rows = state.subjectRows
                        val lineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                        val barColors = rows.map { healthColor(it.summary.health) }
                        Canvas(modifier = Modifier.fillMaxWidth().height(180.dp)) {
                            val targetY = size.height * (1f - (target.toFloat() / 100f))
                            drawLine(
                                color = lineColor,
                                start = Offset(0f, targetY),
                                end = Offset(size.width, targetY),
                                strokeWidth = 3f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                            )
                            val count = rows.size.coerceAtLeast(1)
                            val slotW = size.width / count
                            val barW = (slotW * 0.56f).coerceAtMost(48.dp.toPx())
                            rows.forEachIndexed { idx, r ->
                                val pct = r.summary.percentage.toFloat().coerceIn(0f, 100f)
                                val barH = size.height * (pct / 100f)
                                val left = idx * slotW + (slotW - barW) / 2f
                                drawRoundRect(
                                    color = barColors[idx],
                                    topLeft = Offset(left, size.height - barH),
                                    size = Size(barW, barH.coerceAtLeast(4f)),
                                    cornerRadius = CornerRadius(10f, 10f)
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            rows.forEach { r ->
                                Text(r.subject.shortName.take(6), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Monthly Trend Line Chart
        if (state.monthlyTrends.isNotEmpty()) {
            item {
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader("Monthly Trend", subtitle = "Attendance consistency across months")
                        val pts = state.monthlyTrends
                        val primary = MaterialTheme.colorScheme.primary
                        Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                            if (pts.size == 1) {
                                val y = size.height * (1f - pts.first().second.percentage.toFloat().coerceIn(0f, 100f) / 100f)
                                drawCircle(primary, radius = 10f, center = Offset(size.width / 2f, y))
                            } else {
                                val path = Path()
                                pts.forEachIndexed { idx, (_, s) ->
                                    val x = size.width * idx / (pts.size - 1).coerceAtLeast(1)
                                    val y = size.height * (1f - s.percentage.toFloat().coerceIn(0f, 100f) / 100f)
                                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                    drawCircle(primary, radius = 8f, center = Offset(x, y))
                                }
                                drawPath(path, color = primary, style = Stroke(width = 5f))
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            pts.forEach { (ym, s) ->
                                Text("${ym.month.name.take(3)} (${String.format("%.0f%%", s.percentage)})", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // Status Distribution
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Attendance Distribution")
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DistributionPill("Attended", state.overallSummary.totalAttended, AttendIQColors.SafeGreen)
                        DistributionPill("Bunked", state.overallSummary.bunked, AttendIQColors.DangerRed)
                        DistributionPill("Absent", state.overallSummary.absent, Color(0xFFEA580C))
                        DistributionPill("Cancelled", state.overallSummary.cancelled, AttendIQColors.NeutralGrey)
                    }
                }
            }
        }
    }

    // Selected Date Detail Sheet
    selectedCell?.let { cell ->
        ModalBottomSheet(onDismissRequest = { selectedCell = null }) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(CampusClock.formatDisplayDate(cell.date), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                if (cell.isHoliday) {
                    Text("Holiday: ${cell.holidayTitle}", style = MaterialTheme.typography.bodyMedium, color = AttendIQColors.TealAccent, fontWeight = FontWeight.Bold)
                }
                if (cell.lectures.isEmpty()) {
                    Text("No lectures scheduled on this date.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    cell.lectures.forEach { lec ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${lec.subjectCode} (${lec.lectureType.shortCode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${lec.startTime}–${lec.endTime} • ${lec.room}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            AttendanceStatusChip(lec.status)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DistributionPill(label: String, count: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(count.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
