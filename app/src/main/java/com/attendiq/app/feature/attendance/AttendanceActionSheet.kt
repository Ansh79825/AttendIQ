package com.attendiq.app.feature.attendance

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.attendiq.core.common.AttendanceCalculationEngine
import com.attendiq.core.common.CampusClock
import com.attendiq.core.designsystem.AttendIQColors
import com.attendiq.core.model.AttendanceStatus
import com.attendiq.core.model.LectureInstanceModel
import java.time.LocalDateTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AttendanceActionSheet(
    instance: LectureInstanceModel,
    now: LocalDateTime,
    holidayDates: Set<String>,
    onDismiss: () -> Unit,
    onMark: (AttendanceStatus, String?) -> Unit,
    onSaveFeedbackNote: (title: String, content: String, rating: Int, doubts: String, topics: String, hw: String) -> Unit,
    onReschedule: (newDate: String, newStart: String, newEnd: String, newRoom: String, reason: String) -> Unit,
    onReportCancellation: (message: String) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val lockInfo = remember(instance, now, holidayDates) {
        AttendanceCalculationEngine.getLockInfo(instance, now, holidayDates)
    }
    var mode by remember { mutableStateOf("MARK") }
    var reason by remember { mutableStateOf("") }

    var noteTitle by remember { mutableStateOf("${instance.subjectCode} • ${CampusClock.formatShortDate(instance.date)}") }
    var noteContent by remember { mutableStateOf("") }
    var noteDoubts by remember { mutableStateOf("") }
    var noteTopics by remember { mutableStateOf("") }
    var noteHw by remember { mutableStateOf("") }
    var rating by remember { mutableIntStateOf(4) }

    var reschedDate by remember { mutableStateOf(instance.date) }
    var reschedStart by remember { mutableStateOf(instance.startTime) }
    var reschedEnd by remember { mutableStateOf(instance.endTime) }
    var reschedRoom by remember { mutableStateOf(instance.room) }

    ModalBottomSheet(onDismissRequest = onDismiss, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "${instance.subjectCode} • ${instance.lectureType.label}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                "${instance.subjectName}\n${CampusClock.formatDisplayDate(instance.date)} • ${CampusClock.formatTimeRange(instance.startTime, instance.endTime)} • ${instance.room}\n${instance.facultyName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Live lock / unlock status banner with smooth AnimatedContent transition
            AnimatedContent(targetState = lockInfo.isAttendanceLocked, label = "lockBanner") { locked ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (locked) AttendIQColors.WarningAmberContainer else AttendIQColors.SafeGreenContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (locked) Icons.Rounded.Lock else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (locked) AttendIQColors.WarningAmber else AttendIQColors.SafeGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            lockInfo.lockMessage,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (locked) Color(0xFF78350F) else Color(0xFF14532D)
                        )
                    }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = mode == "MARK", onClick = { mode = "MARK" }, label = { Text("Attendance") })
                FilterChip(
                    selected = mode == "NOTE",
                    onClick = { mode = "NOTE" },
                    label = { Text("Lecture Notes") },
                    leadingIcon = { Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = mode == "RESCHEDULE",
                    onClick = { mode = "RESCHEDULE" },
                    label = { Text("Reschedule") },
                    leadingIcon = { Icon(Icons.Rounded.EventRepeat, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }

            when (mode) {
                "MARK" -> {
                    val unlocked = !lockInfo.isAttendanceLocked
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            enabled = unlocked,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onMark(AttendanceStatus.ATTENDED, reason.ifBlank { null })
                                mode = "NOTE"
                            },
                            modifier = Modifier.weight(1f).height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AttendIQColors.SafeGreen),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(if (unlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Attended", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            enabled = unlocked,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onMark(AttendanceStatus.BUNKED, reason.ifBlank { null })
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f).height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AttendIQColors.DangerRed),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(if (unlocked) Icons.Rounded.Cancel else Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Bunked", fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            enabled = unlocked,
                            onClick = {
                                onMark(AttendanceStatus.ABSENT, reason.ifBlank { null })
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (!unlocked) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text("Absent", fontWeight = FontWeight.SemiBold)
                        }
                        // Genuine cancellation allowed ANYTIME (before/during/after lecture)!
                        OutlinedButton(
                            onClick = {
                                onMark(AttendanceStatus.CANCELLED, reason.ifBlank { "Cancelled by faculty" })
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Cancelled")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            onMark(AttendanceStatus.NOT_CONFIRMED, null)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.HourglassEmpty, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Leave as Not Confirmed (Pending)")
                    }

                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Optional remark / reason") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Text("Time lock uses Asia/Kolkata device time (offline mode is not tamper-proof).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    TextButton(onClick = {
                        onReportCancellation("Reported cancelled by student (${reason.ifBlank { "unverified" }})")
                        onDismiss()
                    }) {
                        Icon(Icons.Rounded.ReportProblem, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Flag class update report (Unverified)")
                    }
                }

                "NOTE" -> {
                    Text("Optional Post-Lecture Feedback & Notes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = noteTitle, onValueChange = { noteTitle = it }, label = { Text("Note Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = noteContent, onValueChange = { noteContent = it }, label = { Text("What was taught today?") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                    OutlinedTextField(value = noteTopics, onValueChange = { noteTopics = it }, label = { Text("Important Exam Topics") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = noteHw, onValueChange = { noteHw = it }, label = { Text("Assignments / Homework given") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = noteDoubts, onValueChange = { noteDoubts = it }, label = { Text("Doubts to revise") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Understanding: $rating / 5", style = MaterialTheme.typography.labelLarge)
                        Slider(value = rating.toFloat(), onValueChange = { rating = it.toInt() }, valueRange = 1f..5f, steps = 3, modifier = Modifier.weight(1f).padding(start = 12.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Skip") }
                        Button(onClick = {
                            onSaveFeedbackNote(noteTitle, noteContent, rating, noteDoubts, noteTopics, noteHw)
                            onDismiss()
                        }, modifier = Modifier.weight(1f)) { Text("Save Note") }
                    }
                }

                "RESCHEDULE" -> {
                    Text("Reschedule Without Double Counting", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = reschedDate, onValueChange = { reschedDate = it }, label = { Text("New Date (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = reschedStart, onValueChange = { reschedStart = it }, label = { Text("Start (HH:mm)") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = reschedEnd, onValueChange = { reschedEnd = it }, label = { Text("End (HH:mm)") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(value = reschedRoom, onValueChange = { reschedRoom = it }, label = { Text("Room / Lab") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(
                        onClick = {
                            onReschedule(reschedDate, reschedStart, reschedEnd, reschedRoom, reason.ifBlank { "Rescheduled" })
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Confirm Reschedule") }
                }
            }
        }
    }
}
