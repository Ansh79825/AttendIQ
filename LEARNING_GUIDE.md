# Bunkify v5.0.0 — Complete Hinglish Learning Guide 🚀

> **Ye guide kiske liye hai?** Agar tum Android development (Kotlin + Jetpack Compose + Firebase) seekh rahe ho aur samajhna chahte ho ki ek real production-style app (**Bunkify**) andar se kaise kaam karta hai, to ye guide step-by-step actual Bunkify files ke saath sab explain karti hai!

---

## 1. Jetpack Compose & Material 3 (Declarative UI)
Purane XML views ke bajaye Bunkify poori tarah **Jetpack Compose** mein bana hai. UI ek pure function hai: `UI = f(State)`.
- **Theme Engine:** [`Theme.kt`](core/designsystem/src/main/java/com/attendiq/core/designsystem/Theme.kt) — yahan Light, Dark, **AMOLED pure black**, Dynamic Colors aur **6 custom accent palettes** handle hote hain.
- **Reusable Components:** [`Components.kt`](core/designsystem/src/main/java/com/attendiq/core/designsystem/Components.kt) — `AnimatedAttendanceRing`, `CleanCard`, `AnimatedSegmentedControl`, `SettingsRow`.
- **Note:** `LocalIsDarkTheme` CompositionLocal use kiya hai taaki app-level Dark/Light toggle OS theme se independently sahi kaam kare.

## 2. MVVM + Clean Architecture + Unidirectional Data Flow (UDF)
App ko 7 modules mein baanta gaya hai taaki har layer ki zimmedari saaf rahe:
- **View (Compose Screens):** Sirf `state` padhti hain aur user clicks ViewModel callbacks pe bhejti hain.
- **ViewModel:** [`AttendIQViewModel.kt`](app/src/main/java/com/attendiq/app/AttendIQViewModel.kt) — sabhi Room `Flow`s ko `combine(...)` karke ek single immutable `StateFlow<AttendIQUiState>` expose karta hai.
- **Repository:** [`AttendIQRepository.kt`](core/data/src/main/java/com/attendiq/core/data/AttendIQRepository.kt) — UI ko pata nahi hota ki data Room se aa raha hai, JSON asset se, ya Firebase se.

## 3. Room Database & Safe Migrations (Data Kabhi Lose Na Ho!)
- **Database:** [`AttendIQDatabase.kt`](core/database/src/main/java/com/attendiq/core/database/AttendIQDatabase.kt) (Version 4).
- **Important Rule:** Hum kabhi `fallbackToDestructiveMigration()` use nahi karte. Har version change (`1→2→3→4`) ke liye explicit SQL `Migration` likha hai taaki students ki puraani attendance & notes safe rahein.
- **Indices & Foreign Keys:** [`Entities.kt`](core/database/src/main/java/com/attendiq/core/database/Entities.kt) mein `dedupKey` unique indices duplicate reports/notifications ko database level par hi rokte hain, aur `ON DELETE CASCADE` orphan subtasks automatically clean karta hai.

## 4. Hilt Dependency Injection (DI)
Manual object creation (`Repository(Database(context))`) ki jagah **Hilt** dependencies inject karta hai:
- `@Singleton` repositories aur Room database app lifetime mein sirf ek baar bante hain.
- [`DatabaseModule.kt`](core/database/src/main/java/com/attendiq/core/database/DatabaseModule.kt) Room database aur DAOs provide karta hai.
- `@HiltViewModel` se Compose screens ko `hiltViewModel()` likhne par poora wired ViewModel mil jaata hai.
- BroadcastReceivers/Widgets/TileService mein Hilt `@EntryPoint` (`NotificationEntryPoint`) se repository access kiya jaata hai.

## 5. Coroutines, Flow & StateFlow
- **Database reads:** Room `Flow<List<...>>` return karta hai — jab bhi DB update hoti hai, UI automatically fresh data ke saath recompose ho jaati hai.
- **Clock ticker:** `AttendIQViewModel` mein ek lightweight 30-second `clockFlow` hai, jiski wajah se time-locked attendance buttons class khatam hote hi automatically unlock ho jaate hain!
- **`SharingStarted.WhileSubscribed(5_000)`:** App background mein jaate hi heavy flow collection pause ho jaati hai — battery bachane ke liye best practice.

## 6. Attendance Calculation & Smart Bunk Planner Engine
Pure Kotlin math (zero Android dependency, isliye 100% JVM unit testable!):
- [`AttendanceCalculationEngine.kt`](core/common/src/main/java/com/attendiq/core/common/AttendanceCalculationEngine.kt):
  - Formula: `Attended / (Attended + Bunked + Absent) * 100` (Cancelled / Rescheduled / Pending denominator mein kabhi nahi jaate).
  - **Strict Time-Lock:** Repository level par `canMarkStatus(...)` check hota hai — UI, notification, widget ya quick tile koi bhi class khatam hone se pehle attendance mark nahi kar sakta!
- [`SmartBunkPlannerEngine.kt`](core/common/src/main/java/com/attendiq/core/common/SmartBunkPlannerEngine.kt): Tomorrow, Monday, custom date range aur end-of-semester predictions compute karta hai aur holidays exclude karta hai.

