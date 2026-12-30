package com.attendiq.core.data.firebase

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.storage.FirebaseStorage

/**
 * Safely gates all Firebase SDK calls so Bunkify continues running 100% offline with zero crashes
 * when google-services.json has not yet been placed in app/.
 * As soon as google-services.json is added, all Firebase Auth, Firestore, Storage, App Check,
 * and Crashlytics calls execute against the live Firebase backend.
 */
object FirebaseConfigGuard {
    const val DEFAULT_MAX_FILE_BYTES = 10L * 1024L * 1024L // 10 MB configurable limit
    const val MAX_UPLOADS_PER_USER_DAILY = 10
    const val NOTES_PAGE_SIZE = 20L

    @Volatile
    private var firestoreConfigured = false

    fun isConfigured(context: Context): Boolean = runCatching {
        if (FirebaseApp.getApps(context).isNotEmpty()) {
            true
        } else {
            // google-services plugin injects google_app_id into string resources when configured
            val resId = context.resources.getIdentifier("google_app_id", "string", context.packageName)
            resId != 0 && FirebaseApp.initializeApp(context) != null
        }
    }.getOrDefault(false)

    fun authOrNull(context: Context): FirebaseAuth? =
        if (isConfigured(context)) runCatching { FirebaseAuth.getInstance() }.getOrNull() else null

    fun firestoreOrNull(context: Context): FirebaseFirestore? {
        if (!isConfigured(context)) return null
        return runCatching {
            val db = FirebaseFirestore.getInstance()
            if (!firestoreConfigured) {
                synchronized(this) {
                    if (!firestoreConfigured) {
                        // Enable disk cache (capped at 50 MB) to drastically cut Firestore reads
                        val cacheSettings = PersistentCacheSettings.newBuilder()
                            .setSizeBytes(50L * 1024L * 1024L)
                            .build()
                        val settings = FirebaseFirestoreSettings.Builder()
                            .setLocalCacheSettings(cacheSettings)
                            .build()
                        runCatching { db.firestoreSettings = settings }
                        firestoreConfigured = true
                    }
                }
            }
            db
        }.getOrNull()
    }

    fun storageOrNull(context: Context): FirebaseStorage? =
        if (isConfigured(context)) runCatching { FirebaseStorage.getInstance() }.getOrNull() else null

    fun crashlyticsOrNull(context: Context): FirebaseCrashlytics? =
        if (isConfigured(context)) runCatching { FirebaseCrashlytics.getInstance() }.getOrNull() else null

    fun webClientIdOrNull(context: Context): String? = runCatching {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (resId != 0) context.getString(resId).takeIf { it.isNotBlank() } else null
    }.getOrNull()

    fun recordNonFatal(context: Context, error: Throwable) {
        crashlyticsOrNull(context)?.recordException(error)
    }
}

class FirebaseNotConfiguredException : IllegalStateException(
    "Firebase isn't connected yet. Add your google-services.json in app/ (see FIREBASE_SETUP.md) to enable live Community Notes."
)
