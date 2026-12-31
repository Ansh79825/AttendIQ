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
import com.attendiq.core.common.CampusClock
import com.attendiq.core.common.FreePeriodFinder
import com.attendiq.core.model.AttendanceStatus
import com.attendiq.core.notifications.NotificationEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class TodaysTimetableWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    NotificationEntryPoint::class.java
                ).repository()
                val instances = repo.observeLectureInstances().first()
                val today = CampusClock.today().format(CampusClock.DATE_FMT)
                val nowTime = CampusClock.nowTime()
                val todayList = instances.filter { it.date == today }.sortedBy { it.startTime }
                val completed = todayList.count { it.status.countsAsConducted }
                val upcoming = todayList.count {
                    it.status == AttendanceStatus.NOT_CONFIRMED && CampusClock.parseTime(it.endTime).isAfter(nowTime)
                }
                val fp = FreePeriodFinder.analyzeDay(today, todayList, nowTime)

                val lines = if (todayList.isEmpty()) {
                    "No classes scheduled today 🎉"
                } else {
                    todayList.take(4).joinToString("\n") {
                        "${it.startTime}  ${it.subjectCode}  •  ${it.room.substringBefore(" (")}"
                    }
                }
                val footer = "Done: $completed • Upcoming: $upcoming • Free: ${FreePeriodFinder.formatDuration(fp.totalFreeMinutes)}"

                ids.forEach { id ->
                    val views = RemoteViews(context.packageName, R.layout.widget_today_timetable).apply {
                        setTextViewText(R.id.wt_lines, lines)
                        setTextViewText(R.id.wt_footer, footer)
                        val pi = PendingIntent.getActivity(
                            context, 1,
                            Intent(context, MainActivity::class.java),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        setOnClickPendingIntent(R.id.wt_root, pi)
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
            val ids = manager.getAppWidgetIds(ComponentName(context, TodaysTimetableWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                context.sendBroadcast(Intent(context, TodaysTimetableWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                })
            }
        }
    }
}
