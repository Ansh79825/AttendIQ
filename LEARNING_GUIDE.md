# AttendIQ – Complete Learning Guide (Hinglish)

Is guide mein poora **AttendIQ** Android project simple Hinglish mein samjhaya gaya hai — taki tum sirf app use hi nahi, **interview aur resume ke liye har ek concept confidently explain kar sako!**

---

## 1. Yeh App Kaise Kaam Karta Hai? (High-Level Flow)

Socho tum ek lecture mark karte ho **"Attended"**:

```
User Tap ("Attended")
   → Compose UI (DashboardScreen / AttendanceActionSheet)
   → ViewModel (AttendIQViewModel.markAttendance)
   → Repository (AttendIQRepository.markAttendance)
   → Room Database (AttendanceRecordEntity upsert in attendiq.db)
   → Flow / StateFlow automatically triggers!
   → AttendanceCalculationEngine recomputes %, bunk count, streak, insights
   → Compose UI + Home-Screen Widget automatically update!
```

**Isko kehte hain Unidirectional Data Flow (UDF):** Data hamesha neeche se upar (DB → UI) aata hai aur user actions upar se neeche (UI → ViewModel → Repo → DB) jaati hain. Isse bugs aur stale UI almost khatam ho jaate hain!

---

## 2. Multi-Module Architecture Kyun Banaya?

| Module | Kaam | Real Benefit |
|---|---|---|
| `:core:model` | Pure data classes (`SubjectModel`, `LectureInstanceModel`, `AttendanceStatus`) | UI ya DB change ho tab bhi models clean rehte hain |
| `:core:common` | `CampusClock` (`Asia/Kolkata`) + `AttendanceCalculationEngine` | Pure math logic bina Android device ke milliseconds mein JUnit test hota hai |
| `:core:database` | Room DB (`24 entities`, DAOs, Foreign Keys, Indices) | Offline-first reliable storage & duplicate prevention |
| `:core:data` | Repositories, DataStore, DTU Timetable JSON seeder, Backup/CSV/ICS export | Single Source of Truth |
| `:core:designsystem` | Material 3 theme, colors, animated circular gauge, badges | Ek jagah design change karo, poori app update |
| `:core:notifications` | `AlarmManager`, `WorkManager`, `BroadcastReceiver`, Boot restore | Background reminders & shade action buttons |
| `:app` | Jetpack Compose screens, Navigation, `AttendIQViewModel`, Home Widget | User-facing layer |

---

## 3. Kotlin Concepts Used
- **Data Classes (`data class`):** Immutable models (`StudentProfileModel`, `AttendanceSummary`) — automatic `equals()`, `copy()`, `toString()`.
- **Enums with Properties:** `AttendanceStatus(label, countsAsConducted, countsAsAttended, countsAsMissed)` — rules ek jagah centralized hain!
- **Sealed Interfaces:** `CloudSyncResult` (`Success`, `LocalOnly`, `Error`) — exhaustive `when` checking, null bugs zero!
- **Null Safety (`?`, `?:`, `let`):** Crash-proof code even when optional fields (roll no, notes, faculty) empty hon.
- **Kotlin Serialization (`@Serializable`):** `dtu_timetable_2026_27_v1.json` ko type-safe Kotlin objects mein parse karne aur local JSON backup banane ke liye.

---

## 4. Jetpack Compose + Material 3
- XML layouts ki jagah **declarative Kotlin functions** (`@Composable`).
- State change hote hi sirf affected part **recompose** hota hai (`AnimatedAttendanceRing` smoothly sweep animate karta hai `animateFloatAsState` ke saath!).
- **Scaffold + NavigationBar:** 5-tab bottom bar (`Home`, `Calendar`, `Subjects`, `Analytics`, `Profile`) + quick FAB.
- **Edge-to-Edge + Dynamic Color:** Android 12+ Material You wallpaper colors automatically adapt hote hain (`AttendIQTheme`).
- **Accessible Status Badges:** Sirf red/green color par rely nahi karta — har status ke saath **icon + text label** hota hai.

---

