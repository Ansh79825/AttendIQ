# Bunkify — Firebase Setup & Deployment Guide

> **Offline-first note:** Bunkify's attendance tracker, timetable, DTU 2027 holidays, Bunk Simulator, PDF timetable export, and personal lecture notes work **100% offline with zero Firebase configuration**. Complete the steps below only to activate live **Community Notes Sharing**, Google Sign-In, Cloud Storage, App Check, and Crashlytics.

---

## 1. Create a Firebase Project
1. Go to [Firebase Console](https://console.firebase.google.com/) and click **Add project**.
2. Name it e.g. `bunkify-campus` (Google Analytics optional).
3. Click **Create project**.

## 2. Register the Android App
1. Click the **Android** icon.
2. **Android package name:** `com.attendiq.app` (exact match to `applicationId` in `app/build.gradle.kts`).
3. **App nickname:** `Bunkify`.
4. Add your **SHA-1** and **SHA-256** fingerprints (see Step 3).
5. Download `google-services.json` and place it at:
   ```
   app/google-services.json
   ```
   > ⚠️ **Never commit `google-services.json` or any service account key to a public repo.** It is already ignored in `.gitignore`.
   > Once `app/google-services.json` is present, `app/build.gradle.kts` automatically activates the `com.google.gms.google-services` and `com.google.firebase.crashlytics` Gradle plugins on your next build.

## 3. Get SHA-1 & SHA-256 Fingerprints
Run on Windows PowerShell:
```powershell
keytool -list -v -keystore "$env:USERPROFILE\.android\debug.keystore" -alias androiddebugkey -storepass android -keypass android
```
For Play Store / release builds, copy the SHA-1 & SHA-256 from your release keystore (and Google Play App Signing page). Paste both into **Firebase Console → Project Settings → Your apps → Bunkify → Add fingerprint**.

## 4. Enable Google Sign-In (Credential Manager)
1. In **Firebase Console → Build → Authentication → Sign-in method**.
2. Enable **Google** and set your support email.
3. Re-download `google-services.json` so `default_web_client_id` is included inside `app/build/generated/res/processDebugGoogleServices/`.

## 5. Enable Cloud Firestore
1. Go to **Build → Firestore Database → Create database**.
2. Select **Production mode** (we deploy strict rules in Step 8).
3. Pick the closest region (e.g., `asia-south1` Mumbai for DTU students).

## 6. Enable Firebase Cloud Storage & Billing Plan
1. Go to **Build → Storage → Get started**.
2. **Important Billing Note:** Firebase Cloud Storage requires the **Blaze (Pay-as-you-go)** plan on new projects. Blaze still includes generous free monthly quotas (see Step 10).
3. Select the same region (`asia-south1`) as Firestore.

## 7. Enable Firebase App Check & Crashlytics
1. **App Check:** Go to **Build → App Check → Apps → Bunkify**.
   - **Release:** Register **Play Integrity**.
   - **Debug:** Debug builds automatically install `DebugAppCheckProviderFactory` in `AttendIQApp.kt`; copy the printed debug token from Logcat and register it under *Manage debug tokens*.
   - Enforce App Check on **Firestore**, **Storage**, and **Authentication** after confirming debug/release tokens work.
2. **Crashlytics:** Open **Build → Crashlytics** and click **Enable Crashlytics**.

## 8. Deploy Security Rules & Composite Indexes
Install the Firebase CLI (`npm install -g firebase-tools`), login, and deploy the files included in the repo root:
```bash
firebase login
firebase init # select existing project, Firestore + Storage (keep existing rules files!)
firebase deploy --only firestore:rules,firestore:indexes,storage
```
Files already included:
- `firestore.rules` — Owner-only private notes, public community reads only for signed-in users, no public email exposure, atomic counter bounds (`±1`), admin custom claims for moderation reports, 10 MB metadata limit, SHA-256 hash format validation.
- `storage.rules` — Owner-only private storage path (`private_notes/{uid}/{noteId}/{file}`), allowed MIME types only (PDF, JPEG/PNG/WEBP, DOC/DOCX, PPT/PPTX, TXT), strict **10 MB max** limit.
- `firestore.indexes.json` — All composite indexes required for paginated sorting & subject/branch/semester filtering.

### Setting Admin Custom Claims (Moderation)
Moderators should be granted `{ admin: true }` strictly from a trusted backend/Admin SDK script — never from the client app:
```js
await admin.auth().setCustomUserClaims(MODERATOR_UID, { admin: true });
```

## 9. Configure Budget Alerts (CRITICAL)
1. Go to [Google Cloud Console → Billing → Budgets & alerts](https://console.cloud.google.com/billing).
2. Create a monthly budget (e.g., ₹250 or \$5) with email alerts at 50%, 80%, and 100%.
3. > **⚠️ Important:** Firebase / Google Cloud **budget alerts do NOT automatically stop billing or shut down services.** They only send notifications. Monitor usage and enforce server-side quotas / Cloud Functions caps if you scale publicly.

## 10. Estimated Monthly Usage (Cost Optimization)
Bunkify already optimizes Firebase billing via:
- **20-doc pagination** (`startAfter` cursor) — never loads entire collections.
- **No permanent realtime listeners** on the community feed.
- **50 MB Firestore disk cache + Room metadata cache.**
- **Zero auto-downloading** of PDFs in the feed; files download only when tapped and stay cached offline forever.
- **Client-side JPEG compression** (max 1920px, quality 82) + **SHA-256 duplicate prevention**.

Estimated usage for **500 active students** (~20 notes uploaded/day, ~1.5 MB avg compressed):
| Resource | Est. Monthly | Free Tier Reference |
|---|---|---|
| Cloud Storage stored | ~1 GB | 5 GB free (legacy) / Blaze low-cost tier |
| Storage egress (downloads) | ~8–15 GB | Watch egress — Room offline cache prevents repeats! |
| Firestore reads | ~120K – 250K | 50K/day (~1.5M/month) free |
| Firestore writes | ~15K – 30K | 20K/day (~600K/month) free |

## 11. Two-Account End-to-End Test Checklist
1. Install the APK (built with `app/google-services.json`) on Device A & Device B.
2. **Student A** signs in with Google in **Bunkify Notes → Community**.
3. Student A uploads a **Software Testing (IT326)** PDF (`Share with Community`). Verify upload progress completes and appears in **My Notes → My Cloud Notes**.
4. **Student B** signs in on Device B, pulls to refresh **Community**, filters by `IT326`, previews the PDF in-app, downloads it, turns on **Airplane Mode**, and opens it from **Downloads**.
5. Verify Student B **cannot** delete/edit Student A's note (no Delete icon in UI + rejected by `firestore.rules` & `storage.rules`).
6. Student A uploads a **Private** note (`Only Me`). Verify Student B never sees it in queries and cannot read `private_notes/{uidA}/...`.
7. Toggle Airplane Mode mid-upload on Student A; reconnect and tap **Retry** in Upload Queue.
8. Confirm all offline features (Attendance, Bunk Simulator, Heatmap, DTU Holidays, Time Lock, VC Splash Screen) work normally when signed out.
