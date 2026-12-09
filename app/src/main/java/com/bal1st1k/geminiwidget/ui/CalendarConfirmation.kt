package com.bal1st1k.geminiwidget.ui

import com.bal1st1k.geminiwidget.gemini.ToolCallLog
import com.bal1st1k.geminiwidget.tools.CreateCalendarEventTool
import org.json.JSONObject

internal fun collectPendingCalendarCreations(toolCalls: List<ToolCallLog>): List<JSONObject> {
    val seen = mutableSetOf<String>()
    return toolCalls.mapNotNull { call ->
        val payload = call.payload
        if (
            call.name == CreateCalendarEventTool.NAME &&
            payload?.optBoolean("confirmation_required", false) == true &&
            payload.optString("action") == CreateCalendarEventTool.NAME
        ) {
            val key = listOf(
                payload.optString("title"),
                payload.optString("start_iso"),
                payload.optString("end_iso", ""),
                payload.optBoolean("all_day", false).toString()
            ).joinToString("|")
            if (seen.add(key)) payload else null
        } else {
            null
        }
    }
}
