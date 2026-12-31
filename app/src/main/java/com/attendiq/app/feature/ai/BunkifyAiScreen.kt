package com.attendiq.app.feature.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.attendiq.core.common.BunkifyAiContext
import com.attendiq.core.common.BunkifyAiEngine
import com.attendiq.core.designsystem.AttendIQColors
import com.attendiq.core.designsystem.CleanCard
import com.attendiq.core.model.AiCardType
import com.attendiq.core.model.AiChatMessage
import java.util.UUID

@Composable
fun BunkifyAiScreen(
    state: AttendIQUiState,
    onBack: () -> Unit
) {
    val messages = remember {
        mutableStateListOf(
            AiChatMessage(
                id = "welcome",
                isUser = false,
                text = "Hey ${state.profile?.fullName?.substringBefore(" ") ?: "Student"}! I'm Bunkify AI — powered by a deterministic local engine using your real timetable, attendance, holidays, notes & exams. No hallucinated math, zero API keys required."
            )
        )
    }
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val aiContext = remember(state) {
        BunkifyAiContext(
            studentName = state.profile?.fullName ?: "Student",
            nowDate = state.nowDateTime.toLocalDate(),
            overallSummary = state.overallSummary,
            subjectSummaries = state.subjectRows.associate { it.subject.code to it.summary },
            subjectNames = state.subjectRows.associate { it.subject.code to it.subject.name },
            allInstances = state.allInstances,
            holidayMap = state.holidays.associate { it.date to it.title },
            pendingAssignments = state.assignments.filter { it.status != "COMPLETED" }.map { it.subjectCode to "${it.title} (Due ${it.dueDate})" },
            upcomingExams = state.exams.map { it.subjectCode to "${it.title} (${it.examDate})" },
            importantNoteTopics = state.notes.mapNotNull { n -> n.importantTopics.takeIf { it.isNotBlank() }?.let { "${n.subjectCode}: $it" } },
            noteSummaries = state.notes.take(10).map { "${it.subjectCode} • ${it.title}: ${it.content.take(80)}" },
            remainingTeachingDays = state.remainingTeachingDays
        )
    }

    fun sendQuery(q: String) {
        val trimmed = q.trim()
        if (trimmed.isEmpty()) return
        messages.add(AiChatMessage(UUID.randomUUID().toString(), isUser = true, text = trimmed))
        messages.add(BunkifyAiEngine.answer(trimmed, aiContext))
        input = ""
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()
    ) {
        // Header
        Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Box(
                    modifier = Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Bunkify AI", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text("Local academic engine • 100% private & offline", style = MaterialTheme.typography.labelSmall, color = AttendIQColors.SafeGreen)
                }
                IconButton(onClick = {
                    val first = messages.firstOrNull()
                    messages.clear()
                    first?.let { messages.add(it) }
                }) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear chat")
                }
            }
        }

        // Message list
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                AiMessageBubble(msg)
            }
        }

        // Suggested prompts strip
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(BunkifyAiEngine.SUGGESTED_PROMPTS) { prompt ->
                AssistChip(
                    onClick = { sendQuery(prompt) },
                    label = { Text(prompt, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                )
            }
        }

        // Composer
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 14.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask about classes, bunks, exams...") },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(24.dp)
            )
            FilledIconButton(
                onClick = { sendQuery(input) },
                enabled = input.isNotBlank(),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
            }
        }
    }
}

@Composable
private fun AiMessageBubble(msg: AiChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier.widthIn(max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = if (msg.isUser) 18.dp else 4.dp,
                    bottomEnd = if (msg.isUser) 4.dp else 18.dp
                ),
                color = if (msg.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                tonalElevation = if (msg.isUser) 0.dp else 1.dp
            ) {
                Text(
                    msg.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (msg.isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
            if (!msg.isUser && msg.cardType != AiCardType.NONE && msg.cardBullets.isNotEmpty()) {
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(msg.cardTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                            if (msg.cardBadge.isNotBlank()) {
                                Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                    Text(
                                        msg.cardBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        msg.cardBullets.forEach { bullet ->
                            Text("• $bullet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
