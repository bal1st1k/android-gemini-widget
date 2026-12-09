package com.bal1st1k.geminiwidget.ui

import com.bal1st1k.geminiwidget.config.optTrimmedString
import com.bal1st1k.geminiwidget.gemini.ToolCallLog
import com.bal1st1k.geminiwidget.tools.DeleteNoteTool

internal data class PendingNoteDeletion(val id: String, val text: String)

internal fun collectPendingNoteDeletions(toolCalls: List<ToolCallLog>): List<PendingNoteDeletion> {
    val seenIds = mutableSetOf<String>()
    return toolCalls.mapNotNull { call ->
        val payload = call.payload
        if (
            call.name == DeleteNoteTool.NAME &&
            payload?.optBoolean("confirmation_required", false) == true &&
            payload.optString("action") == DeleteNoteTool.NAME
        ) {
            val id = payload.optTrimmedString("id")
            if (!id.isNullOrBlank() && seenIds.add(id)) {
                PendingNoteDeletion(
                    id = id,
                    text = payload.optTrimmedString("text").orEmpty().ifBlank { "Эта заметка" }
                )
            } else {
                null
            }
        } else {
            null
        }
    }
}
