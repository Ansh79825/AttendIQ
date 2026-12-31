# Bunkify — Room Database Migration Guide

Bunkify uses **Room Database (`attendiq.db`)** with **`exportSchema = true`**, so every historical schema JSON is checked into `core/database/schemas/com.attendiq.core.database.AttendIQDatabase/` (`1.json` .. `4.json`). We **never** call `fallbackToDestructiveMigration()` in production, ensuring existing students keep 100% of their attendance records, notes, electives, and holidays across upgrades.

## Schema History

### `v1 → v2` (`MIGRATION_1_2`)
- **Problem fixed:** `holidays.date` previously had a unique index, which dropped co-occurring DTU holidays (e.g., `2027-08-15`: Independence Day + Milad-un Nabi).
- **Change:** Recreated `holidays` with a non-unique index on `date`, preserving all rows via `INSERT OR IGNORE`.
- **Session default:** Updated only untouched default end dates (`'2027-05-15' → '2027-04-22'`), preserving custom user dates.

### `v2 → v3` (`MIGRATION_2_3`)
- Added **Firebase Community Notes** offline cache & queue tables:
  - `community_notes_cache` (indexed on `subjectCode`, `branchCode`, `semesterNumber`, `uploaderId`, `visibility`, `fileHash`)
  - `note_downloads` (offline downloaded PDFs/images, indexed on `sha256Hash`, `downloadedAt`)
  - `pending_note_uploads` (retryable WorkManager upload queue, indexed on `status`, `sha256Hash`)

### `v3 → v4` (`MIGRATION_3_4`)
- Added **Bunkify v5.0** academic companion tables:
  - `notification_history` (in-app Notification Center with read/unread states & unique `dedupKey`)
  - `semester_grade_records` (SGPA / CGPA history across semesters)
  - `community_class_updates` (section-scoped reports, confirmation/dispute votes, expiration timestamp, unique `dedupKey`)
  - `friend_timetables` (opt-in revocable shared timetable codes)
  - `exam_revision_tasks` (foreign key cascade to `examinations.id`)
  - `assignment_subtasks` (foreign key cascade to `assignments.id`)

## Zero Data Loss Verification Checklist
- `attendance_records`, `lecture_instances`, `lecture_notes`, `attachments`, `academic_profiles`, and `students` are never dropped or cleared in migrations.
- `applicationId` remains `com.attendiq.app` so Play Store / sideload APK upgrades seamlessly reuse the existing app sandbox and SQLite database.
