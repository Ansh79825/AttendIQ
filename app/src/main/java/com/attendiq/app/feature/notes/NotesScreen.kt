package com.attendiq.app.feature.notes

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.attendiq.app.AttendIQUiState
import com.attendiq.core.common.CampusClock
import com.attendiq.core.database.LectureNoteEntity
import com.attendiq.core.designsystem.AttendIQColors
import com.attendiq.core.designsystem.EmptyStateCard

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotesScreen(
    state: AttendIQUiState,
    initialSubjectFilter: String? = null,
    onBack: () -> Unit,
    onSaveNote: (
        existingId: String?,
        subjectCode: String,
        subjectName: String,
        faculty: String,
        date: String,
        title: String,
        content: String,
        rating: Int,
        doubts: String,
        topics: String,
        hw: String
    ) -> Unit,
    onToggleBookmark: (LectureNoteEntity) -> Unit,
    onDeleteNote: (LectureNoteEntity) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var subjectFilter by remember { mutableStateOf(initialSubjectFilter) }
    var bookmarkedOnly by remember { mutableStateOf(false) }
    var showCreate by remember { mutableStateOf(false) }

    val filtered = remember(state.notes, query, subjectFilter, bookmarkedOnly) {
        state.notes.filter { n ->
            (subjectFilter == null || n.subjectCode == subjectFilter) &&
                (!bookmarkedOnly || n.isBookmarked) &&
                (query.isBlank() ||
                    n.title.contains(query, true) ||
                    n.content.contains(query, true) ||
                    n.importantTopics.contains(query, true) ||
                    n.subjectCode.contains(query, true))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Notes Library", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    Text("${filtered.size} notes • Searchable by subject & topic", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { showCreate = true }) { Icon(Icons.Rounded.Add, contentDescription = "New Note", tint = MaterialTheme.colorScheme.primary) }
            }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search lecture notes, topics, doubts") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = subjectFilter == null, onClick = { subjectFilter = null }, label = { Text("All") })
                FilterChip(selected = bookmarkedOnly, onClick = { bookmarkedOnly = !bookmarkedOnly }, label = { Text("Bookmarked") })
                state.subjectRows.forEach { r ->
                    FilterChip(selected = subjectFilter == r.subject.code, onClick = { subjectFilter = r.subject.code }, label = { Text(r.subject.code) })
                }
            }
        }
        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.EditNote,
                    title = "No Notes Yet",
                    description = "Tap '+' to add lecture notes, doubts, exam topics, or mark a class attended to add feedback."
                )
            }
        } else {
            items(filtered, key = { it.id }) { note ->
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(note.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${note.subjectCode} • ${CampusClock.formatDisplayDate(note.date)} • Clarity ${note.understandingRating}/5", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { onToggleBookmark(note) }) {
                                Icon(
                                    if (note.isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = "Bookmark",
                                    tint = if (note.isBookmarked) AttendIQColors.AmberAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteNote(note) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        if (note.content.isNotBlank()) Text(note.content, style = MaterialTheme.typography.bodyMedium)
                        if (note.importantTopics.isNotBlank()) Text("Exam topics: ${note.importantTopics}", style = MaterialTheme.typography.bodySmall, color = AttendIQColors.TealAccent)
                        if (note.doubts.isNotBlank()) Text("Doubts: ${note.doubts}", style = MaterialTheme.typography.bodySmall, color = AttendIQColors.WarningAmber)
                        if (note.homeworkAssigned.isNotBlank()) Text("HW/Assignment: ${note.homeworkAssigned}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showCreate) {
        var subjectCode by remember { mutableStateOf(subjectFilter ?: state.subjectRows.firstOrNull()?.subject?.code ?: "IT302n") }
        var title by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        var topics by remember { mutableStateOf("") }
        var doubts by remember { mutableStateOf("") }
        var hw by remember { mutableStateOf("") }
        var rating by remember { mutableIntStateOf(4) }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("New Lecture Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = subjectCode, onValueChange = { subjectCode = it }, label = { Text("Subject Code") }, singleLine = true)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Notes / Summary") }, minLines = 3)
                    OutlinedTextField(value = topics, onValueChange = { topics = it }, label = { Text("Important Topics") }, singleLine = true)
                    OutlinedTextField(value = doubts, onValueChange = { doubts = it }, label = { Text("Doubts") }, singleLine = true)
                    OutlinedTextField(value = hw, onValueChange = { hw = it }, label = { Text("Assignment / HW") }, singleLine = true)
                    Text("Understanding: $rating/5", style = MaterialTheme.typography.labelMedium)
                    Slider(value = rating.toFloat(), onValueChange = { rating = it.toInt() }, valueRange = 1f..5f, steps = 3)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val subjectName = state.subjectRows.firstOrNull { it.subject.code == subjectCode }?.subject?.name ?: subjectCode
                    onSaveNote(
                        null, subjectCode.trim(), subjectName, "",
                        CampusClock.today().format(CampusClock.DATE_FMT),
                        title, content, rating, doubts, topics, hw
                    )
                    showCreate = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }
}
