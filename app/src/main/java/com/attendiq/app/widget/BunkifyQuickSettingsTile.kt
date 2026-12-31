package com.attendiq.app.widget

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.attendiq.app.MainActivity
import com.attendiq.core.common.AttendanceCalculationEngine
import com.attendiq.core.common.CampusClock
import com.attendiq.core.model.LectureLifecycle
import com.attendiq.core.notifications.NotificationEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Android Quick Settings Tile for instant access to Bunkify's pending count & next class.
 * NEVER bypasses lecture end-time attendance locks — tapping opens the app cleanly.
 */
class BunkifyQuickSettingsTile : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val repo = EntryPointAccessors.fromApplication(
                    applicationContext,
                    NotificationEntryPoint::class.java
                ).repository()
                val instances = repo.observeLectureInstances().first()
                val now = CampusClock.nowDateTime()
                val pendingCount = instances.count {
                    AttendanceCalculationEngine.resolveLifecycle(it, now) == LectureLifecycle.AWAITING_CONFIRMATION
                }
                val todayIso = now.toLocalDate().format(CampusClock.DATE_FMT)
                val next = instances
                    .filter { it.date == todayIso && CampusClock.parseTime(it.endTime).isAfter(now.toLocalTime()) }
                    .minByOrNull { it.startTime }

                tile.label = "Bunkify"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = when {
                        pendingCount > 0 -> "$pendingCount pending"
                        next != null -> "${next.subjectCode} ${next.startTime}"
                        else -> "All done today"
                    }
                }
                tile.state = if (pendingCount > 0) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                tile.updateTile()
            }
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(this, 1001, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
