package com.attendiq.app.feature.notes

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.attendiq.app.AttendIQUiState
import com.attendiq.core.common.CampusClock
import com.attendiq.core.data.firebase.CommunityNote
import com.attendiq.core.data.firebase.FirebaseConfigGuard
import com.attendiq.core.data.firebase.NoteCategory
import com.attendiq.core.data.firebase.NoteFileUtils
import com.attendiq.core.data.firebase.NoteFilterQuery
import com.attendiq.core.data.firebase.NoteSortOrder
import com.attendiq.core.data.firebase.NoteUploadRequest
import com.attendiq.core.data.firebase.NoteVisibility
import com.attendiq.core.database.LectureNoteEntity
import com.attendiq.core.database.NoteDownloadEntity
import com.attendiq.core.database.PendingNoteUploadEntity
import com.attendiq.core.designsystem.AnimatedSegmentedControl
import com.attendiq.core.designsystem.AttendIQColors
import com.attendiq.core.designsystem.CleanCard
import com.attendiq.core.designsystem.EmptyStateCard

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    onDeleteNote: (LectureNoteEntity) -> Unit,
    communityVm: CommunityNotesViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val commState by communityVm.uiState.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Community, 1=My Notes, 2=Bookmarks, 3=Downloads
    var showSearch by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showCreateLocal by remember { mutableStateOf(false) }
    var showUploadSheet by remember { mutableStateOf(false) }
    var reportTarget by remember { mutableStateOf<CommunityNote?>(null) }
    var previewTarget by remember { mutableStateOf<NoteDownloadEntity?>(null) }

    val enrolledCodes = remember(state.subjectRows) { state.subjectRows.map { it.subject.code }.toSet() }
    val subjectColorMap = state.subjectColors

    // Apply initial subject shortcut from SubjectDetailScreen
    LaunchedEffect(initialSubjectFilter) {
        if (!initialSubjectFilter.isNullOrBlank()) {
            communityVm.updateFilter(commState.filter.copy(subjectCode = initialSubjectFilter), fetchRemote = false)
        }
    }

    // SAF picker for uploading PDFs, images, DOC/DOCX, PPT/PPTX, TXT
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            pickedUri = uri
            showUploadSheet = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header
        Column(modifier = Modifier.padding(start = 8.dp, end = 12.dp, top = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Bunkify Notes",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "Community hub • Offline library • Smart picks",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showSearch = !showSearch }) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search notes")
                }
                IconButton(onClick = { showFilterSheet = true }) {
                    Icon(Icons.Rounded.FilterList, contentDescription = "Filters")
                }
                IconButton(onClick = {
                    if (selectedTab == 1) showCreateLocal = true
                    else filePicker.launch(
                        arrayOf(
                            "application/pdf",
                            "image/*",
                            "application/msword",
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                            "application/vnd.ms-powerpoint",
                            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                            "text/plain"
                        )
                    )
                }) {
                    Icon(
                        if (selectedTab == 1) Icons.Rounded.Add else Icons.Rounded.CloudUpload,
                        contentDescription = if (selectedTab == 1) "Add Personal Note" else "Upload Note",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            AnimatedVisibility(visible = showSearch) {
                OutlinedTextField(
                    value = searchText,
                    onValueChange = {
                        searchText = it
                        communityVm.updateFilter(commState.filter.copy(searchQuery = it), fetchRemote = false)
                    },
                    placeholder = { Text("Search code, title, topic, uploader...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            AnimatedSegmentedControl(
                options = listOf("Community", "My Notes", "Bookmarks", "Downloads"),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Surface status message banner cleanly
            commState.message?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .clickable { communityVm.clearMessage() }
                ) {
                    Text(
                        msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Main tab content
        PullToRefreshBox(
            isRefreshing = commState.isRefreshing,
            onRefresh = {
                if (selectedTab == 1) communityVm.refreshMyNotes()
                else communityVm.refreshCommunity()
            },
            modifier = Modifier.weight(1f)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    // 0. COMMUNITY NOTES
                    0 -> {
                        item {
                            AuthStatusStrip(
                                isConfigured = commState.isFirebaseConfigured,
                                user = commState.currentUser,
                                isSigningIn = commState.isSigningIn,
                                onSignIn = {
                                    if (activity != null) {
                                        val p = state.profile
                                        communityVm.signInWithGoogle(
                                            activity,
                                            p?.branchCode ?: "IT",
                                            p?.semesterNumber ?: 6,
                                            p?.sectionName ?: "A"
                                        )
                                    }
                                },
                                onVerifyEmail = { communityVm.sendEmailVerification() },
                                onSignOut = { communityVm.signOut() },
                                onUploadClick = {
                                    filePicker.launch(
                                        arrayOf(
                                            "application/pdf", "image/*",
                                            "application/msword",
                                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                            "application/vnd.ms-powerpoint",
                                            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                            "text/plain"
                                        )
                                    )
                                }
                            )
                        }

                        // Active filter chips
                        if (commState.filter.subjectCode != null || commState.filter.category != null || commState.filter.branchCode != null) {
                            item {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    commState.filter.subjectCode?.let { code ->
                                        FilterChip(selected = true, onClick = {
                                            communityVm.updateFilter(commState.filter.copy(subjectCode = null), true)
                                        }, label = { Text("$code ✕") })
                                    }
                                    commState.filter.category?.let { cat ->
                                        FilterChip(selected = true, onClick = {
                                            communityVm.updateFilter(commState.filter.copy(category = null), true)
                                        }, label = { Text("${cat.label} ✕") })
                                    }
                                    commState.filter.branchCode?.let { br ->
                                        FilterChip(selected = true, onClick = {
                                            communityVm.updateFilter(commState.filter.copy(branchCode = null), true)
                                        }, label = { Text("$br ✕") })
                                    }
                                }
                            }
                        }

                        // Recommended quick chips based on enrolled subjects
                        if (state.subjectRows.isNotEmpty()) {
                            item {
                                Text(
                                    "Recommended for Your Subjects",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        FilterChip(
                                            selected = commState.filter.subjectCode == null,
                                            onClick = { communityVm.updateFilter(commState.filter.copy(subjectCode = null), true) },
                                            label = { Text("All") }
                                        )
                                    }
                                    items(state.subjectRows) { row ->
                                        FilterChip(
                                            selected = commState.filter.subjectCode == row.subject.code,
                                            onClick = {
                                                communityVm.updateFilter(commState.filter.copy(subjectCode = row.subject.code), true)
                                            },
                                            label = { Text(row.subject.code) }
                                        )
                                    }
                                }
                            }
                        }

                        val notesToShow = commState.communityNotes
                        if (commState.isRefreshing && notesToShow.isEmpty()) {
                            items(3) { NoteSkeletonCard() }
                        } else if (notesToShow.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Public,
                                    title = if (!commState.isFirebaseConfigured) "Connect Firebase for Live Notes" else "No Community Notes Yet",
                                    description = if (!commState.isFirebaseConfigured) {
                                        "Offline attendance & personal notes are ready! Drop your google-services.json in app/ (see FIREBASE_SETUP.md) to unlock live sharing."
                                    } else {
                                        "Pull to refresh or be the first student to share PDFs, handwritten notes, or PYQs with your classmates!"
                                    }
                                )
                            }
                        } else {
                            // Float enrolled-subject notes gently first
                            val sortedRec = notesToShow.sortedByDescending { it.subjectCode in enrolledCodes }
                            items(sortedRec, key = { it.noteId }) { note ->
                                CommunityNoteCard(
                                    note = note,
                                    accentColor = Color(subjectColorMap[note.subjectCode] ?: 0xFF6366F1),
                                    isMine = note.uploaderId == commState.currentUser?.uid,
                                    isDownloading = commState.downloadingNoteId == note.noteId,
                                    onLike = { communityVm.toggleLike(note) },
                                    onBookmark = { communityVm.toggleBookmark(note) },
                                    onDownload = {
                                        communityVm.downloadNote(note) { dl -> previewTarget = dl }
                                    },
                                    onPreview = {
                                        commState.downloads.firstOrNull { it.noteId == note.noteId }?.let {
                                            previewTarget = it
                                        } ?: communityVm.downloadNote(note) { dl -> previewTarget = dl }
                                    },
                                    onReport = { reportTarget = note },
                                    onDelete = { communityVm.deleteNote(note) }
                                )
                            }
                            if (commState.hasMoreCommunity) {
                                item {
                                    OutlinedButton(
                                        onClick = { communityVm.loadMoreCommunity() },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (commState.isLoadingMore) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        else Text("Load More Notes")
                                    }
                                }
                            }
                        }
                    }

                    // 1. MY NOTES (Queue + Cloud Uploads + Local Lecture Notes)
                    1 -> {
                        if (commState.pendingUploads.isNotEmpty()) {
                            item {
                                Text("Upload Queue", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            items(commState.pendingUploads, key = { it.uploadId }) { upl ->
                                UploadQueueCard(
                                    item = upl,
                                    onCancel = { communityVm.cancelUpload(upl.uploadId) },
                                    onRetry = { communityVm.retryUpload(upl.uploadId) }
                                )
                            }
                        }

                        if (commState.myCloudNotes.isNotEmpty()) {
                            item {
                                Text("My Cloud Notes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            items(commState.myCloudNotes, key = { it.noteId }) { note ->
                                CommunityNoteCard(
                                    note = note,
                                    accentColor = Color(subjectColorMap[note.subjectCode] ?: 0xFF6366F1),
                                    isMine = true,
                                    isDownloading = commState.downloadingNoteId == note.noteId,
                                    onLike = { communityVm.toggleLike(note) },
                                    onBookmark = { communityVm.toggleBookmark(note) },
                                    onDownload = { communityVm.downloadNote(note) { previewTarget = it } },
                                    onPreview = {
                                        commState.downloads.firstOrNull { it.noteId == note.noteId }?.let { previewTarget = it }
                                            ?: communityVm.downloadNote(note) { previewTarget = it }
                                    },
                                    onReport = {},
                                    onDelete = { communityVm.deleteNote(note) }
                                )
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Personal Offline Notes (${state.notes.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                TextButton(onClick = { showCreateLocal = true }) { Text("+ Add Note") }
                            }
                        }

                        val localFiltered = state.notes.filter { n ->
                            (commState.filter.subjectCode == null || n.subjectCode == commState.filter.subjectCode) &&
                                (searchText.isBlank() ||
                                    n.title.contains(searchText, true) ||
                                    n.content.contains(searchText, true) ||
                                    n.subjectCode.contains(searchText, true))
                        }

                        if (localFiltered.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.EditNote,
                                    title = "No Personal Notes Yet",
                                    description = "Tap '+ Add Note' to jot lecture highlights, doubts, or exam topics offline."
                                )
                            }
                        } else {
                            items(localFiltered, key = { it.id }) { note ->
                                PersonalNoteCard(
                                    note = note,
                                    onToggleBookmark = { onToggleBookmark(note) },
                                    onDelete = { onDeleteNote(note) }
                                )
                            }
                        }
                    }

                    // 2. BOOKMARKS
                    2 -> {
                        val bmCloud = commState.bookmarkedNotes
                        val bmLocal = state.notes.filter { it.isBookmarked }
                        if (bmCloud.isEmpty() && bmLocal.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.BookmarkBorder,
                                    title = "No Bookmarks Yet",
                                    description = "Bookmark helpful community PDFs or important lecture notes to find them fast before exams!"
                                )
                            }
                        } else {
                            items(bmCloud, key = { it.noteId }) { note ->
                                CommunityNoteCard(
                                    note = note,
                                    accentColor = Color(subjectColorMap[note.subjectCode] ?: 0xFF6366F1),
                                    isMine = note.uploaderId == commState.currentUser?.uid,
                                    isDownloading = commState.downloadingNoteId == note.noteId,
                                    onLike = { communityVm.toggleLike(note) },
                                    onBookmark = { communityVm.toggleBookmark(note) },
                                    onDownload = { communityVm.downloadNote(note) { previewTarget = it } },
                                    onPreview = {
                                        commState.downloads.firstOrNull { it.noteId == note.noteId }?.let { previewTarget = it }
                                            ?: communityVm.downloadNote(note) { previewTarget = it }
                                    },
                                    onReport = { reportTarget = note },
                                    onDelete = { communityVm.deleteNote(note) }
                                )
                            }
                            items(bmLocal, key = { it.id }) { note ->
                                PersonalNoteCard(
                                    note = note,
                                    onToggleBookmark = { onToggleBookmark(note) },
                                    onDelete = { onDeleteNote(note) }
                                )
                            }
                        }
                    }

                    // 3. DOWNLOADS (100% OFFLINE)
                    3 -> {
                        if (commState.downloads.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Download,
                                    title = "No Offline Downloads Yet",
                                    description = "Download notes from Community to read them anytime without internet — PDFs & images preview right inside Bunkify."
                                )
                            }
                        } else {
                            items(commState.downloads, key = { it.noteId }) { dl ->
                                CleanCard(modifier = Modifier.fillMaxWidth().clickable { previewTarget = dl }) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        FileBadgeIcon(dl.fileName, dl.mimeType, MaterialTheme.colorScheme.primary)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(dl.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${dl.subjectCode} • ${NoteFileUtils.formatSize(dl.fileSizeBytes)} • Offline Ready", style = MaterialTheme.typography.labelSmall, color = AttendIQColors.SafeGreen)
                                        }
                                        IconButton(onClick = { previewTarget = dl }) {
                                            Icon(Icons.Rounded.Visibility, contentDescription = "Preview")
                                        }
                                        IconButton(onClick = { communityVm.shareDownload(dl) }) {
                                            Icon(Icons.Rounded.Share, contentDescription = "Share")
                                        }
                                        IconButton(onClick = { communityVm.deleteDownload(dl) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete copy", tint = MaterialTheme.colorScheme.error)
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

    // ---- Filter Bottom Sheet ----
    if (showFilterSheet) {
        var draft by remember(commState.filter) { mutableStateOf(commState.filter) }
        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Filter & Sort Notes", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text("Sort by", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NoteSortOrder.entries.forEach { order ->
                        FilterChip(
                            selected = draft.sortOrder == order,
                            onClick = { draft = draft.copy(sortOrder = order) },
                            label = { Text(order.label) }
                        )
                    }
                }
                Text("Category", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = draft.category == null, onClick = { draft = draft.copy(category = null) }, label = { Text("All") })
                    NoteCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = draft.category == cat,
                            onClick = { draft = draft.copy(category = cat) },
                            label = { Text(cat.label) }
                        )
                    }
                }
                Text("Subject", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = draft.subjectCode == null, onClick = { draft = draft.copy(subjectCode = null) }, label = { Text("All") })
                    state.subjectRows.forEach { row ->
                        FilterChip(
                            selected = draft.subjectCode == row.subject.code,
                            onClick = { draft = draft.copy(subjectCode = row.subject.code) },
                            label = { Text(row.subject.code) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                    OutlinedButton(onClick = {
                        draft = NoteFilterQuery()
                        communityVm.updateFilter(draft, true)
                        showFilterSheet = false
                    }, modifier = Modifier.weight(1f)) { Text("Reset") }
                    Button(onClick = {
                        communityVm.updateFilter(draft, true)
                        showFilterSheet = false
                    }, modifier = Modifier.weight(1f)) { Text("Apply") }
                }
            }
        }
    }

    // ---- Upload Bottom Sheet (SAF File Selected) ----
    if (showUploadSheet && pickedUri != null) {
        val uri = pickedUri!!
        val (fileName, fileSize) = remember(uri) { NoteFileUtils.queryDisplayNameAndSize(context, uri) }
        val mime = remember(uri, fileName) { NoteFileUtils.resolveMimeType(context, uri, fileName) }
        val sizeOk = NoteFileUtils.isWithinSizeLimit(fileSize)

        var title by remember { mutableStateOf(fileName.substringBeforeLast('.').replace('_', ' ')) }
        var desc by remember { mutableStateOf("") }
        var subjectCode by remember { mutableStateOf(initialSubjectFilter ?: state.subjectRows.firstOrNull()?.subject?.code ?: "IT326") }
        var unit by remember { mutableIntStateOf(1) }
        var category by remember { mutableStateOf(NoteCategory.LECTURE_NOTES) }
        var visibility by remember { mutableStateOf(NoteVisibility.COMMUNITY) }

        ModalBottomSheet(onDismissRequest = { showUploadSheet = false }) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Upload Note to Bunkify", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FileBadgeIcon(fileName, mime, MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(fileName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${NoteFileUtils.formatSize(fileSize)} • Max ${NoteFileUtils.formatSize(FirebaseConfigGuard.DEFAULT_MAX_FILE_BYTES)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sizeOk) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Note Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Short Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subjectCode, onValueChange = { subjectCode = it.uppercase() }, label = { Text("Subject Code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Unit $unit", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Slider(value = unit.toFloat(), onValueChange = { unit = it.toInt() }, valueRange = 1f..6f, steps = 4)
                Text("Category", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NoteCategory.entries.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.label) })
                    }
                }
                Text("Visibility", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NoteVisibility.entries.forEach { vis ->
                        FilterChip(
                            selected = visibility == vis,
                            onClick = { visibility = vis },
                            leadingIcon = {
                                Icon(
                                    if (vis == NoteVisibility.COMMUNITY) Icons.Rounded.Public else Icons.Rounded.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(vis.label) }
                        )
                    }
                }
                Button(
                    enabled = sizeOk && title.isNotBlank(),
                    onClick = {
                        val subName = state.subjectRows.firstOrNull { it.subject.code.equals(subjectCode, true) }?.subject?.name ?: subjectCode
                        communityVm.uploadNote(
                            NoteUploadRequest(
                                uriString = uri.toString(),
                                fileName = fileName,
                                mimeType = mime,
                                fileSizeBytes = fileSize,
                                title = title,
                                description = desc,
                                subjectCode = subjectCode,
                                subjectName = subName,
                                branchCode = state.profile?.branchCode ?: "IT",
                                semesterNumber = state.profile?.semesterNumber ?: 6,
                                unitNumber = unit,
                                category = category,
                                visibility = visibility
                            )
                        )
                        selectedTab = 1
                        showUploadSheet = false
                    },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Upload Securely")
                }
            }
        }
    }

    // ---- Create Local Offline Lecture Note Dialog ----
    if (showCreateLocal) {
        var subjectCode by remember { mutableStateOf(initialSubjectFilter ?: state.subjectRows.firstOrNull()?.subject?.code ?: "IT302n") }
        var title by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        var topics by remember { mutableStateOf("") }
        var doubts by remember { mutableStateOf("") }
        var hw by remember { mutableStateOf("") }
        var rating by remember { mutableIntStateOf(4) }

        AlertDialog(
            onDismissRequest = { showCreateLocal = false },
            title = { Text("New Personal Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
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
                    showCreateLocal = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCreateLocal = false }) { Text("Cancel") } }
        )
    }

    // ---- Report Note Dialog ----
    reportTarget?.let { note ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reportTarget = null },
            title = { Text("Report Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Flag '${note.title}' if it contains spam, copyrighted leaks, or wrong subject material.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") }, minLines = 2)
                }
            },
            confirmButton = {
                Button(onClick = {
                    communityVm.reportNote(note, reason.ifBlank { "Inappropriate or inaccurate note" })
                    reportTarget = null
                }) { Text("Submit Report") }
            },
            dismissButton = { TextButton(onClick = { reportTarget = null }) { Text("Cancel") } }
        )
    }

    // ---- In-App PDF & Image Preview ----
    previewTarget?.let { dl ->
        NotePreviewDialog(
            download = dl,
            onShare = { communityVm.shareDownload(dl) },
            onDismiss = { previewTarget = null }
        )
    }
}

