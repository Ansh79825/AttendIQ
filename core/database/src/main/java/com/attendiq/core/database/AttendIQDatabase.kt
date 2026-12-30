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
        PendingNoteUploadEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class AttendIQDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun catalogDao(): CatalogDao
    abstract fun lectureDao(): LectureDao
    abstract fun notesDao(): NotesDao
    abstract fun productivityDao(): ProductivityDao
    abstract fun communityNotesDao(): CommunityNotesDao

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
    }
}
