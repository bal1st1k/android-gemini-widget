package com.bal1st1k.geminiwidget.gemini

import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class AssistantPromptTest {

    @Test
    fun buildSystemInstruction_injectsDateDayOfWeekTimezoneAndRoutingRules() {
        val fixedNow = ZonedDateTime.of(
            2026, 11, 30, 14, 30, 0, 0,
            ZoneId.of("Europe/Kyiv")
        )

        val prompt = AssistantPrompt.buildSystemInstruction(fixedNow)

        assertTrue(prompt.contains("2026-11-30"))
        assertTrue(prompt.contains("Monday"))
        assertTrue(prompt.contains("Europe/Kyiv"))
        assertTrue(prompt.contains("create_calendar_event"))
        assertTrue(prompt.contains("save_note"))
        assertTrue(prompt.contains("get_notes"))
        assertTrue(prompt.contains("delete_note"))
        assertTrue(prompt.contains("get_calendar_events"))
        assertTrue(prompt.contains("save_class_schedule"))
        assertTrue(prompt.contains("get_class_schedule"))
        assertTrue(prompt.contains("toggle_schedule_reminders"))
        assertTrue(prompt.contains("schedule_notification"))
        assertTrue(prompt.contains("get_weather"))
        assertTrue(prompt.contains("wake_laptop"))
    }

    @Test
    fun systemInstructionGetter_dynamicallyIncludesCurrentDeviceContext() {
        val now = ZonedDateTime.now()
        val prompt = AssistantPrompt.SYSTEM_INSTRUCTION

        assertTrue(prompt.contains(now.zone.id))
        assertTrue(prompt.contains(now.toLocalDate().toString()))
        assertTrue(prompt.contains("call create_calendar_event"))
        assertTrue(prompt.contains("schedule_notification"))
        assertTrue(prompt.contains("NO date, day, or time -> call save_note"))
    }
}
