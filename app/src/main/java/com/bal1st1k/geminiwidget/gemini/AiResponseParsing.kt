package com.bal1st1k.geminiwidget.gemini

import com.bal1st1k.geminiwidget.config.optNonNullString
import org.json.JSONException
import org.json.JSONObject

internal object AiResponseParsing {
    fun parseToolArguments(raw: Any?): Pair<JSONObject, String?> = when (raw) {
        is JSONObject -> raw to null
        is String -> {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) JSONObject() to null else try {
                JSONObject(trimmed) to null
            } catch (e: JSONException) {
                JSONObject() to "Malformed JSON arguments: ${e.message ?: "invalid JSON"}"
            }
        }
        null, JSONObject.NULL -> JSONObject() to null
        else -> JSONObject() to "Malformed tool arguments: expected JSON object."
    }

    fun parseErrorMessage(statusCode: Int, body: String): String {
        if (body.isBlank()) return "HTTP $statusCode"
        return try {
            val json = JSONObject(body)
            val message = json.optJSONObject("error")?.optNonNullString("message").orEmpty().ifBlank {
                json.optNonNullString("message").orEmpty()
            }
            if (message.isNotBlank()) "HTTP $statusCode: $message" else "HTTP $statusCode: ${body.take(240)}"
        } catch (_: JSONException) {
            "HTTP $statusCode: ${body.take(240)}"
        }
    }
}
