package com.bal1st1k.geminiwidget.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Shows fired reminders, removes one-off entries, and immediately reschedules the next class reminder.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val scheduler = ReminderScheduler.create(context)
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Reminder" }
        val text = intent.getStringExtra(EXTRA_TEXT).orEmpty()

        var minTriggerAfterMillis = 0L
        when (intent.action) {
            ACTION_ONE_OFF -> {
                val id = intent.getStringExtra(EXTRA_ID).orEmpty()
                val notifId = ReminderScheduler.safeOneOffCode(id)
                ReminderScheduler.showNotification(context, notifId, title, text)
                if (id.isNotEmpty()) {
                    scheduler.removeReminder(id)
                }
            }
            ACTION_CLASS_REMINDER -> {
                ReminderScheduler.showNotification(context, ReminderScheduler.NOTIFICATION_ID_CLASS, title, text)
                minTriggerAfterMillis = intent.getLongExtra(EXTRA_TRIGGER_AT_MILLIS, 0L)
            }
            else -> return
        }
        scheduler.rescheduleClassReminder(minTriggerAfterMillis)
    }

    companion object {
        const val ACTION_CLASS_REMINDER = "com.bal1st1k.geminiwidget.action.CLASS_REMINDER"
        const val ACTION_ONE_OFF = "com.bal1st1k.geminiwidget.action.ONE_OFF_REMINDER"
        const val EXTRA_ID = "extra_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TEXT = "extra_text"
        const val EXTRA_TRIGGER_AT_MILLIS = "extra_trigger_at_millis"
    }
}
