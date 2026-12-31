package com.attendiq.core.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudent(student: StudentEntity)

    @Query("SELECT * FROM students LIMIT 1")
    fun observeStudent(): Flow<StudentEntity?>

    @Query("SELECT * FROM students LIMIT 1")
    suspend fun getStudent(): StudentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: AcademicProfileEntity)

    @Query("SELECT * FROM academic_profiles WHERE isActive = 1 LIMIT 1")
    fun observeActiveProfile(): Flow<AcademicProfileEntity?>

    @Query("SELECT * FROM academic_profiles WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveProfile(): AcademicProfileEntity?

    @Query("SELECT * FROM academic_profiles ORDER BY updatedAt DESC")
    fun observeAllProfiles(): Flow<List<AcademicProfileEntity>>

    @Query("UPDATE academic_profiles SET isActive = 0")
    suspend fun deactivateAllProfiles()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPolicy(policy: AttendancePolicyEntity)

    @Query("SELECT * FROM attendance_policies WHERE profileId = :profileId")
    fun observePolicies(profileId: String): Flow<List<AttendancePolicyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBaseline(baseline: AttendanceBaselineEntity)

    @Query("SELECT * FROM attendance_baselines WHERE profileId = :profileId")
    fun observeBaselines(profileId: String): Flow<List<AttendanceBaselineEntity>>

    @Query("SELECT * FROM attendance_baselines WHERE profileId = :profileId")
    suspend fun getBaselines(profileId: String): List<AttendanceBaselineEntity>

    @Query("DELETE FROM students")
    suspend fun deleteAllStudents()
}

