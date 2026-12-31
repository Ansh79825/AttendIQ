package com.attendiq.app.feature.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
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
import com.attendiq.core.database.NotificationPreferenceEntity
import com.attendiq.core.designsystem.AttendIQColors
import com.attendiq.core.designsystem.CleanCard
import com.attendiq.core.designsystem.SemesterProgressStrip
import com.attendiq.core.designsystem.SettingsGroupCard
import com.attendiq.core.designsystem.SettingsRow
import com.attendiq.core.model.AttendancePolicyMode
import com.attendiq.core.model.HolidayType
import com.attendiq.core.model.StudentProfileModel
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    state: AttendIQUiState,
    onUpdateProfile: (StudentProfileModel) -> Unit,
    onUpdateNotificationPrefs: (NotificationPreferenceEntity) -> Unit,
    onSetThemeMode: (String) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetAccentPalette: (String) -> Unit = {},
    onSetReducedMotion: (Boolean) -> Unit = {},
    onSetBiometricLock: (Boolean) -> Unit = {},
    onSetQuietHours: (Boolean, String, String) -> Unit = { _, _, _ -> },
    onSwitchProfile: (String) -> Unit = {},
    onStartNewSemester: (String, Int, String, String, String, String, String) -> Unit = { _, _, _, _, _, _, _ -> },
    onSyncDeviceCalendar: () -> Unit = {},
    onClearDeviceCalendar: () -> Unit = {},
    onOpenTools: (Int) -> Unit = {},
    onOpenBunkPlanner: () -> Unit = {},
    onOpenAi: () -> Unit = {},
    onOpenWrapped: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onSetPolicyMode: (AttendancePolicyMode) -> Unit,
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
    val today = state.nowDateTime.toLocalDate()
    val semesterProgress = remember(profile, today) {
        if (profile == null) 0f else runCatching {
            val s = CampusClock.parseDate(profile.sessionStartDate)
            val e = CampusClock.parseDate(profile.sessionEndDate)
            val total = ChronoUnit.DAYS.between(s, e).coerceAtLeast(1)
            val elapsed = ChronoUnit.DAYS.between(s, today).coerceIn(0, total)
            elapsed.toFloat() / total.toFloat()
        }.getOrDefault(0f)
    }

    var showEditProfile by remember { mutableStateOf(false) }
    var showEditElectives by remember { mutableStateOf(false) }
    var showTargetDialog by remember { mutableStateOf(false) }
    var showNotifDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showPlannerDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAssignmentDialog by remember { mutableStateOf(false) }
    var showExamDialog by remember { mutableStateOf(false) }
    var showHolidayDialog by remember { mutableStateOf(false) }
    var showProfilesDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text("Profile", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
        }

        // Clean Hero Profile Card
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Image(
                            painter = painterResource(R.drawable.attendiq_logo),
                            contentDescription = "Profile Picture",
                            modifier = Modifier.size(64.dp).clip(CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(profile?.fullName ?: "Student", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                            if (!profile?.rollNumber.isNullOrBlank()) {
                                Text(profile!!.rollNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                "${profile?.branchCode ?: "IT"} • Sem ${profile?.semesterNumber ?: 6} • Sec ${profile?.sectionName ?: "A"} • ${profile?.labBatch ?: "G1"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    SemesterProgressStrip(
                        label = "${profile?.sessionStartDate ?: "2027-01-01"} → ${profile?.sessionEndDate ?: "2027-04-22"}",
                        daysLeftText = "${state.remainingTeachingDays} days left",
                        progress = semesterProgress
                    )
                }
            }
        }

        // Smart Companion Shortcuts Group
        item {
            SettingsGroupCard("Smart Companion") {
                SettingsRow(
                    icon = Icons.Rounded.TrendingUp,
                    title = "Smart Bunk Planner",
                    subtitle = "Tomorrow, Monday, date-range & end-of-sem forecast",
                    onClick = onOpenBunkPlanner
                )
                SettingsRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Bunkify AI Assistant",
                    subtitle = "Instant local attendance, timetable & revision help",
                    iconTint = Color(0xFF8B5CF6),
                    onClick = onOpenAi
                )
                SettingsRow(
                    icon = Icons.Rounded.School,
                    title = "Academic Tools Hub",
                    subtitle = "Exams, CGPA, Tasks, Free Time, Friends & Updates",
                    iconTint = AttendIQColors.TealAccent,
                    onClick = { onOpenTools(0) }
                )
                SettingsRow(
                    icon = Icons.Rounded.Celebration,
                    title = "Semester Wrapped",
                    subtitle = "Shareable story cards from your real attendance",
                    iconTint = Color(0xFFEC4899),
                    onClick = onOpenWrapped
                )
                SettingsRow(
                    icon = Icons.Rounded.Notifications,
                    title = "Notification Center",
                    subtitle = "${state.unreadNotificationCount} unread notifications",
                    iconTint = AttendIQColors.AmberAccent,
                    showDivider = false,
                    onClick = onOpenNotifications
                )
            }
        }

        // Academic Settings Group
        item {
            SettingsGroupCard("Academic") {
                SettingsRow(
                    icon = Icons.Rounded.Edit,
                    title = "Edit Profile",
                    subtitle = "Name, roll number, batch & teaching dates",
                    onClick = { showEditProfile = true }
                )
                SettingsRow(
                    icon = Icons.Rounded.Layers,
                    title = "Semester Archive & Profiles",
                    subtitle = "${state.allProfiles.size} profile(s) saved without mixing records",
                    iconTint = Color(0xFF0EA5E9),
                    onClick = { showProfilesDialog = true }
                )
                SettingsRow(
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    title = "Edit Electives",
                    subtitle = "${profile?.selectedElectives?.size ?: 0} elective(s) selected",
                    iconTint = AttendIQColors.TealAccent,
                    onClick = { showEditElectives = true }
                )
                SettingsRow(
                    icon = Icons.Rounded.TrackChanges,
                    title = "Attendance Target",
                    subtitle = "Default ${profile?.targetPercentage?.toInt() ?: 75}% • ${if (profile?.policyMode == AttendancePolicyMode.COMBINED) "Combined" else "Separate T/P"}",
                    iconTint = Color(0xFF6366F1),
                    onClick = { showTargetDialog = true }
                )
                SettingsRow(
                    icon = Icons.Rounded.Checklist,
                    title = "Academic Planner",
                    subtitle = "${state.assignments.size} assignments • ${state.exams.size} exams • ${state.todos.count { !it.isDone }} to-dos",
                    iconTint = AttendIQColors.AmberAccent,
                    showDivider = false,
                    onClick = { showPlannerDialog = true }
                )
            }
        }

        // Preferences Group
        item {
            SettingsGroupCard("Preferences & Privacy") {
                SettingsRow(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Notification Settings",
                    subtitle = if (state.notificationPref.preLectureEnabled) "${state.notificationPref.preLectureMinutesBefore} min before class" else "Paused",
                    onClick = { showNotifDialog = true }
                )
                SettingsRow(
                    icon = Icons.Rounded.Palette,
                    title = "Appearance & Theme",
                    subtitle = "${state.preferences.darkMode.lowercase().replaceFirstChar { it.uppercase() }} • ${state.preferences.accentPalette.lowercase().replaceFirstChar { it.uppercase() }}",
                    iconTint = Color(0xFF8B5CF6),
                    onClick = { showThemeDialog = true }
                )
                SettingsRow(
                    icon = Icons.Rounded.Fingerprint,
                    title = "Biometric App Lock",
                    subtitle = if (state.preferences.biometricLockEnabled) "Enabled (fingerprint / device PIN)" else "Optional privacy lock disabled",
                    iconTint = AttendIQColors.TealAccent,
                    showDivider = false,
                    trailing = {
                        Switch(
                            checked = state.preferences.biometricLockEnabled,
                            onCheckedChange = onSetBiometricLock
                        )
                    }
                )
            }
        }

        // Data Backup & Sync Group
        item {
            SettingsGroupCard("Calendar, Backup & Sync") {
                SettingsRow(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "Sync to Device / Google Calendar",
                    subtitle = "Adds [Bunkify] lectures, holidays & exams safely",
                    iconTint = AttendIQColors.AmberAccent,
                    onClick = onSyncDeviceCalendar
                )
                SettingsRow(
                    icon = Icons.Rounded.DeleteForever,
                    title = "Remove Bunkify Calendar Events",
                    subtitle = "Leaves all unrelated personal events untouched",
                    iconTint = AttendIQColors.NeutralGrey,
                    onClick = onClearDeviceCalendar
                )
                SettingsRow(
                    icon = Icons.Rounded.CloudSync,
                    title = "Cloud Sync Status",
                    subtitle = "Offline-first private storage",
                    iconTint = AttendIQColors.TealAccent,
                    onClick = onCloudSync
                )
                SettingsRow(
                    icon = Icons.Rounded.Download,
                    title = "Export Attendance CSV",
                    subtitle = "Spreadsheet-ready summary",
                    onClick = onExportCsv
                )
                SettingsRow(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "Export Calendar (.ICS)",
                    subtitle = "Import into Google or system calendar",
                    onClick = onExportIcs
                )
                SettingsRow(
                    icon = Icons.Rounded.Backup,
                    title = "Create Local Backup (JSON)",
                    onClick = onBackupJson
                )
                SettingsRow(
                    icon = Icons.Rounded.Restore,
                    title = "Restore from Backup",
                    showDivider = false,
                    onClick = { showRestoreDialog = true }
                )
            }
        }

        // About Group
        item {
            SettingsGroupCard("About Application") {
                SettingsRow(
                    icon = Icons.Rounded.Info,
                    title = "Bunkify",
                    subtitle = "Version 5.0.0 • Bunk Smart. Stay on Track.",
                    onClick = { showAboutDialog = true }
                )
                SettingsRow(
                    icon = Icons.Rounded.DeleteForever,
                    title = "Reset & Delete Local Data",
                    subtitle = "Clears profile, attendance & notes on device",
                    iconTint = MaterialTheme.colorScheme.error,
                    showDivider = false,
                    onClick = { showDeleteConfirm = true }
                )
            }
        }
    }

    // ---- Dialogs ----
    if (showEditProfile && profile != null) {
        var name by remember { mutableStateOf(profile.fullName) }
        var roll by remember { mutableStateOf(profile.rollNumber) }
        var batch by remember { mutableStateOf(profile.labBatch) }
        var start by remember { mutableStateOf(profile.sessionStartDate) }
        var end by remember { mutableStateOf(profile.sessionEndDate) }
        var pickerTarget by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showEditProfile = false },
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true)
                    OutlinedTextField(value = roll, onValueChange = { roll = it }, label = { Text("Roll Number") }, singleLine = true)
                    Text("Lab Batch", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("G1", "G2", "G3").forEach { b ->
                            FilterChip(selected = batch == b, onClick = { batch = b }, label = { Text(b) })
                        }
                    }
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
            title = { Text("Edit Electives") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (sec == null || sec.electiveSlots.isEmpty()) {
                        Text("No elective slots apply to this section.")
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
                                    onClick = { chosen.removeAll(slotKeys); chosen.add(opt.key) },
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
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditElectives = false }) { Text("Cancel") } }
        )
    }

    if (showTargetDialog && profile != null) {
        var target by remember { mutableDoubleStateOf(profile.targetPercentage) }
        var policy by remember { mutableStateOf(profile.policyMode) }
        AlertDialog(
            onDismissRequest = { showTargetDialog = false },
            title = { Text("Attendance Target") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${target.toInt()}%", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                    Slider(value = target.toFloat(), onValueChange = { target = it.toInt().toDouble() }, valueRange = 60f..95f, steps = 34)
                    Text("Calculation Policy", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AttendancePolicyMode.entries.forEach { mode ->
                            FilterChip(
                                selected = policy == mode,
                                onClick = { policy = mode },
                                label = { Text(if (mode == AttendancePolicyMode.COMBINED) "Combined" else "Separate T/P") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateProfile(profile.copy(targetPercentage = target, policyMode = policy))
                    showTargetDialog = false
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showTargetDialog = false }) { Text("Cancel") } }
        )
    }

    if (showNotifDialog) {
        var np by remember { mutableStateOf(state.notificationPref) }
        AlertDialog(
            onDismissRequest = { showNotifDialog = false },
            title = { Text("Notification Settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SwitchRow("Pre-lecture reminders (${np.preLectureMinutesBefore}m)", np.preLectureEnabled) { np = np.copy(preLectureEnabled = it) }
                    SwitchRow("Post-lecture prompts", np.postLectureEnabled) { np = np.copy(postLectureEnabled = it) }
                    SwitchRow("Morning schedule summary", np.morningSummaryEnabled) { np = np.copy(morningSummaryEnabled = it) }
                    SwitchRow("Low attendance warnings", np.lowAttendanceWarningEnabled) { np = np.copy(lowAttendanceWarningEnabled = it) }
                }
            },
            confirmButton = {
                Button(onClick = { onUpdateNotificationPrefs(np); showNotifDialog = false }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showNotifDialog = false }) { Text("Cancel") } }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Appearance & Theme") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Theme Mode", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SYSTEM", "LIGHT", "DARK", "AMOLED").forEach { mode ->
                            FilterChip(
                                selected = state.preferences.darkMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(if (mode == "AMOLED") "AMOLED" else mode.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    Text("Accent Color", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AttendIQColors.AccentPalettes.forEach { pal ->
                            FilterChip(
                                selected = state.preferences.accentPalette == pal.key,
                                onClick = { onSetAccentPalette(pal.key) },
                                label = { Text(pal.label) }
                            )
                        }
                    }
                    SwitchRow("Dynamic wallpaper colors", state.preferences.dynamicColor) { onSetDynamicColor(it) }
                    SwitchRow("Reduced motion (accessibility)", state.preferences.reducedMotion) { onSetReducedMotion(it) }
                }
            },
            confirmButton = { TextButton(onClick = { showThemeDialog = false }) { Text("Done") } }
        )
    }

    if (showProfilesDialog && profile != null) {
        var newSession by remember { mutableStateOf("Odd Semester 2027-28") }
        var newSem by remember { mutableStateOf(((profile.semesterNumber + 1).coerceAtMost(8)).toString()) }
        var newSec by remember { mutableStateOf(profile.sectionName) }
        var newBatch by remember { mutableStateOf(profile.labBatch) }
        AlertDialog(
            onDismissRequest = { showProfilesDialog = false },
            title = { Text("Semester Archive & Profiles") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Switch between saved profiles or archive the current semester and start fresh.", style = MaterialTheme.typography.bodySmall)
                    state.allProfiles.forEach { p ->
                        OutlinedButton(
                            onClick = { onSwitchProfile(p.id); showProfilesDialog = false },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${if (p.isActive) "✓ " else ""}${p.sessionName} • ${p.branchCode} S${p.semesterNumber}${p.sectionName}")
                        }
                    }
                    Text("Start New Semester (Archives Current)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = newSession, onValueChange = { newSession = it }, label = { Text("Session Name") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = newSem, onValueChange = { newSem = it.filter(Char::isDigit) }, label = { Text("Sem") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = newSec, onValueChange = { newSec = it }, label = { Text("Sec") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = newBatch, onValueChange = { newBatch = it }, label = { Text("Batch") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onStartNewSemester(
                        profile.branchCode,
                        newSem.toIntOrNull() ?: profile.semesterNumber,
                        newSec.ifBlank { "A" },
                        newBatch.ifBlank { "G1" },
                        "2027-08-01",
                        "2027-11-30",
                        newSession.ifBlank { "New Semester" }
                    )
                    showProfilesDialog = false
                }) { Text("Archive & Start") }
            },
            dismissButton = { TextButton(onClick = { showProfilesDialog = false }) { Text("Close") } }
        )
    }

    if (showPlannerDialog) {
        var newTodo by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPlannerDialog = false },
            title = { Text("Academic Planner") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showPlannerDialog = false; showAssignmentDialog = true }) { Text("+ Assignment") }
                        OutlinedButton(onClick = { showPlannerDialog = false; showExamDialog = true }) { Text("+ Exam") }
                        OutlinedButton(onClick = { showPlannerDialog = false; showHolidayDialog = true }) { Text("+ Holiday") }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = newTodo, onValueChange = { newTodo = it }, placeholder = { Text("New to-do item") }, modifier = Modifier.weight(1f), singleLine = true)
                        IconButton(onClick = { onAddTodo(newTodo); newTodo = "" }) { Icon(Icons.Rounded.Add, contentDescription = "Add") }
                    }
                    state.todos.forEach { t ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = t.isDone, onCheckedChange = { onToggleTodo(t.id, it) })
                            Text(t.title, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPlannerDialog = false }) { Text("Close") } }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("About Bunkify") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Version 5.0.0 — Bunk Smart. Stay on Track.", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("A youthful, offline-first attendance tracker, Bunk Simulator, and community notes companion designed for college students.", style = MaterialTheme.typography.bodySmall)
                    Text("All personal attendance data is self-reported and stored locally on your device. Bunkify is not affiliated with or officially endorsed by DTU.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text("OK") } }
        )
    }

    if (showRestoreDialog) {
        var jsonInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text("Restore Local Backup") },
            text = { OutlinedTextField(value = jsonInput, onValueChange = { jsonInput = it }, label = { Text("Paste Backup JSON") }, minLines = 5) },
            confirmButton = { Button(onClick = { onRestoreJson(jsonInput); showRestoreDialog = false }) { Text("Restore") } },
            dismissButton = { TextButton(onClick = { showRestoreDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete all local data?") },
            text = { Text("This permanently deletes your profile, attendance records, and notes on this device.") },
            confirmButton = {
                Button(colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error), onClick = { onDeleteAllData(); showDeleteConfirm = false }) { Text("Delete") }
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
            confirmButton = { Button(onClick = { if (title.isNotBlank()) onAddAssignment(code.trim(), title.trim(), "", due.trim(), "HIGH"); showAssignmentDialog = false }) { Text("Add") } },
            dismissButton = { TextButton(onClick = { showAssignmentDialog = false }) { Text("Cancel") } }
        )
    }

    if (showExamDialog) {
        var code by remember { mutableStateOf(state.subjectRows.firstOrNull()?.subject?.code ?: "IT302n") }
        var title by remember { mutableStateOf("Mid-Sem Exam") }
        var date by remember { mutableStateOf(CampusClock.today().plusDays(30).format(CampusClock.DATE_FMT)) }
        var room by remember { mutableStateOf("To be announced") }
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
            confirmButton = { Button(onClick = { onAddExam(code.trim(), title.trim(), "MID_SEM", date.trim(), "10:00", room.trim(), ""); showExamDialog = false }) { Text("Add") } },
            dismissButton = { TextButton(onClick = { showExamDialog = false }) { Text("Cancel") } }
        )
    }

    if (showHolidayDialog) {
        var title by remember { mutableStateOf("") }
        var date by remember { mutableStateOf(CampusClock.today().plusDays(10).format(CampusClock.DATE_FMT)) }
        AlertDialog(
            onDismissRequest = { showHolidayDialog = false },
            title = { Text("Add Holiday") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Holiday Title") }, singleLine = true)
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                }
            },
            confirmButton = { Button(onClick = { if (title.isNotBlank()) onAddHoliday(date.trim(), title.trim(), HolidayType.PUBLIC, "Added by student"); showHolidayDialog = false }) { Text("Add") } },
            dismissButton = { TextButton(onClick = { showHolidayDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
