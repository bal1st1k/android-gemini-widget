package com.bal1st1k.geminiwidget.tools

import com.bal1st1k.geminiwidget.calendar.AndroidCalendarClient
import com.bal1st1k.geminiwidget.config.optTrimmedString
import com.bal1st1k.geminiwidget.notifications.ReminderScheduling
import com.bal1st1k.geminiwidget.schedule.OneOffReminder
import org.json.JSONArray
import org.json.JSONObject
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * Schedules a one-off local push notification via [ReminderScheduling].
 */
class ScheduleNotificationTool(
    private val scheduler: ReminderScheduling,
    private val clock: () -> ZonedDateTime = { ZonedDateTime.now() }
) : AssistantTool {

    override val name: String = NAME

    override val description: String =
        "Schedules a one-off push notification reminder on the device at a specific ISO-8601 time."

    override fun parametersSchema(): JSONObject = JSONObject().apply {
        put("type", "object")
        put(
            "properties",
            JSONObject().apply {
                put(
                    "title",
                    JSONObject().put("type", "string")
                        .put("description", "Short notification title.")
                )
                put(
                    "text",
                    JSONObject().put("type", "string")
                        .put("description", "Notification body text.")
                )
                put(
                    "trigger_iso",
                    JSONObject().put("type", "string")
                        .put("description", "Trigger timestamp in ISO-8601 format (e.g. 2026-11-30T19:00:00+02:00).")
                )
            }
        )
        put("required", JSONArray().put("title").put("text").put("trigger_iso"))
    }

    override fun execute(arguments: JSONObject): ToolExecutionResult {
        val title = arguments.optTrimmedString("title").orEmpty()
        val text = arguments.optTrimmedString("text").orEmpty()
        val triggerIso = arguments.optTrimmedString("trigger_iso").orEmpty()

        if (title.isEmpty() || text.isEmpty() || triggerIso.isEmpty()) {
            return ToolExecutionResult(
                ok = false,
                payload = JSONObject().put("error", "Parameters 'title', 'text', and 'trigger_iso' are required."),
                displaySummary = "missing notification fields"
            )
        }

        val now = clock()
        val triggerZdt = try {
            AndroidCalendarClient.parseZonedDateTime(triggerIso, now.zone)
        } catch (e: IllegalArgumentException) {
            return ToolExecutionResult(
                ok = false,
                payload = JSONObject().put("error", e.message ?: "Invalid trigger_iso"),
                displaySummary = "invalid trigger_iso"
            )
        }

        val triggerMillis = triggerZdt.toInstant().toEpochMilli()
        if (triggerMillis <= now.toInstant().toEpochMilli()) {
            return ToolExecutionResult(
                ok = false,
                payload = JSONObject().put("error", "trigger_iso must be in the future."),
                displaySummary = "trigger time in past"
            )
        }

        val reminder = OneOffReminder(
            id = UUID.randomUUID().toString(),
            title = title.take(MAX_TITLE_LENGTH),
            message = text.take(MAX_TEXT_LENGTH),
            triggerAtMillis = triggerMillis
        )
        scheduler.scheduleOneOff(reminder)

        val formattedIso = triggerZdt.withZoneSameInstant(now.zone)
            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

        return ToolExecutionResult(
            ok = true,
            payload = JSONObject().apply {
                put("scheduled", true)
                put("id", reminder.id)
                put("title", reminder.title)
                put("text", reminder.message)
                put("trigger_iso", formattedIso)
                put("trigger_at_ms", reminder.triggerAtMillis)
            },
            displaySummary = "reminder set"
        )
    }

    companion object {
        const val NAME = "schedule_notification"
        private const val MAX_TITLE_LENGTH = 120
        private const val MAX_TEXT_LENGTH = 500
    }
}
