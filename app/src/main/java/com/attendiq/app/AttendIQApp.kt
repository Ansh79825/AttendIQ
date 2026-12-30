package com.attendiq.app

import android.app.Application
import com.attendiq.core.data.firebase.FirebaseConfigGuard
import com.attendiq.core.notifications.NotificationChannels
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class AttendIQApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationChannels.ensureAll(this)
        if (FirebaseConfigGuard.isConfigured(this)) {
            runCatching {
                val appCheck = FirebaseAppCheck.getInstance()
                val factory = if (BuildConfig.DEBUG) {
                    // Load debug App Check factory reflectively so release builds never reference it
                    val cls = Class.forName("com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory")
                    val method = cls.getMethod("getInstance")
                    method.invoke(null) as com.google.firebase.appcheck.AppCheckProviderFactory
                } else {
                    PlayIntegrityAppCheckProviderFactory.getInstance()
                }
                appCheck.installAppCheckProviderFactory(factory)
            }.onFailure { FirebaseConfigGuard.recordNonFatal(this, it) }
        }
    }
}
