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
    version = 1,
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
         * Example forward migration placeholder demonstrating zero-data-loss evolution.
         * Add real SQL ALTER statements when bumping schema version.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Schema v2 migration hook preserved for future releases
            }
        }
    }
}
