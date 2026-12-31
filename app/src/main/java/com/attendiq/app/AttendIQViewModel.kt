package com.attendiq.app

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.attendiq.app.widget.AttendIQWidgetProvider
import com.attendiq.core.common.AttendanceCalculationEngine
import com.attendiq.core.common.CampusClock
import com.attendiq.core.common.FreePeriodFinder
import com.attendiq.core.common.HeatmapAnalyzer
import com.attendiq.core.common.SemesterWrappedEngine
import com.attendiq.core.common.SmartBunkPlannerEngine
import com.attendiq.core.common.TimetableConflictDetector
import com.attendiq.core.data.AppPreferences
import com.attendiq.core.data.AttendIQRepository
import com.attendiq.core.data.CloudSyncService
import com.attendiq.core.data.ExportFormatter
import com.attendiq.core.data.UserPreferencesRepository
import com.attendiq.core.database.AcademicProfileEntity
import com.attendiq.core.database.AmbiguityFlagEntity
import com.attendiq.core.database.AssignmentEntity
import com.attendiq.core.database.AssignmentSubtaskEntity
import com.attendiq.core.database.AttendanceBaselineEntity
import com.attendiq.core.database.CommunityClassUpdateEntity
import com.attendiq.core.database.CommunityReportEntity
import com.attendiq.core.database.ExamRevisionTaskEntity
import com.attendiq.core.database.ExaminationEntity
import com.attendiq.core.database.FriendTimetableEntity
import com.attendiq.core.database.HolidayEntity
import com.attendiq.core.database.LectureNoteEntity
import com.attendiq.core.database.NotificationHistoryEntity
import com.attendiq.core.database.NotificationPreferenceEntity
import com.attendiq.core.database.SemesterGradeRecordEntity
import com.attendiq.core.database.SubjectEntity
import com.attendiq.core.database.TodoItemEntity
import com.attendiq.core.model.AttendancePolicyMode
import com.attendiq.core.model.AttendanceStatus
import com.attendiq.core.model.AttendanceSummary
import com.attendiq.core.model.EndOfSemesterPrediction
import com.attendiq.core.model.FreePeriodAnalysis
import com.attendiq.core.model.HeatmapAnalytics
import com.attendiq.core.model.HolidayType
import com.attendiq.core.model.LectureInstanceModel
import com.attendiq.core.model.LectureLifecycle
import com.attendiq.core.model.LectureType
import com.attendiq.core.model.LongWeekendInfo
import com.attendiq.core.model.RecoveryPrediction
import com.attendiq.core.model.SemesterWrappedStats
import com.attendiq.core.model.StudentProfileModel
import com.attendiq.core.model.TimetableConflictItem
import com.attendiq.core.model.TimetableDataset
import com.attendiq.core.model.TimetableSlotModel
import com.attendiq.core.notifications.LectureReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject

data class SubjectAnalyticsRow(
    val subject: SubjectEntity,
    val summary: AttendanceSummary,
    val prediction: RecoveryPrediction,
    val byType: Map<LectureType, AttendanceSummary>,
    val instances: List<LectureInstanceModel>
)

data class FreePeriodWindow(
    val startTime: String,
    val endTime: String,
    val durationMinutes: Long
)

