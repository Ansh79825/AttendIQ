package com.attendiq.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.attendiq.app.feature.ai.BunkifyAiScreen
import com.attendiq.app.feature.analytics.AnalyticsScreen
import com.attendiq.app.feature.attendance.AttendanceActionSheet
import com.attendiq.app.feature.bunkplanner.BunkPlannerScreen
import com.attendiq.app.feature.dashboard.DashboardScreen
import com.attendiq.app.feature.notes.NotesScreen
import com.attendiq.app.feature.notifications.NotificationCenterScreen
import com.attendiq.app.feature.onboarding.OnboardingScreen
import com.attendiq.app.feature.profile.ProfileScreen
import com.attendiq.app.feature.tools.AcademicToolsScreen
import com.attendiq.app.feature.wrapped.SemesterWrappedScreen
import com.attendiq.app.security.BiometricLockManager
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import com.attendiq.app.feature.splash.WelcomeSplashScreen
import com.attendiq.app.feature.subjects.SubjectDetailScreen
import com.attendiq.app.feature.subjects.SubjectsScreen
import com.attendiq.app.feature.timetable.CalendarScreen
import com.attendiq.core.designsystem.AttendIQTheme
import com.attendiq.core.model.LectureInstanceModel
import dagger.hilt.android.AndroidEntryPoint

