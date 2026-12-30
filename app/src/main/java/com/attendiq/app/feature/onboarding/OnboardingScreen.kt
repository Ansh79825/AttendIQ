package com.attendiq.app.feature.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import com.attendiq.app.R
import com.attendiq.core.common.CampusClock
import com.attendiq.core.designsystem.AttendIQColors
import com.attendiq.core.model.StudentProfileModel
import com.attendiq.core.model.TimetableDataset
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    dataset: TimetableDataset,
    onComplete: (StudentProfileModel) -> Unit
) {
    var step by remember { mutableIntStateOf(0) } // 0..4
    var fullName by remember { mutableStateOf("") }
    var rollNumber by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }

    val defaultSection = remember(dataset) {
        dataset.sections.firstOrNull { it.key == "IT_S6_A" } ?: dataset.sections.first()
    }
    var selectedSection by remember { mutableStateOf(defaultSection) }
    var selectedBatch by remember { mutableStateOf("G1") }

    // IMPORTANT: Do NOT auto-select any elective! Empty map = "No Subject / Not Enrolled" for all slots.
    val selectedElectives = remember { mutableStateMapOf<String, String>() }
    var electiveSearch by remember { mutableStateOf("") }

    var targetPct by remember { mutableDoubleStateOf(75.0) }
    var startDate by remember { mutableStateOf(dataset.defaultStartDate) }
    var endDate by remember { mutableStateOf(dataset.defaultEndDate) }
    var activeDatePicker by remember { mutableStateOf<String?>(null) } // "START" or "END"

    val totalSteps = 5
    val progress = (step + 1).toFloat() / totalSteps

    val coreSubjects = remember(dataset, selectedSection) {
        dataset.subjects.filter {
            !it.isElective && it.branchCode == selectedSection.branchCode && it.semesterNumber == selectedSection.semesterNumber
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact elegant edge-to-edge header with proper statusBarsPadding
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(AttendIQColors.IndigoDark, AttendIQColors.IndigoPrimary)))
                    .statusBarsPadding()
                    .padding(top = 12.dp, bottom = 16.dp, start = 16.dp, end = 20.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (step > 0) {
                            IconButton(onClick = { step-- }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                        } else {
                            Image(
                                painter = painterResource(R.drawable.attendiq_logo),
                                contentDescription = "AttendIQ Logo",
                                modifier = Modifier.size(40.dp).clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Column {
                            Text("AttendIQ", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                            Text("Step ${step + 1} of $totalSteps • ${dataset.sessionName}", style = MaterialTheme.typography.labelMedium, color = Color(0xFFC7D2FE))
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
                        color = Color(0xFF5EEAD4),
                        trackColor = Color.White.copy(alpha = 0.25f)
                    )
                }
            }

            // Scrollable body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                AnimatedContent(targetState = step, label = "onboardingStep") { currentStep ->
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        when (currentStep) {
                            0 -> {
                                Text("Welcome to AttendIQ", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    "Your offline-first attendance tracker, time-locked lecture companion, and personalized PDF timetable builder for DTU.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FeatureCard(
                                    icon = Icons.Rounded.AutoAwesome,
                                    title = "Official DTU ${dataset.sessionName} Dataset",
                                    desc = "${dataset.sections.size} sections • 18 Official 2027 Holidays • Teaching period ${dataset.defaultStartDate} to ${dataset.defaultEndDate}."
                                )
                                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name *") }, placeholder = { Text("e.g., Aarav Sharma") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                OutlinedTextField(value = rollNumber, onValueChange = { rollNumber = it }, label = { Text("Roll Number (Optional)") }, placeholder = { Text("e.g., 2K24/IT/042") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email (Optional for local-only mode)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                Text("Privacy-first: 100% local by default. Icon design is a student-project customization, not an official DTU/HOD endorsement.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }

                            1 -> {
                                Text("Select Your Academic Profile", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("Choose your branch, semester, section, and lab batch.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                dataset.sections.forEach { sec ->
                                    val selected = sec.key == selectedSection.key
                                    Card(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            selectedSection = sec
                                            selectedBatch = sec.batches.firstOrNull() ?: "G1"
                                            selectedElectives.clear() // Reset cleanly — no auto-select!
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                                    ) {
                                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${sec.branchCode} • Sem ${sec.semesterNumber} • Section ${sec.sectionName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                Text("${sec.branchName} (${sec.yearLabel})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            if (selected) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                                Text("Lab / Tutorial Batch", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    selectedSection.batches.forEach { batch ->
                                        FilterChip(selected = selectedBatch == batch, onClick = { selectedBatch = batch }, label = { Text("Batch $batch", fontWeight = FontWeight.SemiBold) })
                                    }
                                }
                            }

                            2 -> {
                                Text("Elective Subject Selection", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "Optional! Select only the electives you are enrolled in. Leave any slot on \"No Subject / Not Enrolled\" to skip it completely.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                // Mandatory core subjects summary (separate from electives!)
                                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text("Mandatory Core Subjects (Auto-included)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        if (coreSubjects.isEmpty()) {
                                            Text("Core subjects loaded automatically from timetable.", style = MaterialTheme.typography.bodySmall)
                                        } else {
                                            coreSubjects.forEach { sub ->
                                                Text("• ${sub.code} — ${sub.name}", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }

                                if (selectedSection.electiveSlots.isNotEmpty()) {
                                    OutlinedTextField(
                                        value = electiveSearch,
                                        onValueChange = { electiveSearch = it },
                                        label = { Text("Filter electives (e.g., NLP, Cyber, IoT)") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    selectedSection.electiveSlots.forEach { slot ->
                                        val currentKey = selectedElectives[slot.slotLabel]
                                        val visibleOptions = slot.options.filter {
                                            electiveSearch.isBlank() ||
                                                it.subjectCode.contains(electiveSearch, true) ||
                                                it.subjectName.contains(electiveSearch, true)
                                        }
                                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                    Text(slot.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                                    Text(if (currentKey == null) "Skipped" else "Selected", style = MaterialTheme.typography.labelSmall, color = if (currentKey == null) MaterialTheme.colorScheme.onSurfaceVariant else AttendIQColors.SafeGreen, fontWeight = FontWeight.Bold)
                                                }
                                                // Explicit "No Subject / Not Enrolled" option for EVERY slot!
                                                val isNone = currentKey == null
                                                Surface(
                                                    modifier = Modifier.fillMaxWidth().clickable { selectedElectives.remove(slot.slotLabel) },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (isNone) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                                    border = if (isNone) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null
                                                ) {
                                                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text("No Subject / Not Enrolled", style = MaterialTheme.typography.bodyMedium, fontWeight = if (isNone) FontWeight.Bold else FontWeight.Medium)
                                                    }
                                                }
                                                visibleOptions.forEach { opt ->
                                                    val chosen = currentKey == opt.key
                                                    Surface(
                                                        modifier = Modifier.fillMaxWidth().clickable {
                                                            if (chosen) selectedElectives.remove(slot.slotLabel)
                                                            else selectedElectives[slot.slotLabel] = opt.key
                                                        },
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = if (chosen) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                                        border = if (chosen) BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary) else null
                                                    ) {
                                                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text("${opt.subjectCode} [${opt.electiveGroup}] — ${opt.subjectName}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                                                Text(opt.facultyHint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                            }
                                                            if (chosen) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            3 -> {
                                Text("Target & Teaching Period", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("Required Attendance Target", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("${targetPct.toInt()}%", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                                        }
                                        Slider(value = targetPct.toFloat(), onValueChange = { targetPct = it.toInt().toDouble() }, valueRange = 60f..95f, steps = 34)
                                    }
                                }
                                OutlinedButton(onClick = { activeDatePicker = "START" }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
                                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Start Date: ${CampusClock.formatDisplayDate(startDate)}")
                                }
                                OutlinedButton(onClick = { activeDatePicker = "END" }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
                                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Teaching End Date: ${CampusClock.formatDisplayDate(endDate)}")
                                }
                                FeatureCard(
                                    icon = Icons.Rounded.AutoAwesome,
                                    title = "DTU 2027 Holidays Pre-Loaded",
                                    desc = "18 official holidays integrated (Order F.1/2-683/Estt./2017/DTU/157). 6 fall inside Jan 1 – Apr 22, 2027 and are auto-excluded."
                                )
                            }

                            4 -> {
                                Text("Review & Launch", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(fullName.ifBlank { "Student" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                                        if (rollNumber.isNotBlank()) Text("Roll: $rollNumber", style = MaterialTheme.typography.bodyMedium)
                                        Text("${selectedSection.branchCode} • Sem ${selectedSection.semesterNumber} • Sec ${selectedSection.sectionName} • Batch $selectedBatch", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text("Teaching Period: $startDate → $endDate • Target ${targetPct.toInt()}%", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Mandatory Core (${coreSubjects.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text(coreSubjects.joinToString { it.code }.ifBlank { "Auto-assigned" }, style = MaterialTheme.typography.bodySmall)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text("Selected Electives (${selectedElectives.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text(
                                            if (selectedElectives.isEmpty()) "None selected (you can add electives anytime in Profile)."
                                            else selectedElectives.entries.joinToString("\n") { "• ${it.key}: ${it.value.replace("|", " – ")}" },
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                                if (dataset.ambiguities.isNotEmpty()) {
                                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = AttendIQColors.WarningAmberContainer)) {
                                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AttendIQColors.WarningAmber, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("${dataset.ambiguities.size} cross-PDF checks flagged in Profile → Timetable Audit (e.g., IT302n Lab G2 faculty).", style = MaterialTheme.typography.bodySmall, color = Color(0xFF78350F))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Sticky bottom bar strictly ABOVE Android gesture / 3-button nav bar AND keyboard!
            Surface(
                tonalElevation = 4.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (step > 0) {
                        OutlinedButton(
                            onClick = { step-- },
                            modifier = Modifier.weight(1f).height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("Back") }
                    }
                    Button(
                        onClick = {
                            if (step < totalSteps - 1) step++
                            else {
                                onComplete(
                                    StudentProfileModel(
                                        id = "active-profile",
                                        fullName = fullName.trim().ifBlank { "DTU Student" },
                                        rollNumber = rollNumber.trim(),
                                        email = email.trim(),
                                        branchCode = selectedSection.branchCode,
                                        academicYear = selectedSection.yearLabel,
                                        semesterNumber = selectedSection.semesterNumber,
                                        sectionName = selectedSection.sectionName,
                                        labBatch = selectedBatch,
                                        selectedElectives = selectedElectives.values.toList(),
                                        sessionName = dataset.sessionName,
                                        sessionStartDate = startDate,
                                        sessionEndDate = endDate,
                                        targetPercentage = targetPct,
                                        onboardingCompleted = true
                                    )
                                )
                            }
                        },
                        modifier = Modifier.weight(if (step > 0) 2f else 1f).height(50.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(if (step < totalSteps - 1) "Continue" else "Generate My Timetable", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }

    // Material 3 Date Picker Dialog
    activeDatePicker?.let { which ->
        val initialIso = if (which == "START") startDate else endDate
        val initialMillis = runCatching {
            CampusClock.parseDate(initialIso).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        }.getOrNull()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { activeDatePicker = null },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().format(CampusClock.DATE_FMT)
                        if (which == "START") startDate = picked else endDate = picked
                    }
                    activeDatePicker = null
                }) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { activeDatePicker = null }) { Text("Cancel") } }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun FeatureCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    desc: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(2.dp))
                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
