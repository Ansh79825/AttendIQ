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
        TodoItemEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class AttendIQDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun catalogDao(): CatalogDao
    abstract fun lectureDao(): LectureDao
    abstract fun notesDao(): NotesDao
    abstract fun productivityDao(): ProductivityDao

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
    }
}
