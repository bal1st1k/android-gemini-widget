package com.bal1st1k.geminiwidget.ui

import com.bal1st1k.geminiwidget.gemini.ToolCallLog
import com.bal1st1k.geminiwidget.tools.DeleteNoteTool
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeletionConfirmationTest {

    private fun confirmation(id: String, text: String) = JSONObject()
        .put("confirmation_required", true)
        .put("action", DeleteNoteTool.NAME)
        .put("id", id)
        .put("text", text)

    @Test
    fun collectsUniqueDeletionRequestsInOrder() {
        val calls = listOf(
            ToolCallLog(DeleteNoteTool.NAME, false, "requires confirmation", payload = confirmation("a", "First")),
            ToolCallLog(DeleteNoteTool.NAME, false, "requires confirmation", payload = confirmation("a", "Duplicate")),
            ToolCallLog(DeleteNoteTool.NAME, false, "requires confirmation", payload = confirmation("b", "Second"))
        )

        val deletions = collectPendingNoteDeletions(calls)

        assertEquals(2, deletions.size)
        assertEquals("a", deletions[0].id)
        assertEquals("First", deletions[0].text)
        assertEquals("b", deletions[1].id)
        assertEquals("Second", deletions[1].text)
    }

    @Test
    fun ignoresInvalidOrConfirmedFalseDeletionPayloads() {
        val calls = listOf(
            ToolCallLog(DeleteNoteTool.NAME, false, "bad", payload = JSONObject().put("confirmation_required", false)),
            ToolCallLog(DeleteNoteTool.NAME, false, "bad", payload = confirmation("  ", "Blank id")),
            ToolCallLog("other_tool", false, "bad", payload = confirmation("c", "Wrong tool"))
        )

        assertTrue(collectPendingNoteDeletions(calls).isEmpty())
    }
}