## 7. Bunkify AI Assistant Architecture (Zero Hallucination!)
- [`BunkifyAiEngine.kt`](core/common/src/main/java/com/attendiq/core/common/BunkifyAiEngine.kt)
- Golden rule: **Attendance math aur timetable lookups kabhi LLM se mat karwao!** Local deterministic engine real database data se instant, 100% exact jawab deta hai (aur bina API key ke offline chalta hai).
- Future mein note summarization ke liye agar LLM lagana ho, to hamesha apne backend proxy (Cloud Functions / FastAPI) ke through call karo — secret API key APK mein kabhi hardcode mat karo.

## 8. Firebase Auth, Cloud Firestore & Cloud Storage
- Guarded via [`FirebaseConfigGuard.kt`](core/data/src/main/java/com/attendiq/core/data/firebase/FirebaseConfigGuard.kt) — agar `google-services.json` nahi hai to app crash nahi karta, cleanly offline chalta rehta hai!
- **Security Rules:** [`firestore.rules`](firestore.rules) aur [`storage.rules`](storage.rules) ensure karte hain:
  - Private notes (`private_notes/{uid}/...`) sirf owner padh sakta hai.
  - Community notes feed sirf signed-in users ke liye hai, max 10 MB, MIME type check, aur SHA-256 duplicate prevention.
  - Community class updates (`community_updates`) kabhi kisi student ki personal attendance automatically change nahi karte.
- **Cost Optimization:** 20-doc pagination, 50 MB Firestore disk cache, JPEG compression (`NoteFileUtils.kt`), aur permanent realtime listeners avoid kiye gaye hain.

## 9. WorkManager, AlarmManager & Notifications
- [`Notifications.kt`](core/notifications/src/main/java/com/attendiq/core/notifications/Notifications.kt):
  - `AlarmManager` (`setExactAndAllowWhileIdle` with safe fallback) pre-lecture reminders aur post-lecture actionable prompts fire karta hai.
  - `BootCompletedReceiver` phone restart hone ke baad alarms wapas schedule karta hai.
  - `DailyAcademicSummaryWorker` (**WorkManager**) roz subah schedule summary bhejta hai.
  - Har notification `notification_history` table mein dedup key ke saath log hoti hai!

## 10. Home-Screen Widgets & Quick Settings Tile
- 3 native, lightweight `AppWidgetProvider`s:
  - [`AttendIQWidgetProvider.kt`](app/src/main/java/com/attendiq/app/widget/AttendIQWidgetProvider.kt) (Next Class + Attendance %)
  - [`TodaysTimetableWidgetProvider.kt`](app/src/main/java/com/attendiq/app/widget/TodaysTimetableWidgetProvider.kt) (Today's classes + Free time)
  - [`BunkPlannerWidgetProvider.kt`](app/src/main/java/com/attendiq/app/widget/BunkPlannerWidgetProvider.kt) (Safe bunks + low subjects)
- [`BunkifyQuickSettingsTile.kt`](app/src/main/java/com/attendiq/app/widget/BunkifyQuickSettingsTile.kt) — Android status bar Quick Settings tile se 1-tap pending count aur app launch!

## 11. Calendar Integration & PDF/PNG Exports
- [`CalendarSyncHelper.kt`](core/data/src/main/java/com/attendiq/core/data/CalendarSyncHelper.kt) — Android `CalendarContract` use karke `[Bunkify Managed Event]` tagged lectures/holidays/exams add aur safely clean karta hai (unrelated personal events kabhi touch nahi hote).
- [`TimetablePdfGenerator.kt`](app/src/main/java/com/attendiq/app/feature/timetable/TimetablePdfGenerator.kt) — Native Android `PdfDocument` + `Canvas` se Light/Dark A4 Landscape PDF aur high-res PNG render karta hai.

## 12. Biometric App Lock & Privacy
- [`BiometricLockManager.kt`](app/src/main/java/com/attendiq/app/security/BiometricLockManager.kt) — AndroidX `BiometricPrompt` (Fingerprint / Face / Device PIN fallback). App kabhi biometric data store nahi karta — OS hardware security handle karta hai.

## 13. Friend Timetable Comparison (Privacy-Safe Codes)
- [`FriendTimetableComparer.kt`](core/common/src/main/java/com/attendiq/core/common/FriendTimetableComparer.kt) — Base64 URL-safe `BKFY1:` invite code sirf timings, subject codes & rooms encode karta hai. Attendance ya personal notes kabhi share nahi hote!

## 14. Testing & Performance Tips
- Pure Kotlin logic ko `:core:common` mein rakhne se unit tests milliseconds mein chal jaate hain:
  - [`AttendanceCalculationEngineTest.kt`](core/common/src/test/java/com/attendiq/core/common/AttendanceCalculationEngineTest.kt)
  - [`AdvancedEnginesTest.kt`](core/common/src/test/java/com/attendiq/core/common/AdvancedEnginesTest.kt)
- Gradle command:
  ```bash
  gradle :core:common:testDebugUnitTest :core:data:testDebugUnitTest
  gradle :app:assembleDebug
  ```
- **Pro Tip:** Heavy calculations ko `remember(...)` mein wrap karo, `LazyColumn` mein stable `key = { it.id }` do, aur images compress karke upload karo taaki app smooth aur Play Store ready rahe!