@Composable
private fun AuthStatusStrip(
    isConfigured: Boolean,
    user: com.attendiq.core.data.firebase.CommunityUser?,
    isSigningIn: Boolean,
    onSignIn: () -> Unit,
    onVerifyEmail: () -> Unit,
    onSignOut: () -> Unit,
    onUploadClick: () -> Unit
) {
    CleanCard(modifier = Modifier.fillMaxWidth()) {
        if (user == null) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(42.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Bunkify Community Notes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        if (isConfigured) "Sign in with Google to share & download notes." else "Setup google-services.json to enable live sharing.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(onClick = onSignIn, enabled = !isSigningIn && isConfigured) {
                    if (isSigningIn) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    else Text("Sign In")
                }
            }
        } else {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(shape = CircleShape, color = AttendIQColors.SafeGreenContainer, modifier = Modifier.size(38.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Verified, contentDescription = null, tint = AttendIQColors.SafeGreen, modifier = Modifier.size(20.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(user.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(
                        if (user.isEmailVerified) "Verified • ${user.branchCode} Sem ${user.semesterNumber}" else "Tap to verify college email",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (user.isEmailVerified) AttendIQColors.SafeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = if (!user.isEmailVerified) Modifier.clickable(onClick = onVerifyEmail) else Modifier
                    )
                }
                IconButton(onClick = onUploadClick) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = "Upload note", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onSignOut) {
                    Icon(Icons.Rounded.Logout, contentDescription = "Sign out")
                }
            }
        }
    }
}