private enum class TopTab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Rounded.Home),
    CALENDAR("calendar", "Timetable", Icons.Rounded.CalendarMonth),
    SUBJECTS("subjects", "Subjects", Icons.AutoMirrored.Rounded.MenuBook),
    ANALYTICS("analytics", "Analytics", Icons.Rounded.Analytics),
    PROFILE("profile", "Profile", Icons.Rounded.Person)
}

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: AttendIQViewModel = hiltViewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            AttendIQTheme(
                darkThemeMode = state.preferences.darkMode,
                dynamicColor = state.preferences.dynamicColor,
                accentPalette = state.preferences.accentPalette,
                reducedMotion = state.preferences.reducedMotion
            ) {
                AttendIQRoot(state = state, viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun AttendIQRoot(
    state: AttendIQUiState,
    viewModel: AttendIQViewModel
) {
    var showSplash by remember { mutableStateOf(true) }

    Crossfade(
        targetState = showSplash,
        animationSpec = tween(durationMillis = 480),
        label = "splashTransition"
    ) { splashVisible ->
        if (splashVisible) {
            WelcomeSplashScreen(
                darkThemeMode = state.preferences.darkMode,
                onFinished = { showSplash = false }
            )
            return@Crossfade
        }

        AttendIQMainContent(state = state, viewModel = viewModel)
    }
}

@Composable
private fun AttendIQMainContent(
    state: AttendIQUiState,
    viewModel: AttendIQViewModel
) {
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.scheduleNotifications()
    }

    val calendarPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) viewModel.syncToDeviceCalendar()
        else viewModel.showMessage("Calendar permission denied — you can still export .ICS files anytime.")
    }

    val activity = LocalContext.current as? FragmentActivity
    var biometricUnlocked by remember { mutableStateOf(false) }
    var biometricError by remember { mutableStateOf<String?>(null) }

    if (state.preferences.biometricLockEnabled && !biometricUnlocked && activity != null && BiometricLockManager.canAuthenticate(activity)) {
        LaunchedEffect(Unit) {
            BiometricLockManager.promptUnlock(
                activity = activity,
                onSuccess = { biometricUnlocked = true; biometricError = null },
                onError = { biometricError = it }
            )
        }
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(64.dp))
                Spacer(modifier = Modifier.height(16.dp))
                Text("Bunkify is Locked", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(biometricError ?: "Authenticate to access your private attendance & notes.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(20.dp))
                Button(onClick = {
                    BiometricLockManager.promptUnlock(
                        activity = activity,
                        onSuccess = { biometricUnlocked = true; biometricError = null },
                        onError = { biometricError = it }
                    )
                }) { Text("Unlock") }
            }
        }
        return
    }

    LaunchedEffect(state.profile?.onboardingCompleted) {
        if (state.profile?.onboardingCompleted == true && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    if (state.isLoading || state.dataset == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (state.profile == null || !state.profile.onboardingCompleted) {
        OnboardingScreen(
            dataset = state.dataset,
            onComplete = { viewModel.completeOnboarding(it) }
        )
        return
    }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: TopTab.HOME.route
    val showBottomBar = TopTab.entries.any { it.route == currentRoute }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.statusBanner) {
        state.statusBanner?.let { msg ->
            val hasUndo = state.undoPayload != null
            val res = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = if (hasUndo) "Undo" else null,
                duration = if (hasUndo) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed && hasUndo) {
                viewModel.undoLastAttendance()
            } else {
                viewModel.clearBanner()
            }
        }
    }

    val holidayDates = remember(state.holidays) {
        state.holidays.map { it.date }.toSet()
    }

    var activeLectureSheet by remember { mutableStateOf<LectureInstanceModel?>(null) }
    var notesFilterSubject by remember { mutableStateOf<String?>(null) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp
                ) {
                    TopTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(TopTab.HOME.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (currentRoute == TopTab.HOME.route) {
                val quickTarget = state.pendingLectures.firstOrNull()
                    ?: state.todayClasses.firstOrNull()
                    ?: state.nextLecture
                if (quickTarget != null) {
                    FloatingActionButton(
                        onClick = { activeLectureSheet = quickTarget },
                        containerColor = MaterialTheme.colorScheme.primary
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Quick Mark Attendance")
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopTab.HOME.route,
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)
        ) {
            composable(TopTab.HOME.route) {
                DashboardScreen(
                    state = state,
                    onLectureClick = { activeLectureSheet = it },
                    onQuickMark = { lec, status -> viewModel.markAttendance(lec.id, status) },
                    onOpenSubject = { code -> navController.navigate("subject/$code") },
                    onOpenNotes = {
                        notesFilterSubject = null
                        navController.navigate("notes")
                    },
                    onOpenAnalytics = { navController.navigate(TopTab.ANALYTICS.route) },
                    onOpenCalendar = { navController.navigate(TopTab.CALENDAR.route) },
                    onOpenBunkPlanner = { navController.navigate("bunk_planner") },
                    onOpenAi = { navController.navigate("ai") },
                    onOpenTools = { tabIdx -> navController.navigate("tools/$tabIdx") },
                    onOpenNotifications = { navController.navigate("notifications") },
                    onOpenWrapped = { navController.navigate("wrapped") },
                    onUpdateHiddenCards = { viewModel.setHiddenDashboardCards(it) }
                )
            }
            composable(TopTab.CALENDAR.route) {
                CalendarScreen(
                    state = state,
                    onLectureClick = { activeLectureSheet = it },
                    onQuickMark = { lec, status -> viewModel.markAttendance(lec.id, status) },
                    onAddExtraClass = { c, t, d, s, e, r, f -> viewModel.addExtraLecture(c, t, d, s, e, r, f) },
                    onMessage = { viewModel.showMessage(it) }
                )
            }
            composable(TopTab.SUBJECTS.route) {
                SubjectsScreen(
                    state = state,
                    onOpenSubject = { code -> navController.navigate("subject/$code") }
                )
            }
            composable("subject/{code}") { entry ->
                val code = entry.arguments?.getString("code")
                val row = state.subjectRows.firstOrNull { it.subject.code == code }
                if (row != null) {
                    SubjectDetailScreen(
                        row = row,
                        notesCount = state.notes.count { it.subjectCode == code },
                        onBack = { navController.popBackStack() },
                        onLectureClick = { activeLectureSheet = it },
                        onQuickMark = { lec, st -> viewModel.markAttendance(lec.id, st) },
                        onSaveBaseline = { a, c -> viewModel.saveBaseline(row.subject.code, a, c) },
                        onUpdateTarget = { t -> viewModel.updateSubjectTarget(row.subject.code, t) },
                        onOpenNotes = {
                            notesFilterSubject = row.subject.code
                            navController.navigate("notes")
                        }
                    )
                }
            }
            composable("notes") {
                NotesScreen(
                    state = state,
                    initialSubjectFilter = notesFilterSubject,
                    onBack = { navController.popBackStack() },
                    onSaveNote = { id, code, name, fac, date, title, content, rating, doubts, topics, hw ->
                        viewModel.saveNote(id, null, code, name, fac, date, title, content, rating, doubts, topics, hw)
                    },
                    onToggleBookmark = { viewModel.toggleNoteBookmark(it) },
                    onDeleteNote = { viewModel.deleteNote(it) }
                )
            }
            composable(TopTab.ANALYTICS.route) {
                AnalyticsScreen(
                    state = state,
                    onOpenBunkPlanner = { navController.navigate("bunk_planner") },
                    onOpenWrapped = { navController.navigate("wrapped") }
                )
            }
            composable("bunk_planner") {
                BunkPlannerScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onOpenSubject = { code -> navController.navigate("subject/$code") }
                )
            }
            composable("ai") {
                BunkifyAiScreen(
                    state = state,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("tools/{tab}") { entry ->
                val tabIdx = entry.arguments?.getString("tab")?.toIntOrNull() ?: 0
                AcademicToolsScreen(
                    state = state,
                    initialTab = tabIdx,
                    onBack = { navController.popBackStack() },
                    onMessage = { viewModel.showMessage(it) },
                    onAddExam = { c, t, ty, d, s, r, n -> viewModel.addExam(c, t, ty, d, s, r, n) },
                    onDeleteExam = { viewModel.deleteExam(it) },
                    onAddRevisionTask = { exId, title -> viewModel.addRevisionTask(exId, title) },
                    onToggleRevisionTask = { id, done -> viewModel.toggleRevisionTask(id, done) },
                    onAddAssignment = { c, t, d, due, p -> viewModel.addAssignment(c, t, d, due, p) },
                    onToggleAssignmentStatus = { id, st -> viewModel.updateAssignmentStatus(id, st) },
                    onDeleteAssignment = { viewModel.deleteAssignment(it) },
                    onAddSubtask = { aId, title -> viewModel.addAssignmentSubtask(aId, title) },
                    onToggleSubtask = { id, done -> viewModel.toggleAssignmentSubtask(id, done) },
                    onSaveGradeRecord = { lbl, cr, sg -> viewModel.saveGradeRecord(lbl, cr, sg) },
                    onDeleteGradeRecord = { viewModel.deleteGradeRecord(it) },
                    onSubmitClassUpdate = { c, d, ty, msg -> viewModel.submitClassUpdate(c, d, ty, msg) },
                    onVoteClassUpdate = { item, v -> viewModel.voteClassUpdate(item, v) },
                    onWithdrawClassUpdate = { viewModel.withdrawClassUpdate(it) },
                    onAddFriendCode = { viewModel.addFriendTimetable(it) },
                    onRemoveFriend = { viewModel.removeFriendTimetable(it) }
                )
            }
            composable("wrapped") {
                state.semesterWrapped?.let { stats ->
                    SemesterWrappedScreen(
                        stats = stats,
                        onClose = { navController.popBackStack() }
                    )
                }
            }
            composable("notifications") {
                NotificationCenterScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onMarkRead = { viewModel.markNotificationRead(it) },
                    onMarkAllRead = { viewModel.markAllNotificationsRead() },
                    onClearAll = { viewModel.clearNotificationHistory() },
                    onOpenRoute = { route ->
                        when (route) {
                            "calendar" -> navController.navigate(TopTab.CALENDAR.route)
                            "tools" -> navController.navigate("tools/5")
                            "notes" -> navController.navigate("notes")
                            else -> navController.navigate(TopTab.HOME.route)
                        }
                    }
                )
            }
            composable(TopTab.PROFILE.route) {
                ProfileScreen(
                    state = state,
                    onUpdateProfile = { viewModel.updateProfile(it) },
                    onUpdateNotificationPrefs = { viewModel.saveNotificationPrefs(it) },
                    onSetThemeMode = { viewModel.setThemeMode(it) },
                    onSetDynamicColor = { viewModel.setDynamicColor(it) },
                    onSetAccentPalette = { viewModel.setAccentPalette(it) },
                    onSetReducedMotion = { viewModel.setReducedMotion(it) },
                    onSetBiometricLock = { viewModel.setBiometricLock(it) },
                    onSetQuietHours = { en, s, e -> viewModel.setQuietHours(en, s, e) },
                    onSwitchProfile = { viewModel.switchProfile(it) },
                    onStartNewSemester = { br, sm, sc, bt, st, en, name ->
                        viewModel.startNewSemesterProfile(br, sm, sc, bt, st, en, name)
                    },
                    onSyncDeviceCalendar = {
                        calendarPermLauncher.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
                    },
                    onClearDeviceCalendar = { viewModel.clearBunkifyCalendarEvents() },
                    onOpenTools = { tabIdx -> navController.navigate("tools/$tabIdx") },
                    onOpenBunkPlanner = { navController.navigate("bunk_planner") },
                    onOpenAi = { navController.navigate("ai") },
                    onOpenWrapped = { navController.navigate("wrapped") },
                    onOpenNotifications = { navController.navigate("notifications") },
                    onSetPolicyMode = { viewModel.setPolicyMode(it) },
                    onAddAssignment = { c, t, d, due, p -> viewModel.addAssignment(c, t, d, due, p) },
                    onToggleAssignmentDone = { id, st -> viewModel.updateAssignmentStatus(id, st) },
                    onAddExam = { c, t, ty, d, s, r, n -> viewModel.addExam(c, t, ty, d, s, r, n) },
                    onAddHoliday = { d, t, ty, n -> viewModel.addHoliday(d, t, ty, n) },
                    onAddTodo = { viewModel.addTodo(it) },
                    onToggleTodo = { id, done -> viewModel.toggleTodo(id, done) },
                    onExportCsv = { viewModel.shareCsvExport() },
                    onExportIcs = { viewModel.shareIcsExport() },
                    onBackupJson = { viewModel.shareJsonBackup() },
                    onRestoreJson = { viewModel.restoreJsonBackup(it) },
                    onCloudSync = { viewModel.triggerCloudSync() },
                    onDeleteAllData = { viewModel.deleteAllData() }
                )
            }
        }
    }

    activeLectureSheet?.let { lec ->
        AttendanceActionSheet(
            instance = lec,
            now = state.nowDateTime,
            holidayDates = holidayDates,
            onDismiss = { activeLectureSheet = null },
            onMark = { status, reason -> viewModel.markAttendance(lec.id, status, reason) },
            onSaveFeedbackNote = { title, content, rating, doubts, topics, hw ->
                viewModel.saveNote(
                    existingId = null,
                    lectureInstanceId = lec.id,
                    subjectCode = lec.subjectCode,
                    subjectName = lec.subjectName,
                    facultyName = lec.facultyName,
                    date = lec.date,
                    title = title,
                    content = content,
                    rating = rating,
                    doubts = doubts,
                    topics = topics,
                    homework = hw
                )
            },
            onReschedule = { d, s, e, r, reason ->
                viewModel.rescheduleLecture(lec.id, d, s, e, r, reason)
            },
            onReportCancellation = { msg -> viewModel.reportClassEvent(lec, "CANCELLED", msg) }
        )
    }
}
