package com.bal1st1k.geminiwidget.calendar

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

data class CreatedCalendarEvent(
    val eventId: Long,
    val calendarId: Long,
    val calendarName: String,
    val title: String,
    val startIso: String,
    val endIso: String,
    val allDay: Boolean,
    val reminderMinutes: Int
)

data class CalendarEventItem(
    val eventId: Long,
    val title: String,
    val startIso: String,
    val endIso: String,
    val allDay: Boolean,
    val location: String?,
    val description: String?,
    val calendarName: String?
)

class CalendarPermissionException(message: String) : SecurityException(message)

class CalendarOperationException(message: String, cause: Throwable? = null) : Exception(message, cause)

interface CalendarClient {
    fun createEvent(
        title: String,
        startIso: String,
        endIso: String? = null,
        description: String? = null,
        allDay: Boolean = false,
        reminderMinutes: Int = DEFAULT_REMINDER_MINUTES
    ): CreatedCalendarEvent

    fun getEvents(
        startDateIso: String? = null,
        days: Int = DEFAULT_QUERY_DAYS
    ): List<CalendarEventItem>

    companion object {
        const val DEFAULT_REMINDER_MINUTES = 15
        const val DEFAULT_QUERY_DAYS = 1
    }
}

/**
 * Local Android [CalendarContract] client (zero-dependency, no OAuth).
 */
