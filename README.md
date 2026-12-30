# Bunkify – Bunk Smart. Stay on Track.

A production-quality, offline-first **Android attendance tracking & academic planning app** built with **Kotlin, Jetpack Compose, Material 3, Hilt, Room, Coroutines/StateFlow, WorkManager, AlarmManager, and DataStore**, seeded directly with **official Delhi Technological University (DTU) Even Semester 2026-27 (w.e.f. 01.01.2027 V1)** timetables.

---

## Features Implemented

### 1. Official DTU Timetable Data Engine (Zero Fabrication)
- Extracted and cross-verified from **4 official DTU PDFs** (63 pages total):
  - ClassRoom-wise (`AB3-007`..`SPS11`)
  - First Year / Sem II (`IT Sec1`, `IT Sec2`, etc.)
  - Lab-wise (`DSCA`, `ML`, `IS`, `DSA`, `PR`, `NIOT`, `OS`, `OOPS`)
  - Semester-wise (`Sem VI IT A/B/C`, `Sem IV IT A/B`, `Sem IV CY`, plus Elective sheets `E1–E6`)
- Structured JSON asset: `core/data/src/main/assets/dtu_timetable_2026_27_v1.json` (**59 faculties, 8 sections, 27 subjects, 184 timetable slots, 6 cross-PDF discrepancy flags, 5 editable holidays**).
- Real discrepancies flagged inside **Profile → Timetable Audit** (never silently guessed):
  - `AMB-01`: `IT302n Lab G2` — Sem-wise PDF lists **Bhawna (`PHD-BW`)**, Lab-wise PDF lists **Dr. Anamika Chauhan + Renu (`AC + PHD-RN`)**.
  - `AMB-02`: `IT302n Lab G1` — Co-instructor **Seema (`PHD-SEM`)** present in Lab-wise PDF.
  - `AMB-03`: `MG302` — External course / TBA faculty.
  - `AMB-04`: `IT304` Wed 12–2 & `MG302` Thu 12–2 merged cell span mismatch vs Classroom PDF.
  - `AMB-05`: `IT304` (Core) vs `IT304N` (Elective E5) duplicate title `"Cyber Forensics"`.
  - `AMB-06`: End-semester date & official DTU holiday circular missing from PDFs.

### 2. Multi-Step Onboarding & Profile Management
- Full name, optional roll number/email, branch, semester, section, lab batch (`G1`/`G2`/`G3`), elective slot picker (`E1–E6`), target percentage (default 75%), session dates.
- Updating profile/batch **preserves all past marked attendance records** safely.

### 3. Intelligent Home Dashboard
- Time-aware greeting, academic week (`Asia/Kolkata`), animated circular attendance gauge, streak pill, dynamic insights, next-class countdown banner, pending confirmations, low-attendance alerts, free-period detector, upcoming holidays/exams/assignments, and 1-tap attendance marking (`Attended` / `Bunked` / full lifecycle sheet).

### 4. Smart Lecture Lifecycle & Calculation Engine
- Lifecycle: `Scheduled → Upcoming → In Progress → Awaiting Confirmation → Recorded` (plus `Cancelled` / `Rescheduled`).
- Rules strictly enforced: **Cancelled, Rescheduled, and Pending** never enter the denominator.
- Rescheduling creates a linked replacement class without double counting.
- Supports **mid-semester attendance baseline imports**, **custom per-subject targets**, and **Combined vs Separate Theory/Practical** policy toggle.
- Pure tested math engine: recovery lectures needed, safe bunks left, target achievability, and interactive **What-If Bunk Simulator**.

### 5. Calendar, Subjects, Notes & Analytics
- **Calendar:** Daily, Weekly, Monthly (status dot indicators), Agenda, Holidays, Extra/Makeup classes.
- **Subjects & Detail:** Progress cards, Theory/Tutorial/Practical breakdown, baseline import, target editor, history filter, linked notes.
- **Notes Library:** Post-lecture feedback (rating 1–5, doubts, exam topics, homework), bookmarks, full-text search.
- **Analytics:** Subject-wise Bar Chart with target dashed line, Monthly Trend Line Chart, Recent 28-lecture Attendance Heatmap, Status Distribution, Interactive What-If Simulator.

