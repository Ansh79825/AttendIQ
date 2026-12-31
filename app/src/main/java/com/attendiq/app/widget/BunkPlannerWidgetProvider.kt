package com.attendiq.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.attendiq.app.MainActivity
import com.attendiq.app.R
import com.attendiq.core.common.AttendanceCalculationEngine
import com.attendiq.core.common.SmartBunkPlannerEngine
import com.attendiq.core.notifications.NotificationEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BunkPlannerWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    NotificationEntryPoint::class.java
                ).repository()
                val profile = repo.getActiveProfileOnce()
                val target = profile?.targetPercentage ?: 75.0
                val instances = repo.observeLectureInstances().first()
                val overall = AttendanceCalculationEngine.summarize(instances, targetPercentage = target)
                val safeBunks = SmartBunkPlannerEngine.maxSafeSkipsForCurrentStanding(overall.totalAttended, overall.totalConducted, target)
                val lowCount = instances
                    .groupBy { it.subjectCode }
                    .count { (_, list) ->
                        val s = AttendanceCalculationEngine.summarize(list, targetPercentage = target)
                        s.totalConducted > 0 && s.percentage < target
                    }

                val headline = when {
                    overall.totalConducted == 0 -> "Mark classes to unlock"
                    safeBunks > 0 -> "$safeBunks safe bunk(s)"
                    else -> "Attend next classes!"
                }
                val sub = if (lowCount > 0) "$lowCount subject(s) below ${target.toInt()}% • Tap to plan"
                else "All tracked subjects safe • Tap to simulate"

                ids.forEach { id ->
                    val views = RemoteViews(context.packageName, R.layout.widget_bunk_planner).apply {
                        setTextViewText(R.id.wb_headline, headline)
                        setTextViewText(R.id.wb_sub, sub)
                        val pi = PendingIntent.getActivity(
                            context, 2,
                            Intent(context, MainActivity::class.java),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        setOnClickPendingIntent(R.id.wb_root, pi)
                    }
                    manager.updateAppWidget(id, views)
                }
            } catch (_: Throwable) {
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, BunkPlannerWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                context.sendBroadcast(Intent(context, BunkPlannerWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                })
            }
        }
    }
}
