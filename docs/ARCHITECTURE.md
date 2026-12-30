# AttendIQ Architecture Documentation

## Module Dependency Graph

```mermaid
flowchart TD
    app[":app (Compose UI + ViewModels + Nav + Widget)"]
    ds[":core:designsystem (Material 3 Theme & Components)"]
    notif[":core:notifications (AlarmManager + WorkManager)"]
    data[":core:data (Repositories + JSON Seeder + DataStore + Export)"]
    db[":core:database (Room 24 Entities + DAOs)"]
    common[":core:common (CampusClock + AttendanceCalculationEngine)"]
    model[":core:model (Pure Domain Models & Enums)"]

    app --> ds
    app --> notif
    app --> data
    app --> db
    app --> common
    app --> model
    notif --> data
    notif --> common
    notif --> model
    data --> db
    data --> common
    data --> model
    db --> common
    db --> model
    common --> model
    ds --> model
```

## Navigation Flow

```mermaid
flowchart LR
    Launch["App Launch"] --> Check{"Onboarding Completed?"}
    Check -- "No" --> OB["5-Step Onboarding Wizard"]
    OB --> Home["Home Dashboard"]
    Check -- "Yes" --> Home
    Home --> Cal["Calendar (Daily / Weekly / Monthly / Agenda)"]
    Home --> Sub["Subjects List"]
    Home --> Ana["Analytics & What-If Simulator"]
    Home --> Pro["Profile, Audit, Planner, Export & Settings"]
    Sub --> SubDet["Subject Detail (Breakdown, Baseline, History)"]
    Home --> Notes["Notes Library"]
    SubDet --> Notes
    Home --> Sheet["Attendance Action Sheet (Mark / Feedback Note / Reschedule)"]
    Cal --> Sheet
    SubDet --> Sheet
```

## Database ER Diagram (Room — 24 Normalized Entities)

```mermaid
erDiagram
    STUDENTS ||--o{ ACADEMIC_PROFILES : owns
    ACADEMIC_PROFILES ||--o{ ATTENDANCE_POLICIES : configures
    ACADEMIC_PROFILES ||--o{ ATTENDANCE_BASELINES : imports
    BRANCHES ||--o{ SECTIONS : has
    SEMESTERS ||--o{ SECTIONS : groups
    SECTIONS ||--o{ LAB_BATCHES : divides
    ACADEMIC_SESSIONS ||--o{ TIMETABLE_VERSIONS : versions
    TIMETABLE_VERSIONS ||--o{ TIMETABLE_SLOTS : defines
    TIMETABLE_SLOTS ||--o{ LECTURE_INSTANCES : generates
    LECTURE_INSTANCES ||--o| ATTENDANCE_RECORDS : records
    LECTURE_INSTANCES ||--o{ LECTURE_NOTES : links
    LECTURE_NOTES ||--o{ ATTACHMENTS : stores
    LECTURE_INSTANCES ||--o{ COMMUNITY_REPORTS : references
    SUBJECTS ||--o{ TIMETABLE_SLOTS : scheduled_in
    SUBJECTS ||--o{ ASSIGNMENTS : tracks
    SUBJECTS ||--o{ EXAMINATIONS : schedules
```

### Duplicate Prevention Guarantees
- `lecture_instances`: unique composite index on `(timetableSlotId, date, startTime)` + `OnConflictStrategy.IGNORE`.
- `attendance_records`: unique index on `(lectureInstanceId)` + upsert by deterministic ID `att_<lectureInstanceId>`.
- `holidays`: unique index on `(date)`.
- `attendance_baselines`: unique index on `(profileId, subjectCode)`.
