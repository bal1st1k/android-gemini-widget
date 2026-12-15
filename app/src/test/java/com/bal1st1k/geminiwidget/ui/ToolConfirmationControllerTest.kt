package com.bal1st1k.geminiwidget.ui

import com.bal1st1k.geminiwidget.gemini.ToolCallLog
import com.bal1st1k.geminiwidget.tools.AssistantTool
import com.bal1st1k.geminiwidget.tools.CreateCalendarEventTool
import com.bal1st1k.geminiwidget.tools.DeleteNoteTool
import com.bal1st1k.geminiwidget.tools.ToolExecutionResult
import com.bal1st1k.geminiwidget.tools.ToolRegistry
import org.json.JSONObject
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

class ToolConfirmationControllerTest {

    @Test
    fun queuesUniqueDeletionsBeforeCalendarEventsAndDrainsInOrder() {
        val deletion = JSONObject()
            .put("confirmation_required", true)
            .put("action", DeleteNoteTool.NAME)
            .put("id", "note-1")
            .put("text", "First note")
        val event = JSONObject()
            .put("confirmation_required", true)
            .put("action", CreateCalendarEventTool.NAME)
            .put("title", "Dentist")
            .put("start_iso", "2026-12-11T10:00:00Z")
        val controller = ToolConfirmationController()

        controller.enqueue(
            listOf(
                ToolCallLog(DeleteNoteTool.NAME, false, "confirm", payload = deletion),
                ToolCallLog(DeleteNoteTool.NAME, false, "duplicate", payload = JSONObject(deletion.toString())),
                ToolCallLog(CreateCalendarEventTool.NAME, false, "confirm", payload = event)
            )
        )

        assertTrue(controller.hasPending)
        val deletionRequest = controller.next() as ToolConfirmation.DeleteNote
        assertEquals("note-1", deletionRequest.id)
        assertEquals("First note", deletionRequest.text)
        val calendarRequest = controller.next() as ToolConfirmation.CreateCalendarEvent
        assertEquals("Dentist", calendarRequest.payload.getString("title"))
        assertFalse(controller.hasPending)
        assertNull(controller.next())
        controller.close()
    }

    @Test
    fun executesConfirmedCalendarToolOnBackgroundExecutor() {
        val callerThread = Thread.currentThread()
        val executionThread = AtomicReference<Thread>()
        val confirmed = AtomicBoolean(false)
        val callback = CountDownLatch(1)
        val controller = ToolConfirmationController()
        val tool = object : AssistantTool {
            override val name = CreateCalendarEventTool.NAME
            override val description = "test tool"

            override fun parametersSchema() = JSONObject()

            override fun execute(arguments: JSONObject): ToolExecutionResult {
                executionThread.set(Thread.currentThread())
                confirmed.set(arguments.optBoolean("confirmed"))
                return ToolExecutionResult(true, JSONObject(), "created")
            }
        }

        try {
            controller.executeCalendarEvent(
                ToolRegistry(listOf(tool)),
                JSONObject().put("title", "Test")
            ) { callback.countDown() }

            assertTrue(callback.await(2, TimeUnit.SECONDS))
            assertTrue(confirmed.get())
            assertNotSame(callerThread, executionThread.get())
        } finally {
            controller.close()
        }
    }

    @Test
    fun toolRegistryStripsConfirmedFlagUnlessExplicitlyAllowed() {
        val observedConfirmed = AtomicBoolean(false)
        val tool = object : AssistantTool {
            override val name = CreateCalendarEventTool.NAME
            override val description = "test tool"
            override fun parametersSchema() = JSONObject()
            override fun execute(arguments: JSONObject): ToolExecutionResult {
                observedConfirmed.set(arguments.optBoolean("confirmed", false))
                return ToolExecutionResult(true, JSONObject(), "ok")
            }
        }
        val registry = ToolRegistry(listOf(tool))

        registry.execute(
            CreateCalendarEventTool.NAME,
            JSONObject().put("title", "Injected").put("confirmed", true)
        )
        assertFalse(observedConfirmed.get())

        registry.execute(
            CreateCalendarEventTool.NAME,
            JSONObject().put("title", "Confirmed").put("confirmed", true),
            allowConfirmed = true
        )
        assertTrue(observedConfirmed.get())
    }
}