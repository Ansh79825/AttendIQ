# Bunkify v5.0.0 — Bunk Smart. Stay on Track.

A premium, offline-first **Android attendance tracking & smart academic companion** built with **Kotlin, Jetpack Compose, Material 3, Room v4, Hilt, Coroutines/StateFlow, WorkManager, AlarmManager, DataStore, BiometricPrompt, and optional Firebase**, seeded directly with **DTU Even Semester 2026-27 (w.e.f. 01.01.2027 V1)** timetables and **18 official DTU 2027 holidays**.

---

## What's New in v5.0.0

- **Smart Bunk Planner:** Instant answers for *"Can I bunk tomorrow?"*, *"Skip Monday?"*, *"Full week off?"*, custom date ranges, end-of-semester predictions, unachievable target alerts, and before/after projections.
- **Interactive GitHub-Style Attendance Heatmap:** Monthly & semester contribution grids, subject filtering, tap any date cell for full lecture history, streaks, and best/worst attendance weeks.
- **Bunkify AI Assistant:** 100% deterministic local academic chat assistant with structured cards for timetable lookups, bunk checks, lowest-attendance alerts, free periods, pending assignments, note summaries, and revision plans (zero hallucinated math, zero hardcoded API keys).
- **Academic Tools Hub:**
  - **Exams & Revision:** Mid-Sem / End-Sem / Practical / Viva / Class Test countdowns, venues, topics & revision checklists.
  - **SGPA / CGPA Calculator:** Semester records, cumulative CGPA, bar chart, Target CGPA required SGPA simulator & live what-if grade calculator (configurable 10-pt scale).
  - **Assignments & Subtasks:** Deadlines, priorities, completion tracking & nested subtasks.
  - **Intelligent Free-Period Finder:** Current free period, next gap, total free time, first/last class, and next room.
  - **Friend Timetable Comparison:** Opt-in, privacy-safe `BKFY1:` invite codes (timings/rooms only — zero attendance/notes shared) to spot common free slots & common lectures.
  - **Section Community Updates:** Cancelled/absent/room-changed/extra/exam/notes reports with confirmation voting, duplicate prevention, withdrawal & unverified badges (never alters personal attendance automatically).
- **Bunkify Semester Wrapped:** Animated story recap cards with one-tap high-res PNG image export & share.
- **Multi-Widget Suite & Quick Settings Tile:**
  - Next Class & Attendance Widget
  - Today's Timetable Widget
  - Bunk Planner Widget
  - Android Quick Settings Tile (`TileService`)
- **In-App Notification Center:** Read/unread states, category filters, deduplication, and deep links.
- **Premium Theme System:** Light, Dark, **AMOLED Pure Black**, Dynamic Color, **6 Accent Palettes** (`Indigo`, `Teal`, `Emerald`, `Crimson`, `Amber`, `Violet`), Reduced Motion mode, and a **Customizable Bento Dashboard**.
- **Privacy & Security:** Optional **Biometric App Lock** (`BiometricPrompt`), Multiple Academic Profiles & Semester Archive, safe **Android Calendar Integration** (`[Bunkify Managed Event]` tags), and **A4 Landscape PDF + Hi-Res PNG** timetable export in Light & Dark themes.

## Preserved Core Rules
- **HOD launcher icon** & **`applicationId = "com.attendiq.app"`** preserved for seamless updates with zero data loss.
- **Strict time-based attendance locking** across Dashboard, Timetable, Subjects, Notifications, Widgets, Quick Tile & Repository (cannot mark Attended/Bunked/Absent before lecture end time).
- **Optional electives (E1–E6)** with explicit **"No Subject / Not Enrolled"** support.
- **DTU 2027 holiday dataset** & default teaching dates (`2027-01-01` → `2027-04-22`).
- **Offline-first privacy:** Works 100% offline with zero Firebase configuration required.

## Documentation
- [`LEARNING_GUIDE.md`](LEARNING_GUIDE.md) — Detailed **Hinglish** guide explaining every concept in Bunkify's actual code.
- [`FIREBASE_SETUP.md`](FIREBASE_SETUP.md) — Firebase Auth, Firestore, Storage, App Check, Crashlytics & cost optimization.
- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) — Module map & Mermaid architecture diagram.
- [`docs/DB_MIGRATIONS.md`](docs/DB_MIGRATIONS.md) — Safe Room v1 → v4 migrations.
- [`docs/FEATURE_CHECKLIST.md`](docs/FEATURE_CHECKLIST.md) — Complete feature status & external setup requirements.

## Build & Tests
```bash
gradle :core:common:testDebugUnitTest :core:data:testDebugUnitTest
gradle :app:assembleDebug
```

> **Disclaimer:** Bunkify is an independent student project, not affiliated with or officially endorsed by Delhi Technological University (DTU). Attendance calculations are self-reported and may differ from official ERP records.
