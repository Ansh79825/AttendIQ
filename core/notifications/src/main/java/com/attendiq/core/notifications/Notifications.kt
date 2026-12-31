package com.attendiq.core.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.attendiq.core.common.CampusClock
import com.attendiq.core.data.AttendIQRepository
import com.attendiq.core.model.AttendanceStatus
import com.attendiq.core.model.LectureInstanceModel
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object NotificationChannels {
    const val LECTURE_REMINDERS = "lecture_reminders"
    const val ATTENDANCE_PROMPTS = "attendance_prompts"
    const val ACADEMIC_ALERTS = "academic_alerts"

    fun ensureAll(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channels = listOf(
            NotificationChannel(
                LECTURE_REMINDERS,
                "Lecture Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Upcoming lecture alerts with room & faculty details" },
            NotificationChannel(
                ATTENDANCE_PROMPTS,
                "Attendance Confirmations",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Post-lecture actionable prompts to mark attendance" },
            NotificationChannel(
                ACADEMIC_ALERTS,
                "Academic Summary & Warnings",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Morning schedule, low attendance warnings & weekly reports" }
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }
}

object LectureAlarmConstants {
    const val EXTRA_INSTANCE_ID = "extra_instance_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_PHASE = "extra_phase" // "PRE" or "POST"
    const val EXTRA_STATUS = "extra_status"
    const val EXTRA_NOTIFICATION_ID = "extra_notif_id"
    const val ACTION_MARK = "com.attendiq.ACTION_MARK_ATTENDANCE"
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface NotificationEntryPoint {
    fun repository(): AttendIQRepository
}

class LectureReminderScheduler(private val context: Context) {

    fun scheduleForInstances(instances: List<LectureInstanceModel>, minutesBefore: Int = 15, preEnabled: Boolean = true, postEnabled: Boolean = true) {
        NotificationChannels.ensureAll(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val nowMillis = System.currentTimeMillis()
        val zone = CampusClock.ZONE_KOLKATA

        for (item in instances) {
            val date = runCatching { CampusClock.parseDate(item.date) }.getOrNull() ?: continue
            val start = runCatching { CampusClock.parseTime(item.startTime) }.getOrNull() ?: continue
            val end = runCatching { CampusClock.parseTime(item.endTime) }.getOrNull() ?: continue

            if (preEnabled) {
                val triggerMillis = LocalDateTime.of(date, start)
                    .minusMinutes(minutesBefore.toLong())
                    .atZone(zone).toInstant().toEpochMilli()
                if (triggerMillis > nowMillis) {
                    val body = "Your ${item.subjectName} (${item.lectureType.label}) starts in $minutesBefore min in ${item.room} • ${item.facultyName}"
                    scheduleSingle(
                        alarmManager = alarmManager,
                        requestCode = ("PRE_${item.id}").hashCode(),
                        triggerMillis = triggerMillis,
                        instanceId = item.id,
                        phase = "PRE",
                        title = "Upcoming: ${item.subjectCode} in ${minutesBefore}m",
                        body = body
                    )
                }
            }

            if (postEnabled) {
                // Send actionable prompt immediately after the scheduled lecture ends!
                val triggerMillis = LocalDateTime.of(date, end)
                    .atZone(zone).toInstant().toEpochMilli()
                if (triggerMillis > nowMillis) {
                    val body = "How was your ${item.subjectCode} (${item.subjectName}) class? Mark your attendance."
                    scheduleSingle(
                        alarmManager = alarmManager,
                        requestCode = ("POST_${item.id}").hashCode(),
                        triggerMillis = triggerMillis,
                        instanceId = item.id,
                        phase = "POST",
                        title = "Class ended: ${item.subjectCode}",
                        body = body
                    )
                }
            }
        }
        scheduleDailySummaryWorker()
    }

    private fun scheduleSingle(
        alarmManager: AlarmManager,
        requestCode: Int,
        triggerMillis: Long,
        instanceId: String,
        phase: String,
        title: String,
        body: String
    ) {
        val intent = Intent(context, LectureAlarmReceiver::class.java).apply {
            putExtra(LectureAlarmConstants.EXTRA_INSTANCE_ID, instanceId)
            putExtra(LectureAlarmConstants.EXTRA_PHASE, phase)
            putExtra(LectureAlarmConstants.EXTRA_TITLE, title)
            putExtra(LectureAlarmConstants.EXTRA_BODY, body)
            putExtra(LectureAlarmConstants.EXTRA_NOTIFICATION_ID, requestCode)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
            }
        }.onFailure {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
        }
    }

    fun cancelForInstance(instanceId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        listOf("PRE_$instanceId", "POST_$instanceId").forEach { key ->
            val pi = PendingIntent.getBroadcast(
                context,
                key.hashCode(),
                Intent(context, LectureAlarmReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }
    }

    private fun scheduleDailySummaryWorker() {
        val req = PeriodicWorkRequestBuilder<DailyAcademicSummaryWorker>(24, TimeUnit.HOURS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "attendiq_daily_summary",
            ExistingPeriodicWorkPolicy.KEEP,
            req
        )
    }
}

class LectureAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        NotificationChannels.ensureAll(context)
        if (!hasNotifPermission(context)) return

        val instanceId = intent.getStringExtra(LectureAlarmConstants.EXTRA_INSTANCE_ID) ?: return
        val phase = intent.getStringExtra(LectureAlarmConstants.EXTRA_PHASE) ?: "PRE"
        val title = intent.getStringExtra(LectureAlarmConstants.EXTRA_TITLE) ?: "Bunkify Reminder"
        val body = intent.getStringExtra(LectureAlarmConstants.EXTRA_BODY) ?: ""
        val notifId = intent.getIntExtra(LectureAlarmConstants.EXTRA_NOTIFICATION_ID, instanceId.hashCode())

        val channel = if (phase == "POST") NotificationChannels.ATTENDANCE_PROMPTS else NotificationChannels.LECTURE_REMINDERS
        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

        if (phase == "POST") {
            builder.addAction(0, "Attended", actionIntent(context, notifId, instanceId, AttendanceStatus.ATTENDED, 1))
            builder.addAction(0, "Bunked", actionIntent(context, notifId, instanceId, AttendanceStatus.BUNKED, 2))
            builder.addAction(0, "Absent", actionIntent(context, notifId, instanceId, AttendanceStatus.ABSENT, 3))
        }

        context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { launch ->
            val contentPi = PendingIntent.getActivity(
                context, notifId, launch,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.setContentIntent(contentPi)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        }
        val pending = goAsync()
        val entryPoint = EntryPointAccessors.fromApplication(context.applicationContext, NotificationEntryPoint::class.java)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                entryPoint.repository().logNotification(
                    category = if (phase == "POST") "ATTENDANCE" else "LECTURE",
                    title = title,
                    body = body,
                    deepLinkRoute = if (phase == "POST") "home" else "calendar",
                    dedupKey = "${phase}_$instanceId"
                )
            } finally {
                pending.finish()
            }
        }
    }

    private fun actionIntent(
        context: Context,
        notifId: Int,
        instanceId: String,
        status: AttendanceStatus,
        codeOffset: Int
    ): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = LectureAlarmConstants.ACTION_MARK
            putExtra(LectureAlarmConstants.EXTRA_INSTANCE_ID, instanceId)
            putExtra(LectureAlarmConstants.EXTRA_STATUS, status.name)
            putExtra(LectureAlarmConstants.EXTRA_NOTIFICATION_ID, notifId)
        }
        return PendingIntent.getBroadcast(
            context,
            notifId + codeOffset * 31,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun hasNotifPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
}

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != LectureAlarmConstants.ACTION_MARK) return
        val instanceId = intent.getStringExtra(LectureAlarmConstants.EXTRA_INSTANCE_ID) ?: return
        val statusName = intent.getStringExtra(LectureAlarmConstants.EXTRA_STATUS) ?: return
        val notifId = intent.getIntExtra(LectureAlarmConstants.EXTRA_NOTIFICATION_ID, 0)
        val status = runCatching { AttendanceStatus.valueOf(statusName) }.getOrNull() ?: return

        val pendingResult = goAsync()
        val entryPoint = EntryPointAccessors.fromApplication(context.applicationContext, NotificationEntryPoint::class.java)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Repository enforces strict time-lock so notification actions cannot mark prematurely!
                val res = entryPoint.repository().markAttendance(instanceId, status, source = "NOTIFICATION")
                if (res.isSuccess) {
                    NotificationManagerCompat.from(context).cancel(notifId)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        val entryPoint = EntryPointAccessors.fromApplication(context.applicationContext, NotificationEntryPoint::class.java)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val upcoming = entryPoint.repository().getNextUpcomingInstancesForReminders(20)
                LectureReminderScheduler(context).scheduleForInstances(upcoming)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class DailyAcademicSummaryWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        NotificationChannels.ensureAll(applicationContext)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(applicationContext, android.Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return Result.success()

        val entryPoint = EntryPointAccessors.fromApplication(applicationContext, NotificationEntryPoint::class.java)
        val repo = entryPoint.repository()
        val upcoming = repo.getNextUpcomingInstancesForReminders(12)
        val todayIso = CampusClock.today().format(CampusClock.DATE_FMT)
        val todayCount = upcoming.count { it.date == todayIso }

        val text = if (todayCount > 0) {
            "You have $todayCount scheduled ${if (todayCount == 1) "class" else "classes"} today. First starts at ${CampusClock.formatDisplayTime(upcoming.first { it.date == todayIso }.startTime)}."
        } else {
            "No scheduled lectures for today. Great time for revision or assignments!"
        }

        val notif = NotificationCompat.Builder(applicationContext, NotificationChannels.ACADEMIC_ALERTS)
            .setSmallIcon(android.R.drawable.ic_menu_today)
            .setContentTitle("Bunkify • Today's Schedule")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .build()

        runCatching { NotificationManagerCompat.from(applicationContext).notify(9001, notif) }
        repo.logNotification(
            category = "SUMMARY",
            title = "Bunkify • Today's Schedule",
            body = text,
            deepLinkRoute = "calendar",
            dedupKey = "DAILY_SUMMARY_$todayIso"
        )
        return Result.success()
    }
}