### 6. Actionable Notifications & Home-Screen Widget
- Pre-lecture reminders (`AlarmManager` with exact/inexact fallback) & Post-lecture prompts with **Attended / Bunked / Cancelled** actions directly in the notification shade.
- `BootCompletedReceiver` restores reminders after reboot.
- `WorkManager` daily academic schedule summary.
- **Android Home-Screen Widget** (`AttendIQWidgetProvider`) displaying attendance % and next scheduled class.
- **Firebase Community Notes Sharing (`v4.0.0`)** — Real Google Sign-In (Credential Manager), Cloud Firestore (`users`, `notes`, `bookmarks`, `likes`, `reports`), Cloud Storage (`community_notes/` & `private_notes/`), App Check, Crashlytics, 4-tab Notes Library (`Community`, `My Notes`, `Bookmarks`, `Downloads`), SHA-256 deduplication, 10 MB cap, image compression, WorkManager upload queue, offline PDF/image preview, and cost-optimized 20-doc pagination. See [`FIREBASE_SETUP.md`](FIREBASE_SETUP.md).

### 7. Export, Backup & Privacy
- **100% offline-first & private by default.** No hardcoded API keys or credentials.
- Export Attendance **CSV**, Calendar **`.ICS`**, Local **JSON Backup & Restore**, Delete All Data.
- Optional `CloudSyncService` abstraction ready for Firebase Auth + Firestore (`LocalOnlyCloudSyncService` active by default).

---

## Project Modules

- `:app` — Compose UI (`feature/onboarding`, `dashboard`, `timetable`, `attendance`, `subjects`, `notes`, `analytics`, `profile`), Navigation, `AttendIQViewModel`, Widget
- `:core:model` — Immutable Kotlin domain models & enums
- `:core:common` — `CampusClock` (`Asia/Kolkata`) & `AttendanceCalculationEngine`
- `:core:database` — Room database (`AttendIQDatabase`, 24 normalized entities, foreign keys, unique indices, DAOs, migrations)
- `:core:data` — `AttendIQRepository`, `LectureInstanceGenerator`, `UserPreferencesRepository` (DataStore), `ExportFormatter`, `CloudSyncService`, bundled DTU JSON dataset
- `:core:designsystem` — Material 3 theme (Light/Dark/Dynamic), color/typography tokens, animated gauge, accessible status badges
- `:core:notifications` — Channels, `LectureReminderScheduler`, `NotificationActionReceiver`, `BootCompletedReceiver`, `DailyAcademicSummaryWorker`

---

## Build & Run

Requirements: **Android Studio (AGP 9.3.3 / JDK 17–25)**, Android SDK 37 (`minSdk 26`).

```bash
./gradlew :core:common:testDebugUnitTest :core:data:testDebugUnitTest
./gradlew :app:assembleDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

---

## Remaining Limitations & Roadmap
- **Firebase Cloud Sync & Community Reports backend:** Interface (`CloudSyncService`) is implemented with a local-only default; attach your own `google-services.json` and Firestore binding to enable live cross-device sync and multi-student cancellation reporting.
- **PDF/Image Board Note Attachments & PDF Report Generation:** Text notes, topics, doubts, homework, and CSV/ICS/JSON exports are live; photo/PDF attachment picker UI & styled PDF report exporter are planned next.
- **Remaining DTU Timetable Pages (Sem VIII, BT/CE/M&C First Year):** All core IT Sem VI A/B/C, Sem IV IT A/B, Sem IV CY, and Sem II IT Sec1/Sec2 slots are included; remaining branch sheets can be appended directly to `dtu_timetable_2026_27_v1.json` without changing a line of code.
- **Official ERP Disclaimer:** Bunkify is self-reported and does not integrate with DTU's official ERP attendance portal.