## 5. MVVM + Clean Architecture
- **Model / Domain:** `:core:model` + `AttendanceCalculationEngine` + `LectureInstanceGenerator` (business rules).
- **View:** Compose Screens (`DashboardScreen`, `CalendarScreen`, etc.) — **zero SQL ya math calculation directly in UI!**
- **ViewModel (`AttendIQViewModel`):** `StateFlow<AttendIQUiState>` hold karta hai; screen rotate hone par data lose nahi hota!

---

## 6. Hilt (Dependency Injection)
Manually `AttendIQRepository(context, profileDao, catalogDao, ...)` har jagah create karne ke badle **Hilt** dependencies automatically inject karta hai:
- `@HiltAndroidApp` on `AttendIQApp`
- `@AndroidEntryPoint` on `MainActivity`
- `@HiltViewModel` + `@Inject constructor(...)` on `AttendIQViewModel`
- `@Module` + `@Provides` (`DatabaseModule`) & `@Binds` (`DataModule` — isse future mein `LocalOnlyCloudSyncService` ko easily `FirebaseCloudSyncService` se swap kar sakte ho!)
- `@EntryPoint` for `BroadcastReceiver` / `WorkManager` / `AppWidgetProvider`.

---

## 7. Room Database (SQLite Made Safe)
- Compile-time SQL query verification (typo hoga to app build hi nahi hogi!).
- **Recurring Timetable vs Dated Lecture Instances:**
  - `TimetableSlotEntity` = *"Every Monday 10–12 IT302n in AB3-007"*
  - `LectureInstanceEntity` = *"Specifically Monday 12 Jan 2027 10–12 IT302n"*
  - `AttendanceRecordEntity` = *"User marked ATTENDED for 12 Jan 2027"*
  - Is separation ki wajah se **elective change ya profile edit karne par purani attendance kabhi delete nahi hoti!**
- **Unique Index:** `Index(value = ["timetableSlotId", "date", "startTime"], unique = true)` ensures zero duplicate classes!

---

## 8. Coroutines, Flow & StateFlow
- **`suspend fun` + `Dispatchers.IO`:** Heavy database/JSON work main UI thread par nahi hota, isliye app smooth 60fps chalti hai.
- **`Flow<List<...>>`:** Room DB se real-time stream. Jaise hi `markAttendance()` chalta hai, Flow naya list emit karta hai!
- **`combine(...)` + `stateIn(WhileSubscribed(5_000))`:** Multiple streams (profile + subjects + lectures + notes + holidays + baselines) ko ek immutable `AttendIQUiState` mein merge karta hai!

---

## 9. WorkManager & AlarmManager
- **`AlarmManager`:** Exact/near-exact pre-lecture (15 min pehle) aur post-lecture confirmation alerts.
- **`NotificationActionReceiver`:** Notification shade ke andar hi **Attended / Bunked / Cancelled** buttons dabane par background mein Room DB update ho jaata hai (`goAsync()`).
- **`BootCompletedReceiver`:** Phone restart hone ke baad alarms automatically reschedule ho jaate hain.
- **`WorkManager` (`DailyAcademicSummaryWorker`):** Reliable periodic 24-hour academic summary background job (battery-friendly!).

---

## 10. Interview Questions Jo Tum Easily Answer Kar Sakte Ho!
1. *"App offline kaise chalta hai?"* → Room DB + DataStore + bundled DTU JSON asset = Single Source of Truth; `CloudSyncService` optional hai.
2. *"Cancelled lecture attendance % kyun nahi bigaadta?"* → Denominator sirf `ATTENDED + BUNKED + ABSENT + BASELINE` count karta hai.
3. *"Duplicate attendance records kaise roke?"* → Unique Room index on `lectureInstanceId` + deterministic ID `att_<lectureInstanceId>` upsert.
4. *"Cross-PDF timetable conflict kaise handle kiya?"* → Fabricate nahi kiya! `ambiguity_flags` table mein store karke UI (**Timetable Audit**) mein source A vs source B dikhaya.
5. *"Rescheduling mein double counting kaise bachti hai?"* → Original instance `RESCHEDULED` mark hota hai (excluded) aur replacement instance link hota hai `rescheduledToInstanceId` se.

**All the best — build something awesome! 🚀**
