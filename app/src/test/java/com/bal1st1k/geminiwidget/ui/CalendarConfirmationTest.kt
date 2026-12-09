package com.bal1st1k.geminiwidget.ui

import com.bal1st1k.geminiwidget.gemini.ToolCallLog
import com.bal1st1k.geminiwidget.tools.CreateCalendarEventTool
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarConfirmationTest {

    private fun confirmation(title: String, start: String) = JSONObject()
        .put("confirmation_required", true)
        .put("action", CreateCalendarEventTool.NAME)
        .put("title", title)
        .put("start_iso", start)

    @Test
    fun collectsUniqueCalendarCreationsInOrder() {
        val calls = listOf(
            ToolCallLog(CreateCalendarEventTool.NAME, false, "confirm", payload = confirmation("Dentist", "2026-11-30T10:00:00+02:00")),
            ToolCallLog(CreateCalendarEventTool.NAME, false, "confirm", payload = confirmation("Dentist", "2026-11-30T10:00:00+02:00")),
            ToolCallLog(CreateCalendarEventTool.NAME, false, "confirm", payload = confirmation("Meeting", "2026-12-01T09:00:00+02:00"))
        )

        val confirmations = collectPendingCalendarCreations(calls)

        assertEquals(2, confirmations.size)
        assertEquals("Dentist", confirmations[0].getString("title"))
        assertEquals("Meeting", confirmations[1].getString("title"))
    }

    @Test
    fun ignoresNonCalendarAndInvalidConfirmationPayloads() {
        val calls = listOf(
            ToolCallLog(CreateCalendarEventTool.NAME, false, "bad", payload = JSONObject().put("confirmation_required", false)),
            ToolCallLog("other_tool", false, "bad", payload = confirmation("Wrong", "2026-12-01"))
        )

        assertTrue(collectPendingCalendarCreations(calls).isEmpty())
    }
}
