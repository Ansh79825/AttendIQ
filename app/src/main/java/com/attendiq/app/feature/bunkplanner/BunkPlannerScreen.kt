package com.attendiq.app.feature.bunkplanner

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.attendiq.core.common.AttendanceCalculationEngine
import com.attendiq.core.common.CampusClock
import com.attendiq.core.common.SmartBunkPlannerEngine
import com.attendiq.core.designsystem.AttendIQColors
import com.attendiq.core.designsystem.CleanCard
import com.attendiq.core.designsystem.LocalIsDarkTheme
import com.attendiq.core.designsystem.SectionHeader
import com.attendiq.core.model.BunkVerdict
import com.attendiq.core.model.SubjectBunkProjection
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BunkPlannerScreen(
    state: AttendIQUiState,
    onBack: () -> Unit,
    onOpenSubject: (String) -> Unit
) {
    val today = state.nowDateTime.toLocalDate()
    val holidayDates = remember(state.holidays) { state.holidays.map { it.date }.toSet() }
    val summariesMap = remember(state.subjectRows) { state.subjectRows.associate { it.subject.code to it.summary } }
    val subjectMeta = remember(state.subjectRows) { state.subjectRows.associate { it.subject.code to (it.subject.name to it.subject.colorHex) } }

    var preset by remember { mutableStateOf("TOMORROW") } // TOMORROW, MONDAY, WEEK, CUSTOM
    var customStart by remember { mutableStateOf(today.plusDays(1)) }
    var customEnd by remember { mutableStateOf(today.plusDays(3)) }
    var datePickerTarget by remember { mutableStateOf<String?>(null) }

    val (label, startDate, endDate) = remember(preset, today, customStart, customEnd) {
        when (preset) {
            "TOMORROW" -> Triple("Tomorrow", today.plusDays(1), today.plusDays(1))
            "MONDAY" -> {
                val mon = SmartBunkPlannerEngine.nextWeekday(today, DayOfWeek.MONDAY)
                Triple("Next Monday (${mon.format(CampusClock.SHORT_DATE_FMT)})", mon, mon)
            }
            "WEEK" -> Triple("Next 7 Days", today.plusDays(1), today.plusDays(7))
            else -> Triple(
                "${customStart.format(CampusClock.SHORT_DATE_FMT)} – ${customEnd.format(CampusClock.SHORT_DATE_FMT)}",
                customStart,
                customEnd
            )
        }
    }

    val plan = remember(label, startDate, endDate, state.allInstances, summariesMap, state.overallSummary, holidayDates) {
        SmartBunkPlannerEngine.planDateRange(
            label = label,
            startDate = startDate,
            endDate = endDate,
            instances = state.allInstances,
            summariesBySubject = summariesMap,
            overallSummary = state.overallSummary,
            subjectMeta = subjectMeta,
            holidayDates = holidayDates
        )
    }

    val isDark = LocalIsDarkTheme.current
    val (verdictFg, verdictBg, verdictIcon) = when (plan.overallVerdict) {
        BunkVerdict.SAFE -> Triple(AttendIQColors.SafeGreen, if (isDark) AttendIQColors.SafeGreenDarkContainer else AttendIQColors.SafeGreenContainer, Icons.Rounded.CheckCircle)
        BunkVerdict.CAUTION -> Triple(AttendIQColors.WarningAmber, if (isDark) AttendIQColors.WarningAmberDarkContainer else AttendIQColors.WarningAmberContainer, Icons.Rounded.WarningAmber)
        BunkVerdict.RISKY, BunkVerdict.UNACHIEVABLE -> Triple(AttendIQColors.DangerRed, if (isDark) AttendIQColors.DangerRedDarkContainer else AttendIQColors.DangerRedContainer, Icons.Rounded.ErrorOutline)
        BunkVerdict.HOLIDAY -> Triple(AttendIQColors.TealAccent, MaterialTheme.colorScheme.secondaryContainer, Icons.Rounded.Info)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Smart Bunk Planner", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    Text("Simulate tomorrow, Monday, or any leave range", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Quick question chips
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "TOMORROW" to "Bunk Tomorrow?",
                    "MONDAY" to "Skip Monday?",
                    "WEEK" to "Full Week Off?",
                    "CUSTOM" to "Custom Dates"
                ).forEach { (key, text) ->
                    FilterChip(
                        selected = preset == key,
                        onClick = { preset = key },
                        label = { Text(text, fontWeight = FontWeight.SemiBold) }
                    )
                }
            }
            if (preset == "CUSTOM") {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { datePickerTarget = "START" }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(customStart.format(CampusClock.SHORT_DATE_FMT))
                    }
                    OutlinedButton(onClick = { datePickerTarget = "END" }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(customEnd.format(CampusClock.SHORT_DATE_FMT))
                    }
                }
            }
        }

        // Verdict Hero Card (Confirmed vs Predicted clearly separated!)
        item {
            Surface(shape = RoundedCornerShape(24.dp), color = verdictBg, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(verdictIcon, contentDescription = null, tint = verdictFg, modifier = Modifier.size(28.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(plan.overallVerdict.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = verdictFg)
                            Text("${plan.label} • ${plan.totalClassesToSkip} scheduled class(es)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("CONFIRMED NOW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                                Text(AttendanceCalculationEngine.formatPct(plan.overallBeforePct), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("PREDICTED AFTER", style = MaterialTheme.typography.labelSmall, color = verdictFg, fontWeight = FontWeight.Bold)
                                Text(AttendanceCalculationEngine.formatPct(plan.overallAfterPct), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = verdictFg)
                            }
                        }
                    }
                    Text(plan.recommendation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    if (plan.excludedHolidayDates.isNotEmpty()) {
                        Text(
                            "Excluded holiday(s): ${plan.excludedHolidayDates.joinToString { CampusClock.formatShortDate(it) }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AttendIQColors.TealAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        "Predicted estimate from your recorded classes — not official DTU ERP records.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Subject-wise Impact Breakdown
        if (plan.subjectProjections.isNotEmpty()) {
            item { SectionHeader("Subject-by-Subject Impact", subtitle = "Before vs After skipping this range") }
            items(plan.subjectProjections, key = { it.subjectCode }) { proj ->
                ProjectionCard(proj = proj, onClick = { onOpenSubject(proj.subjectCode) })
            }
        }

        // End-of-Semester Predictions
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeader("End-of-Semester Forecast", subtitle = "Based on remaining scheduled lectures")
        }
        items(state.endOfSemPredictions, key = { "eos_${it.subjectCode}" }) { eos ->
            CleanCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenSubject(eos.subjectCode) }) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(eos.subjectCode, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                            Text("${eos.remainingLectures} lecture(s) left • Goal ${eos.targetPct.toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (eos.isMathematicallyAchievable) AttendIQColors.SafeGreenContainer else AttendIQColors.DangerRedContainer
                        ) {
                            Text(
                                if (!eos.isMathematicallyAchievable) "Unachievable"
                                else if (eos.minLecturesNeededToHitTarget > 0) "Need ${eos.minLecturesNeededToHitTarget}"
                                else "Can skip ${eos.maxSafeSkipsFromNow}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (eos.isMathematicallyAchievable) AttendIQColors.SafeGreen else AttendIQColors.DangerRed,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Current: ${AttendanceCalculationEngine.formatPct(eos.currentPct)}", style = MaterialTheme.typography.labelSmall)
                        Text("If current pace: ${AttendanceCalculationEngine.formatPct(eos.projectedAtCurrentRatePct)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text("Best: ${AttendanceCalculationEngine.formatPct(eos.bestPossiblePct)}", style = MaterialTheme.typography.labelSmall, color = AttendIQColors.SafeGreen)
                    }
                    LinearProgressIndicator(
                        progress = { (eos.bestPossiblePct / 100.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
                        color = if (eos.isMathematicallyAchievable) AttendIQColors.SafeGreen else AttendIQColors.DangerRed,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }
    }

    datePickerTarget?.let { target ->
        val cur = if (target == "START") customStart else customEnd
        val dp = rememberDatePickerState(initialSelectedDateMillis = cur.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { datePickerTarget = null },
            confirmButton = {
                TextButton(onClick = {
                    dp.selectedDateMillis?.let { ms ->
                        val picked = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        if (target == "START") {
                            customStart = picked
                            if (customEnd.isBefore(picked)) customEnd = picked
                        } else {
                            customEnd = if (picked.isBefore(customStart)) customStart else picked
                        }
                    }
                    datePickerTarget = null
                }) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { datePickerTarget = null }) { Text("Cancel") } }
        ) { DatePicker(state = dp) }
    }
}

@Composable
private fun ProjectionCard(proj: SubjectBunkProjection, onClick: () -> Unit) {
    val accent = when (proj.verdict) {
        BunkVerdict.SAFE -> AttendIQColors.SafeGreen
        BunkVerdict.CAUTION -> AttendIQColors.WarningAmber
        BunkVerdict.RISKY, BunkVerdict.UNACHIEVABLE -> AttendIQColors.DangerRed
        BunkVerdict.HOLIDAY -> AttendIQColors.NeutralGrey
    }
    CleanCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.width(4.dp).height(52.dp).clip(RoundedCornerShape(999.dp)).background(Color(proj.colorHex)))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${proj.subjectCode} (-${proj.classesInPlan})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    Text(proj.verdict.label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = accent)
                }
                Text(
                    "${AttendanceCalculationEngine.formatPct(proj.currentPercentage)} → ${AttendanceCalculationEngine.formatPct(proj.projectedAfterMissPercentage)} (Goal ${proj.targetPercentage.toInt()}%)",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
                Text(
                    if (!proj.isTargetAchievableAfterMiss) "Mathematically unachievable after skipping! Best possible: ${AttendanceCalculationEngine.formatPct(proj.projectedEndIfAttendRest)}"
                    else if (proj.recoveryNeededAfterMiss > 0) "Need ${proj.recoveryNeededAfterMiss} consecutive class(es) after to recover."
                    else "Safe cushion remains. ${proj.remainingAfterPlan} classes left after this plan.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
