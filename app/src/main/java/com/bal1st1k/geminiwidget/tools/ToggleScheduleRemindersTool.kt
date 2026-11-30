package com.bal1st1k.geminiwidget.tools

import com.bal1st1k.geminiwidget.notifications.ReminderScheduling
import com.bal1st1k.geminiwidget.schedule.ScheduleRepository
import org.json.JSONArray
import org.json.JSONObject

/**
 * Enables or disables proactive class schedule reminders and optionally updates lead minutes.
 */
class ToggleScheduleRemindersTool(
    private val repository: ScheduleRepository,
    private val scheduler: ReminderScheduling
) : AssistantTool {

    override val name: String = NAME

    override val description: String =
        "Enables or disables automatic class schedule reminder notifications, and optionally updates remind_minutes_before."

    override fun parametersSchema(): JSONObject = JSONObject().apply {
        put("type", "object")
        put(
            "properties",
            JSONObject().apply {
                put(
                    "enabled",
                    JSONObject().put("type", "boolean")
                        .put("description", "True to enable class reminders, false to disable.")
                )
                put(
                    "remind_minutes_before",
                    JSONObject().put("type", "integer")
                        .put("description", "Optional minutes before class start (0..180).")
                )
            }
        )
        put("required", JSONArray().put("enabled"))
    }

    override fun execute(arguments: JSONObject): ToolExecutionResult {
        if (!arguments.has("enabled") || arguments.isNull("enabled")) {
            return ToolExecutionResult(
                ok = false,
                payload = JSONObject().put("error", "Parameter 'enabled' is required."),
                displaySummary = "missing enabled"
            )
        }

        val current = repository.loadConfig()
        val enabled = arguments.getBoolean("enabled")
        val minutes = if (arguments.has("remind_minutes_before") && !arguments.isNull("remind_minutes_before")) {
            arguments.optInt("remind_minutes_before", current.remindMinutesBefore).coerceIn(0, 180)
        } else {
            current.remindMinutesBefore
        }

        val updated = current.copy(enabled = enabled, remindMinutesBefore = minutes)
        repository.saveConfig(updated)
        scheduler.rescheduleAll()

        return ToolExecutionResult(
            ok = true,
            payload = JSONObject().apply {
                put("enabled", updated.enabled)
                put("remind_minutes_before", updated.remindMinutesBefore)
                put("classes_count", updated.entries.size)
            },
            displaySummary = if (enabled) "reminders on (${minutes}m)" else "reminders off"
        )
    }

    companion object {
        const val NAME = "toggle_schedule_reminders"
    }
}
