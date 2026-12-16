package com.bal1st1k.geminiwidget.tools

import com.bal1st1k.geminiwidget.config.optTrimmedString
import com.bal1st1k.geminiwidget.notifications.ReminderScheduling
import com.bal1st1k.geminiwidget.schedule.ClassEntry
import com.bal1st1k.geminiwidget.schedule.ScheduleCalculator
import com.bal1st1k.geminiwidget.schedule.ScheduleConfig
import com.bal1st1k.geminiwidget.schedule.ScheduleRepository
import com.bal1st1k.geminiwidget.schedule.WeekType
import org.json.JSONArray
import org.json.JSONObject

/**
 * Saves a parsed weekly class schedule and immediately schedules the next class alarm.
 */
class SaveClassScheduleTool(
    private val repository: ScheduleRepository,
    private val scheduler: ReminderScheduling
) : AssistantTool {

    override val name: String = NAME

    override val description: String =
        "Saves a weekly school/university class schedule and schedules proactive reminders before classes."

    override fun parametersSchema(): JSONObject = JSONObject().apply {
        put("type", "object")
        put(
            "properties",
            JSONObject().apply {
                put(
                    "classes",
                    JSONObject().apply {
                        put("type", "array")
                        put(
                            "description",
                            "List of class entries with day_of_week (1=Mon..7=Sun), start_time (HH:mm), optional end_time (HH:mm), subject, optional room, and optional week_type (ALL, ODD, EVEN)."
                        )
                        put(
                            "items",
                            JSONObject().apply {
                                put("type", "object")
                                put(
                                    "properties",
                                    JSONObject().apply {
                                        put("day_of_week", JSONObject().put("type", "integer"))
                                        put("start_time", JSONObject().put("type", "string"))
                                        put("end_time", JSONObject().put("type", "string"))
                                        put("subject", JSONObject().put("type", "string"))
                                        put("room", JSONObject().put("type", "string"))
                                        put("week_type", JSONObject().put("type", "string"))
                                    }
                                )
                                put("required", JSONArray().put("day_of_week").put("start_time").put("subject"))
                            }
                        )
                    }
                )
                put(
                    "remind_minutes_before",
                    JSONObject().put("type", "integer")
                        .put("description", "Minutes before class start to notify. Defaults to existing/10.")
                )
                put(
                    "enabled",
                    JSONObject().put("type", "boolean")
                        .put("description", "Whether schedule reminders are enabled. Defaults to true.")
                )
            }
        )
        put("required", JSONArray().put("classes"))
    }

    override fun execute(arguments: JSONObject): ToolExecutionResult {
        val array = arguments.optJSONArray("classes")
        if (array == null || array.length() == 0) {
            return ToolExecutionResult(
                ok = false,
                payload = JSONObject().put("error", "Parameter 'classes' must be a non-empty array."),
                displaySummary = "empty schedule"
            )
        }
        if (array.length() > MAX_CLASS_ENTRIES) {
            return ToolExecutionResult(
                ok = false,
                payload = JSONObject().put("error", "Too many class entries (max $MAX_CLASS_ENTRIES)."),
                displaySummary = "too many class entries"
            )
        }

        val parsedEntries = mutableListOf<ClassEntry>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i)
                ?: return ToolExecutionResult(
                    ok = false,
                    payload = JSONObject().put("error", "Invalid class entry at index $i: expected JSON object."),
                    displaySummary = "invalid class entry"
                )
            val day = item.optInt("day_of_week", -1)
            val startRaw = item.optTrimmedString("start_time").orEmpty()
            val subject = item.optTrimmedString("subject").orEmpty()
            val startNormalized = ScheduleCalculator.normalizeTime(startRaw)
            if (day !in 1..7 || startNormalized == null || subject.isEmpty()) {
                return ToolExecutionResult(
                    ok = false,
                    payload = JSONObject().put(
                        "error",
                        "Invalid class entry at index $i: require day_of_week (1..7), valid start_time (HH:mm), and non-empty subject."
                    ),
                    displaySummary = "invalid class entry"
                )
            }
            val endRaw = item.optTrimmedString("end_time").orEmpty()
            val endNormalized = if (endRaw.isNotEmpty()) {
                ScheduleCalculator.normalizeTime(endRaw)
                    ?: return ToolExecutionResult(
                        ok = false,
                        payload = JSONObject().put(
                            "error",
                            "Invalid class entry at index $i: invalid end_time (expected HH:mm)."
                        ),
                        displaySummary = "invalid class entry"
                    )
            } else {
                null
            }
            if (endNormalized != null && endNormalized <= startNormalized) {
                return ToolExecutionResult(
                    ok = false,
                    payload = JSONObject().put(
                        "error",
                        "Invalid class entry at index $i: end_time must be later than start_time."
                    ),
                    displaySummary = "invalid class time range"
                )
            }
            val room = item.optTrimmedString("room")
            val weekTypeRaw = item.optTrimmedString("week_type")
            val weekType = WeekType.parse(weekTypeRaw)
            if (weekTypeRaw != null && weekTypeRaw.uppercase() !in WeekType.values().map { it.name }) {
                return ToolExecutionResult(
                    ok = false,
                    payload = JSONObject().put(
                        "error",
                        "Invalid class entry at index $i: week_type must be ALL, ODD, or EVEN."
                    ),
                    displaySummary = "invalid week type"
                )
            }

            parsedEntries.add(
                ClassEntry(
                    dayOfWeek = day,
                    startTime = startNormalized,
                    endTime = endNormalized,
                    subject = subject,
                    room = room,
                    weekType = weekType
                )
            )
        }

        val existing = repository.loadConfig()
        val remindMinutes = if (arguments.has("remind_minutes_before") && !arguments.isNull("remind_minutes_before")) {
            arguments.optInt("remind_minutes_before", existing.remindMinutesBefore).coerceIn(0, 180)
        } else {
            existing.remindMinutesBefore
        }
        val enabled = if (arguments.has("enabled") && !arguments.isNull("enabled")) {
            arguments.optBoolean("enabled", true)
        } else {
            true
        }

        val updated = ScheduleConfig(
            enabled = enabled,
            remindMinutesBefore = remindMinutes,
            entries = parsedEntries
        )
        repository.saveConfig(updated)
        scheduler.rescheduleAll()

        return ToolExecutionResult(
            ok = true,
            payload = JSONObject().apply {
                put("saved", true)
                put("count", parsedEntries.size)
                put("enabled", updated.enabled)
                put("remind_minutes_before", updated.remindMinutesBefore)
            },
            displaySummary = "${parsedEntries.size} class(es) saved"
        )
    }

    companion object {
        const val NAME = "save_class_schedule"
        private const val MAX_CLASS_ENTRIES = 200
    }
}
