package com.bal1st1k.geminiwidget.schedule

import com.bal1st1k.geminiwidget.notifications.ReminderScheduling
import com.bal1st1k.geminiwidget.notifications.ReminderText
import com.bal1st1k.geminiwidget.tools.GetClassScheduleTool
import com.bal1st1k.geminiwidget.tools.SaveClassScheduleTool
import com.bal1st1k.geminiwidget.tools.ScheduleNotificationTool
import com.bal1st1k.geminiwidget.tools.ToggleScheduleRemindersTool
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleCalculatorAndToolsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeScheduler : ReminderScheduling {
        var rescheduleCount = 0
        val scheduledOneOffs = mutableListOf<OneOffReminder>()

        override fun rescheduleAll() {
            rescheduleCount++
        }

        override fun scheduleOneOff(reminder: OneOffReminder) {
            scheduledOneOffs.add(reminder)
        }
    }

    @Test
    fun nextClassAndReminder_wrapsAcrossWeekend() {
        val zone = ZoneId.of("Europe/Kyiv")
        // 2026-11-27 is Friday 18:00
        val fridayEvening = ZonedDateTime.of(2026, 11, 27, 18, 0, 0, 0, zone)
        val config = ScheduleConfig(
            enabled = true,
            remindMinutesBefore = 10,
            entries = listOf(
                ClassEntry(dayOfWeek = 1, startTime = "08:30", endTime = "10:05", subject = "Физика", room = "301"),
                ClassEntry(dayOfWeek = 5, startTime = "14:00", endTime = "15:35", subject = "История")
            )
        )

        val next = ScheduleCalculator.nextReminder(config, fridayEvening)
        assertNotNull(next)
        assertEquals("Физика", next!!.entry.subject)
        assertEquals(2026, next.startAt.year)
        assertEquals(11, next.startAt.monthValue)
        assertEquals(30, next.startAt.dayOfMonth)
        assertEquals("08:20", next.triggerAt.toLocalTime().toString())
        assertEquals("Через 10 мин: Физика · каб. 301", ReminderText.classTitle(next, 10))
        assertEquals("08:30–10:05", ReminderText.classBody(next))
    }

    @Test
    fun nextClass_respectsOddEvenIsoWeekParity() {
        val zone = ZoneId.of("Europe/Kyiv")
        // 2026-11-30 is Monday in ISO week 49 (ODD)
        val mondayWeek49 = ZonedDateTime.of(2026, 11, 30, 7, 0, 0, 0, zone)
        assertEquals(WeekType.ODD, ScheduleCalculator.weekParity(mondayWeek49.toLocalDate()))

        val config = ScheduleConfig(
            enabled = true,
            remindMinutesBefore = 10,
            entries = listOf(
                ClassEntry(dayOfWeek = 1, startTime = "08:30", subject = "Even Only Lab", weekType = WeekType.EVEN),
                ClassEntry(dayOfWeek = 1, startTime = "10:15", subject = "Odd Only Lecture", weekType = WeekType.ODD)
            )
        )

        val nextOdd = ScheduleCalculator.nextClass(config, mondayWeek49)
        assertNotNull(nextOdd)
        assertEquals("Odd Only Lecture", nextOdd!!.entry.subject)

        // If only EVEN class exists, nextClass jumps to Monday of week 50 (2026-12-07)
        val evenOnlyConfig = config.copy(
            entries = listOf(ClassEntry(dayOfWeek = 1, startTime = "08:30", subject = "Even Only Lab", weekType = WeekType.EVEN))
        )
        val nextEven = ScheduleCalculator.nextClass(evenOnlyConfig, mondayWeek49)
        assertNotNull(nextEven)
        assertEquals(7, nextEven!!.startAt.dayOfMonth)
        assertEquals(12, nextEven.startAt.monthValue)
    }

    @Test
    fun saveGetAndToggleScheduleTools_persistAndReschedule() {
        val repo = JsonScheduleRepository(File(tempFolder.root, "schedule.json"))
        val scheduler = FakeScheduler()
        val fixedNow = ZonedDateTime.of(2026, 11, 30, 8, 0, 0, 0, ZoneId.of("Europe/Kyiv"))

        val saveTool = SaveClassScheduleTool(repo, scheduler)
        val saveArgs = JSONObject().apply {
            put("remind_minutes_before", 15)
            put(
                "classes",
                JSONArray().put(
                    JSONObject().apply {
                        put("day_of_week", 1)
                        put("start_time", "9:00")
                        put("end_time", "10:35")
                        put("subject", "Математика")
                        put("room", "204")
                    }
                )
            )
        }
        val saveResult = saveTool.execute(saveArgs)
        assertTrue(saveResult.ok)
        assertEquals(1, scheduler.rescheduleCount)

        val getTool = GetClassScheduleTool(repo) { fixedNow }
        val getResult = getTool.execute(JSONObject().put("day_of_week", 1))
        assertTrue(getResult.ok)
        assertEquals(1, getResult.payload.getInt("total_classes"))
        assertEquals("Математика", getResult.payload.getJSONObject("next_class").getString("subject"))
        assertEquals("09:00", getResult.payload.getJSONObject("next_class").getString("start_time"))

        val toggleTool = ToggleScheduleRemindersTool(repo, scheduler)
        val toggleResult = toggleTool.execute(JSONObject().put("enabled", false))
        assertTrue(toggleResult.ok)
        assertFalse(repo.loadConfig().enabled)
        assertNull(ScheduleCalculator.nextReminder(repo.loadConfig(), fixedNow))
        assertEquals(2, scheduler.rescheduleCount)
    }

    @Test
    fun scheduleNotificationTool_validatesFutureTimestampAndSchedules() {
        val scheduler = FakeScheduler()
        val fixedNow = ZonedDateTime.of(2026, 11, 30, 12, 0, 0, 0, ZoneId.of("Europe/Kyiv"))
        val tool = ScheduleNotificationTool(scheduler) { fixedNow }

        val pastResult = tool.execute(
            JSONObject()
                .put("title", "Water")
                .put("text", "Drink water")
                .put("trigger_iso", "2026-11-30T11:50:00+02:00")
        )
        assertFalse(pastResult.ok)
        assertTrue(scheduler.scheduledOneOffs.isEmpty())

        val futureResult = tool.execute(
            JSONObject()
                .put("title", "Laundry")
                .put("text", "Take out laundry")
                .put("trigger_iso", "2026-11-30T12:20:00+02:00")
        )
        assertTrue(futureResult.ok)
        assertEquals(1, scheduler.scheduledOneOffs.size)
        assertEquals("Laundry", scheduler.scheduledOneOffs[0].title)
    }

    @Test
    fun saveClassScheduleTool_handlesJsonNullOptionalFieldsAndFindsEvenAcross53WeekYearBoundary() {
        val repo = JsonScheduleRepository(File(tempFolder.root, "schedule.json"))
        val scheduler = FakeScheduler()
        val saveTool = SaveClassScheduleTool(repo, scheduler)

        val result = saveTool.execute(
            JSONObject().put(
                "classes",
                JSONArray().put(
                    JSONObject()
                        .put("day_of_week", 1)
                        .put("start_time", "09:00")
                        .put("end_time", JSONObject.NULL)
                        .put("subject", "Algorithms")
                        .put("room", JSONObject.NULL)
                        .put("week_type", "EVEN")
                )
            )
        )
        assertTrue(result.ok)
        val savedEntry = repo.loadConfig().entries.single()
        assertNull(savedEntry.endTime)
        assertNull(savedEntry.room)
        assertEquals(WeekType.EVEN, savedEntry.weekType)

        // 2026-12-28 is Monday of ISO week 53 (ODD); 2027-01-04 is week 1 (ODD); 2027-01-11 is week 2 (EVEN)
        val mondayWeek53AfterStart = ZonedDateTime.of(2026, 12, 28, 10, 0, 0, 0, ZoneId.of("Europe/Kyiv"))
        val next = ScheduleCalculator.nextClass(repo.loadConfig(), mondayWeek53AfterStart)
        assertNotNull(next)
        assertEquals(2027, next!!.startAt.year)
        assertEquals(1, next.startAt.monthValue)
        assertEquals(11, next.startAt.dayOfMonth)
    }
}
