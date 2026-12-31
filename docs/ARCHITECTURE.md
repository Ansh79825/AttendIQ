# Bunkify v5.0.0 — Architecture Overview

Bunkify follows **Clean Architecture + MVVM + Unidirectional Data Flow (UDF)** across 7 modular Gradle modules, strictly offline-first with optional Firebase integration.

```mermaid
flowchart TD
    UI["Compose UI (:app)\nDashboard • Planner • Heatmap • AI • Tools • Wrapped • Notes • Profile"] --> VM["AttendIQViewModel / CommunityNotesViewModel\nStateFlow & Immutable UI State"]
    Widgets["AppWidgets & Quick Settings Tile\nNext Class • Today's Timetable • Bunk Planner"] --> Repo
    Notif["AlarmManager & WorkManager (:core:notifications)\nPre/Post Reminders • Daily Summary • Boot Receiver"] --> Repo
    VM --> Engines["Pure Domain Engines (:core:common)\nAttendanceCalc • SmartBunkPlanner • HeatmapAnalyzer\nFreePeriodFinder • CgpaCalc • FriendComparer\nSemesterWrapped • BunkifyAi • ConflictDetector"]
    VM --> Repo["AttendIQRepository & UserPreferencesRepository (:core:data)\nCalendarSyncHelper • ExportFormatter • FirebaseConfigGuard"]
    Repo --> Room["Room DB v4 (:core:database)\n27+ Normalized Entities & Safe Migrations (1->2->3->4)"]
    Repo --> DS["DataStore Preferences\nTheme • AMOLED • Accent • Biometric • Dashboard Cards"]
    Repo -.Optional.-> FB["Firebase (Auth • Firestore • Storage • App Check • Crashlytics)"]
    Models["Immutable Domain Models (:core:model)"] --> Engines
    Models --> Repo
    Models --> UI
    Design["Material 3 Design System (:core:designsystem)\nLight • Dark • AMOLED • 6 Accents • Reduced Motion"] --> UI
```

## Module Responsibilities

| Module | Responsibility |
|---|---|
| `:core:model` | Pure Kotlin immutable data classes, enums, UI/domain contracts |
| `:core:common` | `CampusClock` (`Asia/Kolkata`) + all pure, unit-tested deterministic math & planning engines |
| `:core:database` | Room v4 (`AttendIQDatabase`), entities, foreign keys, unique indices, DAOs, safe migrations |
| `:core:data` | Repositories, DataStore preferences, DTU timetable JSON asset, `CalendarSyncHelper`, `ExportFormatter`, optional Firebase layer |
| `:core:designsystem` | Material 3 theme engine (Light/Dark/AMOLED/Dynamic + 6 accents), reusable Compose components |
| `:core:notifications` | Notification channels, exact/inexact alarms, action receivers, boot receiver, daily summary worker |
| `:app` | Jetpack Compose feature screens, Navigation, ViewModels, Biometric lock gate, 3 AppWidgets, Quick Settings Tile, PDF/PNG exporter |
