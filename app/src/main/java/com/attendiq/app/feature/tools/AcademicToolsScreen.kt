package com.attendiq.app.feature.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.attendiq.app.AttendIQUiState
import com.attendiq.core.common.CampusClock
import com.attendiq.core.common.CgpaCalculatorEngine
import com.attendiq.core.common.FreePeriodFinder
import com.attendiq.core.common.FriendTimetableComparer
import com.attendiq.core.database.AssignmentEntity
import com.attendiq.core.database.AssignmentSubtaskEntity
import com.attendiq.core.database.CommunityClassUpdateEntity
import com.attendiq.core.database.ExamRevisionTaskEntity
import com.attendiq.core.database.ExaminationEntity
import com.attendiq.core.database.FriendTimetableEntity
import com.attendiq.core.database.SemesterGradeRecordEntity
import com.attendiq.core.designsystem.AttendIQColors
import com.attendiq.core.designsystem.CleanCard
import com.attendiq.core.designsystem.EmptyStateCard
import com.attendiq.core.designsystem.SectionHeader
import com.attendiq.core.model.ClassUpdateType
import com.attendiq.core.model.ConflictSeverity
import com.attendiq.core.model.SemesterGpaRecord
import com.attendiq.core.model.SubjectGradeInput
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AcademicToolsScreen(
    state: AttendIQUiState,
    initialTab: Int = 0,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    onAddExam: (code: String, title: String, type: String, date: String, start: String, room: String, note: String) -> Unit,
    onDeleteExam: (ExaminationEntity) -> Unit,
    onAddRevisionTask: (examId: String, title: String) -> Unit,
    onToggleRevisionTask: (String, Boolean) -> Unit,
    onAddAssignment: (code: String, title: String, desc: String, due: String, priority: String) -> Unit,
    onToggleAssignmentStatus: (String, String) -> Unit,
    onDeleteAssignment: (AssignmentEntity) -> Unit,
    onAddSubtask: (assignmentId: String, title: String) -> Unit,
    onToggleSubtask: (String, Boolean) -> Unit,
    onSaveGradeRecord: (label: String, credits: Double, sgpa: Double) -> Unit,
    onDeleteGradeRecord: (SemesterGradeRecordEntity) -> Unit,
    onSubmitClassUpdate: (code: String, date: String, type: String, message: String) -> Unit,
    onVoteClassUpdate: (CommunityClassUpdateEntity, Int) -> Unit,
    onWithdrawClassUpdate: (String) -> Unit,
    onAddFriendCode: (String) -> Unit,
    onRemoveFriend: (FriendTimetableEntity) -> Unit
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(initialTab) }
    val tabs = listOf("Exams", "CGPA", "Tasks", "Free Time", "Friends", "Community")

    var showExamDialog by remember { mutableStateOf(false) }
    var showAssignmentDialog by remember { mutableStateOf(false) }
    var showGpaDialog by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showFriendDialog by remember { mutableStateOf(false) }
    var addTaskForExamId by remember { mutableStateOf<String?>(null) }
    var addSubtaskForAsgId by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
            Column(modifier = Modifier.weight(1f)) {
                Text("Academic Tools", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                Text("Exams, CGPA, tasks, friends & section updates", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tabs.indices.toList()) { idx ->
                FilterChip(selected = tab == idx, onClick = { tab = idx }, label = { Text(tabs[idx], fontWeight = FontWeight.SemiBold) })
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Optional gentle conflict banner if genuine conflicts exist
            if (state.timetableConflicts.isNotEmpty() && tab == 3) {
                item {
                    SectionHeader("Scheduling Checks (${state.timetableConflicts.size})")
                }
                items(state.timetableConflicts.take(3), key = { it.id }) { c ->
                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                            Icon(
                                Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = if (c.severity == ConflictSeverity.ACTION_NEEDED) AttendIQColors.DangerRed else AttendIQColors.WarningAmber
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(c.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(c.message, style = MaterialTheme.typography.bodySmall)
                                Text(c.suggestedAction, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            when (tab) {
                // 0. EXAMS & REVISION
                0 -> {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            SectionHeader("Examinations (${state.exams.size})", subtitle = "Add real dates — Bunkify never invents official exams")
                            IconButton(onClick = { showExamDialog = true }) { Icon(Icons.Rounded.Add, contentDescription = "Add Exam", tint = MaterialTheme.colorScheme.primary) }
                        }
                    }
                    if (state.exams.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.School,
                                title = "No exams added yet",
                                description = "Tap + to add Mid-Sem, End-Sem, Practical, Viva, or Class Tests with revision checklists."
                            )
                        }
                    } else {
                        val today = state.nowDateTime.toLocalDate()
                        items(state.exams, key = { it.id }) { ex ->
                            val daysLeft = runCatching { ChronoUnit.DAYS.between(today, CampusClock.parseDate(ex.examDate)) }.getOrNull()
                            val tasks = state.revisionTasks.filter { it.examId == ex.id }
                            val doneCount = tasks.count { it.isDone }
                            val prog = if (tasks.isEmpty()) 0f else doneCount.toFloat() / tasks.size
                            CleanCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${ex.subjectCode} • ${ex.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                            Text("${CampusClock.formatDisplayDate(ex.examDate)} • ${ex.startTime} • ${ex.room}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                            Text(
                                                when {
                                                    daysLeft == null -> ex.examType
                                                    daysLeft < 0 -> "Done"
                                                    daysLeft == 0L -> "Today!"
                                                    else -> "${daysLeft}d left"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    if (ex.syllabusNote.isNotBlank()) {
                                        Text("Topics: ${ex.syllabusNote}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (tasks.isNotEmpty()) {
                                        LinearProgressIndicator(
                                            progress = { prog },
                                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
                                            color = AttendIQColors.SafeGreen
                                        )
                                        tasks.forEach { t ->
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Checkbox(checked = t.isDone, onCheckedChange = { onToggleRevisionTask(t.id, it) })
                                                Text(t.title, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        TextButton(onClick = { addTaskForExamId = ex.id }) { Text("+ Revision Task") }
                                        TextButton(onClick = { onDeleteExam(ex) }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                                    }
                                }
                            }
                        }
                    }
                }

                // 1. SGPA / CGPA CALCULATOR
                1 -> {
                    item {
                        val records = state.gradeRecords.map { SemesterGpaRecord(it.id, it.semesterLabel, it.totalCredits, it.sgpa, it.isCurrent) }
                        val cgpa = CgpaCalculatorEngine.calculateCgpa(records)
                        val completedCredits = records.sumOf { it.totalCredits }
                        var targetCgpaText by remember { mutableStateOf("8.5") }
                        var nextCreditsText by remember { mutableStateOf("22") }
                        val proj = CgpaCalculatorEngine.calculateTargetCgpa(
                            previousSemesters = records,
                            targetCgpa = targetCgpaText.toDoubleOrNull() ?: 8.5,
                            nextSemesterCredits = nextCreditsText.toDoubleOrNull() ?: 22.0
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CleanCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Cumulative CGPA", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(if (completedCredits == 0.0) "--" else String.format("%.2f", cgpa), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                                    Text("Total credits recorded: ${String.format("%.1f", completedCredits)} • Configurable 10-pt scale", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Verify grade rules against your official DTU ordinance.", style = MaterialTheme.typography.labelSmall, color = AttendIQColors.WarningAmber)
                                    Button(onClick = { showGpaDialog = true }, modifier = Modifier.fillMaxWidth()) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Add Semester Record")
                                    }
                                }
                            }

                            if (records.isNotEmpty()) {
                                CleanCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("SGPA Trend", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        val primary = MaterialTheme.colorScheme.primary
                                        Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
                                            val slotW = size.width / records.size.coerceAtLeast(1)
                                            val barW = (slotW * 0.55f).coerceAtMost(44.dp.toPx())
                                            records.forEachIndexed { i, r ->
                                                val h = (r.sgpa / 10.0).toFloat().coerceIn(0f, 1f) * size.height
                                                drawRoundRect(
                                                    color = primary,
                                                    topLeft = Offset(i * slotW + (slotW - barW) / 2f, size.height - h),
                                                    size = Size(barW, h.coerceAtLeast(6f)),
                                                    cornerRadius = CornerRadius(10f, 10f)
                                                )
                                            }
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                            records.forEach { Text("${it.semesterLabel}\n${String.format("%.2f", it.sgpa)}", style = MaterialTheme.typography.labelSmall) }
                                        }
                                    }
                                }
                            }

                            // Target CGPA Simulator
                            CleanCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Target CGPA Simulator", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(value = targetCgpaText, onValueChange = { targetCgpaText = it }, label = { Text("Target CGPA") }, modifier = Modifier.weight(1f), singleLine = true)
                                        OutlinedTextField(value = nextCreditsText, onValueChange = { nextCreditsText = it }, label = { Text("Next Credits") }, modifier = Modifier.weight(1f), singleLine = true)
                                    }
                                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth()) {
                                        Text(proj.message, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                                    }
                                }
                            }
                        }
                    }

                    // What-If Grade Calculator for enrolled subjects
                    item {
                        var grades by remember(state.subjectRows) {
                            mutableStateOf(state.subjectRows.associate { it.subject.code to "A" })
                        }
                        val inputs = state.subjectRows.map { r ->
                            SubjectGradeInput(r.subject.code, r.subject.code, r.subject.name, r.subject.credits, grades[r.subject.code] ?: "A")
                        }
                        val liveSgpa = CgpaCalculatorEngine.calculateSgpa(inputs)
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Current Term What-If SGPA", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(String.format("%.2f", liveSgpa), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = AttendIQColors.TealAccent)
                                }
                                state.subjectRows.forEach { row ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("${row.subject.code} (${row.subject.credits} cr)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(CgpaCalculatorEngine.DEFAULT_TEN_POINT_SCALE) { rule ->
                                                val sel = (grades[row.subject.code] ?: "A") == rule.grade
                                                FilterChip(selected = sel, onClick = { grades = grades + (row.subject.code to rule.grade) }, label = { Text(rule.grade) })
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    items(state.gradeRecords, key = { it.id }) { rec ->
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.semesterLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${rec.totalCredits} credits • SGPA ${String.format("%.2f", rec.sgpa)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onDeleteGradeRecord(rec) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }

                // 2. ASSIGNMENTS & SUBTASKS
                2 -> {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            SectionHeader("Assignments & Tasks (${state.assignments.count { it.status != "COMPLETED" }} open)")
                            IconButton(onClick = { showAssignmentDialog = true }) { Icon(Icons.Rounded.Add, contentDescription = "Add Assignment", tint = MaterialTheme.colorScheme.primary) }
                        }
                    }
                    if (state.assignments.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.CheckCircle,
                                title = "No assignments tracked yet",
                                description = "Tap + to add deadlines, priority levels & subtasks."
                            )
                        }
                    } else {
                        items(state.assignments, key = { it.id }) { asg ->
                            val isDone = asg.status == "COMPLETED"
                            val subs = state.assignmentSubtasks.filter { it.assignmentId == asg.id }
                            CleanCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = isDone,
                                            onCheckedChange = { onToggleAssignmentStatus(asg.id, if (it) "COMPLETED" else "PENDING") }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(asg.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("${asg.subjectCode} • Due ${asg.dueDate} • ${asg.priority}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        IconButton(onClick = { onDeleteAssignment(asg) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error) }
                                    }
                                    subs.forEach { st ->
                                        Row(modifier = Modifier.padding(start = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(checked = st.isDone, onCheckedChange = { onToggleSubtask(st.id, it) })
                                            Text(st.title, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    TextButton(onClick = { addSubtaskForAsgId = asg.id }) { Text("+ Add Subtask") }
                                }
                            }
                        }
                    }
                }

                // 3. FREE-PERIOD FINDER
                3 -> {
                    val fp = state.freePeriodAnalysis
                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = AttendIQColors.TealAccent)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Intelligent Free-Period Finder", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                }
                                if (fp == null || fp.firstClassStart == null) {
                                    Text("Today is completely open — no regular lectures scheduled!", style = MaterialTheme.typography.bodyMedium)
                                } else {
                                    Text("First class: ${CampusClock.formatDisplayTime(fp.firstClassStart!!)}  •  Last ends: ${CampusClock.formatDisplayTime(fp.lastClassEnd!!)}", style = MaterialTheme.typography.bodySmall)
                                    Text("Total free gap time today: ${FreePeriodFinder.formatDuration(fp.totalFreeMinutes)}", style = MaterialTheme.typography.titleSmall, color = AttendIQColors.TealAccent, fontWeight = FontWeight.Bold)
                                    fp.currentFreePeriod?.let { cur ->
                                        Surface(shape = RoundedCornerShape(12.dp), color = AttendIQColors.SafeGreenContainer, modifier = Modifier.fillMaxWidth()) {
                                            Text("You're FREE right now until ${CampusClock.formatDisplayTime(cur.endTime)}! Next room: ${cur.nextRoom ?: "—"}", style = MaterialTheme.typography.bodySmall, color = AttendIQColors.SafeGreen, fontWeight = FontWeight.Bold, modifier = Modifier.padding(10.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (fp != null && fp.allGaps.isNotEmpty()) {
                        items(fp.allGaps) { g ->
                            CleanCard(modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${CampusClock.formatDisplayTime(g.startTime)} – ${CampusClock.formatDisplayTime(g.endTime)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("After ${g.previousSubject ?: "—"} → Next ${g.nextSubject ?: "—"} (${g.nextRoom ?: "—"})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Surface(shape = RoundedCornerShape(999.dp), color = if (g.isLongGap) AttendIQColors.WarningAmberContainer else MaterialTheme.colorScheme.secondaryContainer) {
                                        Text(
                                            FreePeriodFinder.formatDuration(g.durationMinutes) + if (g.isLongGap) " • Long" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. FRIEND TIMETABLE COMPARISON
                4 -> {
                    item {
                        val profile = state.profile
                        val myCode = remember(profile, state.filteredSlots) {
                            if (profile == null || state.filteredSlots.isEmpty()) ""
                            else FriendTimetableComparer.encodeShareCode(
                                displayLabel = profile.fullName.substringBefore(" "),
                                branchSemSec = "${profile.branchCode} S${profile.semesterNumber} ${profile.sectionName}",
                                slots = state.filteredSlots
                            )
                        }
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Compare Timetables (Opt-In)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                }
                                Text("Your invite code shares ONLY class timings, subjects & rooms — never attendance, notes, or personal info.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Bunkify Timetable Code", myCode))
                                            onMessage("Copied your privacy-safe timetable code!")
                                        },
                                        enabled = myCode.isNotBlank(),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Copy My Code")
                                    }
                                    OutlinedButton(onClick = { showFriendDialog = true }, modifier = Modifier.weight(1f)) {
                                        Text("+ Add Friend")
                                    }
                                }
                            }
                        }
                    }

                    if (state.friendTimetables.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Groups,
                                title = "No friends added yet",
                                description = "Share your code on WhatsApp and paste a friend's Bunkify code to spot common free slots for group study!"
                            )
                        }
                    } else {
                        items(state.friendTimetables, key = { it.id }) { fr ->
                            val cmp = remember(fr, state.filteredSlots) {
                                FriendTimetableComparer.decodeShareCode(fr.shareCode).getOrNull()?.let { payload ->
                                    FriendTimetableComparer.compare(state.filteredSlots, payload)
                                }
                            }
                            CleanCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column {
                                            Text(fr.displayLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                            Text(fr.branchSemSec, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        TextButton(onClick = { onRemoveFriend(fr) }) { Text("Revoke", color = MaterialTheme.colorScheme.error) }
                                    }
                                    if (cmp != null) {
                                        Text("Common Free Slots (${cmp.commonFreePeriods.size})", style = MaterialTheme.typography.labelLarge, color = AttendIQColors.TealAccent, fontWeight = FontWeight.Bold)
                                        cmp.commonFreePeriods.take(5).forEach {
                                            Text("• ${CampusClock.dayName(it.dayOfWeek).take(3)} ${it.startTime}–${it.endTime} (${FreePeriodFinder.formatDuration(it.durationMinutes)})", style = MaterialTheme.typography.bodySmall)
                                        }
                                        if (cmp.commonLectures.isNotEmpty()) {
                                            Text("Common Lectures (${cmp.commonLectures.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                            cmp.commonLectures.take(5).forEach {
                                                Text("• ${CampusClock.dayName(it.dayOfWeek).take(3)} ${it.startTime} — ${it.label}", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. COMMUNITY CLASS UPDATES (Unverified, Voteable, NEVER alters attendance!)
                5 -> {
                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Section Updates • ${state.profile?.branchCode} S${state.profile?.semesterNumber} ${state.profile?.sectionName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                    Button(onClick = { showUpdateDialog = true }) { Text("+ Report") }
                                }
                                Text("Community reports stay unverified until confirmed and never change your personal attendance automatically.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (state.classUpdates.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Groups,
                                title = "No active section updates",
                                description = "Report cancelled classes, room shifts, extra lectures, or exam notices for your section."
                            )
                        }
                    } else {
                        items(state.classUpdates, key = { it.id }) { upd ->
                            val typeLabel = runCatching { ClassUpdateType.valueOf(upd.updateType).label }.getOrDefault(upd.updateType)
                            CleanCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("${upd.subjectCode} • $typeLabel", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                        Surface(shape = RoundedCornerShape(999.dp), color = if (upd.isVerifiedAdmin) AttendIQColors.SafeGreenContainer else AttendIQColors.WarningAmberContainer) {
                                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                                if (upd.isVerifiedAdmin) Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(12.dp), tint = AttendIQColors.SafeGreen)
                                                Text(if (upd.isVerifiedAdmin) "Verified" else "Unverified", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                    if (upd.message.isNotBlank()) Text(upd.message, style = MaterialTheme.typography.bodySmall)
                                    Text("${upd.eventDate} • Posted by ${upd.authorName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = upd.myVote == 1,
                                            onClick = { onVoteClassUpdate(upd, 1) },
                                            leadingIcon = { Icon(Icons.Rounded.ThumbUp, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                            label = { Text("Confirm (${upd.confirmVotes})") }
                                        )
                                        FilterChip(
                                            selected = upd.myVote == -1,
                                            onClick = { onVoteClassUpdate(upd, -1) },
                                            leadingIcon = { Icon(Icons.Rounded.ThumbDown, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                            label = { Text("Dispute (${upd.disputeVotes})") }
                                        )
                                        if (upd.isMine) {
                                            Spacer(modifier = Modifier.weight(1f))
                                            TextButton(onClick = { onWithdrawClassUpdate(upd.id) }) { Text("Withdraw", color = MaterialTheme.colorScheme.error) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialogs
    if (showExamDialog) {
        var code by remember { mutableStateOf(state.subjectRows.firstOrNull()?.subject?.code ?: "IT302n") }
        var title by remember { mutableStateOf("Mid-Semester Exam") }
        var examType by remember { mutableStateOf("MID_SEM") }
        var date by remember { mutableStateOf(CampusClock.today().plusDays(14).format(CampusClock.DATE_FMT)) }
        var room by remember { mutableStateOf("TBA") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showExamDialog = false },
            title = { Text("Add Examination") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Subject Code") }, singleLine = true)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("MID_SEM", "END_SEM", "PRACTICAL", "VIVA", "CLASS_TEST").forEach { ty ->
                            FilterChip(selected = examType == ty, onClick = { examType = ty }, label = { Text(ty.replace("_", " ")) })
                        }
                    }
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                    OutlinedTextField(value = room, onValueChange = { room = it }, label = { Text("Venue / Room") }, singleLine = true)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Important Topics") })
                }
            },
            confirmButton = { Button(onClick = { onAddExam(code.trim(), title.trim(), examType, date.trim(), "10:00", room.trim(), note.trim()); showExamDialog = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { showExamDialog = false }) { Text("Cancel") } }
        )
    }

    addTaskForExamId?.let { exId ->
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addTaskForExamId = null },
            title = { Text("Add Revision Task") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("e.g., Revise Unit 2 & solve 2025 PYQ") }, singleLine = true) },
            confirmButton = { Button(onClick = { onAddRevisionTask(exId, text); addTaskForExamId = null }) { Text("Add") } },
            dismissButton = { TextButton(onClick = { addTaskForExamId = null }) { Text("Cancel") } }
        )
    }

    if (showAssignmentDialog) {
        var code by remember { mutableStateOf(state.subjectRows.firstOrNull()?.subject?.code ?: "IT302n") }
        var title by remember { mutableStateOf("") }
        var due by remember { mutableStateOf(CampusClock.today().plusDays(7).format(CampusClock.DATE_FMT)) }
        var prio by remember { mutableStateOf("HIGH") }
        AlertDialog(
            onDismissRequest = { showAssignmentDialog = false },
            title = { Text("Add Assignment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Subject Code") }, singleLine = true)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = due, onValueChange = { due = it }, label = { Text("Due Date (YYYY-MM-DD)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("HIGH", "MEDIUM", "LOW").forEach { p ->
                            FilterChip(selected = prio == p, onClick = { prio = p }, label = { Text(p) })
                        }
                    }
                }
            },
            confirmButton = { Button(onClick = { if (title.isNotBlank()) onAddAssignment(code.trim(), title.trim(), "", due.trim(), prio); showAssignmentDialog = false }) { Text("Add") } },
            dismissButton = { TextButton(onClick = { showAssignmentDialog = false }) { Text("Cancel") } }
        )
    }

    addSubtaskForAsgId?.let { asgId ->
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addSubtaskForAsgId = null },
            title = { Text("Add Subtask") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Subtask description") }, singleLine = true) },
            confirmButton = { Button(onClick = { onAddSubtask(asgId, text); addSubtaskForAsgId = null }) { Text("Add") } },
            dismissButton = { TextButton(onClick = { addSubtaskForAsgId = null }) { Text("Cancel") } }
        )
    }

    if (showGpaDialog) {
        var label by remember { mutableStateOf("Sem ${state.gradeRecords.size + 1}") }
        var credits by remember { mutableStateOf("22") }
        var sgpa by remember { mutableStateOf("8.4") }
        AlertDialog(
            onDismissRequest = { showGpaDialog = false },
            title = { Text("Add Semester GPA") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Semester Label") }, singleLine = true)
                    OutlinedTextField(value = credits, onValueChange = { credits = it }, label = { Text("Total Credits") }, singleLine = true)
                    OutlinedTextField(value = sgpa, onValueChange = { sgpa = it }, label = { Text("SGPA (0–10)") }, singleLine = true)
                }
            },
            confirmButton = { Button(onClick = { onSaveGradeRecord(label, credits.toDoubleOrNull() ?: 22.0, sgpa.toDoubleOrNull() ?: 0.0); showGpaDialog = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { showGpaDialog = false }) { Text("Cancel") } }
        )
    }

    if (showUpdateDialog) {
        var code by remember { mutableStateOf(state.subjectRows.firstOrNull()?.subject?.code ?: "IT302n") }
        var date by remember { mutableStateOf(CampusClock.today().format(CampusClock.DATE_FMT)) }
        var type by remember { mutableStateOf(ClassUpdateType.CANCELLED) }
        var msg by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showUpdateDialog = false },
            title = { Text("Report Section Update") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Subject Code") }, singleLine = true)
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ClassUpdateType.entries.forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    OutlinedTextField(value = msg, onValueChange = { msg = it }, label = { Text("Details (e.g., Shifted to AB3-204)") })
                }
            },
            confirmButton = { Button(onClick = { onSubmitClassUpdate(code.trim(), date.trim(), type.name, msg); showUpdateDialog = false }) { Text("Post") } },
            dismissButton = { TextButton(onClick = { showUpdateDialog = false }) { Text("Cancel") } }
        )
    }

    if (showFriendDialog) {
        var codeInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showFriendDialog = false },
            title = { Text("Paste Friend's Timetable Code") },
            text = { OutlinedTextField(value = codeInput, onValueChange = { codeInput = it }, label = { Text("BKFY1:...") }, minLines = 3) },
            confirmButton = { Button(onClick = { onAddFriendCode(codeInput); showFriendDialog = false }) { Text("Compare") } },
            dismissButton = { TextButton(onClick = { showFriendDialog = false }) { Text("Cancel") } }
        )
    }
}
