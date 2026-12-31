package com.attendiq.core.data

import android.content.Context
import com.attendiq.core.common.AttendanceCalculationEngine
import com.attendiq.core.common.CampusClock
import com.attendiq.core.database.AcademicProfileEntity
import com.attendiq.core.database.AcademicSessionEntity
import com.attendiq.core.database.AdvancedFeaturesDao
import com.attendiq.core.database.AmbiguityFlagEntity
import com.attendiq.core.database.AssignmentEntity
import com.attendiq.core.database.AssignmentSubtaskEntity
import com.attendiq.core.database.AttachmentEntity
import com.attendiq.core.database.AttendanceBaselineEntity
import com.attendiq.core.database.AttendanceRecordEntity
import com.attendiq.core.database.BranchEntity
import com.attendiq.core.database.CatalogDao
import com.attendiq.core.database.CommunityClassUpdateEntity
import com.attendiq.core.database.CommunityReportEntity
import com.attendiq.core.database.ExamRevisionTaskEntity
import com.attendiq.core.database.ExaminationEntity
import com.attendiq.core.database.FacultyEntity
import com.attendiq.core.database.FriendTimetableEntity
import com.attendiq.core.database.HolidayEntity
import com.attendiq.core.database.LabBatchEntity
import com.attendiq.core.database.LectureDao
import com.attendiq.core.database.LectureInstanceEntity
import com.attendiq.core.database.LectureNoteEntity
import com.attendiq.core.database.NotesDao
import com.attendiq.core.database.NotificationHistoryEntity
import com.attendiq.core.database.NotificationPreferenceEntity
import com.attendiq.core.database.ProductivityDao
import com.attendiq.core.database.ProfileDao
import com.attendiq.core.database.SectionEntity
import com.attendiq.core.database.SemesterEntity
import com.attendiq.core.database.SemesterGradeRecordEntity
import com.attendiq.core.database.StudentEntity
import com.attendiq.core.database.SubjectEntity
import com.attendiq.core.database.TimetableSlotEntity
import com.attendiq.core.database.TimetableVersionEntity
import com.attendiq.core.database.TodoItemEntity
import com.attendiq.core.model.AttendancePolicyMode
import com.attendiq.core.model.AttendanceStatus
import com.attendiq.core.model.HolidayType
import com.attendiq.core.model.LectureInstanceModel
import com.attendiq.core.model.LectureType
import com.attendiq.core.model.StudentProfileModel
import com.attendiq.core.model.TimetableDataset
import com.attendiq.core.model.TimetableSlotModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AttendIQRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val profileDao: ProfileDao,
    private val catalogDao: CatalogDao,
    private val lectureDao: LectureDao,
    private val notesDao: NotesDao,
    private val productivityDao: ProductivityDao,
    private val advancedDao: AdvancedFeaturesDao
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Volatile
    private var cachedDataset: TimetableDataset? = null

    suspend fun loadDataset(): TimetableDataset = withContext(Dispatchers.IO) {
        cachedDataset ?: run {
            val raw = context.assets.open("dtu_timetable_2026_27_v1.json").bufferedReader().use { it.readText() }
            json.decodeFromString<TimetableDataset>(raw).also { cachedDataset = it }
        }
    }

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        val ds = loadDataset()
        // Always ensure all 18 official DTU 2027 holidays are present (safe on v1->v2 upgrade)
        productivityDao.insertHolidaysIgnore(
            ds.defaultHolidays.mapIndexed { idx, h ->
                HolidayEntity(
                    id = "HOL_DTU_${h.date}_$idx",
                    date = h.date,
                    title = h.title,
                    type = h.type.name,
                    note = h.note
                )
            }
        )
        // Always update AMB-06 metadata flag smoothly
        ds.ambiguities.find { it.id == "AMB-06" }?.let { amb ->
            catalogDao.insertAmbiguityFlags(
                listOf(
                    AmbiguityFlagEntity(
                        id = amb.id,
                        title = amb.title,
                        subjectCode = amb.subjectCode,
                        sectionKey = amb.sectionKey,
                        batchGroup = amb.batchGroup,
                        description = amb.description,
                        sourceA = amb.sourceA,
                        sourceB = amb.sourceB,
                        recommendedResolution = amb.recommendedResolution,
                        severity = amb.severity
                    )
                )
            )
        }
        // Clean up any future unmarked regular lectures that landed on newly added DTU holidays
        val holidayDates = ds.defaultHolidays.map { it.date }.distinct()
        if (holidayDates.isNotEmpty()) {
            lectureDao.deleteUnmarkedOnDates(holidayDates)
        }
        if (catalogDao.countSlots() > 0) return@withContext

        val branches = ds.sections.map {
            BranchEntity(code = it.branchCode, name = it.branchName, department = ds.department)
        }.distinctBy { it.code }
        catalogDao.insertBranches(branches)

        val semesters = ds.sections.map {
            SemesterEntity(id = "SEM_${it.semesterNumber}", number = it.semesterNumber, yearLabel = it.yearLabel)
        }.distinctBy { it.id }
        catalogDao.insertSemesters(semesters)

        catalogDao.insertSections(
            ds.sections.map {
                SectionEntity(
                    key = it.key,
                    branchCode = it.branchCode,
                    semesterId = "SEM_${it.semesterNumber}",
                    semesterNumber = it.semesterNumber,
                    sectionName = it.sectionName
                )
            }
        )

        val batches = ds.sections.flatMap { sec ->
            sec.batches.map { b -> LabBatchEntity(id = "${sec.key}_$b", sectionKey = sec.key, batchName = b) }
        }
        catalogDao.insertLabBatches(batches)

        val sessionId = "DTU_EVEN_2026_27"
        catalogDao.insertSessions(
            listOf(
                AcademicSessionEntity(
                    id = sessionId,
                    name = ds.sessionName,
                    startDate = ds.defaultStartDate,
                    endDate = ds.defaultEndDate,
                    effectiveFrom = ds.effectiveFrom,
                    isActive = true
                )
            )
        )

        catalogDao.insertFaculties(
            ds.faculties.map { FacultyEntity(it.code, it.fullName, it.isPhdScholar, it.isTba) }
        )

        catalogDao.insertSubjects(
            ds.subjects.map {
                SubjectEntity(
                    id = it.id,
                    code = it.code,
                    name = it.name,
                    shortName = it.shortName,
                    branchCode = it.branchCode,
                    semesterNumber = it.semesterNumber,
                    isElective = it.isElective,
                    electiveGroup = it.electiveGroup,
                    colorHex = it.colorHex,
                    targetPercentage = it.targetPercentage,
                    credits = it.credits,
                    notes = it.notes
                )
            }
        )

        val versionId = "${sessionId}_${ds.version}"
        catalogDao.insertTimetableVersion(
            TimetableVersionEntity(
                id = versionId,
                versionCode = ds.version,
                sessionId = sessionId,
                effectiveFrom = ds.effectiveFrom,
                sourceSummary = ds.sourceFiles.joinToString("; ")
            )
        )

        catalogDao.insertTimetableSlots(
            ds.slots.map {
                TimetableSlotEntity(
                    id = it.id,
                    versionId = versionId,
                    sectionKey = it.sectionKey,
                    branchCode = it.branchCode,
                    semesterNumber = it.semesterNumber,
                    sectionName = it.sectionName,
                    subjectCode = it.subjectCode,
                    subjectName = it.subjectName,
                    lectureType = it.lectureType.name,
                    dayOfWeek = it.dayOfWeek,
                    startTime = it.startTime,
                    endTime = it.endTime,
                    room = it.room,
                    facultyCodesCsv = it.facultyCodes.joinToString(","),
                    facultyNamesCsv = it.facultyNames.joinToString("|"),
                    batchGroup = it.batchGroup,
                    electiveGroup = it.electiveGroup,
                    alternateWeekParity = it.alternateWeekParity,
                    ambiguityFlag = it.ambiguityFlag,
                    sourceRef = it.sourceRef
                )
            }
        )

        catalogDao.insertAmbiguityFlags(
            ds.ambiguities.map {
                AmbiguityFlagEntity(
                    id = it.id,
                    title = it.title,
                    subjectCode = it.subjectCode,
                    sectionKey = it.sectionKey,
                    batchGroup = it.batchGroup,
                    description = it.description,
                    sourceA = it.sourceA,
                    sourceB = it.sourceB,
                    recommendedResolution = it.recommendedResolution,
                    severity = it.severity
                )
            }
        )

        productivityDao.insertHolidaysIgnore(
            ds.defaultHolidays.mapIndexed { idx, h ->
                HolidayEntity(
                    id = "HOL_${idx}_${h.date}",
                    date = h.date,
                    title = h.title,
                    type = h.type.name,
                    note = h.note
                )
            }
        )

        if (productivityDao.getNotificationPref() == null) {
            productivityDao.upsertNotificationPref(NotificationPreferenceEntity())
        }
    }

    fun observeActiveProfile(): Flow<StudentProfileModel?> =
        combine(profileDao.observeStudent(), profileDao.observeActiveProfile()) { student, profile ->
            profile?.let {
                StudentProfileModel(
                    id = it.id,
                    fullName = student?.fullName ?: "Student",
                    rollNumber = student?.rollNumber ?: "",
                    email = student?.email ?: "",
                    branchCode = it.branchCode,
                    academicYear = it.academicYear,
                    semesterNumber = it.semesterNumber,
                    sectionName = it.sectionName,
                    labBatch = it.labBatch,
                    selectedElectives = it.selectedElectivesCsv.split(",").filter { s -> s.isNotBlank() },
                    sessionName = it.sessionName,
                    sessionStartDate = it.sessionStartDate,
                    sessionEndDate = it.sessionEndDate,
                    targetPercentage = it.targetPercentage,
                    policyMode = runCatching { AttendancePolicyMode.valueOf(it.policyMode) }
                        .getOrDefault(AttendancePolicyMode.COMBINED),
                    cloudSyncEnabled = it.cloudSyncEnabled,
                    onboardingCompleted = it.onboardingCompleted
                )
            }
        }

    suspend fun getActiveProfileOnce(): StudentProfileModel? {
        val student = profileDao.getStudent()
        val p = profileDao.getActiveProfile() ?: return null
        return StudentProfileModel(
            id = p.id,
            fullName = student?.fullName ?: "Student",
            rollNumber = student?.rollNumber ?: "",
            email = student?.email ?: "",
            branchCode = p.branchCode,
            academicYear = p.academicYear,
            semesterNumber = p.semesterNumber,
            sectionName = p.sectionName,
            labBatch = p.labBatch,
            selectedElectives = p.selectedElectivesCsv.split(",").filter { it.isNotBlank() },
            sessionName = p.sessionName,
            sessionStartDate = p.sessionStartDate,
            sessionEndDate = p.sessionEndDate,
            targetPercentage = p.targetPercentage,
            policyMode = runCatching { AttendancePolicyMode.valueOf(p.policyMode) }
                .getOrDefault(AttendancePolicyMode.COMBINED),
            cloudSyncEnabled = p.cloudSyncEnabled,
            onboardingCompleted = p.onboardingCompleted
        )
    }

    suspend fun saveProfileAndGenerateSchedule(
        profile: StudentProfileModel,
        preservePastMarkedRecords: Boolean = true
    ) = withContext(Dispatchers.IO) {
        ensureSeeded()
        val studentId = "local-student"
        profileDao.upsertStudent(
            StudentEntity(
                id = studentId,
                fullName = profile.fullName.trim().ifBlank { "Student" },
                rollNumber = profile.rollNumber.trim(),
                email = profile.email.trim()
            )
        )
        profileDao.upsertProfile(
            AcademicProfileEntity(
                id = profile.id.ifBlank { "active-profile" },
                studentId = studentId,
                branchCode = profile.branchCode,
                academicYear = profile.academicYear,
                semesterNumber = profile.semesterNumber,
                sectionName = profile.sectionName,
                sectionKey = profile.sectionKey,
                labBatch = profile.labBatch,
                selectedElectivesCsv = profile.selectedElectives.joinToString(","),
                sessionId = "DTU_EVEN_2026_27",
                sessionName = profile.sessionName,
                sessionStartDate = profile.sessionStartDate,
                sessionEndDate = profile.sessionEndDate,
                targetPercentage = profile.targetPercentage.coerceIn(50.0, 99.0),
                policyMode = profile.policyMode.name,
                cloudSyncEnabled = profile.cloudSyncEnabled,
                onboardingCompleted = true,
                isActive = true,
                updatedAt = System.currentTimeMillis()
            )
        )
        if (preservePastMarkedRecords) {
            // Remove all unmarked regular instances (keeping every marked record, note & extra class safe!)
            // so changing electives, batch, or session end date never leaves stale/unselected classes behind.
            lectureDao.deleteAllUnmarkedRegularInstances()
            lectureDao.deleteUnmarkedAfterEndDate(profile.sessionEndDate)
        }
        regenerateInstancesForProfile(profile)
    }

    suspend fun regenerateInstancesForProfile(profile: StudentProfileModel) = withContext(Dispatchers.IO) {
        val slots = catalogDao.getSlotsForSection(profile.sectionKey, profile.semesterNumber).map { it.toModel() }
        val colors = catalogDao.getAllSubjects().associate { it.code to it.colorHex }
        val holidays = productivityDao.getHolidaysOnce().map {
            it.date to runCatching { HolidayType.valueOf(it.type) }.getOrDefault(HolidayType.PUBLIC)
        }
        val generated = LectureInstanceGenerator.generate(slots, profile, colors, holidays)
        lectureDao.insertInstancesIgnore(
            generated.map {
                LectureInstanceEntity(
                    id = it.id,
                    timetableSlotId = it.timetableSlotId,
                    sectionKey = it.sectionKey,
                    subjectCode = it.subjectCode,
                    subjectName = it.subjectName,
                    lectureType = it.lectureType.name,
                    date = it.date,
                    startTime = it.startTime,
                    endTime = it.endTime,
                    room = it.room,
                    facultyName = it.facultyName,
                    batchGroup = it.batchGroup,
                    electiveGroup = it.electiveGroup,
                    isExtraClass = it.isExtraClass,
                    ambiguityNote = it.ambiguityNote,
                    colorHex = it.colorHex
                )
            }
        )
    }

    fun observeLectureInstances(): Flow<List<LectureInstanceModel>> =
        combine(
            lectureDao.observeAllInstances(),
            lectureDao.observeAllAttendance(),
            notesDao.observeAllNotes(),
            productivityDao.observeHolidays()
        ) { instances, records, notes, holidays ->
            val recordMap = records.associateBy { it.lectureInstanceId }
            val noteCounts = notes.mapNotNull { it.lectureInstanceId }.groupingBy { it }.eachCount()
            val holidayDates = holidays
                .filter { it.type == HolidayType.PUBLIC.name || it.type == HolidayType.ACADEMIC_BREAK.name }
                .map { it.date }
                .toSet()
            val now = CampusClock.nowDateTime()
            instances.map { e ->
                val rec = recordMap[e.id]
                val status = rec?.let {
                    runCatching { AttendanceStatus.valueOf(it.status) }.getOrDefault(AttendanceStatus.NOT_CONFIRMED)
                } ?: AttendanceStatus.NOT_CONFIRMED
                val base = LectureInstanceModel(
                    id = e.id,
                    timetableSlotId = e.timetableSlotId,
                    sectionKey = e.sectionKey,
                    subjectCode = e.subjectCode,
                    subjectName = e.subjectName,
                    lectureType = runCatching { LectureType.valueOf(e.lectureType) }.getOrDefault(LectureType.THEORY),
                    date = e.date,
                    startTime = e.startTime,
                    endTime = e.endTime,
                    room = e.room,
                    facultyName = e.facultyName,
                    batchGroup = e.batchGroup,
                    electiveGroup = e.electiveGroup,
                    status = status,
                    isExtraClass = e.isExtraClass,
                    rescheduledToInstanceId = e.rescheduledToInstanceId,
                    rescheduledFromInstanceId = e.rescheduledFromInstanceId,
                    ambiguityNote = e.ambiguityNote,
                    colorHex = e.colorHex,
                    markedAtEpochMillis = rec?.markedAt,
                    noteCount = noteCounts[e.id] ?: 0
                )
                base.copy(lifecycle = AttendanceCalculationEngine.resolveLifecycle(base, now, holidayDates))
            }
        }

    suspend fun markAttendance(
        lectureInstanceId: String,
        status: AttendanceStatus,
        reason: String? = null,
        source: String = "USER"
    ): Result<AttendanceStatus?> = withContext(Dispatchers.IO) {
        val instance = lectureDao.getInstanceById(lectureInstanceId)
            ?: return@withContext Result.failure(IllegalArgumentException("Lecture not found."))
        val holidayDates = productivityDao.getHolidaysOnce()
            .filter { it.type == HolidayType.PUBLIC.name || it.type == HolidayType.ACADEMIC_BREAK.name }
            .map { it.date }
            .toSet()

        val model = LectureInstanceModel(
            id = instance.id,
            timetableSlotId = instance.timetableSlotId,
            sectionKey = instance.sectionKey,
            subjectCode = instance.subjectCode,
            subjectName = instance.subjectName,
            lectureType = runCatching { LectureType.valueOf(instance.lectureType) }.getOrDefault(LectureType.THEORY),
            date = instance.date,
            startTime = instance.startTime,
            endTime = instance.endTime,
            room = instance.room,
            facultyName = instance.facultyName,
            isExtraClass = instance.isExtraClass
        )

        // STRICT REPOSITORY-LAYER TIME LOCK (cannot be bypassed via UI, Notification, Widget or bulk action!)
        if (!AttendanceCalculationEngine.canMarkStatus(model, status, CampusClock.nowDateTime(), holidayDates)) {
            val info = AttendanceCalculationEngine.getLockInfo(model, CampusClock.nowDateTime(), holidayDates)
            return@withContext Result.failure(IllegalStateException(info.lockMessage))
        }

        val existing = lectureDao.getAttendanceForInstance(lectureInstanceId)
        val previousStatus = existing?.let { runCatching { AttendanceStatus.valueOf(it.status) }.getOrNull() }
        val recordId = existing?.id ?: "att_$lectureInstanceId"
        lectureDao.upsertAttendance(
            AttendanceRecordEntity(
                id = recordId,
                lectureInstanceId = lectureInstanceId,
                subjectCode = instance.subjectCode,
                status = status.name,
                reason = reason,
                source = source,
                markedAt = existing?.markedAt ?: System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
        Result.success(previousStatus)
    }

    suspend fun undoAttendance(lectureInstanceId: String, previousStatus: AttendanceStatus?) = withContext(Dispatchers.IO) {
        if (previousStatus == null || previousStatus == AttendanceStatus.NOT_CONFIRMED) {
            lectureDao.deleteAttendanceForInstance(lectureInstanceId)
        } else {
            markAttendance(lectureInstanceId, previousStatus, reason = "Undo restore", source = "UNDO")
        }
    }

    suspend fun getFilteredSlotsForProfile(profile: StudentProfileModel): List<TimetableSlotModel> =
        withContext(Dispatchers.IO) {
            val all = catalogDao.getSlotsForSection(profile.sectionKey, profile.semesterNumber).map { it.toModel() }
            LectureInstanceGenerator.filterSlotsForProfile(all, profile)
        }

    suspend fun rescheduleLecture(
        originalInstanceId: String,
        newDate: String,
        newStartTime: String,
        newEndTime: String,
        newRoom: String? = null,
        reason: String = "Rescheduled"
    ) = withContext(Dispatchers.IO) {
        val original = lectureDao.getInstanceById(originalInstanceId) ?: return@withContext
        val newId = "resched_${UUID.randomUUID().toString().take(8)}"
        lectureDao.upsertInstance(
            original.copy(
                id = newId,
                timetableSlotId = null,
                date = newDate,
                startTime = newStartTime,
                endTime = newEndTime,
                room = newRoom?.ifBlank { original.room } ?: original.room,
                isExtraClass = true,
                rescheduledFromInstanceId = originalInstanceId,
                rescheduledToInstanceId = null
            )
        )
        lectureDao.linkRescheduledTo(originalInstanceId, newId)
        markAttendance(originalInstanceId, AttendanceStatus.RESCHEDULED, reason = reason, source = "RESCHEDULE")
    }

    suspend fun addExtraLecture(
        subjectCode: String,
        lectureType: LectureType,
        date: String,
        startTime: String,
        endTime: String,
        room: String,
        facultyName: String
    ) = withContext(Dispatchers.IO) {
        val profile = getActiveProfileOnce() ?: return@withContext
        val subject = catalogDao.getSubjectByCode(subjectCode)
        lectureDao.upsertInstance(
            LectureInstanceEntity(
                id = "extra_${UUID.randomUUID().toString().take(8)}",
                timetableSlotId = null,
                sectionKey = profile.sectionKey,
                subjectCode = subjectCode,
                subjectName = subject?.name ?: subjectCode,
                lectureType = lectureType.name,
                date = date,
                startTime = startTime,
                endTime = endTime,
                room = room.ifBlank { "TBA" },
                facultyName = facultyName.ifBlank { "TBA" },
                batchGroup = null,
                electiveGroup = null,
                isExtraClass = true,
                colorHex = subject?.colorHex ?: 0xFF6366F1L
            )
        )
    }

    suspend fun updateInstanceDetails(instanceId: String, room: String, faculty: String) {
        lectureDao.updateInstanceDetails(instanceId, room, faculty)
    }

    fun observeSubjects() = catalogDao.observeSubjects()
    fun observeBaselines(profileId: String) = profileDao.observeBaselines(profileId)

    suspend fun saveBaseline(profileId: String, subjectCode: String, attended: Int, conducted: Int) {
        val safeA = attended.coerceAtLeast(0)
        val safeC = conducted.coerceAtLeast(safeA)
        profileDao.upsertBaseline(
            AttendanceBaselineEntity(
                id = "${profileId}_$subjectCode",
                profileId = profileId,
                subjectCode = subjectCode,
                attendedCount = safeA,
                conductedCount = safeC,
                asOfDate = CampusClock.today().format(CampusClock.DATE_FMT),
                note = "Mid-semester baseline import"
            )
        )
    }

    suspend fun updateSubjectTarget(subjectCode: String, target: Double) {
        catalogDao.updateSubjectTarget(subjectCode, target.coerceIn(50.0, 99.0))
    }

    // Notes & attachments
    fun observeAllNotes() = notesDao.observeAllNotes()
    fun observeNotesForSubject(subjectCode: String) = notesDao.observeNotesForSubject(subjectCode)
    fun searchNotes(query: String) = notesDao.searchNotes(query)
    fun observeAttachments(noteId: String) = notesDao.observeAttachments(noteId)

    suspend fun saveNote(note: LectureNoteEntity) = notesDao.upsertNote(note)
    suspend fun deleteNote(note: LectureNoteEntity) = notesDao.deleteNote(note)
    suspend fun addAttachment(noteId: String, displayName: String, mimeType: String, uriString: String) {
        notesDao.upsertAttachment(
            AttachmentEntity(
                id = "attch_${UUID.randomUUID().toString().take(8)}",
                noteId = noteId,
                displayName = displayName,
                mimeType = mimeType,
                uriString = uriString
            )
        )
    }

    // Assignments, exams, holidays, todos, community reports, ambiguities
    fun observeAssignments() = productivityDao.observeAssignments()
    suspend fun saveAssignment(item: AssignmentEntity) = productivityDao.upsertAssignment(item)
    suspend fun deleteAssignment(item: AssignmentEntity) = productivityDao.deleteAssignment(item)
    suspend fun updateAssignmentStatus(id: String, status: String) = productivityDao.updateAssignmentStatus(id, status)

    fun observeExams() = productivityDao.observeExams()
    suspend fun saveExam(item: ExaminationEntity) = productivityDao.upsertExam(item)
    suspend fun deleteExam(item: ExaminationEntity) = productivityDao.deleteExam(item)

    fun observeHolidays() = productivityDao.observeHolidays()
    suspend fun saveHoliday(item: HolidayEntity) {
        productivityDao.upsertHoliday(item)
        lectureDao.deleteUnmarkedOnDates(listOf(item.date))
    }
    suspend fun deleteHoliday(item: HolidayEntity) = productivityDao.deleteHoliday(item)

    fun observeTodos() = productivityDao.observeTodos()
    suspend fun saveTodo(item: TodoItemEntity) = productivityDao.upsertTodo(item)
    suspend fun toggleTodo(id: String, done: Boolean) = productivityDao.toggleTodo(id, done)
    suspend fun deleteTodo(item: TodoItemEntity) = productivityDao.deleteTodo(item)

    fun observeAmbiguities() = catalogDao.observeAmbiguityFlags()
    suspend fun resolveAmbiguity(id: String, resolved: Boolean, note: String?) =
        catalogDao.updateAmbiguityResolution(id, resolved, note)

    fun observeCommunityReports() = productivityDao.observeCommunityReports()
    suspend fun submitCommunityReport(report: CommunityReportEntity) = productivityDao.upsertCommunityReport(report)
    suspend fun updateCommunityReportStatus(id: String, status: String) =
        productivityDao.updateCommunityReportStatus(id, status)

    fun observeNotificationPref() = productivityDao.observeNotificationPref()
    suspend fun saveNotificationPref(pref: NotificationPreferenceEntity) = productivityDao.upsertNotificationPref(pref)

    suspend fun getNextUpcomingInstancesForReminders(limit: Int = 25): List<LectureInstanceModel> {
        val profile = getActiveProfileOnce() ?: return emptyList()
        val today = CampusClock.today().format(CampusClock.DATE_FMT)
        val holidayDates = productivityDao.getHolidaysOnce()
            .filter { it.type == HolidayType.PUBLIC.name || it.type == HolidayType.ACADEMIC_BREAK.name }
            .map { it.date }
            .toSet()
        val cancelledIds = lectureDao.getAllAttendanceOnce()
            .filter { it.status == AttendanceStatus.CANCELLED.name || it.status == AttendanceStatus.RESCHEDULED.name }
            .map { it.lectureInstanceId }
            .toSet()
        return lectureDao.getUpcomingInstances(profile.sectionKey, today)
            .filter { it.date <= profile.sessionEndDate }
            .filter { it.isExtraClass || it.date !in holidayDates }
            .filter { it.id !in cancelledIds }
            .take(limit)
            .map { e ->
                LectureInstanceModel(
                    id = e.id,
                    timetableSlotId = e.timetableSlotId,
                    sectionKey = e.sectionKey,
                    subjectCode = e.subjectCode,
                    subjectName = e.subjectName,
                    lectureType = runCatching { LectureType.valueOf(e.lectureType) }.getOrDefault(LectureType.THEORY),
                    date = e.date,
                    startTime = e.startTime,
                    endTime = e.endTime,
                    room = e.room,
                    facultyName = e.facultyName,
                    batchGroup = e.batchGroup,
                    electiveGroup = e.electiveGroup,
                    isExtraClass = e.isExtraClass,
                    colorHex = e.colorHex
                )
            }
    }

    suspend fun exportLocalBackupJson(): String = withContext(Dispatchers.IO) {
        val profile = getActiveProfileOnce()
        val payload = LocalBackupPayload(
            exportedAt = ExportFormatter.nowIso(),
            profileJson = if (profile != null) json.encodeToString(profile) else "{}",
            attendanceRecords = lectureDao.getAllAttendanceOnce().map {
                BackupAttendanceItem(it.lectureInstanceId, it.subjectCode, it.status, it.reason, it.markedAt)
            },
            notes = notesDao.getAllNotesOnce().map {
                BackupNoteItem(
                    it.id, it.lectureInstanceId, it.subjectCode, it.subjectName,
                    it.facultyName, it.date, it.title, it.content, it.understandingRating,
                    it.doubts, it.importantTopics, it.homeworkAssigned, it.isBookmarked
                )
            },
            holidays = productivityDao.getHolidaysOnce().map {
                BackupHolidayItem(it.id, it.date, it.title, it.type, it.note)
            }
        )
        ExportFormatter.encodeBackup(payload)
    }

    suspend fun restoreLocalBackupJson(rawJson: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = ExportFormatter.decodeBackup(rawJson)
            if (payload.profileJson.length > 5) {
                val restoredProfile = json.decodeFromString<StudentProfileModel>(payload.profileJson)
                saveProfileAndGenerateSchedule(restoredProfile, preservePastMarkedRecords = true)
            }
            payload.holidays.forEach {
                productivityDao.upsertHoliday(HolidayEntity(it.id, it.date, it.title, it.type, it.note))
            }
            var count = 0
            payload.attendanceRecords.forEach { rec ->
                if (lectureDao.getInstanceById(rec.lectureInstanceId) != null) {
                    lectureDao.upsertAttendance(
                        AttendanceRecordEntity(
                            id = "att_${rec.lectureInstanceId}",
                            lectureInstanceId = rec.lectureInstanceId,
                            subjectCode = rec.subjectCode,
                            status = rec.status,
                            reason = rec.reason,
                            source = "BACKUP_RESTORE",
                            markedAt = rec.markedAt
                        )
                    )
                    count++
                }
            }
            payload.notes.forEach { n ->
                notesDao.upsertNote(
                    LectureNoteEntity(
                        id = n.id,
                        lectureInstanceId = n.lectureInstanceId,
                        subjectCode = n.subjectCode,
                        subjectName = n.subjectName,
                        facultyName = n.facultyName,
                        date = n.date,
                        title = n.title,
                        content = n.content,
                        understandingRating = n.understandingRating,
                        doubts = n.doubts,
                        importantTopics = n.importantTopics,
                        homeworkAssigned = n.homeworkAssigned,
                        isBookmarked = n.isBookmarked
                    )
                )
            }
            count
        }
    }

    suspend fun deleteAllUserData() = withContext(Dispatchers.IO) {
        lectureDao.clearAllAttendance()
        lectureDao.clearAllInstances()
        profileDao.deleteAllStudents()
        advancedDao.clearAllNotifications()
    }

    // ---- Multi-Profile & Semester Archive ----
    fun observeAllProfiles(): Flow<List<AcademicProfileEntity>> = profileDao.observeAllProfiles()

    suspend fun switchActiveProfile(profileId: String) = withContext(Dispatchers.IO) {
        val all = profileDao.observeAllProfiles().first()
        val target = all.firstOrNull { it.id == profileId } ?: return@withContext
        profileDao.deactivateAllProfiles()
        profileDao.upsertProfile(target.copy(isActive = true, updatedAt = System.currentTimeMillis()))
    }

    suspend fun createArchivedAndNewProfile(newProfile: StudentProfileModel) = withContext(Dispatchers.IO) {
        profileDao.deactivateAllProfiles()
        saveProfileAndGenerateSchedule(
            newProfile.copy(id = "profile_${UUID.randomUUID().toString().take(8)}"),
            preservePastMarkedRecords = true
        )
    }

    // ---- Notification Center History ----
    fun observeNotifications(): Flow<List<NotificationHistoryEntity>> = advancedDao.observeNotifications()
    fun observeUnreadNotificationCount(): Flow<Int> = advancedDao.observeUnreadNotificationCount()

    suspend fun logNotification(
        category: String,
        title: String,
        body: String,
        deepLinkRoute: String = "home",
        dedupKey: String = "${category}_${title}_${CampusClock.today()}"
    ) = withContext(Dispatchers.IO) {
        advancedDao.insertNotification(
            NotificationHistoryEntity(
                id = "ntf_${UUID.randomUUID().toString().take(10)}",
                category = category,
                title = title,
                body = body,
                deepLinkRoute = deepLinkRoute,
                dedupKey = dedupKey
            )
        )
    }

    suspend fun markNotificationRead(id: String) = advancedDao.markNotificationRead(id)
    suspend fun markAllNotificationsRead() = advancedDao.markAllNotificationsRead()
    suspend fun cleanupOldNotifications(daysOld: Long = 30L) =
        advancedDao.deleteOldNotifications(System.currentTimeMillis() - daysOld * 86_400_000L)
    suspend fun clearAllNotifications() = advancedDao.clearAllNotifications()

    // ---- SGPA / CGPA Records ----
    fun observeGradeRecords(): Flow<List<SemesterGradeRecordEntity>> = advancedDao.observeGradeRecords()
    suspend fun saveGradeRecord(record: SemesterGradeRecordEntity) = advancedDao.upsertGradeRecord(record)
    suspend fun deleteGradeRecord(record: SemesterGradeRecordEntity) = advancedDao.deleteGradeRecord(record)

    // ---- Section-Based Community Class Updates ----
    fun observeActiveClassUpdates(): Flow<List<CommunityClassUpdateEntity>> =
        advancedDao.observeActiveClassUpdates(System.currentTimeMillis())

    suspend fun submitClassUpdate(
        sectionKey: String,
        subjectCode: String,
        eventDate: String,
        updateType: String,
        message: String,
        authorName: String
    ): Boolean = withContext(Dispatchers.IO) {
        val dedupKey = "${sectionKey}_${subjectCode}_${eventDate}_${updateType}"
        val inserted = advancedDao.insertClassUpdate(
            CommunityClassUpdateEntity(
                id = "upd_${UUID.randomUUID().toString().take(10)}",
                sectionKey = sectionKey,
                subjectCode = subjectCode,
                eventDate = eventDate,
                updateType = updateType,
                message = message.trim(),
                authorName = authorName.ifBlank { "Student" },
                isMine = true,
                confirmVotes = 1,
                disputeVotes = 0,
                myVote = 1,
                isVerifiedAdmin = false,
                dedupKey = dedupKey
            )
        )
        inserted != -1L
    }

    suspend fun voteClassUpdate(item: CommunityClassUpdateEntity, vote: Int) = withContext(Dispatchers.IO) {
        // vote: 1 = confirm, -1 = dispute, toggles off if tapped again
        val newVote = if (item.myVote == vote) 0 else vote
        var c = item.confirmVotes
        var d = item.disputeVotes
        if (item.myVote == 1) c = (c - 1).coerceAtLeast(0)
        if (item.myVote == -1) d = (d - 1).coerceAtLeast(0)
        if (newVote == 1) c++
        if (newVote == -1) d++
        advancedDao.updateClassUpdateVote(item.id, c, d, newVote)
    }

    suspend fun withdrawClassUpdate(id: String) = advancedDao.withdrawClassUpdate(id)

    // ---- Friend Timetables (Opt-in, revocable) ----
    fun observeFriendTimetables(): Flow<List<FriendTimetableEntity>> = advancedDao.observeFriendTimetables()
    suspend fun saveFriendTimetable(friend: FriendTimetableEntity) = advancedDao.upsertFriendTimetable(friend)
    suspend fun deleteFriendTimetable(friend: FriendTimetableEntity) = advancedDao.deleteFriendTimetable(friend)

    // ---- Exam Revision Tasks ----
    fun observeAllRevisionTasks(): Flow<List<ExamRevisionTaskEntity>> = advancedDao.observeAllRevisionTasks()
    suspend fun saveRevisionTask(task: ExamRevisionTaskEntity) = advancedDao.upsertRevisionTask(task)
    suspend fun toggleRevisionTask(id: String, done: Boolean) = advancedDao.toggleRevisionTask(id, done)
    suspend fun deleteRevisionTask(task: ExamRevisionTaskEntity) = advancedDao.deleteRevisionTask(task)

    // ---- Assignment Subtasks ----
    fun observeAllSubtasks(): Flow<List<AssignmentSubtaskEntity>> = advancedDao.observeAllSubtasks()
    suspend fun saveSubtask(task: AssignmentSubtaskEntity) = advancedDao.upsertSubtask(task)
    suspend fun toggleSubtask(id: String, done: Boolean) = advancedDao.toggleSubtask(id, done)
    suspend fun deleteSubtask(task: AssignmentSubtaskEntity) = advancedDao.deleteSubtask(task)

    private fun TimetableSlotEntity.toModel(): TimetableSlotModel = TimetableSlotModel(
        id = id,
        sectionKey = sectionKey,
        branchCode = branchCode,
        semesterNumber = semesterNumber,
        sectionName = sectionName,
        subjectCode = subjectCode,
        subjectName = subjectName,
        lectureType = runCatching { LectureType.valueOf(lectureType) }.getOrDefault(LectureType.THEORY),
        dayOfWeek = dayOfWeek,
        startTime = startTime,
        endTime = endTime,
        room = room,
        facultyCodes = facultyCodesCsv.split(",").filter { it.isNotBlank() },
        facultyNames = facultyNamesCsv.split("|").filter { it.isNotBlank() },
        batchGroup = batchGroup,
        electiveGroup = electiveGroup,
        alternateWeekParity = alternateWeekParity,
        ambiguityFlag = ambiguityFlag,
        sourceRef = sourceRef
    )
}
