package com.bal1st1k.geminiwidget.gemini

import com.bal1st1k.geminiwidget.config.ResponseLanguage
import org.junit.Assert.assertEquals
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
        assertTrue(prompt.contains("update_note"))
        assertTrue(prompt.contains("get_calendar_events"))
        assertTrue(prompt.contains("save_class_schedule"))
        assertTrue(prompt.contains("get_class_schedule"))
        assertTrue(prompt.contains("toggle_schedule_reminders"))
        assertTrue(prompt.contains("schedule_notification"))
        assertTrue(prompt.contains("get_weather"))
        assertTrue(!prompt.contains("wake laptop"))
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

    @Test
    fun buildSystemInstruction_explicitLanguagesInjectStrictOverrideTopAndBottom() {
        val fixedNow = ZonedDateTime.of(2026, 12, 2, 10, 0, 0, 0, ZoneId.of("Europe/Kyiv"))

        for (lang in listOf(ResponseLanguage.ENGLISH, ResponseLanguage.RUSSIAN, ResponseLanguage.UKRAINIAN)) {
            val prompt = AssistantPrompt.buildSystemInstruction(fixedNow, lang)
            val expectedRule = AssistantPrompt.buildLanguageRule(lang)
            val label = lang.englishLabel!!

            assertTrue(prompt.startsWith(expectedRule))
            assertTrue(prompt.endsWith(expectedRule))
            assertTrue(expectedRule.contains("STRICT LANGUAGE RULE"))
            assertTrue(expectedRule.contains("strictly in $label"))
            assertTrue(expectedRule.contains("Europe/Kyiv"))
        }
    }

    @Test
    fun buildSystemInstruction_autoModeEnforcesLatestUserPromptLanguageWithoutTimezoneBias() {
        val fixedNow = ZonedDateTime.of(2026, 12, 2, 10, 0, 0, 0, ZoneId.of("Europe/Kyiv"))
        val prompt = AssistantPrompt.buildSystemInstruction(fixedNow, ResponseLanguage.AUTO)
        val expectedRule = AssistantPrompt.buildLanguageRule(ResponseLanguage.AUTO)

        assertTrue(prompt.startsWith(expectedRule))
        assertTrue(prompt.endsWith(expectedRule))
        assertTrue(expectedRule.contains("Match ONLY the language of the user's latest prompt"))
        assertTrue(expectedRule.contains("Do NOT switch language based on device timezone (Europe/Kyiv)"))
        assertEquals(ResponseLanguage.AUTO, ResponseLanguage.fromName("unknown_value"))
        assertEquals(ResponseLanguage.ENGLISH, ResponseLanguage.fromName("english"))
    }
}
