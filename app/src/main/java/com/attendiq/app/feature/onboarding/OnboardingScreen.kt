package com.attendiq.app.feature.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.attendiq.core.designsystem.AttendIQColors
import com.attendiq.core.model.SectionOption
import com.attendiq.core.model.StudentProfileModel
import com.attendiq.core.model.TimetableDataset

@OptIn(ExperimentalLayoutApi::class)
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

    val selectedElectives = remember {
        mutableStateMapOf<String, String>().apply {
            defaultSection.electiveSlots.forEach { slot ->
                slot.options.firstOrNull()?.let { put(slot.slotLabel, it.key) }
            }
        }
    }

    var targetPct by remember { mutableDoubleStateOf(75.0) }
    var startDate by remember { mutableStateOf(dataset.defaultStartDate) }
    var endDate by remember { mutableStateOf(dataset.defaultEndDate) }

    val totalSteps = 5
    val progress = (step + 1).toFloat() / totalSteps

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top gradient header bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(AttendIQColors.IndigoDark, AttendIQColors.IndigoPrimary)
                        )
                    )
                    .padding(top = 48.dp, bottom = 20.dp, start = 20.dp, end = 20.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (step > 0) {
                            IconButton(onClick = { step-- }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                        } else {
                            Icon(Icons.Rounded.School, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Column {
                            Text("AttendIQ", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                            Text("DTU Smart Campus Companion • Step ${step + 1} of $totalSteps", style = MaterialTheme.typography.labelMedium, color = Color(0xFFC7D2FE))
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                        color = Color(0xFF5EEAD4),
                        trackColor = Color.White.copy(alpha = 0.25f)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                AnimatedContent(targetState = step, label = "onboardingStep") { currentStep ->
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        when (currentStep) {
                            0 -> {
                                Text("Welcome to AttendIQ", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    "Your offline-first attendance tracker, smart bunk calculator, and academic planner built directly from official DTU ${dataset.sessionName} (${dataset.version}) timetables.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FeatureHighlightCard(
                                    icon = Icons.Rounded.AutoAwesome,
                                    title = "Official DTU Dataset Pre-Loaded",
                                    desc = "${dataset.sections.size} sections • ${dataset.subjects.size} subjects • ${dataset.slots.size} verified slots • ${dataset.ambiguities.size} cross-PDF checks flagged honestly."
                                )
                                OutlinedTextField(
                                    value = fullName,
                                    onValueChange = { fullName = it },
                                    label = { Text("Full Name *") },
                                    placeholder = { Text("e.g., Aarav Sharma") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = rollNumber,
                                    onValueChange = { rollNumber = it },
                                    label = { Text("Roll Number (Optional)") },
                                    placeholder = { Text("e.g., 2K24/IT/042") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = email,
                                    onValueChange = { email = it },
                                    label = { Text("Email (Optional for local-only mode)") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                Text(
                                    "Privacy-first: Your attendance & notes stay 100% on your device by default. Cloud sync is optional.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            1 -> {
                                Text("Select Your Academic Profile", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("Choose your branch, semester, section, and lab batch. You will only see classes meant for your group.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

                                dataset.sections.forEach { sec ->
                                    val selected = sec.key == selectedSection.key
                                    Card(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            selectedSection = sec
                                            selectedBatch = sec.batches.firstOrNull() ?: "G1"
                                            selectedElectives.clear()
                                            sec.electiveSlots.forEach { slot ->
                                                slot.options.firstOrNull()?.let { selectedElectives[slot.slotLabel] = it.key }
                                            }
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                                        ),
                                        border = BorderStroke(
                                            if (selected) 2.dp else 1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${sec.branchCode} • Sem ${sec.semesterNumber} • Section ${sec.sectionName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                Text("${sec.branchName} (${sec.yearLabel})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            if (selected) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                Text("Lab / Tutorial Batch", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    selectedSection.batches.forEach { batch ->
                                        FilterChip(
                                            selected = selectedBatch == batch,
                                            onClick = { selectedBatch = batch },
                                            label = { Text("Batch $batch", fontWeight = FontWeight.SemiBold) }
                                        )
                                    }
                                }
                            }

                            2 -> {
                                Text("Pick Your Electives", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                if (selectedSection.electiveSlots.isEmpty()) {
                                    FeatureHighlightCard(
                                        icon = Icons.Rounded.CheckCircle,
                                        title = "All Core Subjects Auto-Assigned",
                                        desc = "Sem ${selectedSection.semesterNumber} (${selectedSection.branchCode} ${selectedSection.sectionName}) has no elective slot selection required."
                                    )
                                } else {
                                    Text(
                                        "Select the elective courses you enrolled in for each slot. You can change them later without losing marked history.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    selectedSection.electiveSlots.forEach { slot ->
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(16.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(slot.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                                slot.options.forEach { opt ->
                                                    val chosen = selectedElectives[slot.slotLabel] == opt.key
                                                    Surface(
                                                        modifier = Modifier.fillMaxWidth().clickable {
                                                            selectedElectives[slot.slotLabel] = opt.key
                                                        },
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = if (chosen) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                                        border = if (chosen) BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary) else null
                                                    ) {
                                                        Column(modifier = Modifier.padding(10.dp)) {
                                                            Text("${opt.subjectCode} [${opt.electiveGroup}] — ${opt.subjectName}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                                            Text(opt.facultyHint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            3 -> {
                                Text("Target & Academic Session", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Required Attendance Target", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("${targetPct.toInt()}%", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                                        }
                                        Slider(
                                            value = targetPct.toFloat(),
                                            onValueChange = { targetPct = it.toInt().toDouble() },
                                            valueRange = 60f..95f,
                                            steps = 34
                                        )
                                        Text("Default DTU requirement is 75%. You can customize per subject later.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                OutlinedTextField(
                                    value = startDate,
                                    onValueChange = { startDate = it },
                                    label = { Text("Session Start Date (YYYY-MM-DD)") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = endDate,
                                    onValueChange = { endDate = it },
                                    label = { Text("Session End Date (YYYY-MM-DD)") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                FeatureHighlightCard(
                                    icon = Icons.Rounded.WarningAmber,
                                    title = "Official Date Notice",
                                    desc = "Timetable PDFs specify w.e.f. 01.01.2027 (V1) but omit the semester end date and official holiday notice. Please adjust if DTU revises dates."
                                )
                            }

                            4 -> {
                                Text("Confirm & Launch", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(fullName.ifBlank { "Student" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                                        if (rollNumber.isNotBlank()) Text("Roll: $rollNumber", style = MaterialTheme.typography.bodyMedium)
                                        Text("${selectedSection.branchCode} • Sem ${selectedSection.semesterNumber} • Sec ${selectedSection.sectionName} • Batch $selectedBatch", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text("Target: ${targetPct.toInt()}% • ${startDate} to ${endDate}", style = MaterialTheme.typography.bodySmall)
                                        Text("Electives Selected: ${selectedElectives.size}", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                if (dataset.ambiguities.isNotEmpty()) {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = AttendIQColors.WarningAmberContainer)
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AttendIQColors.WarningAmber, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("${dataset.ambiguities.size} Timetable Discrepancies Flagged", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFF78350F))
                                            }
                                            Text(
                                                "Example: IT302n Lab G2 lists Bhawna in Sem-wise PDF vs Dr. Anamika Chauhan + Renu in Lab-wise PDF. Review anytime inside Profile → Timetable Audit.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFF78350F)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    "Note: Calculated attendance in AttendIQ is self-reported and may differ from official DTU records.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Bottom buttons
            Surface(tonalElevation = 3.dp, shadowElevation = 6.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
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
                            if (step < totalSteps - 1) {
                                step++
                            } else {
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
                                        sessionStartDate = startDate.trim().ifBlank { dataset.defaultStartDate },
                                        sessionEndDate = endDate.trim().ifBlank { dataset.defaultEndDate },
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
}

@Composable
private fun FeatureHighlightCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    desc: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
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