@Composable
private fun CommunityNoteCard(
    note: CommunityNote,
    accentColor: Color,
    isMine: Boolean,
    isDownloading: Boolean,
    onLike: () -> Unit,
    onBookmark: () -> Unit,
    onDownload: () -> Unit,
    onPreview: () -> Unit,
    onReport: () -> Unit,
    onDelete: () -> Unit
) {
    CleanCard(modifier = Modifier.fillMaxWidth().clickable(onClick = onPreview)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FileBadgeIcon(note.fileName, note.mimeType, accentColor)
                Column(modifier = Modifier.weight(1f)) {
                    Text(note.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${note.subjectCode} • Unit ${note.unitNumber} • ${note.category.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "by ${note.uploaderName} • ${NoteFileUtils.formatSize(note.fileSizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (note.visibility == NoteVisibility.PRIVATE) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Private", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
            if (note.description.isNotBlank()) {
                Text(note.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onLike) {
                        Icon(
                            if (note.isLikedByMe) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Like",
                            tint = if (note.isLikedByMe) AttendIQColors.DangerRed else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text("${note.likeCount}", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(onClick = onBookmark) {
                        Icon(
                            if (note.isBookmarkedByMe) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Bookmark",
                            tint = if (note.isBookmarkedByMe) AttendIQColors.AmberAccent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isDownloading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        IconButton(onClick = onDownload) {
                            Icon(
                                if (note.isDownloaded) Icons.Rounded.CloudDone else Icons.Rounded.Download,
                                contentDescription = if (note.isDownloaded) "Downloaded" else "Download",
                                tint = if (note.isDownloaded) AttendIQColors.SafeGreen else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text("${note.downloadCount}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (isMine) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete note", tint = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        IconButton(onClick = onReport) {
                            Icon(Icons.Rounded.Flag, contentDescription = "Report", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonalNoteCard(
    note: LectureNoteEntity,
    onToggleBookmark: () -> Unit,
    onDelete: () -> Unit
) {
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(note.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${note.subjectCode} • ${CampusClock.formatDisplayDate(note.date)} • Clarity ${note.understandingRating}/5", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onToggleBookmark) {
                    Icon(
                        if (note.isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = "Bookmark",
                        tint = if (note.isBookmarked) AttendIQColors.AmberAccent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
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

@Composable
private fun UploadQueueCard(
    item: PendingNoteUploadEntity,
    onCancel: () -> Unit,
    onRetry: () -> Unit
) {
    CleanCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("${item.status} • ${item.progressPercent}% • ${item.subjectCode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (item.status == "FAILED" || item.status == "CANCELLED") {
                    IconButton(onClick = onRetry) { Icon(Icons.Rounded.Refresh, contentDescription = "Retry") }
                } else if (item.status == "UPLOADING" || item.status == "QUEUED") {
                    IconButton(onClick = onCancel) { Icon(Icons.Rounded.Cancel, contentDescription = "Cancel") }
                }
            }
            if (item.status == "UPLOADING" || item.status == "QUEUED") {
                LinearProgressIndicator(progress = { item.progressPercent / 100f }, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp)))
            }
            item.errorMessage?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun FileBadgeIcon(fileName: String, mimeType: String, accent: Color) {
    val icon = when {
        mimeType == "application/pdf" || fileName.endsWith(".pdf", true) -> Icons.Rounded.PictureAsPdf
        mimeType.startsWith("image/") -> Icons.Rounded.Image
        else -> Icons.Rounded.Description
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.14f),
        modifier = Modifier.size(46.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Text(NoteFileUtils.extensionBadge(fileName, mimeType), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = accent)
        }
    }
}

@Composable
private fun NoteSkeletonCard() {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth().height(92.dp)
    ) {}
}