@Dao
interface CatalogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBranches(items: List<BranchEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSemesters(items: List<SemesterEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSections(items: List<SectionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLabBatches(items: List<LabBatchEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(items: List<AcademicSessionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubjects(items: List<SubjectEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFaculties(items: List<FacultyEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimetableVersion(version: TimetableVersionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimetableSlots(items: List<TimetableSlotEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAmbiguityFlags(items: List<AmbiguityFlagEntity>)

    @Query("SELECT COUNT(*) FROM timetable_slots")
    suspend fun countSlots(): Int

    @Query("SELECT * FROM subjects ORDER BY code ASC")
    fun observeSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects WHERE code = :code LIMIT 1")
    suspend fun getSubjectByCode(code: String): SubjectEntity?

    @Query("SELECT * FROM subjects")
    suspend fun getAllSubjects(): List<SubjectEntity>

    @Query("SELECT * FROM timetable_slots WHERE sectionKey = :sectionKey OR (:sem = 6 AND sectionKey = 'IT_S6_A' AND electiveGroup IS NOT NULL) ORDER BY dayOfWeek, startTime")
    suspend fun getSlotsForSection(sectionKey: String, sem: Int): List<TimetableSlotEntity>

    @Query("SELECT * FROM timetable_slots WHERE subjectCode = :subjectCode ORDER BY dayOfWeek, startTime")
    fun observeSlotsForSubject(subjectCode: String): Flow<List<TimetableSlotEntity>>

    @Query("SELECT * FROM ambiguity_flags ORDER BY CASE severity WHEN 'HIGH' THEN 0 WHEN 'WARNING' THEN 1 ELSE 2 END, id ASC")
    fun observeAmbiguityFlags(): Flow<List<AmbiguityFlagEntity>>

    @Query("UPDATE ambiguity_flags SET isResolved = :resolved, resolutionNote = :note WHERE id = :id")
    suspend fun updateAmbiguityResolution(id: String, resolved: Boolean, note: String?)

    @Query("UPDATE subjects SET targetPercentage = :target WHERE code = :code")
    suspend fun updateSubjectTarget(code: String, target: Double)
}

@Dao
interface LectureDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertInstancesIgnore(items: List<LectureInstanceEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInstance(item: LectureInstanceEntity)

    @Query("SELECT * FROM lecture_instances WHERE sectionKey = :sectionKey ORDER BY date ASC, startTime ASC")
    fun observeInstancesForSection(sectionKey: String): Flow<List<LectureInstanceEntity>>

    @Query("SELECT * FROM lecture_instances ORDER BY date ASC, startTime ASC")
    fun observeAllInstances(): Flow<List<LectureInstanceEntity>>

    @Query("SELECT * FROM lecture_instances WHERE date = :date ORDER BY startTime ASC")
    fun observeInstancesByDate(date: String): Flow<List<LectureInstanceEntity>>

    @Query("SELECT * FROM lecture_instances WHERE id = :id LIMIT 1")
    suspend fun getInstanceById(id: String): LectureInstanceEntity?

    @Query("SELECT * FROM lecture_instances WHERE subjectCode = :subjectCode ORDER BY date DESC, startTime DESC")
    fun observeInstancesForSubject(subjectCode: String): Flow<List<LectureInstanceEntity>>

    @Query("DELETE FROM lecture_instances WHERE date >= :fromDate AND isExtraClass = 0 AND id NOT IN (SELECT lectureInstanceId FROM attendance_records)")
    suspend fun deleteFutureUnmarkedInstances(fromDate: String)

    @Query("DELETE FROM lecture_instances WHERE date > :endDate AND isExtraClass = 0 AND id NOT IN (SELECT lectureInstanceId FROM attendance_records)")
    suspend fun deleteUnmarkedAfterEndDate(endDate: String)

    @Query("DELETE FROM lecture_instances WHERE date IN (:holidayDates) AND isExtraClass = 0 AND id NOT IN (SELECT lectureInstanceId FROM attendance_records)")
    suspend fun deleteUnmarkedOnDates(holidayDates: List<String>)

    @Query("DELETE FROM lecture_instances WHERE isExtraClass = 0 AND id NOT IN (SELECT lectureInstanceId FROM attendance_records)")
    suspend fun deleteAllUnmarkedRegularInstances()

    @Query("DELETE FROM attendance_records WHERE lectureInstanceId = :instanceId")
    suspend fun deleteAttendanceForInstance(instanceId: String)

    @Query("SELECT * FROM lecture_instances WHERE sectionKey = :sectionKey AND date >= :fromDate ORDER BY date ASC, startTime ASC")
    suspend fun getUpcomingInstances(sectionKey: String, fromDate: String): List<LectureInstanceEntity>

    @Query("SELECT * FROM lecture_instances")
    suspend fun getAllInstancesOnce(): List<LectureInstanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendance(record: AttendanceRecordEntity)

    @Query("SELECT * FROM attendance_records")
    fun observeAllAttendance(): Flow<List<AttendanceRecordEntity>>

    @Query("SELECT * FROM attendance_records WHERE lectureInstanceId = :instanceId LIMIT 1")
    suspend fun getAttendanceForInstance(instanceId: String): AttendanceRecordEntity?

    @Query("SELECT * FROM attendance_records")
    suspend fun getAllAttendanceOnce(): List<AttendanceRecordEntity>

    @Query("DELETE FROM attendance_records")
    suspend fun clearAllAttendance()

    @Query("DELETE FROM lecture_instances")
    suspend fun clearAllInstances()

    @Query("UPDATE lecture_instances SET rescheduledToInstanceId = :toId WHERE id = :fromId")
    suspend fun linkRescheduledTo(fromId: String, toId: String)

    @Query("UPDATE lecture_instances SET room = :room, facultyName = :faculty WHERE id = :instanceId")
    suspend fun updateInstanceDetails(instanceId: String, room: String, faculty: String)
}

@Dao
interface NotesDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: LectureNoteEntity)

    @Delete
    suspend fun deleteNote(note: LectureNoteEntity)

    @Query("SELECT * FROM lecture_notes ORDER BY date DESC, createdAt DESC")
    fun observeAllNotes(): Flow<List<LectureNoteEntity>>

    @Query("SELECT * FROM lecture_notes WHERE subjectCode = :subjectCode ORDER BY date DESC, createdAt DESC")
    fun observeNotesForSubject(subjectCode: String): Flow<List<LectureNoteEntity>>

    @Query("SELECT * FROM lecture_notes WHERE lectureInstanceId = :instanceId LIMIT 1")
    suspend fun getNoteForInstance(instanceId: String): LectureNoteEntity?

    @Query("SELECT * FROM lecture_notes WHERE title LIKE '%' || :query || '%' OR content LIKE '%' || :query || '%' OR importantTopics LIKE '%' || :query || '%' OR subjectCode LIKE '%' || :query || '%' ORDER BY date DESC")
    fun searchNotes(query: String): Flow<List<LectureNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttachment(attachment: AttachmentEntity)

    @Query("SELECT * FROM attachments WHERE noteId = :noteId")
    fun observeAttachments(noteId: String): Flow<List<AttachmentEntity>>

    @Query("DELETE FROM attachments WHERE id = :id")
    suspend fun deleteAttachment(id: String)

    @Query("SELECT * FROM lecture_notes")
    suspend fun getAllNotesOnce(): List<LectureNoteEntity>
}

@Dao
interface ProductivityDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAssignment(item: AssignmentEntity)

    @Delete
    suspend fun deleteAssignment(item: AssignmentEntity)

    @Query("SELECT * FROM assignments ORDER BY dueDate ASC")
    fun observeAssignments(): Flow<List<AssignmentEntity>>

    @Query("UPDATE assignments SET status = :status WHERE id = :id")
    suspend fun updateAssignmentStatus(id: String, status: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExam(item: ExaminationEntity)

    @Delete
    suspend fun deleteExam(item: ExaminationEntity)

    @Query("SELECT * FROM examinations ORDER BY examDate ASC")
    fun observeExams(): Flow<List<ExaminationEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertHolidaysIgnore(items: List<HolidayEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHoliday(item: HolidayEntity)

    @Delete
    suspend fun deleteHoliday(item: HolidayEntity)

    @Query("SELECT * FROM holidays ORDER BY date ASC")
    fun observeHolidays(): Flow<List<HolidayEntity>>

    @Query("SELECT * FROM holidays")
    suspend fun getHolidaysOnce(): List<HolidayEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTodo(item: TodoItemEntity)

    @Delete
    suspend fun deleteTodo(item: TodoItemEntity)

    @Query("SELECT * FROM todo_items ORDER BY isDone ASC, createdAt DESC")
    fun observeTodos(): Flow<List<TodoItemEntity>>

    @Query("UPDATE todo_items SET isDone = :done WHERE id = :id")
    suspend fun toggleTodo(id: String, done: Boolean)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotificationPref(pref: NotificationPreferenceEntity)

    @Query("SELECT * FROM notification_preferences WHERE id = 'default' LIMIT 1")
    fun observeNotificationPref(): Flow<NotificationPreferenceEntity?>

    @Query("SELECT * FROM notification_preferences WHERE id = 'default' LIMIT 1")
    suspend fun getNotificationPref(): NotificationPreferenceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCommunityReport(report: CommunityReportEntity)

    @Query("SELECT * FROM community_reports ORDER BY createdAt DESC")
    fun observeCommunityReports(): Flow<List<CommunityReportEntity>>

    @Query("UPDATE community_reports SET status = :status WHERE id = :id")
    suspend fun updateCommunityReportStatus(id: String, status: String)
}

@Dao
interface CommunityNotesDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedNotes(items: List<CommunityNoteCacheEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedNote(item: CommunityNoteCacheEntity)

    @Query("DELETE FROM community_notes_cache WHERE noteId = :noteId")
    suspend fun deleteCachedNote(noteId: String)

    @Query("DELETE FROM community_notes_cache WHERE visibility = 'COMMUNITY'")
    suspend fun clearCommunityCache()

    @Query("SELECT * FROM community_notes_cache WHERE moderationStatus != 'REMOVED' ORDER BY uploadTimestamp DESC")
    fun observeAllCachedNotes(): Flow<List<CommunityNoteCacheEntity>>

    @Query("SELECT * FROM community_notes_cache WHERE uploaderId = :uid ORDER BY uploadTimestamp DESC")
    fun observeMyCachedNotes(uid: String): Flow<List<CommunityNoteCacheEntity>>

    @Query("SELECT * FROM community_notes_cache WHERE isBookmarkedByMe = 1 ORDER BY updatedTimestamp DESC")
    fun observeBookmarkedNotes(): Flow<List<CommunityNoteCacheEntity>>

    @Query("SELECT * FROM community_notes_cache WHERE fileHash = :hash LIMIT 1")
    suspend fun findCachedByHash(hash: String): CommunityNoteCacheEntity?

    @Query("UPDATE community_notes_cache SET isLikedByMe = :liked, likeCount = MAX(0, likeCount + :delta) WHERE noteId = :noteId")
    suspend fun updateLocalLike(noteId: String, liked: Boolean, delta: Long)

    @Query("UPDATE community_notes_cache SET isBookmarkedByMe = :bookmarked WHERE noteId = :noteId")
    suspend fun updateLocalBookmark(noteId: String, bookmarked: Boolean)

    @Query("UPDATE community_notes_cache SET downloadCount = downloadCount + 1 WHERE noteId = :noteId")
    suspend fun incrementLocalDownloadCount(noteId: String)

    // Offline downloads
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownload(download: NoteDownloadEntity)

    @Query("SELECT * FROM note_downloads ORDER BY downloadedAt DESC")
    fun observeDownloads(): Flow<List<NoteDownloadEntity>>

    @Query("SELECT * FROM note_downloads WHERE noteId = :noteId LIMIT 1")
    suspend fun getDownload(noteId: String): NoteDownloadEntity?

    @Query("DELETE FROM note_downloads WHERE noteId = :noteId")
    suspend fun deleteDownload(noteId: String)

    // Pending uploads queue
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPendingUpload(item: PendingNoteUploadEntity)

    @Query("SELECT * FROM pending_note_uploads ORDER BY createdAt DESC")
    fun observePendingUploads(): Flow<List<PendingNoteUploadEntity>>

    @Query("SELECT * FROM pending_note_uploads WHERE uploadId = :uploadId LIMIT 1")
    suspend fun getPendingUpload(uploadId: String): PendingNoteUploadEntity?

    @Query("SELECT * FROM pending_note_uploads WHERE sha256Hash = :hash AND status IN ('QUEUED', 'UPLOADING', 'COMPLETED') LIMIT 1")
    suspend fun findUploadByHash(hash: String): PendingNoteUploadEntity?

    @Query("UPDATE pending_note_uploads SET status = :status, progressPercent = :progress, errorMessage = :error, updatedAt = :updatedAt WHERE uploadId = :uploadId")
    suspend fun updateUploadProgress(uploadId: String, status: String, progress: Int, error: String? = null, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM pending_note_uploads WHERE uploadId = :uploadId")
    suspend fun deletePendingUpload(uploadId: String)
}

@Dao
interface AdvancedFeaturesDao {
    // Notification History
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNotification(item: NotificationHistoryEntity): Long

    @Query("SELECT * FROM notification_history ORDER BY createdAt DESC LIMIT 120")
    fun observeNotifications(): Flow<List<NotificationHistoryEntity>>

    @Query("SELECT COUNT(*) FROM notification_history WHERE isRead = 0")
    fun observeUnreadNotificationCount(): Flow<Int>

    @Query("UPDATE notification_history SET isRead = 1 WHERE id = :id")
    suspend fun markNotificationRead(id: String)

    @Query("UPDATE notification_history SET isRead = 1")
    suspend fun markAllNotificationsRead()

    @Query("DELETE FROM notification_history WHERE createdAt < :olderThanMillis")
    suspend fun deleteOldNotifications(olderThanMillis: Long)

    @Query("DELETE FROM notification_history")
    suspend fun clearAllNotifications()

    // SGPA / CGPA Records
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGradeRecord(record: SemesterGradeRecordEntity)

    @Delete
    suspend fun deleteGradeRecord(record: SemesterGradeRecordEntity)

    @Query("SELECT * FROM semester_grade_records ORDER BY createdAt ASC")
    fun observeGradeRecords(): Flow<List<SemesterGradeRecordEntity>>

    // Community Class Updates (section-scoped, voteable, expirable)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertClassUpdate(item: CommunityClassUpdateEntity): Long

    @Query("SELECT * FROM community_class_updates WHERE isWithdrawn = 0 AND expiresAt > :nowMillis ORDER BY createdAt DESC LIMIT 80")
    fun observeActiveClassUpdates(nowMillis: Long): Flow<List<CommunityClassUpdateEntity>>

    @Query("UPDATE community_class_updates SET confirmVotes = :confirms, disputeVotes = :disputes, myVote = :myVote WHERE id = :id")
    suspend fun updateClassUpdateVote(id: String, confirms: Int, disputes: Int, myVote: Int)

    @Query("UPDATE community_class_updates SET isWithdrawn = 1 WHERE id = :id AND isMine = 1")
    suspend fun withdrawClassUpdate(id: String)

    // Friend Shared Timetables
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFriendTimetable(friend: FriendTimetableEntity)

    @Delete
    suspend fun deleteFriendTimetable(friend: FriendTimetableEntity)

    @Query("SELECT * FROM friend_timetables ORDER BY addedAt DESC")
    fun observeFriendTimetables(): Flow<List<FriendTimetableEntity>>

    // Exam Revision Tasks
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRevisionTask(task: ExamRevisionTaskEntity)

    @Query("SELECT * FROM exam_revision_tasks ORDER BY createdAt ASC")
    fun observeAllRevisionTasks(): Flow<List<ExamRevisionTaskEntity>>

    @Query("UPDATE exam_revision_tasks SET isDone = :done WHERE id = :id")
    suspend fun toggleRevisionTask(id: String, done: Boolean)

    @Delete
    suspend fun deleteRevisionTask(task: ExamRevisionTaskEntity)

    // Assignment Subtasks
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubtask(task: AssignmentSubtaskEntity)

    @Query("SELECT * FROM assignment_subtasks ORDER BY createdAt ASC")
    fun observeAllSubtasks(): Flow<List<AssignmentSubtaskEntity>>

    @Query("UPDATE assignment_subtasks SET isDone = :done WHERE id = :id")
    suspend fun toggleSubtask(id: String, done: Boolean)

    @Delete
    suspend fun deleteSubtask(task: AssignmentSubtaskEntity)
}
