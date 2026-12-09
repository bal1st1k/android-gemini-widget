package com.bal1st1k.geminiwidget.calendar

import android.provider.CalendarContract
import com.bal1st1k.geminiwidget.tools.CreateCalendarEventTool
import com.bal1st1k.geminiwidget.tools.GetCalendarEventsTool
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class CalendarToolsTest {

    private class FakeCalendarClient(
        private val permissionDenied: Boolean = false
    ) : CalendarClient {
        var lastCreateArgs: CreateArgs? = null
        var eventsToReturn: List<CalendarEventItem> = emptyList()

        data class CreateArgs(
            val title: String,
            val startIso: String,
            val endIso: String?,
            val description: String?,
            val allDay: Boolean,
            val reminderMinutes: Int
        )

        override fun createEvent(
            title: String,
            startIso: String,
            endIso: String?,
            description: String?,
            allDay: Boolean,
            reminderMinutes: Int
        ): CreatedCalendarEvent {
            if (permissionDenied) {
                throw CalendarPermissionException("WRITE_CALENDAR permission is not granted.")
            }
            lastCreateArgs = CreateArgs(title, startIso, endIso, description, allDay, reminderMinutes)
            return CreatedCalendarEvent(
                eventId = 42L,
                calendarId = 1L,
                calendarName = "Primary",
                title = title,
                startIso = startIso,
                endIso = endIso ?: startIso,
                allDay = allDay,
                reminderMinutes = reminderMinutes
            )
        }

        override fun getEvents(startDateIso: String?, days: Int): List<CalendarEventItem> {
            if (permissionDenied) {
                throw CalendarPermissionException("READ_CALENDAR permission is not granted.")
            }
            return eventsToReturn
        }
    }

    @Test
    fun resolveEventTimeRange_allDayUsesUtcMidnightAndExclusiveNextDay() {
        val range = AndroidCalendarClient.resolveEventTimeRange(
            startIso = "2026-11-30",
            endIso = null,
            allDay = true,
            defaultZone = ZoneId.of("Europe/Kyiv")
        )

        assertEquals("UTC", range.timezoneId)
        assertEquals(Instant.parse("2026-11-30T00:00:00Z").toEpochMilli(), range.startMillis)
        assertEquals(Instant.parse("2026-12-01T00:00:00Z").toEpochMilli(), range.endMillis)
        assertEquals("2026-11-30", range.startIsoFormatted)
        assertEquals("2026-12-01", range.endIsoFormatted)
    }

    @Test
    fun resolveEventTimeRange_timedEventDefaultsToOneHourDuration() {
        val range = AndroidCalendarClient.resolveEventTimeRange(
            startIso = "2026-11-30T15:00:00+02:00",
            endIso = null,
            allDay = false,
            defaultZone = ZoneId.of("Europe/Kyiv")
        )

        assertEquals(Instant.parse("2026-11-30T13:00:00Z").toEpochMilli(), range.startMillis)
        assertEquals(Instant.parse("2026-11-30T14:00:00Z").toEpochMilli(), range.endMillis)
    }

    @Test
    fun createCalendarEventTool_createsEventAndDefaultsReminderTo15Minutes() {
        val client = FakeCalendarClient()
        val tool = CreateCalendarEventTool(client)

        val result = tool.execute(
            JSONObject()
                .put("title", "Dentist")
                .put("start_iso", "2026-11-30T10:00:00+02:00")
        )

        assertFalse(result.ok)
        assertTrue(result.payload.getBoolean("confirmation_required"))
        assertEquals("create_calendar_event", result.payload.getString("action"))

        val confirmed = tool.execute(
            JSONObject()
                .put("title", "Dentist")
                .put("start_iso", "2026-11-30T10:00:00+02:00")
                .put("confirmed", true)
        )
        assertTrue(confirmed.ok)
        assertEquals(42L, confirmed.payload.getLong("event_id"))
        assertEquals(15, client.lastCreateArgs?.reminderMinutes)
        assertFalse(client.lastCreateArgs?.allDay ?: true)
    }

    @Test
    fun calendarTools_reportClearPermissionErrorWhenDenied() {
        val client = FakeCalendarClient(permissionDenied = true)

        val createResult = CreateCalendarEventTool(client).execute(
            JSONObject()
                .put("title", "Sync")
                .put("start_iso", "2026-11-30")
                .put("confirmed", true)
        )
        assertFalse(createResult.ok)
        assertTrue(createResult.payload.getBoolean("permission_required"))
        assertTrue(createResult.payload.getString("error").contains("WRITE_CALENDAR"))

        val getResult = GetCalendarEventsTool(client).execute(JSONObject())
        assertFalse(getResult.ok)
        assertTrue(getResult.payload.getBoolean("permission_required"))
        assertTrue(getResult.payload.getString("error").contains("READ_CALENDAR"))
    }

    @Test
    fun holidayCalendarFilter_excludesSubscribedHolidayCalendarsByDefaultAndKeepsPersonal() {
        val googleHoliday = AndroidCalendarClient.CalendarMetadata(
            id = 10L,
            displayName = "Holidays in Ukraine",
            ownerAccount = "en.ukrainian#holiday@group.v.calendar.google.com",
            accessLevel = CalendarContract.Calendars.CAL_ACCESS_READ
        )
        val localizedUaHoliday = AndroidCalendarClient.CalendarMetadata(
            id = 11L,
            displayName = "Свята в Україні",
            ownerAccount = "uk.ukrainian@example.com",
            accessLevel = CalendarContract.Calendars.CAL_ACCESS_READ
        )
        val localizedRuHoliday = AndroidCalendarClient.CalendarMetadata(
            id = 12L,
            displayName = "Праздники",
            ownerAccount = "ru.holidays@example.com",
            accessLevel = CalendarContract.Calendars.CAL_ACCESS_READ
        )
        val personalCalendar = AndroidCalendarClient.CalendarMetadata(
            id = 1L,
            displayName = "Personal",
            ownerAccount = "user@gmail.com",
            accessLevel = CalendarContract.Calendars.CAL_ACCESS_OWNER
        )
        val writableWorkCalendarWithHolidayWord = AndroidCalendarClient.CalendarMetadata(
            id = 2L,
            displayName = "Team Holiday Planning",
            ownerAccount = "team@company.com",
            accessLevel = CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR
        )

        assertTrue(AndroidCalendarClient.isHolidayCalendar(googleHoliday))
        assertTrue(AndroidCalendarClient.isHolidayCalendar(localizedUaHoliday))
        assertTrue(AndroidCalendarClient.isHolidayCalendar(localizedRuHoliday))
        assertFalse(AndroidCalendarClient.isHolidayCalendar(personalCalendar))
        assertFalse(AndroidCalendarClient.isHolidayCalendar(writableWorkCalendarWithHolidayWord))

        assertFalse(AndroidCalendarClient.shouldIncludeCalendar(googleHoliday, includeHolidayCalendars = false))
        assertFalse(AndroidCalendarClient.shouldIncludeCalendar(localizedUaHoliday, includeHolidayCalendars = false))
        assertFalse(AndroidCalendarClient.shouldIncludeCalendar(localizedRuHoliday, includeHolidayCalendars = false))
        assertTrue(AndroidCalendarClient.shouldIncludeCalendar(personalCalendar, includeHolidayCalendars = false))
        assertTrue(AndroidCalendarClient.shouldIncludeCalendar(writableWorkCalendarWithHolidayWord, includeHolidayCalendars = false))

        assertTrue(AndroidCalendarClient.shouldIncludeCalendar(googleHoliday, includeHolidayCalendars = true))
        assertTrue(AndroidCalendarClient.shouldIncludeCalendar(localizedUaHoliday, includeHolidayCalendars = true))
    }

    @Test
    fun allDayDateWindowFilter_excludesAdjacentDayEventsCausedByUtcOffsets() {
        val windowStart = LocalDate.of(2026, 12, 4)
        val windowEndExclusive = LocalDate.of(2026, 12, 5)

        val yesterdayBegin = LocalDate.of(2026, 12, 3).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val yesterdayEnd = LocalDate.of(2026, 12, 4).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        assertFalse(
            AndroidCalendarClient.isAllDayInDateWindow(
                yesterdayBegin, yesterdayEnd, windowStart, windowEndExclusive
            )
        )

        val todayBegin = LocalDate.of(2026, 12, 4).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val todayEnd = LocalDate.of(2026, 12, 5).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        assertTrue(
            AndroidCalendarClient.isAllDayInDateWindow(
                todayBegin, todayEnd, windowStart, windowEndExclusive
            )
        )

        val tomorrowBegin = LocalDate.of(2026, 12, 5).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val tomorrowEnd = LocalDate.of(2026, 12, 6).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        assertFalse(
            AndroidCalendarClient.isAllDayInDateWindow(
                tomorrowBegin, tomorrowEnd, windowStart, windowEndExclusive
            )
        )

        // Multi-day event spanning Dec 3..Dec 5 covers Dec 4
        assertTrue(
            AndroidCalendarClient.isAllDayInDateWindow(
                yesterdayBegin, tomorrowBegin, windowStart, windowEndExclusive
            )
        )
    }

    @Test
    fun calendarTools_treatJsonNullOptionalFieldsAsOmitted() {
        val client = FakeCalendarClient()
        val createTool = CreateCalendarEventTool(client)

        val createResult = createTool.execute(
            JSONObject()
                .put("title", "Standup")
                .put("start_iso", "2026-12-04T10:00:00+02:00")
                .put("end_iso", JSONObject.NULL)
                .put("description", JSONObject.NULL)
                .put("confirmed", true)
        )
        assertTrue(createResult.ok)
        assertEquals(null, client.lastCreateArgs?.endIso)
        assertEquals(null, client.lastCreateArgs?.description)

        val getTool = GetCalendarEventsTool(client)
        val getResult = getTool.execute(JSONObject().put("start_date_iso", JSONObject.NULL))
        assertTrue(getResult.ok)
        assertFalse(getResult.payload.has("start_date_iso"))
    }

    @Test
    fun calendarTools_rejectMissingRequiredValuesAndNullOptionalParameters() {
        val client = FakeCalendarClient()
        val createTool = CreateCalendarEventTool(client)

        val missingTitle = createTool.execute(JSONObject().put("start_iso", "2026-12-01"))
        assertFalse(missingTitle.ok)
        assertFalse(missingTitle.payload.optBoolean("confirmation_required", false))

        val missingStart = createTool.execute(JSONObject().put("title", "Meeting"))
        assertFalse(missingStart.ok)
        assertFalse(missingStart.payload.optBoolean("confirmation_required", false))

        val nullOptional = createTool.execute(
            JSONObject()
                .put("title", "Meeting")
                .put("start_iso", "2026-12-01")
                .put("end_iso", JSONObject.NULL)
                .put("description", JSONObject.NULL)
                .put("reminder_minutes", JSONObject.NULL)
                .put("confirmed", true)
        )
        assertTrue(nullOptional.ok)
        assertEquals(15, client.lastCreateArgs?.reminderMinutes)

        val getTool = GetCalendarEventsTool(client)
        val nullDays = getTool.execute(
            JSONObject()
                .put("start_date_iso", JSONObject.NULL)
                .put("days", JSONObject.NULL)
        )
        assertTrue(nullDays.ok)
        assertEquals(CalendarClient.DEFAULT_QUERY_DAYS, nullDays.payload.getInt("days"))
    }
}
