package com.bal1st1k.geminiwidget.tools

import com.bal1st1k.geminiwidget.calendar.CalendarClient
import com.bal1st1k.geminiwidget.calendar.CalendarOperationException
import com.bal1st1k.geminiwidget.calendar.CalendarPermissionException
import com.bal1st1k.geminiwidget.config.optTrimmedString
import org.json.JSONArray
import org.json.JSONObject

/**
 * Inserts a local calendar event with a reminder alert through [CalendarClient].
 */
class CreateCalendarEventTool(
    private val calendarClient: CalendarClient
) : AssistantTool {

    override val name: String = NAME

    override val description: String =
        "Creates an event or time-bound reminder in the local Android calendar."

    override fun parametersSchema(): JSONObject = JSONObject().apply {
        put("type", "object")
        put(
            "properties",
            JSONObject().apply {
                put(
                    "title",
                    JSONObject().apply {
                        put("type", "string")
                        put("description", "Short, clear event title.")
                    }
                )
                put(
                    "start_iso",
                    JSONObject().apply {
                        put("type", "string")
                        put(
                            "description",
                            "Start date/time in ISO-8601 format (e.g. 2026-11-30T15:00:00+02:00 or 2026-11-30 for all-day)."
                        )
                    }
                )
                put(
                    "end_iso",
                    JSONObject().apply {
                        put("type", "string")
                        put("description", "Optional end date/time in ISO-8601 format. Defaults to +1 hour (or +1 day for all-day).")
                    }
                )
                put(
                    "description",
                    JSONObject().apply {
                        put("type", "string")
                        put("description", "Optional event notes or description.")
                    }
                )
                put(
                    "all_day",
                    JSONObject().apply {
                        put("type", "boolean")
                        put("description", "True for all-day events without a specific time. Defaults to false.")
                    }
                )
                put(
                    "reminder_minutes",
                    JSONObject().apply {
                        put("type", "integer")
                        put("description", "Alert reminder lead time in minutes. Defaults to 15.")
                    }
                )
            }
        )
        put("required", JSONArray().put("title").put("start_iso"))
    }

    override fun execute(arguments: JSONObject): ToolExecutionResult {
        val title = arguments.optTrimmedString("title").orEmpty()
        val startIso = arguments.optTrimmedString("start_iso").orEmpty()
        if (title.isEmpty() || startIso.isEmpty()) {
            return ToolExecutionResult(
                ok = false,
                payload = JSONObject().put("error", "Parameters 'title' and 'start_iso' are required."),
                displaySummary = "missing title or start_iso"
            )
        }

        val endIso = arguments.optTrimmedString("end_iso")
        val description = arguments.optTrimmedString("description")
        val allDay = arguments.optBoolean("all_day", false)
        val reminderMinutes = if (arguments.has("reminder_minutes") && !arguments.isNull("reminder_minutes")) {
            arguments.optInt("reminder_minutes", CalendarClient.DEFAULT_REMINDER_MINUTES)
        } else {
            CalendarClient.DEFAULT_REMINDER_MINUTES
        }

        if (!arguments.optBoolean("confirmed", false)) {
            return ToolExecutionResult(
                ok = false,
                payload = JSONObject().apply {
                    put("confirmation_required", true)
                    put("action", "create_calendar_event")
                    put("created", false)
                    put("title", title)
                    put("start_iso", startIso)
                    if (endIso != null) put("end_iso", endIso)
                    if (description != null) put("description", description)
                    put("all_day", allDay)
                    put("reminder_minutes", reminderMinutes)
                },
                displaySummary = "calendar event requires confirmation"
            )
        }

        return try {
            val created = calendarClient.createEvent(
                title = title,
                startIso = startIso,
                endIso = endIso,
                description = description,
                allDay = allDay,
                reminderMinutes = reminderMinutes
            )
            val payload = JSONObject().apply {
                put("created", true)
                put("event_id", created.eventId)
                put("calendar_id", created.calendarId)
                put("calendar_name", created.calendarName)
                put("title", created.title)
                put("start_iso", created.startIso)
                put("end_iso", created.endIso)
                put("all_day", created.allDay)
                put("reminder_minutes", created.reminderMinutes)
            }
            ToolExecutionResult(
                ok = true,
                payload = payload,
                displaySummary = "event created: ${created.title}"
            )
        } catch (e: CalendarPermissionException) {
            ToolExecutionResult(
                ok = false,
                payload = JSONObject().apply {
                    put("created", false)
                    put("permission_required", true)
                    put("error", e.message ?: "Calendar permission denied.")
                },
                displaySummary = "calendar permission required"
            )
        } catch (e: CalendarOperationException) {
            ToolExecutionResult(
                ok = false,
                payload = JSONObject().apply {
                    put("created", false)
                    put("error", e.message ?: "Calendar operation failed.")
                },
                displaySummary = "calendar operation failed"
            )
        } catch (e: IllegalArgumentException) {
            ToolExecutionResult(
                ok = false,
                payload = JSONObject().apply {
                    put("created", false)
                    put("error", e.message ?: "Invalid calendar date/time.")
                },
                displaySummary = "invalid calendar date/time"
            )
        }
    }

    companion object {
        const val NAME = "create_calendar_event"
    }
}
