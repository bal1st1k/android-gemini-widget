package com.bal1st1k.geminiwidget.tools

import com.bal1st1k.geminiwidget.calendar.CalendarClient
import com.bal1st1k.geminiwidget.calendar.CalendarOperationException
import com.bal1st1k.geminiwidget.calendar.CalendarPermissionException
import com.bal1st1k.geminiwidget.config.optTrimmedString
import org.json.JSONArray
import org.json.JSONObject

/**
 * Queries upcoming events from the local Android calendar through [CalendarClient].
 */
class GetCalendarEventsTool(
    private val calendarClient: CalendarClient
) : AssistantTool {

    override val name: String = NAME

    override val description: String =
        "Reads events from the local Android calendar starting from a given date for a number of days."

    override fun parametersSchema(): JSONObject = JSONObject().apply {
        put("type", "object")
        put(
            "properties",
            JSONObject().apply {
                put(
                    "start_date_iso",
                    JSONObject().apply {
                        put("type", "string")
                        put("description", "Start date in YYYY-MM-DD format. Optional; defaults to today.")
                    }
                )
                put(
                    "days",
                    JSONObject().apply {
                        put("type", "integer")
                        put("description", "Number of days to inspect starting from start_date_iso. Defaults to 1.")
                    }
                )
            }
        )
    }

    override fun execute(arguments: JSONObject): ToolExecutionResult {
        val startDateIso = arguments.optTrimmedString("start_date_iso")
        val days = if (arguments.has("days") && !arguments.isNull("days")) {
            arguments.optInt("days", CalendarClient.DEFAULT_QUERY_DAYS)
        } else {
            CalendarClient.DEFAULT_QUERY_DAYS
        }

        return try {
            val events = calendarClient.getEvents(startDateIso = startDateIso, days = days)
            val eventsArray = JSONArray()
            for (event in events) {
                eventsArray.put(
                    JSONObject().apply {
                        put("event_id", event.eventId)
                        put("title", event.title)
                        put("start_iso", event.startIso)
                        put("end_iso", event.endIso)
                        put("all_day", event.allDay)
                        if (event.location != null) put("location", event.location)
                        if (event.description != null) put("description", event.description)
                        if (event.calendarName != null) put("calendar_name", event.calendarName)
                    }
                )
            }

            val payload = JSONObject().apply {
                put("count", events.size)
                put("days", days.coerceIn(1, 31))
                if (startDateIso != null) put("start_date_iso", startDateIso)
                put("events", eventsArray)
            }
            ToolExecutionResult(
                ok = true,
                payload = payload,
                displaySummary = "${events.size} event(s)"
            )
        } catch (e: CalendarPermissionException) {
            ToolExecutionResult(
                ok = false,
                payload = JSONObject().apply {
                    put("permission_required", true)
                    put("error", e.message ?: "Calendar permission denied.")
                },
                displaySummary = "calendar permission required"
            )
        } catch (e: CalendarOperationException) {
            ToolExecutionResult(
                ok = false,
                payload = JSONObject().apply {
                    put("error", e.message ?: "Calendar operation failed.")
                },
                displaySummary = "calendar operation failed"
            )
        } catch (e: IllegalArgumentException) {
            ToolExecutionResult(
                ok = false,
                payload = JSONObject().apply {
                    put("error", e.message ?: "Invalid calendar start date.")
                },
                displaySummary = "invalid calendar date"
            )
        }
    }

    companion object {
        const val NAME = "get_calendar_events"
    }
}