data class AttendIQUiState(
    val isLoading: Boolean = true,
    val dataset: TimetableDataset? = null,
    val profile: StudentProfileModel? = null,
    val preferences: AppPreferences = AppPreferences(),
    val notificationPref: NotificationPreferenceEntity = NotificationPreferenceEntity(),
    val allInstances: List<LectureInstanceModel> = emptyList(),
    val todayClasses: List<LectureInstanceModel> = emptyList(),
    val tomorrowClasses: List<LectureInstanceModel> = emptyList(),
    val todayHolidayTitles: List<String> = emptyList(),
    val remainingTeachingDays: Int = 0,
    val longWeekends: List<LongWeekendInfo> = emptyList(),
    val filteredSlots: List<TimetableSlotModel> = emptyList(),
    val subjectColors: Map<String, Long> = emptyMap(),
    val nowDateTime: LocalDateTime = CampusClock.nowDateTime(),
    val nextLecture: LectureInstanceModel? = null,
    val undoPayload: Triple<String, AttendanceStatus?, String>? = null,
    val minutesToNextLecture: Long? = null,
    val pendingLectures: List<LectureInstanceModel> = emptyList(),
    val overallSummary: AttendanceSummary = AttendanceSummary(null, 0, 0, 0, 0, 0, 0),
    val overallPrediction: RecoveryPrediction? = null,
    val subjectRows: List<SubjectAnalyticsRow> = emptyList(),
    val lowAttendanceSubjects: List<SubjectAnalyticsRow> = emptyList(),
    val monthlyTrends: List<Pair<YearMonth, AttendanceSummary>> = emptyList(),
    val attendanceStreak: Int = 0,
    val freePeriodsToday: List<FreePeriodWindow> = emptyList(),
    val insights: List<String> = emptyList(),
    val notes: List<LectureNoteEntity> = emptyList(),
    val assignments: List<AssignmentEntity> = emptyList(),
    val exams: List<ExaminationEntity> = emptyList(),
    val holidays: List<HolidayEntity> = emptyList(),
    val todos: List<TodoItemEntity> = emptyList(),
    val ambiguities: List<AmbiguityFlagEntity> = emptyList(),
    val communityReports: List<CommunityReportEntity> = emptyList(),
    val baselines: List<AttendanceBaselineEntity> = emptyList(),
    val statusBanner: String? = null,
    // v5.0 Advanced Feature Streams
    val notificationHistory: List<NotificationHistoryEntity> = emptyList(),
    val unreadNotificationCount: Int = 0,
    val gradeRecords: List<SemesterGradeRecordEntity> = emptyList(),
    val classUpdates: List<CommunityClassUpdateEntity> = emptyList(),
    val friendTimetables: List<FriendTimetableEntity> = emptyList(),
    val revisionTasks: List<ExamRevisionTaskEntity> = emptyList(),
    val assignmentSubtasks: List<AssignmentSubtaskEntity> = emptyList(),
    val allProfiles: List<AcademicProfileEntity> = emptyList(),
    val freePeriodAnalysis: FreePeriodAnalysis? = null,
    val heatmapAnalytics: HeatmapAnalytics? = null,
    val endOfSemPredictions: List<EndOfSemesterPrediction> = emptyList(),
    val timetableConflicts: List<TimetableConflictItem> = emptyList(),
    val semesterWrapped: SemesterWrappedStats? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AttendIQViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: AttendIQRepository,
    private val prefsRepo: UserPreferencesRepository,
    private val cloudSync: CloudSyncService
) : ViewModel() {

    private val _dataset = MutableStateFlow<TimetableDataset?>(null)
    private val _banner = MutableStateFlow<String?>(null)
    private val _undo = MutableStateFlow<Triple<String, AttendanceStatus?, String>?>(null)
    private val _filteredSlots = MutableStateFlow<List<TimetableSlotModel>>(emptyList())
    val banner: StateFlow<String?> = _banner.asStateFlow()

    // Live ticker every 30s so attendance lock countdowns & unlock transitions update automatically!
    private val clockFlow = flow {
        while (true) {
            emit(CampusClock.nowDateTime())
            delay(30_000L)
        }
    }

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            _dataset.value = repository.loadDataset()
        }
    }

    private val profileFlow = repository.observeActiveProfile()
    private val baselinesFlow = profileFlow.flatMapLatest { profile ->
        if (profile == null) flowOf(emptyList()) else repository.observeBaselines(profile.id)
    }

    // Group secondary streams to stay cleanly typed with Kotlin combine
    private val secondaryFlow = combine(
        repository.observeAllNotes(),
        repository.observeAssignments(),
        repository.observeExams(),
        repository.observeHolidays(),
        repository.observeTodos()
    ) { notes, assignments, exams, holidays, todos ->
        SecondaryBundle(notes, assignments, exams, holidays, todos)
    }

    private val metaFlow = combine(
        repository.observeAmbiguities(),
        repository.observeCommunityReports(),
        repository.observeNotificationPref(),
        prefsRepo.preferences,
        _dataset
    ) { amb, reports, notifPref, appPrefs, ds ->
        MetaBundle(amb, reports, notifPref ?: NotificationPreferenceEntity(), appPrefs, ds)
    }

    private val coreFlow = combine(
        profileFlow,
        repository.observeSubjects(),
        repository.observeLectureInstances(),
        baselinesFlow
    ) { profile, subjects, instances, baselines ->
        CoreBundle(profile, subjects, instances, baselines)
    }

    private val extraFlow = combine(
        repository.observeNotifications(),
        repository.observeUnreadNotificationCount(),
        repository.observeGradeRecords(),
        repository.observeActiveClassUpdates(),
        combine(
            repository.observeFriendTimetables(),
            repository.observeAllRevisionTasks(),
            repository.observeAllSubtasks(),
            repository.observeAllProfiles()
        ) { friends, rev, sub, profiles -> ExtraTail(friends, rev, sub, profiles) }
    ) { notifs, unread, grades, updates, tail ->
        ExtraBundle(notifs, unread, grades, updates, tail.friends, tail.revisions, tail.subtasks, tail.profiles)
    }

    val uiState: StateFlow<AttendIQUiState> = combine(
        coreFlow,
        secondaryFlow,
        metaFlow,
        combine(_banner, _undo, clockFlow, _filteredSlots) { b, u, now, fs -> TickerBundle(b, u, now, fs) },
        extraFlow
    ) { core, sec, meta, tick, extra ->
        buildState(core, sec, meta, tick, extra)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AttendIQUiState()
    )

    init {
        viewModelScope.launch {
            profileFlow.collect { profile ->
                _filteredSlots.value = if (profile == null) emptyList() else repository.getFilteredSlotsForProfile(profile)
            }
        }
    }

    private fun buildState(
        core: CoreBundle,
        sec: SecondaryBundle,
        meta: MetaBundle,
        tick: TickerBundle,
        extra: ExtraBundle
    ): AttendIQUiState {
        val bannerMsg = tick.banner
        val profile = core.profile
        val now = tick.now
        val today = now.toLocalDate()
        val tomorrowIso = today.plusDays(1).format(CampusClock.DATE_FMT)
        val todayIso = today.format(CampusClock.DATE_FMT)
        val nowTime = now.toLocalTime()

        val holidayDates = sec.holidays
            .filter { it.type == HolidayType.PUBLIC.name || it.type == HolidayType.ACADEMIC_BREAK.name }
            .map { it.date }
            .toSet()

        // Re-evaluate live lifecycle on every clock tick so buttons unlock immediately when lecture ends
        val instances = core.instances.map { item ->
            item.copy(lifecycle = AttendanceCalculationEngine.resolveLifecycle(item, now, holidayDates))
        }

        val todayClasses = instances
            .filter { it.date == todayIso && (it.isExtraClass || it.date !in holidayDates) }
            .sortedBy { it.startTime }

        val tomorrowClasses = instances
            .filter { it.date == tomorrowIso && (it.isExtraClass || it.date !in holidayDates) }
            .sortedBy { it.startTime }

        val todayHolidayTitles = sec.holidays.filter { it.date == todayIso }.map { it.title }
        val remainingTeachingDays = profile?.let {
            CampusClock.remainingTeachingDays(today, it.sessionEndDate, holidayDates)
        } ?: 0
        val longWeekends = AttendanceCalculationEngine.detectLongWeekends(
            sec.holidays.map { it.date to it.title },
            today
        )
        val subjectColors = core.subjects.associate { it.code to it.colorHex }

        val nextLecture = instances
            .filter { it.status != AttendanceStatus.CANCELLED && it.status != AttendanceStatus.RESCHEDULED }
            .filter {
                val d = CampusClock.parseDate(it.date)
                d.isAfter(today) || (d == today && CampusClock.parseTime(it.endTime).isAfter(nowTime))
            }
            .minWithOrNull(compareBy({ it.date }, { it.startTime }))

        val minutesToNext = nextLecture?.let { CampusClock.minutesUntil(it.date, it.startTime, now) }

        val pending = instances
            .filter { it.lifecycle == LectureLifecycle.AWAITING_CONFIRMATION }
            .sortedWith(compareByDescending<LectureInstanceModel> { it.date }.thenByDescending { it.startTime })

        val baselineMap = core.baselines.associateBy { it.subjectCode }
        val targetDefault = profile?.targetPercentage ?: 75.0

        val enrolledCodes = instances.map { it.subjectCode }.toSet()
        val enrolledSubjects = core.subjects.filter { it.code in enrolledCodes || baselineMap.containsKey(it.code) }

        val subjectRows = enrolledSubjects.map { subject ->
            val subInstances = instances.filter { it.subjectCode == subject.code }
            val b = baselineMap[subject.code]
            val target = if (subject.targetPercentage > 0) subject.targetPercentage else targetDefault
            val summary = AttendanceCalculationEngine.summarize(
                instances = subInstances,
                subjectCode = subject.code,
                baselineAttended = b?.attendedCount ?: 0,
                baselineConducted = b?.conductedCount ?: 0,
                targetPercentage = target
            )
            val remaining = subInstances.count {
                val d = CampusClock.parseDate(it.date)
                it.status == AttendanceStatus.NOT_CONFIRMED &&
                    (d.isAfter(today) || (d == today && CampusClock.parseTime(it.endTime).isAfter(nowTime)))
            }
            val prediction = AttendanceCalculationEngine.predict(
                attended = summary.totalAttended,
                conducted = summary.totalConducted,
                targetPercentage = target,
                remainingScheduledClasses = remaining
            )
            SubjectAnalyticsRow(
                subject = subject,
                summary = summary,
                prediction = prediction,
                byType = AttendanceCalculationEngine.summarizeByType(subInstances, target),
                instances = subInstances.sortedWith(compareByDescending<LectureInstanceModel> { it.date }.thenByDescending { it.startTime })
            )
        }.sortedBy { it.subject.code }

        val totalBaseA = core.baselines.sumOf { it.attendedCount }
        val totalBaseC = core.baselines.sumOf { it.conductedCount }
        val overallSummary = AttendanceCalculationEngine.summarize(
            instances = instances,
            subjectCode = null,
            baselineAttended = totalBaseA,
            baselineConducted = totalBaseC,
            targetPercentage = targetDefault
        )
        val totalRemaining = instances.count {
            val d = CampusClock.parseDate(it.date)
            it.status == AttendanceStatus.NOT_CONFIRMED &&
                (d.isAfter(today) || (d == today && CampusClock.parseTime(it.endTime).isAfter(nowTime)))
        }
        val overallPrediction = AttendanceCalculationEngine.predict(
            attended = overallSummary.totalAttended,
            conducted = overallSummary.totalConducted,
            targetPercentage = targetDefault,
            remainingScheduledClasses = totalRemaining
        )

        val lowSubjects = subjectRows.filter {
            it.summary.totalConducted > 0 && it.summary.percentage < it.summary.targetPercentage
        }.sortedBy { it.summary.percentage }

        val monthly = AttendanceCalculationEngine.summarizeByMonth(instances, targetDefault)
        val streak = AttendanceCalculationEngine.calculateAttendanceStreak(instances)

        // Free period detector for today
        val freePeriods = detectFreePeriods(todayClasses)

        // Dynamic meaningful insights
        val insights = buildList {
            if (nextLecture != null && minutesToNext != null && minutesToNext in 0..120) {
                add("Your next lecture (${nextLecture.subjectCode}) starts in $minutesToNext min in ${nextLecture.room}.")
            }
            if (pending.isNotEmpty()) {
                add("You have ${pending.size} pending attendance ${if (pending.size == 1) "confirmation" else "confirmations"}.")
            }
            if (overallSummary.totalConducted > 0) {
                if (overallSummary.percentage < targetDefault) {
                    add("Overall attendance (${AttendanceCalculationEngine.formatPct(overallSummary.percentage)}) is below ${AttendanceCalculationEngine.formatPct(targetDefault)}.")
                }
                add(overallPrediction.insightMessage)
            }
            if (lowSubjects.isNotEmpty()) {
                add("Low attendance alert: ${lowSubjects.joinToString { it.subject.code }} below target.")
            }
            if (streak >= 3) {
                add("Great momentum! You're on a $streak-lecture attendance streak.")
            }
        }

        return AttendIQUiState(
            isLoading = meta.dataset == null,
            dataset = meta.dataset,
            profile = profile,
            preferences = meta.appPrefs,
            notificationPref = meta.notifPref,
            allInstances = instances,
            todayClasses = todayClasses,
            tomorrowClasses = tomorrowClasses,
            todayHolidayTitles = todayHolidayTitles,
            remainingTeachingDays = remainingTeachingDays,
            longWeekends = longWeekends,
            filteredSlots = tick.filteredSlots,
            subjectColors = subjectColors,
            nowDateTime = now,
            nextLecture = nextLecture,
            undoPayload = tick.undo,
            minutesToNextLecture = minutesToNext,
            pendingLectures = pending,
            overallSummary = overallSummary,
            overallPrediction = overallPrediction,
            subjectRows = subjectRows,
            lowAttendanceSubjects = lowSubjects,
            monthlyTrends = monthly,
            attendanceStreak = streak,
            freePeriodsToday = freePeriods,
            insights = insights,
            notes = sec.notes,
            assignments = sec.assignments,
            exams = sec.exams,
            holidays = sec.holidays,
            todos = sec.todos,
            ambiguities = meta.ambiguities,
            communityReports = meta.communityReports,
            baselines = core.baselines,
            statusBanner = bannerMsg,
            notificationHistory = extra.notifications,
            unreadNotificationCount = extra.unreadCount,
            gradeRecords = extra.gradeRecords,
            classUpdates = extra.classUpdates,
            friendTimetables = extra.friends,
            revisionTasks = extra.revisionTasks,
            assignmentSubtasks = extra.subtasks,
            allProfiles = extra.allProfiles,
            freePeriodAnalysis = FreePeriodFinder.analyzeDay(todayIso, todayClasses, nowTime),
            heatmapAnalytics = profile?.let {
                val holMap = sec.holidays.associate { h -> h.date to h.title }
                val startD = runCatching { CampusClock.parseDate(it.sessionStartDate) }.getOrDefault(today.minusDays(30))
                val endD = maxOf(today, runCatching { CampusClock.parseDate(it.sessionEndDate) }.getOrDefault(today))
                HeatmapAnalyzer.build(instances, holMap, startD, endD)
            },
            endOfSemPredictions = subjectRows.map { row ->
                SmartBunkPlannerEngine.predictEndOfSemester(
                    subjectCode = row.subject.code,
                    subjectName = row.subject.name,
                    summary = row.summary,
                    remainingLectures = row.prediction.remainingScheduledClasses
                )
            },
            timetableConflicts = TimetableConflictDetector.detect(instances),
            semesterWrapped = profile?.let {
                SemesterWrappedEngine.generate(
                    studentName = it.fullName,
                    branchSemSec = "${it.branchCode} • Sem ${it.semesterNumber} • Sec ${it.sectionName}",
                    sessionName = it.sessionName,
                    instances = instances,
                    overallSummary = overallSummary,
                    subjectSummaries = subjectRows.associate { r -> r.subject.code to r.summary },
                    totalHolidays = sec.holidays.count { h -> h.date >= it.sessionStartDate && h.date <= it.sessionEndDate },
                    notesCreated = sec.notes.size,
                    assignmentsCompleted = sec.assignments.count { a -> a.status == "COMPLETED" }
                )
            }
        )
    }

    private fun detectFreePeriods(todayClasses: List<LectureInstanceModel>): List<FreePeriodWindow> {
        val active = todayClasses
            .filter { it.status != AttendanceStatus.CANCELLED && it.status != AttendanceStatus.RESCHEDULED }
            .sortedBy { it.startTime }
        if (active.size < 2) return emptyList()
        val windows = mutableListOf<FreePeriodWindow>()
        for (i in 0 until active.lastIndex) {
            val endCur = CampusClock.parseTime(active[i].endTime)
            val startNext = CampusClock.parseTime(active[i + 1].startTime)
            val gap = java.time.Duration.between(endCur, startNext).toMinutes()
            if (gap >= 45) {
                windows.add(FreePeriodWindow(active[i].endTime, active[i + 1].startTime, gap))
            }
        }
        return windows
    }

    fun clearBanner() { _banner.value = null; _undo.value = null }

    fun undoLastAttendance() {
        val payload = _undo.value ?: return
        viewModelScope.launch {
            repository.undoAttendance(payload.first, payload.second)
            _undo.value = null
            AttendIQWidgetProvider.refresh(context)
            _banner.value = "Undid attendance change."
        }
    }

    fun showMessage(msg: String) {
        _banner.value = msg
    }

    fun completeOnboarding(profile: StudentProfileModel) {
        viewModelScope.launch {
            repository.saveProfileAndGenerateSchedule(profile, preservePastMarkedRecords = true)
            scheduleNotifications()
            AttendIQWidgetProvider.refresh(context)
            _banner.value = "Timetable ready! Generated your ${profile.sessionName} schedule."
        }
    }

    fun updateProfile(profile: StudentProfileModel) {
        viewModelScope.launch {
            repository.saveProfileAndGenerateSchedule(profile, preservePastMarkedRecords = true)
            scheduleNotifications()
            AttendIQWidgetProvider.refresh(context)
            _banner.value = "Profile updated. Past marked attendance was preserved safely."
        }
    }

    fun markAttendance(instanceId: String, status: AttendanceStatus, reason: String? = null) {
        viewModelScope.launch {
            val res = repository.markAttendance(instanceId, status, reason)
            res.onSuccess { prev ->
                AttendIQWidgetProvider.refresh(context)
                if (status != AttendanceStatus.NOT_CONFIRMED) {
                    _undo.value = Triple(instanceId, prev, "Marked ${status.label}")
                    _banner.value = "Marked ${status.label}"
                }
            }.onFailure { err ->
                _undo.value = null
                _banner.value = err.message ?: "Attendance is locked until the lecture ends."
            }
        }
    }

    fun rescheduleLecture(
        originalInstanceId: String,
        newDate: String,
        newStart: String,
        newEnd: String,
        newRoom: String,
        reason: String
    ) {
        viewModelScope.launch {
            repository.rescheduleLecture(originalInstanceId, newDate, newStart, newEnd, newRoom, reason)
            scheduleNotifications()
            _banner.value = "Class rescheduled to $newDate ($newStart–$newEnd) without double counting."
        }
    }

    fun addExtraLecture(
        subjectCode: String,
        type: LectureType,
        date: String,
        start: String,
        end: String,
        room: String,
        faculty: String
    ) {
        viewModelScope.launch {
            val conflict = AttendanceCalculationEngine.hasTimeConflict(uiState.value.allInstances, date, start, end)
            repository.addExtraLecture(subjectCode, type, date, start, end, room, faculty)
            scheduleNotifications()
            _banner.value = if (conflict != null) {
                "Added extra class (Warning: overlaps ${conflict.subjectCode} ${conflict.startTime}–${conflict.endTime})."
            } else {
                "Added extra class for $subjectCode on $date."
            }
        }
    }

    fun updateInstanceDetails(instanceId: String, room: String, faculty: String) {
        viewModelScope.launch {
            repository.updateInstanceDetails(instanceId, room, faculty)
            _banner.value = "Updated room/faculty details."
        }
    }

    fun saveNote(
        existingId: String?,
        lectureInstanceId: String?,
        subjectCode: String,
        subjectName: String,
        facultyName: String,
        date: String,
        title: String,
        content: String,
        rating: Int,
        doubts: String,
        topics: String,
        homework: String,
        bookmarked: Boolean = false
    ) {
        viewModelScope.launch {
            repository.saveNote(
                LectureNoteEntity(
                    id = existingId ?: "note_${UUID.randomUUID().toString().take(8)}",
                    lectureInstanceId = lectureInstanceId,
                    subjectCode = subjectCode,
                    subjectName = subjectName,
                    facultyName = facultyName,
                    date = date,
                    title = title.ifBlank { "$subjectCode Notes" },
                    content = content,
                    understandingRating = rating.coerceIn(1, 5),
                    doubts = doubts,
                    importantTopics = topics,
                    homeworkAssigned = homework,
                    isBookmarked = bookmarked,
                    updatedAt = System.currentTimeMillis()
                )
            )
            _banner.value = "Lecture note saved!"
        }
    }

    fun toggleNoteBookmark(note: LectureNoteEntity) {
        viewModelScope.launch {
            repository.saveNote(note.copy(isBookmarked = !note.isBookmarked, updatedAt = System.currentTimeMillis()))
        }
    }

    fun deleteNote(note: LectureNoteEntity) {
        viewModelScope.launch { repository.deleteNote(note) }
    }

    fun saveBaseline(subjectCode: String, attended: Int, conducted: Int) {
        viewModelScope.launch {
            val profileId = uiState.value.profile?.id ?: return@launch
            repository.saveBaseline(profileId, subjectCode, attended, conducted)
            AttendIQWidgetProvider.refresh(context)
            _banner.value = "Saved prior attendance baseline for $subjectCode."
        }
    }

    fun updateSubjectTarget(subjectCode: String, target: Double) {
        viewModelScope.launch {
            repository.updateSubjectTarget(subjectCode, target)
            _banner.value = "Updated target for $subjectCode to ${AttendanceCalculationEngine.formatPct(target)}."
        }
    }

    fun addAssignment(subjectCode: String, title: String, desc: String, dueDate: String, priority: String) {
        viewModelScope.launch {
            repository.saveAssignment(
                AssignmentEntity(
                    id = "asg_${UUID.randomUUID().toString().take(8)}",
                    subjectCode = subjectCode,
                    title = title,
                    description = desc,
                    dueDate = dueDate,
                    priority = priority
                )
            )
            _banner.value = "Assignment added!"
        }
    }

    fun updateAssignmentStatus(id: String, status: String) {
        viewModelScope.launch { repository.updateAssignmentStatus(id, status) }
    }

    fun deleteAssignment(item: AssignmentEntity) {
        viewModelScope.launch { repository.deleteAssignment(item) }
    }

    fun addExam(subjectCode: String, title: String, type: String, date: String, startTime: String, room: String, note: String) {
        viewModelScope.launch {
            repository.saveExam(
                ExaminationEntity(
                    id = "exm_${UUID.randomUUID().toString().take(8)}",
                    subjectCode = subjectCode,
                    title = title,
                    examType = type,
                    examDate = date,
                    startTime = startTime,
                    room = room,
                    syllabusNote = note
                )
            )
            _banner.value = "Exam added to academic calendar."
        }
    }

    fun deleteExam(item: ExaminationEntity) {
        viewModelScope.launch { repository.deleteExam(item) }
    }

    fun addHoliday(date: String, title: String, type: HolidayType, note: String) {
        viewModelScope.launch {
            repository.saveHoliday(
                HolidayEntity("hol_${UUID.randomUUID().toString().take(8)}", date, title, type.name, note)
            )
            uiState.value.profile?.let { repository.saveProfileAndGenerateSchedule(it, true) }
            _banner.value = "Calendar updated with $title ($date)."
        }
    }

    fun deleteHoliday(item: HolidayEntity) {
        viewModelScope.launch { repository.deleteHoliday(item) }
    }

    fun addTodo(title: String, subjectCode: String? = null) {
        viewModelScope.launch {
            if (title.isNotBlank()) {
                repository.saveTodo(TodoItemEntity("todo_${UUID.randomUUID().toString().take(8)}", title.trim(), subjectCode))
            }
        }
    }

    fun toggleTodo(id: String, done: Boolean) {
        viewModelScope.launch { repository.toggleTodo(id, done) }
    }

    fun deleteTodo(item: TodoItemEntity) {
        viewModelScope.launch { repository.deleteTodo(item) }
    }

    fun resolveAmbiguity(id: String, resolved: Boolean, note: String) {
        viewModelScope.launch {
            repository.resolveAmbiguity(id, resolved, note)
            _banner.value = if (resolved) "Flag marked as confirmed." else "Flag reopened."
        }
    }

    fun reportClassEvent(instance: LectureInstanceModel, reportType: String, message: String) {
        viewModelScope.launch {
            repository.submitCommunityReport(
                CommunityReportEntity(
                    id = "rep_${UUID.randomUUID().toString().take(8)}",
                    lectureInstanceId = instance.id,
                    sectionKey = instance.sectionKey,
                    subjectCode = instance.subjectCode,
                    date = instance.date,
                    reportType = reportType,
                    message = message,
                    status = "UNVERIFIED"
                )
            )
            _banner.value = "Saved unverified class update report (does not alter others' attendance)."
        }
    }

    fun saveNotificationPrefs(pref: NotificationPreferenceEntity) {
        viewModelScope.launch {
            repository.saveNotificationPref(pref)
            scheduleNotifications()
            _banner.value = "Notification preferences updated."
        }
    }

    fun scheduleNotifications() {
        viewModelScope.launch {
            val pref = uiState.value.notificationPref
            val upcoming = repository.getNextUpcomingInstancesForReminders(24)
            LectureReminderScheduler(context).scheduleForInstances(
                instances = upcoming,
                minutesBefore = pref.preLectureMinutesBefore,
                preEnabled = pref.preLectureEnabled,
                postEnabled = pref.postLectureEnabled
            )
        }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch { prefsRepo.setDarkMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setDynamicColor(enabled) }
    }

    fun setAccentPalette(palette: String) {
        viewModelScope.launch { prefsRepo.setAccentPalette(palette) }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setReducedMotion(enabled) }
    }

    fun setBiometricLock(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setBiometricLock(enabled) }
    }

    fun setQuietHours(enabled: Boolean, start: String, end: String) {
        viewModelScope.launch { prefsRepo.setQuietHours(enabled, start, end) }
    }

    fun setHiddenDashboardCards(hidden: Set<String>) {
        viewModelScope.launch { prefsRepo.setHiddenDashboardCards(hidden.joinToString(",")) }
    }

    fun setCustomUploadLimitMb(mb: Int) {
        viewModelScope.launch { prefsRepo.setUploadLimitMb(mb) }
    }

    // ---- Notification Center Actions ----
    fun markNotificationRead(id: String) { viewModelScope.launch { repository.markNotificationRead(id) } }
    fun markAllNotificationsRead() { viewModelScope.launch { repository.markAllNotificationsRead() } }
    fun clearNotificationHistory() { viewModelScope.launch { repository.clearAllNotifications() } }

    // ---- SGPA / CGPA Actions ----
    fun saveGradeRecord(label: String, credits: Double, sgpa: Double, isCurrent: Boolean = false) {
        viewModelScope.launch {
            repository.saveGradeRecord(
                SemesterGradeRecordEntity(
                    id = "gpa_${UUID.randomUUID().toString().take(8)}",
                    semesterLabel = label.ifBlank { "Semester" },
                    totalCredits = credits.coerceAtLeast(1.0),
                    sgpa = sgpa.coerceIn(0.0, 10.0),
                    isCurrent = isCurrent
                )
            )
            _banner.value = "Saved GPA record for $label."
        }
    }

    fun deleteGradeRecord(record: SemesterGradeRecordEntity) {
        viewModelScope.launch { repository.deleteGradeRecord(record) }
    }

    // ---- Community Class Updates ----
    fun submitClassUpdate(subjectCode: String, eventDate: String, type: String, message: String) {
        val profile = uiState.value.profile ?: return
        viewModelScope.launch {
            val ok = repository.submitClassUpdate(
                sectionKey = profile.sectionKey,
                subjectCode = subjectCode,
                eventDate = eventDate,
                updateType = type,
                message = message,
                authorName = profile.fullName.substringBefore(" ")
            )
            _banner.value = if (ok) {
                repository.logNotification(
                    category = "COMMUNITY",
                    title = "$subjectCode • $type",
                    body = message.ifBlank { "Unverified section update posted." },
                    deepLinkRoute = "tools",
                    dedupKey = "COMM_${subjectCode}_${eventDate}_$type"
                )
                "Posted unverified section update (never alters attendance automatically)."
            } else {
                "Similar update already posted for $subjectCode on $eventDate."
            }
        }
    }

    fun voteClassUpdate(item: CommunityClassUpdateEntity, vote: Int) {
        viewModelScope.launch { repository.voteClassUpdate(item, vote) }
    }

    fun withdrawClassUpdate(id: String) {
        viewModelScope.launch {
            repository.withdrawClassUpdate(id)
            _banner.value = "Update withdrawn."
        }
    }

    // ---- Friend Timetable Comparison ----
    fun addFriendTimetable(code: String) {
        viewModelScope.launch {
            val parsed = com.attendiq.core.common.FriendTimetableComparer.decodeShareCode(code)
            parsed.onSuccess { payload ->
                repository.saveFriendTimetable(
                    FriendTimetableEntity(
                        id = "fr_${UUID.randomUUID().toString().take(8)}",
                        displayLabel = payload.displayLabel,
                        branchSemSec = payload.branchSemSec,
                        shareCode = code.trim()
                    )
                )
                _banner.value = "Added ${payload.displayLabel}'s timetable for comparison!"
            }.onFailure { err ->
                _banner.value = err.message ?: "Invalid Bunkify timetable share code."
            }
        }
    }

    fun removeFriendTimetable(friend: FriendTimetableEntity) {
        viewModelScope.launch {
            repository.deleteFriendTimetable(friend)
            _banner.value = "Removed ${friend.displayLabel}'s shared timetable."
        }
    }

    // ---- Exam Revision Tasks & Assignment Subtasks ----
    fun addRevisionTask(examId: String, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.saveRevisionTask(ExamRevisionTaskEntity("rev_${UUID.randomUUID().toString().take(8)}", examId, title.trim()))
        }
    }
    fun toggleRevisionTask(id: String, done: Boolean) { viewModelScope.launch { repository.toggleRevisionTask(id, done) } }
    fun deleteRevisionTask(task: ExamRevisionTaskEntity) { viewModelScope.launch { repository.deleteRevisionTask(task) } }

    fun addAssignmentSubtask(assignmentId: String, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.saveSubtask(AssignmentSubtaskEntity("sub_${UUID.randomUUID().toString().take(8)}", assignmentId, title.trim()))
        }
    }
    fun toggleAssignmentSubtask(id: String, done: Boolean) { viewModelScope.launch { repository.toggleSubtask(id, done) } }
    fun deleteAssignmentSubtask(task: AssignmentSubtaskEntity) { viewModelScope.launch { repository.deleteSubtask(task) } }

    // ---- Multiple Academic Profiles & Semester Archive ----
    fun switchProfile(profileId: String) {
        viewModelScope.launch {
            repository.switchActiveProfile(profileId)
            AttendIQWidgetProvider.refresh(context)
            _banner.value = "Switched active academic profile."
        }
    }

    fun startNewSemesterProfile(branchCode: String, semNumber: Int, sectionName: String, labBatch: String, startIso: String, endIso: String, sessionName: String) {
        val current = uiState.value.profile ?: return
        viewModelScope.launch {
            repository.createArchivedAndNewProfile(
                current.copy(
                    branchCode = branchCode,
                    semesterNumber = semNumber,
                    sectionName = sectionName,
                    labBatch = labBatch,
                    selectedElectives = emptyList(),
                    sessionName = sessionName,
                    sessionStartDate = startIso,
                    sessionEndDate = endIso,
                    onboardingCompleted = true
                )
            )
            _banner.value = "Previous semester archived! Started $sessionName."
        }
    }

    // ---- Android Calendar Sync ----
    fun syncToDeviceCalendar() {
        viewModelScope.launch {
            val calendars = com.attendiq.core.data.CalendarSyncHelper.listWritableCalendars(context)
            if (calendars.isEmpty()) {
                _banner.value = "No writable calendar found or calendar permission not granted."
                return@launch
            }
            val res = com.attendiq.core.data.CalendarSyncHelper.syncUpcomingToCalendar(
                context = context,
                calendarId = calendars.first().first,
                instances = uiState.value.allInstances,
                holidays = uiState.value.holidays,
                exams = uiState.value.exams,
                assignments = uiState.value.assignments
            )
            _banner.value = res.fold(
                onSuccess = { it.message },
                onFailure = { "Calendar sync failed: ${it.message}" }
            )
        }
    }

    fun clearBunkifyCalendarEvents() {
        viewModelScope.launch {
            val removed = com.attendiq.core.data.CalendarSyncHelper.removeBunkifyEvents(context)
            _banner.value = "Removed $removed Bunkify-generated calendar event(s)."
        }
    }

    fun setPolicyMode(mode: AttendancePolicyMode) {
        val current = uiState.value.profile ?: return
        updateProfile(current.copy(policyMode = mode))
    }

    fun triggerCloudSync() {
        viewModelScope.launch {
            val res = cloudSync.syncNow()
            _banner.value = when (res) {
                is com.attendiq.core.data.CloudSyncResult.Success -> res.message
                is com.attendiq.core.data.CloudSyncResult.LocalOnly -> res.message
                is com.attendiq.core.data.CloudSyncResult.Error -> res.message
            }
        }
    }

    fun shareCsvExport() {
        viewModelScope.launch {
            val state = uiState.value
            val csv = ExportFormatter.buildAttendanceCsv(
                studentName = state.profile?.fullName ?: "Student",
                rollNumber = state.profile?.rollNumber ?: "",
                summaries = listOf(state.overallSummary) + state.subjectRows.map { it.summary },
                subjectNames = state.subjectRows.associate { it.subject.code to it.subject.name }
            )
            shareText(csv, "Bunkify_Attendance_Report.csv", "Share Attendance CSV")
        }
    }

    fun shareIcsExport() {
        viewModelScope.launch {
            val st = uiState.value
            val ics = ExportFormatter.buildIcsCalendar(
                instances = st.allInstances.take(250),
                holidayPairs = st.holidays.map { it.date to it.title },
                examItems = st.exams.map { Triple(it.examDate, "${it.subjectCode} • ${it.title}", it.room) }
            )
            shareText(ics, "Bunkify_Timetable.ics", "Export Academic Calendar (.ics)")
        }
    }

    fun shareJsonBackup() {
        viewModelScope.launch {
            val backup = repository.exportLocalBackupJson()
            shareText(backup, "Bunkify_Backup.json", "Save Local Backup JSON")
        }
    }

    fun restoreJsonBackup(raw: String) {
        viewModelScope.launch {
            val result = repository.restoreLocalBackupJson(raw)
            _banner.value = result.fold(
                onSuccess = { "Restored backup successfully ($it attendance records processed)." },
                onFailure = { "Invalid backup JSON: ${it.message}" }
            )
        }
    }

    fun deleteAllData() {
        viewModelScope.launch {
            repository.deleteAllUserData()
            AttendIQWidgetProvider.refresh(context)
            _banner.value = "All local attendance & profile data deleted."
        }
    }

    private fun shareText(content: String, fileHint: String, chooserTitle: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, fileHint)
            putExtra(Intent.EXTRA_TEXT, content)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private data class CoreBundle(
        val profile: StudentProfileModel?,
        val subjects: List<SubjectEntity>,
        val instances: List<LectureInstanceModel>,
        val baselines: List<AttendanceBaselineEntity>
    )

    private data class SecondaryBundle(
        val notes: List<LectureNoteEntity>,
        val assignments: List<AssignmentEntity>,
        val exams: List<ExaminationEntity>,
        val holidays: List<HolidayEntity>,
        val todos: List<TodoItemEntity>
    )

    private data class MetaBundle(
        val ambiguities: List<AmbiguityFlagEntity>,
        val communityReports: List<CommunityReportEntity>,
        val notifPref: NotificationPreferenceEntity,
        val appPrefs: AppPreferences,
        val dataset: TimetableDataset?
    )

    private data class TickerBundle(
        val banner: String?,
        val undo: Triple<String, AttendanceStatus?, String>?,
        val now: LocalDateTime,
        val filteredSlots: List<TimetableSlotModel>
    )

    private data class ExtraTail(
        val friends: List<FriendTimetableEntity>,
        val revisions: List<ExamRevisionTaskEntity>,
        val subtasks: List<AssignmentSubtaskEntity>,
        val profiles: List<AcademicProfileEntity>
    )

    private data class ExtraBundle(
        val notifications: List<NotificationHistoryEntity>,
        val unreadCount: Int,
        val gradeRecords: List<SemesterGradeRecordEntity>,
        val classUpdates: List<CommunityClassUpdateEntity>,
        val friends: List<FriendTimetableEntity>,
        val revisionTasks: List<ExamRevisionTaskEntity>,
        val subtasks: List<AssignmentSubtaskEntity>,
        val allProfiles: List<AcademicProfileEntity>
    )
}
