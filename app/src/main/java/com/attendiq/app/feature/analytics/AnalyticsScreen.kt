package com.attendiq.app.feature.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.attendiq.core.designsystem.AttendIQColors
import com.attendiq.core.designsystem.SectionHeader
import com.attendiq.core.designsystem.healthColor
import com.attendiq.core.model.AttendanceHealth
import com.attendiq.core.model.AttendanceStatus

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyticsScreen(state: AttendIQUiState) {
    val target = state.profile?.targetPercentage ?: 75.0
    var simSubjectCode by remember { mutableStateOf<String?>(null) } // null = overall
    var futureAttend by remember { mutableIntStateOf(4) }
    var futureMiss by remember { mutableIntStateOf(1) }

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

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Analytics & Predictor", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
            Text("Visual trends, subject comparison & interactive bunk simulator", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Interactive What-If Bunk Simulator
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
                                Text("Projected Attendance", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Subject-wise Attendance", subtitle = "Dashed line marks ${target.toInt()}% goal")
                    if (state.subjectRows.isEmpty()) {
                        Text("No enrolled subjects yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        val rows = state.subjectRows
                        val lineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                        val barColors = rows.map { healthColor(it.summary.health) }
                        Canvas(modifier = Modifier.fillMaxWidth().height(190.dp)) {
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
                Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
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

        // Recent Attendance Heatmap
        item {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Attendance Heatmap (Recent 28 Lectures)", subtitle = "Green = Attended • Red = Missed • Grey = Cancelled/Pending")
                    val recent = state.allInstances.filter { it.status != AttendanceStatus.NOT_CONFIRMED }.takeLast(28)
                    if (recent.isEmpty()) {
                        Text("Mark a few classes to light up your consistency heatmap!", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            recent.forEach { item ->
                                val c = when (item.status) {
                                    AttendanceStatus.ATTENDED -> AttendIQColors.SafeGreen
                                    AttendanceStatus.BUNKED, AttendanceStatus.ABSENT -> AttendIQColors.DangerRed
                                    else -> AttendIQColors.NeutralGrey
                                }
                                Box(modifier = Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).background(c))
                            }
                        }
                    }
                }
            }
        }

        // Status Distribution & Key Metrics
        item {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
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
}

@Composable
private fun DistributionPill(label: String, count: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(count.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
