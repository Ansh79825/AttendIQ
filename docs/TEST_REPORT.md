# Bunkify v5.0.0 — Automated Testing Report

Date: 2026-12-31
Environment: Windows 11, OpenJDK 25.0.4.1 (Android Studio JBR), Gradle 9.6.0, Android SDK 37, `--offline`.

## JVM Unit Tests (25 / 25 Passed — 0 Failures, 0 Errors)

| Test Suite | Module | Tests | Passed | Time |
|---|---|---:|---:|---:|
| `AdvancedEnginesTest` | `:core:common` | 7 | 7 | 0.471s |
| `AttendanceCalculationEngineTest` | `:core:common` | 11 | 11 | 0.073s |
| `LectureInstanceGeneratorTest` | `:core:data` | 3 | 3 | 0.410s |
| `NoteFileUtilsTest` | `:core:data` | 4 | 4 | 0.083s |
| **Total** | | **25** | **25** | **1.037s** |

### Key Verified Scenarios
- Smart Bunk Planner holiday exclusion & before/after attendance projection accuracy
- End-of-semester unachievable target detection (`bestPossiblePct` vs target)
- Free-Period Finder current gap, next gap & total free time calculation
- SGPA calculation & Target CGPA required next-semester SGPA math
- Friend Timetable `BKFY1:` invite code encode/decode round-trip & common free-period / lecture detection
- Timetable Conflict Detector overlap reporting
- Bunkify AI deterministic lowest-attendance query response
- Core attendance math, recovery formulas, safe-miss bounds, strict end-time locking & streak calculations
- DTU elective selection, `No Subject / Not Enrolled` exclusion, holiday skipping & SHA-256 note deduplication

## Room Schema Export Verification
- `core/database/schemas/com.attendiq.core.database.AttendIQDatabase/1.json` (57 KB)
- `core/database/schemas/com.attendiq.core.database.AttendIQDatabase/2.json` (57 KB)
- `core/database/schemas/com.attendiq.core.database.AttendIQDatabase/3.json` (72 KB)
- `core/database/schemas/com.attendiq.core.database.AttendIQDatabase/4.json` (87 KB) — exported cleanly by KSP

## Not Tested in This Environment (Transparent Disclosure)
- **Live Firebase Cloud Auth / Firestore / Cloud Storage:** Requires your own `app/google-services.json`, SHA fingerprints, and Blaze plan for Storage.
- **Physical Device / Emulator UI & BiometricPrompt Hardware Test:** No emulator or USB Android device attached in this headless shell; verify biometric prompt, widgets, Quick Settings Tile, calendar permission flow, and dark/AMOLED themes on device after installing the APK.
- **Google Calendar OAuth REST API:** Implemented via native Android `CalendarContract` + `.ICS` export; direct Google OAuth sync requires your own OAuth client setup.