class AndroidCalendarClient(
    private val context: Context,
    private val includeHolidayCalendarsProvider: () -> Boolean = { false }
) : CalendarClient {

    override fun createEvent(
        title: String,
        startIso: String,
        endIso: String?,
        description: String?,
        allDay: Boolean,
        reminderMinutes: Int
    ): CreatedCalendarEvent {
        requireCalendarPermission(write = true)

        val trimmedTitle = title.trim()
        require(trimmedTitle.isNotEmpty()) { "Event title must not be empty." }

        val calendar = pickBestWritableCalendar()
            ?: throw CalendarOperationException("No writable calendar found on this device.")

        val range = resolveEventTimeRange(
            startIso = startIso,
            endIso = endIso,
            allDay = allDay,
            defaultZone = ZoneId.systemDefault()
        )

        val eventValues = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, calendar.id)
            put(CalendarContract.Events.TITLE, trimmedTitle)
            put(CalendarContract.Events.DTSTART, range.startMillis)
            put(CalendarContract.Events.DTEND, range.endMillis)
            put(CalendarContract.Events.ALL_DAY, if (allDay) 1 else 0)
            put(CalendarContract.Events.EVENT_TIMEZONE, range.timezoneId)
            if (!description.isNullOrBlank()) {
                put(CalendarContract.Events.DESCRIPTION, description.trim())
            }
        }

        val insertedUri = context.contentResolver.insert(
            CalendarContract.Events.CONTENT_URI,
            eventValues
        ) ?: throw CalendarOperationException("Failed to insert event into Android calendar.")

        val eventId = ContentUris.parseId(insertedUri)
        if (eventId <= 0L) {
            throw CalendarOperationException("Calendar provider returned invalid event ID: $eventId")
        }

        val safeReminderMinutes = reminderMinutes.coerceAtLeast(0)
        if (reminderMinutes >= 0) {
            val reminderValues = ContentValues().apply {
                put(CalendarContract.Reminders.EVENT_ID, eventId)
                put(CalendarContract.Reminders.MINUTES, safeReminderMinutes)
                put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
            }
            context.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, reminderValues)
        }

        return CreatedCalendarEvent(
            eventId = eventId,
            calendarId = calendar.id,
            calendarName = calendar.displayName,
            title = trimmedTitle,
            startIso = range.startIsoFormatted,
            endIso = range.endIsoFormatted,
            allDay = allDay,
            reminderMinutes = if (reminderMinutes >= 0) safeReminderMinutes else -1
        )
    }

    override fun getEvents(
        startDateIso: String?,
        days: Int
    ): List<CalendarEventItem> {
        requireCalendarPermission(write = false)

        val clampedDays = days.coerceIn(1, MAX_QUERY_DAYS)
        val zone = ZoneId.systemDefault()
        val startDate = if (startDateIso.isNullOrBlank()) {
            LocalDate.now(zone)
        } else {
            parseLocalDate(startDateIso)
        }

        val windowStartMillis = startDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val windowEndDateExclusive = startDate.plusDays(clampedDays.toLong())
        val windowEndMillis = windowEndDateExclusive
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()

        val includeHolidays = includeHolidayCalendarsProvider()
        val allowedCalendarIds = if (includeHolidays) {
            null
        } else {
            queryAllowedCalendarIds(includeHolidays = false)
        }

        val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(uriBuilder, windowStartMillis)
        ContentUris.appendId(uriBuilder, windowEndMillis)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.CALENDAR_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.DESCRIPTION,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
            CalendarContract.Instances.OWNER_ACCOUNT,
            CalendarContract.Instances.CALENDAR_ACCESS_LEVEL
        )

        val events = mutableListOf<CalendarEventItem>()
        context.contentResolver.query(
            uriBuilder.build(),
            projection,
            null,
            null,
            "${CalendarContract.Instances.BEGIN} ASC"
        )?.use { cursor ->
            val idxEventId = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID)
            val idxCalendarId = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_ID)
            val idxTitle = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
            val idxBegin = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
            val idxEnd = cursor.getColumnIndex(CalendarContract.Instances.END)
            val idxAllDay = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
            val idxLocation = cursor.getColumnIndex(CalendarContract.Instances.EVENT_LOCATION)
            val idxDescription = cursor.getColumnIndex(CalendarContract.Instances.DESCRIPTION)
            val idxCalendarName = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_DISPLAY_NAME)
            val idxOwnerAccount = cursor.getColumnIndex(CalendarContract.Instances.OWNER_ACCOUNT)
            val idxAccessLevel = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_ACCESS_LEVEL)

            while (cursor.moveToNext()) {
                val calendarId = if (idxCalendarId >= 0) cursor.getLong(idxCalendarId) else -1L
                val calendarName = if (idxCalendarName >= 0) cursor.getString(idxCalendarName)?.takeIf { it.isNotBlank() } else null
                val ownerAccount = if (idxOwnerAccount >= 0) cursor.getString(idxOwnerAccount).orEmpty() else ""
                val accessLevel = if (idxAccessLevel >= 0 && !cursor.isNull(idxAccessLevel)) {
                    cursor.getInt(idxAccessLevel)
                } else {
                    CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR
                }

                if (!includeHolidays) {
                    if (allowedCalendarIds != null && calendarId >= 0L && calendarId !in allowedCalendarIds) {
                        continue
                    }
                    val rowMeta = CalendarMetadata(
                        id = calendarId,
                        displayName = calendarName.orEmpty(),
                        ownerAccount = ownerAccount,
                        accessLevel = accessLevel
                    )
                    if (!shouldIncludeCalendar(rowMeta, includeHolidayCalendars = false)) {
                        continue
                    }
                }

                val eventId = if (idxEventId >= 0) cursor.getLong(idxEventId) else 0L
                val title = if (idxTitle >= 0) cursor.getString(idxTitle).orEmpty() else ""
                val beginMillis = if (idxBegin >= 0) cursor.getLong(idxBegin) else 0L
                val endMillis = if (idxEnd >= 0) cursor.getLong(idxEnd) else beginMillis
                val isAllDay = idxAllDay >= 0 && cursor.getInt(idxAllDay) == 1
                if (isAllDay && !isAllDayInDateWindow(beginMillis, endMillis, startDate, windowEndDateExclusive)) {
                    continue
                }
                val location = if (idxLocation >= 0) cursor.getString(idxLocation)?.takeIf { it.isNotBlank() } else null
                val description = if (idxDescription >= 0) cursor.getString(idxDescription)?.takeIf { it.isNotBlank() } else null

                events.add(
                    CalendarEventItem(
                        eventId = eventId,
                        title = title.ifBlank { "(No title)" },
                        startIso = formatInstant(beginMillis, isAllDay, zone),
                        endIso = formatInstant(endMillis, isAllDay, zone),
                        allDay = isAllDay,
                        location = location,
                        description = description,
                        calendarName = calendarName
                    )
                )
            }
        }
        return events
    }

    private fun queryAllowedCalendarIds(includeHolidays: Boolean): Set<Long>? {
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.OWNER_ACCOUNT,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL
        )
        val cursor = context.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            projection,
            null,
            null,
            null
        ) ?: return null

        val allowed = mutableSetOf<Long>()
        cursor.use { c ->
            val idxId = c.getColumnIndex(CalendarContract.Calendars._ID)
            val idxName = c.getColumnIndex(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
            val idxOwner = c.getColumnIndex(CalendarContract.Calendars.OWNER_ACCOUNT)
            val idxAccount = c.getColumnIndex(CalendarContract.Calendars.ACCOUNT_NAME)
            val idxAccess = c.getColumnIndex(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL)

            while (c.moveToNext()) {
                val id = if (idxId >= 0) c.getLong(idxId) else continue
                val meta = CalendarMetadata(
                    id = id,
                    displayName = if (idxName >= 0) c.getString(idxName).orEmpty() else "",
                    ownerAccount = if (idxOwner >= 0) c.getString(idxOwner).orEmpty() else "",
                    accountName = if (idxAccount >= 0) c.getString(idxAccount).orEmpty() else "",
                    accessLevel = if (idxAccess >= 0 && !c.isNull(idxAccess)) c.getInt(idxAccess) else 0
                )
                if (shouldIncludeCalendar(meta, includeHolidays)) {
                    allowed.add(id)
                }
            }
        }
        return allowed
    }

    private fun requireCalendarPermission(write: Boolean) {
        val hasRead = context.checkSelfPermission(Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasRead) {
            throw CalendarPermissionException(
                "READ_CALENDAR permission is not granted. Please grant Calendar permission in Android settings."
            )
        }
        if (write) {
            val hasWrite = context.checkSelfPermission(Manifest.permission.WRITE_CALENDAR) ==
                PackageManager.PERMISSION_GRANTED
            if (!hasWrite) {
                throw CalendarPermissionException(
                    "WRITE_CALENDAR permission is not granted. Please grant Calendar permission in Android settings."
                )
            }
        }
    }

    private fun pickBestWritableCalendar(): CalendarCandidate? {
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
            CalendarContract.Calendars.VISIBLE,
            CalendarContract.Calendars.IS_PRIMARY
        )

        val candidates = mutableListOf<CalendarCandidate>()
        context.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            projection,
            "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?",
            arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString()),
            null
        )?.use { cursor ->
            val idxId = cursor.getColumnIndex(CalendarContract.Calendars._ID)
            val idxAccountType = cursor.getColumnIndex(CalendarContract.Calendars.ACCOUNT_TYPE)
            val idxName = cursor.getColumnIndex(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
            val idxAccess = cursor.getColumnIndex(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL)
            val idxVisible = cursor.getColumnIndex(CalendarContract.Calendars.VISIBLE)
            val idxPrimary = cursor.getColumnIndex(CalendarContract.Calendars.IS_PRIMARY)

            while (cursor.moveToNext()) {
                val id = if (idxId >= 0) cursor.getLong(idxId) else continue
                val accessLevel = if (idxAccess >= 0) cursor.getInt(idxAccess) else 0
                if (accessLevel < CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR) continue

                val accountType = if (idxAccountType >= 0) cursor.getString(idxAccountType).orEmpty() else ""
                val displayName = if (idxName >= 0) cursor.getString(idxName).orEmpty().ifBlank { "Calendar #$id" } else "Calendar #$id"
                val visible = idxVisible >= 0 && !cursor.isNull(idxVisible) && cursor.getInt(idxVisible) == 1
                val isPrimary = idxPrimary >= 0 && !cursor.isNull(idxPrimary) && cursor.getInt(idxPrimary) == 1

                candidates.add(
                    CalendarCandidate(
                        id = id,
                        displayName = displayName,
                        accountType = accountType,
                        accessLevel = accessLevel,
                        visible = visible,
                        isPrimary = isPrimary
                    )
                )
            }
        }

        return candidates.maxByOrNull { calendarScore(it) }
    }

    private data class CalendarCandidate(
        val id: Long,
        val displayName: String,
        val accountType: String,
        val accessLevel: Int,
        val visible: Boolean,
        val isPrimary: Boolean
    )

    internal data class ResolvedTimeRange(
        val startMillis: Long,
        val endMillis: Long,
        val timezoneId: String,
        val startIsoFormatted: String,
        val endIsoFormatted: String
    )

    internal data class CalendarMetadata(
        val id: Long,
        val displayName: String,
        val ownerAccount: String,
        val accountName: String = "",
        val accessLevel: Int
    )

    companion object {
        private const val MAX_QUERY_DAYS = 31
        private const val GOOGLE_ACCOUNT_TYPE = "com.google"
        private val HOLIDAY_KEYWORDS = listOf(
            "holiday",
            "holidays",
            "свята",
            "свято",
            "праздник",
            "праздники"
        )

        internal fun isHolidayCalendar(meta: CalendarMetadata): Boolean {
            val owner = meta.ownerAccount.lowercase(Locale.ROOT)
            val account = meta.accountName.lowercase(Locale.ROOT)
            val name = meta.displayName.lowercase(Locale.ROOT)

            if (owner.contains("#holiday@group.v.calendar.google.com") ||
                owner.contains("#holiday@") ||
                account.contains("#holiday@")
            ) {
                return true
            }

            val isReadOnly = meta.accessLevel < CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR
            return isReadOnly && HOLIDAY_KEYWORDS.any { kw -> name.contains(kw) || owner.contains(kw) }
        }

        internal fun shouldIncludeCalendar(
            meta: CalendarMetadata,
            includeHolidayCalendars: Boolean
        ): Boolean = includeHolidayCalendars || !isHolidayCalendar(meta)

        private fun calendarScore(c: CalendarCandidate): Int {
            var score = 0
            if (c.accountType == GOOGLE_ACCOUNT_TYPE) score += 100
            if (c.isPrimary) score += 40
            if (c.visible) score += 20
            if (c.accessLevel >= CalendarContract.Calendars.CAL_ACCESS_OWNER) score += 5
            return score
        }

        internal fun resolveEventTimeRange(
            startIso: String,
            endIso: String?,
            allDay: Boolean,
            defaultZone: ZoneId = ZoneId.systemDefault()
        ): ResolvedTimeRange {
            if (allDay) {
                val startDate = parseLocalDate(startIso)
                val parsedEndDate = if (!endIso.isNullOrBlank()) parseLocalDate(endIso) else null
                val endDate = if (parsedEndDate != null && parsedEndDate.isAfter(startDate)) {
                    parsedEndDate
                } else {
                    startDate.plusDays(1)
                }
                val startMillis = startDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                val endMillis = endDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                return ResolvedTimeRange(
                    startMillis = startMillis,
                    endMillis = endMillis,
                    timezoneId = "UTC",
                    startIsoFormatted = startDate.toString(),
                    endIsoFormatted = endDate.toString()
                )
            }

            val startZdt = parseZonedDateTime(startIso, defaultZone)
            val parsedEndZdt = if (!endIso.isNullOrBlank()) parseZonedDateTime(endIso, defaultZone) else null
            val endZdt = if (parsedEndZdt != null && parsedEndZdt.toInstant().isAfter(startZdt.toInstant())) {
                parsedEndZdt
            } else {
                startZdt.plusHours(1)
            }

            val eventTimezoneId = when (val zone = startZdt.zone) {
                is ZoneOffset -> if (zone == ZoneOffset.UTC) "UTC" else defaultZone.id
                else -> zone.id
            }

            return ResolvedTimeRange(
                startMillis = startZdt.toInstant().toEpochMilli(),
                endMillis = endZdt.toInstant().toEpochMilli(),
                timezoneId = eventTimezoneId,
                startIsoFormatted = startZdt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                endIsoFormatted = endZdt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
            )
        }

        internal fun parseLocalDate(raw: String): LocalDate {
            val trimmed = raw.trim()
            require(trimmed.isNotEmpty()) { "Date string must not be empty." }
            return try {
                LocalDate.parse(trimmed)
            } catch (_: DateTimeParseException) {
                try {
                    OffsetDateTime.parse(trimmed).toLocalDate()
                } catch (_: DateTimeParseException) {
                    try {
                        LocalDateTime.parse(trimmed).toLocalDate()
                    } catch (e: DateTimeParseException) {
                        throw IllegalArgumentException("Invalid ISO date: '$raw'", e)
                    }
                }
            }
        }

        internal fun parseZonedDateTime(raw: String, defaultZone: ZoneId): ZonedDateTime {
            val trimmed = raw.trim()
            require(trimmed.isNotEmpty()) { "Date-time string must not be empty." }
            return try {
                ZonedDateTime.parse(trimmed)
            } catch (_: DateTimeParseException) {
                try {
                    OffsetDateTime.parse(trimmed).toZonedDateTime()
                } catch (_: DateTimeParseException) {
                    try {
                        LocalDateTime.parse(trimmed).atZone(defaultZone)
                    } catch (_: DateTimeParseException) {
                        try {
                            LocalDate.parse(trimmed).atTime(9, 0).atZone(defaultZone)
                        } catch (e: DateTimeParseException) {
                            throw IllegalArgumentException("Invalid ISO date-time: '$raw'", e)
                        }
                    }
                }
            }
        }

        internal fun formatInstant(epochMillis: Long, allDay: Boolean, zone: ZoneId): String {
            return if (allDay) {
                Instant.ofEpochMilli(epochMillis).atZone(ZoneOffset.UTC).toLocalDate().toString()
            } else {
                Instant.ofEpochMilli(epochMillis).atZone(zone).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
            }
        }

        internal fun isAllDayInDateWindow(
            beginMillis: Long,
            endMillis: Long,
            windowStartDate: LocalDate,
            windowEndDateExclusive: LocalDate
        ): Boolean {
            val beginDate = Instant.ofEpochMilli(beginMillis).atZone(ZoneOffset.UTC).toLocalDate()
            val rawEndDate = Instant.ofEpochMilli(endMillis).atZone(ZoneOffset.UTC).toLocalDate()
            val endDate = if (rawEndDate.isAfter(beginDate)) rawEndDate else beginDate.plusDays(1)
            return beginDate.isBefore(windowEndDateExclusive) && endDate.isAfter(windowStartDate)
        }
    }
}
