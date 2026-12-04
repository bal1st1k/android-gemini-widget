package com.bal1st1k.geminiwidget.schedule

import com.bal1st1k.geminiwidget.config.optTrimmedString
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.IsoFields
import java.util.concurrent.ConcurrentHashMap

enum class WeekType { ALL, ODD, EVEN;
    companion object {
        fun parse(raw: String?): WeekType =
            values().firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ALL
    }
}

data class ClassEntry(
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String? = null,
    val subject: String,
    val room: String? = null,
    val weekType: WeekType = WeekType.ALL
)

data class ScheduleConfig(
    val enabled: Boolean = true,
    val remindMinutesBefore: Int = DEFAULT_REMIND_MINUTES,
    val entries: List<ClassEntry> = emptyList()
) {
    companion object {
        const val DEFAULT_REMIND_MINUTES = 10
    }
}

data class OneOffReminder(
    val id: String,
    val title: String,
    val message: String,
    val triggerAtMillis: Long
)

/** A concrete upcoming occurrence of a [ClassEntry]. */
data class ClassOccurrence(
    val entry: ClassEntry,
    val startAt: ZonedDateTime,
    val endAt: ZonedDateTime?,
    val triggerAt: ZonedDateTime
)

/**
 * Pure helpers for time parsing, week parity and next class/reminder computation.
 */
object ScheduleCalculator {

    private val TIME_FORMAT = DateTimeFormatter.ofPattern("H:mm")

    fun parseTime(raw: String): LocalTime? = try {
        LocalTime.parse(raw.trim(), TIME_FORMAT)
    } catch (_: DateTimeParseException) {
        null
    }

    fun normalizeTime(raw: String): String? =
        parseTime(raw)?.format(DateTimeFormatter.ofPattern("HH:mm"))

    /** ODD when the ISO week-of-year is odd, otherwise EVEN. */
    fun weekParity(date: LocalDate): WeekType =
        if (date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) % 2 == 1) WeekType.ODD else WeekType.EVEN

    fun matchesWeek(entry: ClassEntry, date: LocalDate): Boolean =
        entry.weekType == WeekType.ALL || entry.weekType == weekParity(date)

    /** Upcoming class occurrences (start strictly after [now]) within [lookaheadDays], sorted by start. */
    fun upcomingOccurrences(
        config: ScheduleConfig,
        now: ZonedDateTime,
        lookaheadDays: Int = 21
    ): List<ClassOccurrence> {
        val result = mutableListOf<ClassOccurrence>()
        val today = now.toLocalDate()
        for (offset in 0..lookaheadDays) {
            val date = today.plusDays(offset.toLong())
            for (entry in config.entries) {
                if (entry.dayOfWeek != date.dayOfWeek.value) continue
                if (!matchesWeek(entry, date)) continue
                val start = parseTime(entry.startTime) ?: continue
                val startAt = ZonedDateTime.of(date, start, now.zone)
                if (!startAt.isAfter(now)) continue
                val endAt = entry.endTime?.let { parseTime(it) }?.let { ZonedDateTime.of(date, it, now.zone) }
                result.add(
                    ClassOccurrence(
                        entry = entry,
                        startAt = startAt,
                        endAt = endAt,
                        triggerAt = startAt.minusMinutes(config.remindMinutesBefore.toLong())
                    )
                )
            }
        }
        return result.sortedBy { it.startAt.toInstant() }
    }

    /** The next class that has not started yet. */
    fun nextClass(config: ScheduleConfig, now: ZonedDateTime): ClassOccurrence? =
        upcomingOccurrences(config, now).firstOrNull()

    /** The next class whose reminder trigger time is still in the future. */
    fun nextReminder(config: ScheduleConfig, now: ZonedDateTime): ClassOccurrence? =
        if (!config.enabled) {
            null
        } else {
            upcomingOccurrences(config, now)
                .filter { it.triggerAt.isAfter(now) }
                .minByOrNull { it.triggerAt.toInstant() }
        }
}

interface ScheduleRepository {
    fun loadConfig(): ScheduleConfig
    fun saveConfig(config: ScheduleConfig)
    fun listReminders(): List<OneOffReminder>
    fun addReminder(reminder: OneOffReminder)
    fun removeReminder(id: String): Boolean
}

/**
 * JSON file backed [ScheduleRepository] (filesDir/schedule.json).
 */
class JsonScheduleRepository(private val file: File) : ScheduleRepository {

    private val lock: Any = lockFor(file)

