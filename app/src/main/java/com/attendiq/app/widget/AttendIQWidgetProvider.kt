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
import com.attendiq.core.common.CampusClock
import com.attendiq.core.notifications.NotificationEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AttendIQWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    NotificationEntryPoint::class.java
                ).repository()
                val instances = repo.observeLectureInstances().first()
                val summary = AttendanceCalculationEngine.summarize(instances)
                val today = CampusClock.today().format(CampusClock.DATE_FMT)
                val nowTime = CampusClock.nowTime()
                val next = instances
                    .filter { it.date == today && CampusClock.parseTime(it.endTime).isAfter(nowTime) }
                    .minByOrNull { it.startTime }

                val pctText = if (summary.totalConducted > 0) String.format("%.0f%%", summary.percentage) else "--%"
                val nextText = next?.let { "${it.subjectCode} @ ${CampusClock.formatDisplayTime(it.startTime)}\n${it.room}" }
                    ?: "No more classes today"

                ids.forEach { id ->
                    val views = RemoteViews(context.packageName, R.layout.widget_attendiq).apply {
                        setTextViewText(R.id.widget_pct, pctText)
                        setTextViewText(R.id.widget_next, nextText)
                        val pi = PendingIntent.getActivity(
                            context, 0,
                            Intent(context, MainActivity::class.java),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        setOnClickPendingIntent(R.id.widget_root, pi)
                    }
                    manager.updateAppWidget(id, views)
                }
            } catch (_: Throwable) {
                // Keep default widget layout gracefully on cold start
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, AttendIQWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val intent = Intent(context, AttendIQWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
            TodaysTimetableWidgetProvider.refresh(context)
            BunkPlannerWidgetProvider.refresh(context)
        }
    }
}
