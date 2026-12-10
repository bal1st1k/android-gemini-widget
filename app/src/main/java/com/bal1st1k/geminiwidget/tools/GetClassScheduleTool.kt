package com.bal1st1k.geminiwidget.tools

import com.bal1st1k.geminiwidget.schedule.ScheduleCalculator
import com.bal1st1k.geminiwidget.schedule.ScheduleRepository
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Returns the stored class schedule (optionally filtered by day_of_week), current ISO week parity,
 * and the next upcoming class.
 */
class GetClassScheduleTool(
    private val repository: ScheduleRepository,
    private val clock: () -> ZonedDateTime = { ZonedDateTime.now() }
) : AssistantTool {

    override val name: String = NAME

    override val description: String =
        "Reads the saved weekly class schedule, current week parity (ODD/EVEN), and the next upcoming class. " +
            "Optional 'day_of_week' (1=Mon..7=Sun) filters classes for that day."

    override fun parametersSchema(): JSONObject = JSONObject().apply {
        put("type", "object")
        put(
            "properties",
            JSONObject().put(
                "day_of_week",
                JSONObject().apply {
                    put("type", "integer")
                    put("description", "Optional ISO day of week (1=Monday .. 7=Sunday).")
                }
            )
        )
    }

    override fun execute(arguments: JSONObject): ToolExecutionResult {
        val now = clock()
        val config = repository.loadConfig()
        val dayFilter = if (arguments.has("day_of_week") && !arguments.isNull("day_of_week")) {
            val rawDay = arguments.optInt("day_of_week", -1)
            if (rawDay !in 1..7) {
                return ToolExecutionResult(
                    ok = false,
                    payload = JSONObject().put("error", "day_of_week must be between 1 (Monday) and 7 (Sunday)."),
                    displaySummary = "invalid day_of_week"
                )
            }
            rawDay
        } else {
            null
        }

        val filtered = config.entries
            .filter { dayFilter == null || it.dayOfWeek == dayFilter }
            .sortedWith(
                compareBy(
                    { it.dayOfWeek },
                    { ScheduleCalculator.parseTime(it.startTime) ?: LocalTime.MAX },
                    { it.startTime }
                )
            )

        val classesArr = JSONArray()
        for (entry in filtered) {
            classesArr.put(
                JSONObject().apply {
                    put("day_of_week", entry.dayOfWeek)
                    put("start_time", entry.startTime)
                    if (entry.endTime != null) put("end_time", entry.endTime)
                    put("subject", entry.subject)
                    if (entry.room != null) put("room", entry.room)
                    put("week_type", entry.weekType.name)
                }
            )
        }

        val next = ScheduleCalculator.nextClass(config, now)
        val parity = ScheduleCalculator.weekParity(now.toLocalDate())

        val payload = JSONObject().apply {
            put("enabled", config.enabled)
            put("remind_minutes_before", config.remindMinutesBefore)
            put("total_classes", config.entries.size)
            put("current_week_parity", parity.name)
            put("classes", classesArr)
            if (next != null) {
                put(
                    "next_class",
                    JSONObject().apply {
                        put("subject", next.entry.subject)
                        put("day_of_week", next.entry.dayOfWeek)
                        put("start_time", next.entry.startTime)
                        if (next.entry.endTime != null) put("end_time", next.entry.endTime)
                        if (next.entry.room != null) put("room", next.entry.room)
                        put("start_iso", next.startAt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
                    }
                )
            }
        }

        val summary = when {
            config.entries.isEmpty() -> "no schedule saved"
            next != null -> "next: ${next.entry.subject} (${next.entry.startTime})"
            else -> "${filtered.size} class(es)"
        }
        return ToolExecutionResult(
            ok = true,
            payload = payload,
            displaySummary = summary
        )
    }

    companion object {
        const val NAME = "get_class_schedule"
    }
}