    override fun loadConfig(): ScheduleConfig = synchronized(lock) { readRoot().first }

    override fun saveConfig(config: ScheduleConfig) = synchronized(lock) {
        writeRoot(config, readRoot().second)
    }

    override fun listReminders(): List<OneOffReminder> = synchronized(lock) { readRoot().second }

    override fun addReminder(reminder: OneOffReminder) = synchronized(lock) {
        val (config, reminders) = readRoot()
        writeRoot(config, reminders.filterNot { it.id == reminder.id } + reminder)
    }

    override fun removeReminder(id: String): Boolean = synchronized(lock) {
        val (config, reminders) = readRoot()
        val remaining = reminders.filterNot { it.id == id }
        if (remaining.size == reminders.size) return false
        writeRoot(config, remaining)
        true
    }

    private fun readRoot(): Pair<ScheduleConfig, List<OneOffReminder>> {
        if (!file.exists()) return ScheduleConfig() to emptyList()
        val raw = file.readText(Charsets.UTF_8).trim()
        if (raw.isEmpty()) return ScheduleConfig() to emptyList()
        return try {
            val root = JSONObject(raw)
            val entries = mutableListOf<ClassEntry>()
            val arr = root.optJSONArray("entries") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val day = o.optInt("dayOfWeek", -1)
                val startTime = o.optTrimmedString("startTime") ?: continue
                val subject = o.optTrimmedString("subject") ?: continue
                if (day !in 1..7) continue
                entries.add(
                    ClassEntry(
                        dayOfWeek = day,
                        startTime = startTime,
                        endTime = o.optTrimmedString("endTime"),
                        subject = subject,
                        room = o.optTrimmedString("room"),
                        weekType = WeekType.parse(o.optTrimmedString("weekType"))
                    )
                )
            }
            val config = ScheduleConfig(
                enabled = root.optBoolean("enabled", true),
                remindMinutesBefore = root.optInt("remindMinutesBefore", ScheduleConfig.DEFAULT_REMIND_MINUTES)
                    .coerceIn(0, 180),
                entries = entries
            )
            val reminders = mutableListOf<OneOffReminder>()
            val rArr = root.optJSONArray("reminders") ?: JSONArray()
            for (i in 0 until rArr.length()) {
                val o = rArr.optJSONObject(i) ?: continue
                val id = o.optTrimmedString("id") ?: continue
                val title = o.optTrimmedString("title") ?: continue
                val triggerAtMillis = o.optLong("triggerAtMillis", -1L)
                if (triggerAtMillis <= 0L) continue
                reminders.add(
                    OneOffReminder(
                        id = id,
                        title = title,
                        message = o.optTrimmedString("message").orEmpty(),
                        triggerAtMillis = triggerAtMillis
                    )
                )
            }
            config to reminders
        } catch (_: JSONException) {
            ScheduleConfig() to emptyList()
        }
    }

    private fun writeRoot(config: ScheduleConfig, reminders: List<OneOffReminder>) {
        val entries = JSONArray()
        for (e in config.entries) {
            entries.put(
                JSONObject().apply {
                    put("dayOfWeek", e.dayOfWeek)
                    put("startTime", e.startTime)
                    if (e.endTime != null) put("endTime", e.endTime)
                    put("subject", e.subject)
                    if (e.room != null) put("room", e.room)
                    put("weekType", e.weekType.name)
                }
            )
        }
        val rArr = JSONArray()
        for (r in reminders) {
            rArr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("title", r.title)
                    put("message", r.message)
                    put("triggerAtMillis", r.triggerAtMillis)
                }
            )
        }
        val root = JSONObject().apply {
            put("enabled", config.enabled)
            put("remindMinutesBefore", config.remindMinutesBefore)
            put("entries", entries)
            put("reminders", rArr)
        }
        file.parentFile?.mkdirs()
        val payload = root.toString()
        val tmpFile = File(file.parentFile, "${file.name}.tmp")
        tmpFile.writeText(payload, Charsets.UTF_8)
        if (!tmpFile.renameTo(file)) {
            file.writeText(payload, Charsets.UTF_8)
            tmpFile.delete()
        }
    }

    companion object {
        private val fileLocks = ConcurrentHashMap<String, Any>()

        private fun lockFor(file: File): Any {
            val key = try {
                file.canonicalPath
            } catch (_: Exception) {
                file.absolutePath
            }
            return fileLocks.computeIfAbsent(key) { Any() }
        }
    }
}
