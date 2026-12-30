package com.attendiq.app.feature.subjects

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.attendiq.app.AttendIQUiState
import com.attendiq.app.SubjectAnalyticsRow
import com.attendiq.app.feature.dashboard.LectureRowCard
import com.attendiq.core.designsystem.AnimatedAttendanceRing
import com.attendiq.core.designsystem.EmptyStateCard
import com.attendiq.core.designsystem.HealthStatusBadge
import com.attendiq.core.designsystem.SectionHeader
import com.attendiq.core.designsystem.healthColor
import com.attendiq.core.model.AttendanceStatus
import com.attendiq.core.model.LectureInstanceModel
import com.attendiq.core.model.LectureType

@Composable
fun SubjectsScreen(
    state: AttendIQUiState,
    onOpenSubject: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(state.subjectRows, query) {
        if (query.isBlank()) state.subjectRows
        else state.subjectRows.filter {
            it.subject.code.contains(query, ignoreCase = true) ||
                it.subject.name.contains(query, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("My Subjects", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
            Text("${state.subjectRows.size} enrolled courses • Tap any subject for full breakdown", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search subject code or name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
        }
        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    title = "No matching subjects",
                    description = "Complete onboarding or clear your search filter."
                )
            }
        } else {
            items(filtered, key = { it.subject.code }) { row ->
                SubjectCard(row = row, onClick = { onOpenSubject(row.subject.code) })
            }
        }
    }
}

@Composable
private fun SubjectCard(row: SubjectAnalyticsRow, onClick: () -> Unit) {
    val pct = row.summary.percentage
    val barColor = healthColor(row.summary.health)

    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.width(6.dp).height(40.dp).clip(RoundedCornerShape(999.dp)).background(Color(row.subject.colorHex)))
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(row.subject.code, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        if (row.subject.isElective) {
                            Text(row.subject.electiveGroup ?: "Elective", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Text(row.subject.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                Text(
                    if (row.summary.totalConducted == 0) "Not started" else String.format("%.1f%%", pct),
                    style = if (row.summary.totalConducted == 0) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = barColor
                )
            }
            LinearProgressIndicator(
                progress = { (pct / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp)),
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${row.summary.totalAttended}/${row.summary.totalConducted} attended • Target ${row.summary.targetPercentage.toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HealthStatusBadge(health = row.summary.health)
            }
            Text(row.prediction.insightMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectDetailScreen(
    row: SubjectAnalyticsRow,
    notesCount: Int,
    onBack: () -> Unit,
    onLectureClick: (LectureInstanceModel) -> Unit,
    onQuickMark: (LectureInstanceModel, AttendanceStatus) -> Unit,
    onSaveBaseline: (attended: Int, conducted: Int) -> Unit,
    onUpdateTarget: (Double) -> Unit,
    onOpenNotes: () -> Unit
) {
    var typeFilter by remember { mutableStateOf<LectureType?>(null) }
    var showBaselineDialog by remember { mutableStateOf(false) }
    var showTargetDialog by remember { mutableStateOf(false) }

    val filteredInstances = remember(row.instances, typeFilter) {
        if (typeFilter == null) row.instances else row.instances.filter { it.lectureType == typeFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Column(modifier = Modifier.weight(1f)) {
                    Text(row.subject.code, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    Text(row.subject.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AnimatedAttendanceRing(
                            percentage = row.summary.percentage,
                            targetPercentage = row.summary.targetPercentage,
                            health = row.summary.health,
                            size = 112.dp,
                            centerLabel = "Goal ${row.summary.targetPercentage.toInt()}%",
                            hasData = row.summary.totalConducted > 0
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            HealthStatusBadge(health = row.summary.health)
                            Text("Attended: ${row.summary.totalAttended} (base: ${row.summary.baselineAttended})", style = MaterialTheme.typography.bodySmall)
                            Text("Conducted: ${row.summary.totalConducted} (base: ${row.summary.baselineConducted})", style = MaterialTheme.typography.bodySmall)
                            Text("Bunked: ${row.summary.bunked} • Absent: ${row.summary.absent}", style = MaterialTheme.typography.bodySmall)
                            Text("Cancelled: ${row.summary.cancelled} • Pending: ${row.summary.pending}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)) {
                        Text(row.prediction.insightMessage, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { showBaselineDialog = true }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Edit, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Import Total")
                        }
                        OutlinedButton(onClick = { showTargetDialog = true }, modifier = Modifier.weight(1f)) {
                            Text("Target ${row.summary.targetPercentage.toInt()}%")
                        }
                        OutlinedButton(onClick = onOpenNotes) {
                            Text("Notes ($notesCount)")
                        }
                    }
                }
            }
        }

        // Theory / Tutorial / Practical breakdown
        item {
            SectionHeader("Type Breakdown")
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LectureType.entries.forEach { t ->
                    val s = row.byType[t]
                    Card(modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(t.label.substringBefore(" "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(if (s == null || s.totalConducted == 0) "--" else String.format("%.0f%%", s.percentage), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                            Text("${s?.totalAttended ?: 0}/${s?.totalConducted ?: 0}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        item {
            SectionHeader("Lecture History (${filteredInstances.size})")
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = typeFilter == null, onClick = { typeFilter = null }, label = { Text("All") })
                LectureType.entries.forEach { t ->
                    FilterChip(selected = typeFilter == t, onClick = { typeFilter = t }, label = { Text(t.label) })
                }
            }
        }

        items(filteredInstances.take(60), key = { it.id }) { lec ->
            LectureRowCard(
                lecture = lec,
                onClick = { onLectureClick(lec) },
                onQuickAttended = { onQuickMark(lec, AttendanceStatus.ATTENDED) },
                onQuickBunked = { onQuickMark(lec, AttendanceStatus.BUNKED) }
            )
        }
    }

    if (showBaselineDialog) {
        var attendedStr by remember { mutableStateOf(row.summary.baselineAttended.toString()) }
        var conductedStr by remember { mutableStateOf(row.summary.baselineConducted.toString()) }
        AlertDialog(
            onDismissRequest = { showBaselineDialog = false },
            title = { Text("Import Mid-Semester Attendance") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Add classes already conducted before you started using AttendIQ for ${row.subject.code}.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = attendedStr, onValueChange = { attendedStr = it.filter(Char::isDigit) }, label = { Text("Prior Attended Classes") }, singleLine = true)
                    OutlinedTextField(value = conductedStr, onValueChange = { conductedStr = it.filter(Char::isDigit) }, label = { Text("Prior Conducted Classes") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val a = attendedStr.toIntOrNull() ?: 0
                    val c = conductedStr.toIntOrNull() ?: a
                    onSaveBaseline(a, c)
                    showBaselineDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showBaselineDialog = false }) { Text("Cancel") } }
        )
    }

    if (showTargetDialog) {
        var target by remember { mutableDoubleStateOf(row.summary.targetPercentage) }
        AlertDialog(
            onDismissRequest = { showTargetDialog = false },
            title = { Text("Custom Target for ${row.subject.code}") },
            text = {
                Column {
                    Text("${target.toInt()}%", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Slider(value = target.toFloat(), onValueChange = { target = it.toInt().toDouble() }, valueRange = 55f..95f, steps = 39)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateTarget(target)
                    showTargetDialog = false
                }) { Text("Update") }
            },
            dismissButton = { TextButton(onClick = { showTargetDialog = false }) { Text("Cancel") } }
        )
    }
}
