package com.attendiq.app.feature.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.attendiq.app.AttendIQUiState
import com.attendiq.app.R
import com.attendiq.core.common.CampusClock
import java.time.Instant
import java.time.ZoneOffset
import com.attendiq.core.database.NotificationPreferenceEntity
import com.attendiq.core.designsystem.AttendIQColors
import com.attendiq.core.designsystem.SectionHeader
import com.attendiq.core.model.AttendancePolicyMode
import com.attendiq.core.model.HolidayType
import com.attendiq.core.model.StudentProfileModel

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    state: AttendIQUiState,
    onUpdateProfile: (StudentProfileModel) -> Unit,
    onUpdateNotificationPrefs: (NotificationPreferenceEntity) -> Unit,
    onSetThemeMode: (String) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetPolicyMode: (AttendancePolicyMode) -> Unit,
    onResolveAmbiguity: (String, Boolean, String) -> Unit,
    onAddAssignment: (code: String, title: String, desc: String, due: String, priority: String) -> Unit,
    onToggleAssignmentDone: (String, String) -> Unit,
    onAddExam: (code: String, title: String, type: String, date: String, start: String, room: String, note: String) -> Unit,
    onAddHoliday: (date: String, title: String, type: HolidayType, note: String) -> Unit,
    onAddTodo: (String) -> Unit,
    onToggleTodo: (String, Boolean) -> Unit,
    onExportCsv: () -> Unit,
    onExportIcs: () -> Unit,
    onBackupJson: () -> Unit,
    onRestoreJson: (String) -> Unit,
    onCloudSync: () -> Unit,
    onDeleteAllData: () -> Unit
) {
    val profile = state.profile
    var showEditProfile by remember { mutableStateOf(false) }
    var showEditElectives by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAssignmentDialog by remember { mutableStateOf(false) }
    var showExamDialog by remember { mutableStateOf(false) }
    var showHolidayDialog by remember { mutableStateOf(false) }
    var newTodo by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Profile & Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
        }

        // Student Profile Card with portrait branding
        item {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Image(
                            painter = painterResource(R.drawable.attendiq_logo),
                            contentDescription = "AttendIQ Logo",
                            modifier = Modifier.size(54.dp).clip(CircleShape)
                        )
                        Column {
                            Text(profile?.fullName ?: "Student", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                            if (!profile?.rollNumber.isNullOrBlank()) Text("Roll: ${profile?.rollNumber}", style = MaterialTheme.typography.bodySmall)
                            Text("${profile?.branchCode ?: "IT"} • Sem ${profile?.semesterNumber ?: 6} • Section ${profile?.sectionName ?: "A"} • Batch ${profile?.labBatch ?: "G1"}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Text("Teaching Period: ${profile?.sessionStartDate} → ${profile?.sessionEndDate} • Target ${profile?.targetPercentage?.toInt() ?: 75}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Electives Enrolled: ${profile?.selectedElectives?.size ?: 0}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showEditProfile = true }) { Text("Edit Profile / Dates") }
                        OutlinedButton(onClick = { showEditElectives = true }) { Text("Edit Electives") }
                        OutlinedButton(onClick = onCloudSync) {
                            Icon(Icons.Rounded.CloudOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync")
                        }
                    }
                }
            }
        }

        // Timetable Audit / Ambiguity Flags (Real DTU PDF discrepancies!)
        item {
            SectionHeader(
                "Timetable Audit (${state.ambiguities.count { !it.isResolved }} open)",
                subtitle = "Cross-PDF discrepancies flagged from official DTU V1 files"
            )
        }
        items(state.ambiguities, key = { it.id }) { flag ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (flag.isResolved) MaterialTheme.colorScheme.surface
                    else AttendIQColors.WarningAmberContainer.copy(alpha = 0.85f)
                )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (flag.isResolved) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (flag.isResolved) AttendIQColors.SafeGreen else AttendIQColors.WarningAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(flag.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), color = Color(0xFF1E293B))
                    }
                    Text(flag.description, style = MaterialTheme.typography.bodySmall, color = Color(0xFF334155))
                    Text("A: ${flag.sourceA}\nB: ${flag.sourceB}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF475569))
                    TextButton(onClick = { onResolveAmbiguity(flag.id, !flag.isResolved, "Verified by student") }) {
                        Text(if (flag.isResolved) "Reopen Flag" else "Mark Confirmed with Dept.")
                    }
                }
            }
        }

        // Academic Planner Quick Hub (Assignments, Exams, Todos, Holidays)
        item {
            SectionHeader("Academic Planner", subtitle = "Manage deadlines, exams, holidays & to-dos")
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showAssignmentDialog = true }) { Text("+ Assignment (${state.assignments.size})") }
                OutlinedButton(onClick = { showExamDialog = true }) { Text("+ Exam (${state.exams.size})") }
                OutlinedButton(onClick = { showHolidayDialog = true }) { Text("+ Holiday (${state.holidays.size})") }
            }
        }

        // Academic To-Do List
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Quick Academic To-Do", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = newTodo, onValueChange = { newTodo = it }, placeholder = { Text("e.g., Print IT302n lab manual") }, modifier = Modifier.weight(1f), singleLine = true)
                        IconButton(onClick = {
                            onAddTodo(newTodo)
                            newTodo = ""
                        }) { Icon(Icons.Rounded.Add, contentDescription = "Add Todo") }
                    }
                    state.todos.forEach { t ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = t.isDone, onCheckedChange = { onToggleTodo(t.id, it) })
                            Text(t.title, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        // Attendance Policy & Notification Settings
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Notifications & Policy", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    val np = state.notificationPref
                    SettingSwitch("Pre-lecture reminders (${np.preLectureMinutesBefore} min before)", np.preLectureEnabled) {
                        onUpdateNotificationPrefs(np.copy(preLectureEnabled = it))
                    }
                    SettingSwitch("Post-lecture confirmation prompts", np.postLectureEnabled) {
                        onUpdateNotificationPrefs(np.copy(postLectureEnabled = it))
                    }
                    SettingSwitch("Morning academic schedule summary", np.morningSummaryEnabled) {
                        onUpdateNotificationPrefs(np.copy(morningSummaryEnabled = it))
                    }
                    SettingSwitch("Low attendance warnings", np.lowAttendanceWarningEnabled) {
                        onUpdateNotificationPrefs(np.copy(lowAttendanceWarningEnabled = it))
                    }
                    Text("Attendance Calculation Policy", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AttendancePolicyMode.entries.forEach { mode ->
                            FilterChip(
                                selected = profile?.policyMode == mode,
                                onClick = { onSetPolicyMode(mode) },
                                label = { Text(if (mode == AttendancePolicyMode.COMBINED) "Combined" else "Separate T/P") }
                            )
                        }
                    }
                }
            }
        }

        // Theme & Appearance
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Appearance", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SYSTEM", "LIGHT", "DARK").forEach { mode ->
                            FilterChip(
                                selected = state.preferences.darkMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    SettingSwitch("Material You Dynamic Color (Android 12+)", state.preferences.dynamicColor) {
                        onSetDynamicColor(it)
                    }
                }
            }
        }

        // Export, Backup & Privacy
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Export, Backup & Privacy", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onExportCsv) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Export CSV")
                        }
                        OutlinedButton(onClick = onExportIcs) {
                            Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Export .ICS")
                        }
                        OutlinedButton(onClick = onBackupJson) {
                            Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Backup JSON")
                        }
                        OutlinedButton(onClick = { showRestoreDialog = true }) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Restore JSON")
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Disclaimer: AttendIQ is a personal, self-reported attendance companion and is not connected to official DTU ERP attendance servers.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete All Local Data & Reset")
                    }
                }
            }
        }
    }

    if (showEditProfile && profile != null) {
        var name by remember { mutableStateOf(profile.fullName) }
        var roll by remember { mutableStateOf(profile.rollNumber) }
        var batch by remember { mutableStateOf(profile.labBatch) }
        var target by remember { mutableStateOf(profile.targetPercentage.toInt().toString()) }
        var start by remember { mutableStateOf(profile.sessionStartDate) }
        var end by remember { mutableStateOf(profile.sessionEndDate) }
        var pickerTarget by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showEditProfile = false },
            title = { Text("Edit Profile (Keeps History)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true)
                    OutlinedTextField(value = roll, onValueChange = { roll = it }, label = { Text("Roll Number") }, singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("G1", "G2", "G3").forEach { b ->
                            FilterChip(selected = batch == b, onClick = { batch = b }, label = { Text(b) })
                        }
                    }
                    OutlinedTextField(value = target, onValueChange = { target = it.filter(Char::isDigit) }, label = { Text("Target %") }, singleLine = true)
                    OutlinedButton(onClick = { pickerTarget = "START" }, modifier = Modifier.fillMaxWidth()) { Text("Start: $start") }
                    OutlinedButton(onClick = { pickerTarget = "END" }, modifier = Modifier.fillMaxWidth()) { Text("Teaching End: $end") }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateProfile(
                        profile.copy(
                            fullName = name.trim().ifBlank { profile.fullName },
                            rollNumber = roll.trim(),
                            labBatch = batch,
                            targetPercentage = (target.toDoubleOrNull() ?: 75.0).coerceIn(50.0, 99.0),
                            sessionStartDate = start,
                            sessionEndDate = end
                        )
                    )
                    showEditProfile = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditProfile = false }) { Text("Cancel") } }
        )

        pickerTarget?.let { which ->
            val curIso = if (which == "START") start else end
            val initMillis = runCatching { CampusClock.parseDate(curIso).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() }.getOrNull()
            val dp = rememberDatePickerState(initialSelectedDateMillis = initMillis)
            DatePickerDialog(
                onDismissRequest = { pickerTarget = null },
                confirmButton = {
                    TextButton(onClick = {
                        dp.selectedDateMillis?.let { ms ->
                            val iso = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().format(CampusClock.DATE_FMT)
                            if (which == "START") start = iso else end = iso
                        }
                        pickerTarget = null
                    }) { Text("Confirm") }
                },
                dismissButton = { TextButton(onClick = { pickerTarget = null }) { Text("Cancel") } }
            ) { DatePicker(state = dp) }
        }
    }

    if (showEditElectives && profile != null) {
        val sec = state.dataset?.sections?.firstOrNull { it.key == profile.sectionKey }
        val chosen = remember(profile.selectedElectives) {
            mutableStateListOf<String>().apply { addAll(profile.selectedElectives) }
        }
        AlertDialog(
            onDismissRequest = { showEditElectives = false },
            title = { Text("Edit Electives (Keeps History)") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Unselect any slot to skip it. Historical marked attendance & notes are always preserved.", style = MaterialTheme.typography.bodySmall)
                    if (sec == null || sec.electiveSlots.isEmpty()) {
                        Text("No elective slots configured for this section.")
                    } else {
                        sec.electiveSlots.forEach { slot ->
                            Text(slot.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            val slotKeys = slot.options.map { it.key }.toSet()
                            val activeForSlot = chosen.firstOrNull { it in slotKeys }
                            FilterChip(
                                selected = activeForSlot == null,
                                onClick = { chosen.removeAll(slotKeys) },
                                label = { Text("No Subject / Not Enrolled") }
                            )
                            slot.options.forEach { opt ->
                                FilterChip(
                                    selected = activeForSlot == opt.key,
                                    onClick = {
                                        chosen.removeAll(slotKeys)
                                        chosen.add(opt.key)
                                    },
                                    label = { Text("${opt.subjectCode} [${opt.electiveGroup}]") }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateProfile(profile.copy(selectedElectives = chosen.toList()))
                    showEditElectives = false
                }) { Text("Save Electives") }
            },
            dismissButton = { TextButton(onClick = { showEditElectives = false }) { Text("Cancel") } }
        )
    }

    if (showRestoreDialog) {
        var jsonInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text("Restore Local JSON Backup") },
            text = { OutlinedTextField(value = jsonInput, onValueChange = { jsonInput = it }, label = { Text("Paste Backup JSON") }, minLines = 5) },
            confirmButton = {
                Button(onClick = {
                    onRestoreJson(jsonInput)
                    showRestoreDialog = false
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { showRestoreDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete all local data?") },
            text = { Text("This permanently deletes your profile, attendance history, and notes on this device.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteAllData()
                        showDeleteConfirm = false
                    }
                ) { Text("Delete Everything") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }

    if (showAssignmentDialog) {
        var code by remember { mutableStateOf(state.subjectRows.firstOrNull()?.subject?.code ?: "IT302n") }
        var title by remember { mutableStateOf("") }
        var due by remember { mutableStateOf(CampusClock.today().plusDays(7).format(CampusClock.DATE_FMT)) }
        AlertDialog(
            onDismissRequest = { showAssignmentDialog = false },
            title = { Text("Add Assignment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Subject Code") }, singleLine = true)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = due, onValueChange = { due = it }, label = { Text("Due Date (YYYY-MM-DD)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) onAddAssignment(code.trim(), title.trim(), "", due.trim(), "HIGH")
                    showAssignmentDialog = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAssignmentDialog = false }) { Text("Cancel") } }
        )
    }

    if (showExamDialog) {
        var code by remember { mutableStateOf(state.subjectRows.firstOrNull()?.subject?.code ?: "IT302n") }
        var title by remember { mutableStateOf("Mid-Sem Exam") }
        var date by remember { mutableStateOf(CampusClock.today().plusDays(30).format(CampusClock.DATE_FMT)) }
        var room by remember { mutableStateOf("TBA") }
        AlertDialog(
            onDismissRequest = { showExamDialog = false },
            title = { Text("Add Examination") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Subject Code") }, singleLine = true)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Exam Title") }, singleLine = true)
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                    OutlinedTextField(value = room, onValueChange = { room = it }, label = { Text("Room / Hall") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddExam(code.trim(), title.trim(), "MID_SEM", date.trim(), "10:00", room.trim(), "")
                    showExamDialog = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showExamDialog = false }) { Text("Cancel") } }
        )
    }

    if (showHolidayDialog) {
        var title by remember { mutableStateOf("") }
        var date by remember { mutableStateOf(CampusClock.today().plusDays(10).format(CampusClock.DATE_FMT)) }
        AlertDialog(
            onDismissRequest = { showHolidayDialog = false },
            title = { Text("Add Holiday / Academic Break") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Holiday Title") }, singleLine = true)
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) onAddHoliday(date.trim(), title.trim(), HolidayType.PUBLIC, "Added by student")
                    showHolidayDialog = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showHolidayDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
