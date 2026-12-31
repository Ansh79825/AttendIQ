package com.attendiq.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        StudentEntity::class,
        BranchEntity::class,
        SemesterEntity::class,
        SectionEntity::class,
        LabBatchEntity::class,
        AcademicSessionEntity::class,
        AcademicProfileEntity::class,
        SubjectEntity::class,
        FacultyEntity::class,
        TimetableVersionEntity::class,
        TimetableSlotEntity::class,
        LectureInstanceEntity::class,
        AttendanceRecordEntity::class,
        AttendancePolicyEntity::class,
        AttendanceBaselineEntity::class,
        LectureNoteEntity::class,
        AttachmentEntity::class,
        AssignmentEntity::class,
        ExaminationEntity::class,
        HolidayEntity::class,
        NotificationPreferenceEntity::class,
        CommunityReportEntity::class,
        AmbiguityFlagEntity::class,
        TodoItemEntity::class,
        CommunityNoteCacheEntity::class,
        NoteDownloadEntity::class,
        PendingNoteUploadEntity::class,
        NotificationHistoryEntity::class,
        SemesterGradeRecordEntity::class,
        CommunityClassUpdateEntity::class,
        FriendTimetableEntity::class,
        ExamRevisionTaskEntity::class,
        AssignmentSubtaskEntity::class
    ],
    version = 4,
    exportSchema = true
)
abstract class AttendIQDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun catalogDao(): CatalogDao
    abstract fun lectureDao(): LectureDao
    abstract fun notesDao(): NotesDao
    abstract fun productivityDao(): ProductivityDao
    abstract fun communityNotesDao(): CommunityNotesDao
    abstract fun advancedFeaturesDao(): AdvancedFeaturesDao

    companion object {
        const val DB_NAME = "attendiq.db"

        /**
         * Safe v1 -> v2 migration:
         * 1. Removes unique index on holidays.date so multiple DTU holidays on the same date
         *    (e.g., 2027-08-15: Independence Day + Milad-un Nabi) coexist cleanly without data loss.
         * 2. Updates uncustomized default session end date ('2027-05-15' -> '2027-04-22') while
         *    preserving any explicitly customized user dates and all attendance records.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS holidays_new (
                        id TEXT NOT NULL PRIMARY KEY,
                        date TEXT NOT NULL,
                        title TEXT NOT NULL,
                        type TEXT NOT NULL,
                        note TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("INSERT OR IGNORE INTO holidays_new (id, date, title, type, note) SELECT id, date, title, type, note FROM holidays")
                db.execSQL("DROP TABLE holidays")
                db.execSQL("ALTER TABLE holidays_new RENAME TO holidays")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_holidays_date ON holidays (date)")

                db.execSQL("UPDATE academic_sessions SET endDate = '2027-04-22' WHERE endDate = '2027-05-15'")
                db.execSQL("UPDATE academic_profiles SET sessionEndDate = '2027-04-22' WHERE sessionEndDate = '2027-05-15'")
            }
        }

        /**
         * Safe v2 -> v3 migration:
         * Adds Bunkify Community Notes cache, offline downloads, and retryable upload queue tables.
         * Preserves 100% of existing student records, attendance history, holidays, and personal notes.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS community_notes_cache (
                        noteId TEXT NOT NULL PRIMARY KEY,
                        uploaderId TEXT NOT NULL,
                        uploaderName TEXT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL,
                        subjectName TEXT NOT NULL,
                        subjectCode TEXT NOT NULL,
                        branchCode TEXT NOT NULL,
                        semesterNumber INTEGER NOT NULL,
                        unitNumber INTEGER NOT NULL,
                        category TEXT NOT NULL,
                        storagePath TEXT NOT NULL,
                        fileName TEXT NOT NULL,
                        mimeType TEXT NOT NULL,
                        fileSizeBytes INTEGER NOT NULL,
                        fileHash TEXT NOT NULL,
                        visibility TEXT NOT NULL,
                        uploadTimestamp INTEGER NOT NULL,
                        updatedTimestamp INTEGER NOT NULL,
                        likeCount INTEGER NOT NULL,
                        downloadCount INTEGER NOT NULL,
                        moderationStatus TEXT NOT NULL,
                        isLikedByMe INTEGER NOT NULL,
                        isBookmarkedByMe INTEGER NOT NULL,
                        cachedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_community_notes_cache_subjectCode ON community_notes_cache (subjectCode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_community_notes_cache_branchCode ON community_notes_cache (branchCode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_community_notes_cache_semesterNumber ON community_notes_cache (semesterNumber)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_community_notes_cache_uploaderId ON community_notes_cache (uploaderId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_community_notes_cache_visibility ON community_notes_cache (visibility)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_community_notes_cache_fileHash ON community_notes_cache (fileHash)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS note_downloads (
                        noteId TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        subjectCode TEXT NOT NULL,
                        subjectName TEXT NOT NULL,
                        fileName TEXT NOT NULL,
                        mimeType TEXT NOT NULL,
                        localPath TEXT NOT NULL,
                        fileSizeBytes INTEGER NOT NULL,
                        sha256Hash TEXT NOT NULL,
                        downloadedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_note_downloads_sha256Hash ON note_downloads (sha256Hash)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_note_downloads_downloadedAt ON note_downloads (downloadedAt)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS pending_note_uploads (
                        uploadId TEXT NOT NULL PRIMARY KEY,
                        noteId TEXT NOT NULL,
                        uriString TEXT NOT NULL,
                        fileName TEXT NOT NULL,
                        mimeType TEXT NOT NULL,
                        fileSizeBytes INTEGER NOT NULL,
                        sha256Hash TEXT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL,
                        subjectCode TEXT NOT NULL,
                        subjectName TEXT NOT NULL,
                        branchCode TEXT NOT NULL,
                        semesterNumber INTEGER NOT NULL,
                        unitNumber INTEGER NOT NULL,
                        category TEXT NOT NULL,
                        visibility TEXT NOT NULL,
                        progressPercent INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        errorMessage TEXT,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_pending_note_uploads_status ON pending_note_uploads (status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_pending_note_uploads_sha256Hash ON pending_note_uploads (sha256Hash)")
            }
        }

        /**
         * Safe v3 -> v4 migration:
         * Adds Notification Center history, SGPA/CGPA semester records, community class updates,
         * friend timetable connections, exam revision tasks, and assignment subtasks.
         * Preserves 100% of existing student records, attendance history, holidays, notes & uploads.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS notification_history (
                        id TEXT NOT NULL PRIMARY KEY,
                        category TEXT NOT NULL,
                        title TEXT NOT NULL,
                        body TEXT NOT NULL,
                        deepLinkRoute TEXT NOT NULL,
                        dedupKey TEXT NOT NULL,
                        isRead INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_notification_history_category ON notification_history (category)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_notification_history_isRead ON notification_history (isRead)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_notification_history_createdAt ON notification_history (createdAt)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_notification_history_dedupKey ON notification_history (dedupKey)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS semester_grade_records (
                        id TEXT NOT NULL PRIMARY KEY,
                        semesterLabel TEXT NOT NULL,
                        totalCredits REAL NOT NULL,
                        sgpa REAL NOT NULL,
                        isCurrent INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_semester_grade_records_createdAt ON semester_grade_records (createdAt)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS community_class_updates (
                        id TEXT NOT NULL PRIMARY KEY,
                        sectionKey TEXT NOT NULL,
                        subjectCode TEXT NOT NULL,
                        eventDate TEXT NOT NULL,
                        updateType TEXT NOT NULL,
                        message TEXT NOT NULL,
                        authorName TEXT NOT NULL,
                        isMine INTEGER NOT NULL,
                        confirmVotes INTEGER NOT NULL,
                        disputeVotes INTEGER NOT NULL,
                        myVote INTEGER NOT NULL,
                        isVerifiedAdmin INTEGER NOT NULL,
                        isWithdrawn INTEGER NOT NULL,
                        dedupKey TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        expiresAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_community_class_updates_sectionKey ON community_class_updates (sectionKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_community_class_updates_subjectCode ON community_class_updates (subjectCode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_community_class_updates_eventDate ON community_class_updates (eventDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_community_class_updates_expiresAt ON community_class_updates (expiresAt)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_community_class_updates_dedupKey ON community_class_updates (dedupKey)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS friend_timetables (
                        id TEXT NOT NULL PRIMARY KEY,
                        displayLabel TEXT NOT NULL,
                        branchSemSec TEXT NOT NULL,
                        shareCode TEXT NOT NULL,
                        addedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS exam_revision_tasks (
                        id TEXT NOT NULL PRIMARY KEY,
                        examId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        isDone INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(examId) REFERENCES examinations(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_exam_revision_tasks_examId ON exam_revision_tasks (examId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS assignment_subtasks (
                        id TEXT NOT NULL PRIMARY KEY,
                        assignmentId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        isDone INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(assignmentId) REFERENCES assignments(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_assignment_subtasks_assignmentId ON assignment_subtasks (assignmentId)")
            }
        }
    }
}
