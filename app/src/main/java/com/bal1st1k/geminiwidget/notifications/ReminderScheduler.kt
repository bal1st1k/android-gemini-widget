package com.bal1st1k.geminiwidget.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import com.bal1st1k.geminiwidget.R
import com.bal1st1k.geminiwidget.schedule.ClassOccurrence
import com.bal1st1k.geminiwidget.schedule.JsonScheduleRepository
import com.bal1st1k.geminiwidget.schedule.OneOffReminder
import com.bal1st1k.geminiwidget.schedule.ScheduleCalculator
import com.bal1st1k.geminiwidget.schedule.ScheduleRepository
import com.bal1st1k.geminiwidget.ui.MainActivity
import java.io.File
import java.time.Instant
import java.time.ZonedDateTime

/**
 * Abstraction used by assistant tools so scheduling logic is testable without Android.
 */
interface ReminderScheduling {
    fun rescheduleAll()
    fun scheduleOneOff(reminder: OneOffReminder)
}

/**
 * Pure formatting of notification texts (kept free of Android types).
 */
object ReminderText {
    fun classTitle(occurrence: ClassOccurrence, minutesBefore: Int): String {
        val room = occurrence.entry.room?.takeIf { it.isNotBlank() }?.let { " · каб. $it" }.orEmpty()
        return "Через $minutesBefore мин: ${occurrence.entry.subject}$room"
    }

    fun classBody(occurrence: ClassOccurrence): String {
        val start = occurrence.entry.startTime
        val end = occurrence.entry.endTime
        return if (end.isNullOrBlank()) start else "$start–$end"
    }
}

/**
 * Schedules exact (or safely degraded) AlarmManager alarms for class reminders and one-off reminders.
 */
class ReminderScheduler(
    context: Context,
    private val repository: ScheduleRepository,
    private val clock: () -> ZonedDateTime = { ZonedDateTime.now() }
) : ReminderScheduling {

    private val appContext: Context = context.applicationContext
    private val alarmManager: AlarmManager =
        appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override fun rescheduleAll() {
        ensureChannel(appContext)
        rescheduleClassReminder()
        val nowMillis = clock().toInstant().toEpochMilli()
        for (reminder in repository.listReminders()) {
            if (reminder.triggerAtMillis <= nowMillis) {
                repository.removeReminder(reminder.id)
            } else {
                scheduleOneOffAlarm(reminder)
            }
        }
    }

    fun rescheduleClassReminder(minTriggerAfterMillis: Long = 0L) {
        ensureChannel(appContext)
        val pending = classPendingIntent(null)
        alarmManager.cancel(pending)

        val config = repository.loadConfig()
        val now = clock()
        val nowMillis = now.toInstant().toEpochMilli()
        val searchAnchor = if (minTriggerAfterMillis > nowMillis) {
            ZonedDateTime.ofInstant(Instant.ofEpochMilli(minTriggerAfterMillis), now.zone)
        } else {
            now
        }
        val next = ScheduleCalculator.nextReminder(config, searchAnchor) ?: return
        val triggerAtMillis = next.triggerAt.toInstant().toEpochMilli()

        val intent = Intent(appContext, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_CLASS_REMINDER
            putExtra(AlarmReceiver.EXTRA_TITLE, ReminderText.classTitle(next, config.remindMinutesBefore))
            putExtra(AlarmReceiver.EXTRA_TEXT, ReminderText.classBody(next))
            putExtra(AlarmReceiver.EXTRA_TRIGGER_AT_MILLIS, triggerAtMillis)
        }
        val pi = PendingIntent.getBroadcast(
            appContext, REQUEST_CLASS, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setAlarm(triggerAtMillis, pi)
    }

    override fun scheduleOneOff(reminder: OneOffReminder) {
        ensureChannel(appContext)
        repository.addReminder(reminder)
        scheduleOneOffAlarm(reminder)
    }

    private fun scheduleOneOffAlarm(reminder: OneOffReminder) {
        ensureChannel(appContext)
        val requestCode = safeOneOffCode(reminder.id)
        val intent = Intent(appContext, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_ONE_OFF
            putExtra(AlarmReceiver.EXTRA_ID, reminder.id)
            putExtra(AlarmReceiver.EXTRA_TITLE, reminder.title)
            putExtra(AlarmReceiver.EXTRA_TEXT, reminder.message)
        }
        val pi = PendingIntent.getBroadcast(
            appContext, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setAlarm(reminder.triggerAtMillis, pi)
    }

    fun removeReminder(id: String) {
        repository.removeReminder(id)
    }

    private fun classPendingIntent(extras: Intent?): PendingIntent {
        val intent = extras ?: Intent(appContext, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_CLASS_REMINDER
        }
        return PendingIntent.getBroadcast(
            appContext, REQUEST_CLASS, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Exact when permitted, otherwise a safe inexact fallback. Never throws SecurityException or quota IllegalStateException. */
    private fun setAlarm(triggerAtMillis: Long, pi: PendingIntent) {
        val exactAllowed = canScheduleExact(appContext)
        try {
            if (exactAllowed) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        } catch (_: SecurityException) {
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } catch (_: IllegalStateException) {
                // AlarmManager per-app quota exceeded; ignore rather than crashing.
            }
        } catch (_: IllegalStateException) {
            // AlarmManager per-app quota exceeded; ignore rather than crashing.
        }
    }

    companion object {
        const val CHANNEL_ID = "assistant_reminders"
        private const val REQUEST_CLASS = 7001
        internal const val NOTIFICATION_ID_CLASS = 9001

        internal fun safeOneOffCode(id: String): Int {
            var code = id.hashCode()
            while (code == REQUEST_CLASS || code == NOTIFICATION_ID_CLASS) {
                code += 1
            }
            return code
        }

        fun create(context: Context): ReminderScheduler =
            ReminderScheduler(
                context,
                JsonScheduleRepository(File(context.applicationContext.filesDir, "schedule.json"))
            )

        fun canScheduleExact(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            return am.canScheduleExactAlarms()
        }

        fun canPostNotifications(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
            return context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        }

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "AI Assist reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Class and one-off reminders"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 150, 250)
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            }
            nm.createNotificationChannel(channel)
        }

        fun showNotification(context: Context, notificationId: Int, title: String, text: String) {
            if (!canPostNotifications(context)) return
            ensureChannel(context)
            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = android.app.Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(android.app.Notification.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .setCategory(android.app.Notification.CATEGORY_REMINDER)
                .build()
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(notificationId, notification)
        }
    }
}
