package com.bal1st1k.geminiwidget.ui

import com.bal1st1k.geminiwidget.gemini.ToolCallLog
import com.bal1st1k.geminiwidget.tools.CreateCalendarEventTool
import com.bal1st1k.geminiwidget.tools.ToolExecutionResult
import com.bal1st1k.geminiwidget.tools.ToolRegistry
import org.json.JSONObject
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

internal sealed class ToolConfirmation {
    data class DeleteNote(val id: String, val text: String) : ToolConfirmation()
    data class CreateCalendarEvent(val payload: JSONObject) : ToolConfirmation()
}

internal class ToolConfirmationController(
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
) : AutoCloseable {

    private val queue = ArrayDeque<ToolConfirmation>()

    fun enqueue(toolCalls: List<ToolCallLog>) {
        collectPendingNoteDeletions(toolCalls).forEach { deletion ->
            queue.addLast(ToolConfirmation.DeleteNote(deletion.id, deletion.text))
        }
        collectPendingCalendarCreations(toolCalls).forEach { payload ->
            queue.addLast(ToolConfirmation.CreateCalendarEvent(JSONObject(payload.toString())))
        }
    }

    fun next(): ToolConfirmation? = queue.removeFirstOrNull()

    val hasPending: Boolean
        get() = queue.isNotEmpty()

    fun executeCalendarEvent(
        toolRegistry: ToolRegistry,
        payload: JSONObject,
        onComplete: (ToolExecutionResult) -> Unit
    ) {
        val arguments = JSONObject(payload.toString()).put("confirmed", true)
        executor.execute {
            onComplete(toolRegistry.execute(CreateCalendarEventTool.NAME, arguments, allowConfirmed = true))
        }
    }

    override fun close() {
        executor.shutdownNow()
        queue.clear()
    }
}