package com.bal1st1k.geminiwidget.gemini

import com.bal1st1k.geminiwidget.config.optNonNullString
import com.bal1st1k.geminiwidget.config.optTrimmedString
import com.bal1st1k.geminiwidget.tools.ToolExecutionResult
import com.bal1st1k.geminiwidget.tools.ToolRegistry
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class ToolCallLog(
    val name: String,
    val ok: Boolean,
    val summary: String,
    val durationMs: Long = 0L,
    val payload: JSONObject? = null
)

data class AssistantTurnResult(
    val replyText: String,
    val toolCalls: List<ToolCallLog>,
    val interactionId: String?
)

class GeminiApiException(
    val statusCode: Int,
    message: String
) : Exception(message)

/**
 * Minimal REST client for the Gemini Interactions API with multi-turn function calling.
 */
class GeminiInteractionsClient(
    private val transport: HttpTransport = UrlConnectionHttpTransport(),
    private val endpoint: String = DEFAULT_ENDPOINT
) {

    fun sendCommand(
        apiKey: String,
        model: String,
        userText: String,
        systemInstruction: String,
        toolRegistry: ToolRegistry,
        maxToolRounds: Int = 3
    ): AssistantTurnResult {
        require(apiKey.isNotBlank()) { "Gemini API key is not set" }
        require(userText.isNotBlank()) { "Empty command" }

        val headers = mapOf(
            "x-goog-api-key" to apiKey.trim(),
            "Content-Type" to "application/json"
        )
        val toolsJson = toolRegistry.toToolsJsonArray()
        val toolCallLogs = mutableListOf<ToolCallLog>()

        val trimmedModel = model.trim()
        require(trimmedModel.isNotEmpty()) { "Gemini model ID is not set" }

        var responseJson = postInteraction(
            headers = headers,
            payload = JSONObject().apply {
                put("model", trimmedModel)
                put("system_instruction", systemInstruction)
                put("input", userText.trim())
                put("tools", toolsJson)
            }
        )

        var interactionId = responseJson.optTrimmedString("id")

        for (round in 0 until maxToolRounds) {
            val steps = responseJson.optJSONArray("steps") ?: JSONArray()
            val functionCalls = extractFunctionCalls(steps)
            if (functionCalls.isEmpty()) {
                val reply = extractModelOutputText(steps)
                    .ifBlank { "Done." }
                return AssistantTurnResult(
                    replyText = reply,
                    toolCalls = toolCallLogs,
                    interactionId = interactionId
                )
            }

            val resultSteps = JSONArray()
            for (call in functionCalls) {
                val startNs = System.nanoTime()
                val execResult = if (call.argumentError != null) {
                    ToolExecutionResult(
                        ok = false,
                        payload = JSONObject().put("error", call.argumentError),
                        displaySummary = "invalid arguments"
                    )
                } else {
                    toolRegistry.execute(call.name, call.arguments)
                }
                val durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                toolCallLogs.add(
                    ToolCallLog(
                        name = call.name,
                        ok = execResult.ok,
                        summary = execResult.displaySummary,
                        durationMs = durationMs,
                        payload = execResult.payload
                    )
                )
                resultSteps.put(
                    JSONObject().apply {
                        put("type", "function_result")
                        put("name", call.name)
                        put("call_id", call.id)
                        put("is_error", !execResult.ok)
                        put(
                            "result",
                            JSONArray().put(
                                JSONObject().apply {
                                    put("type", "text")
                                    put("text", execResult.payload.toString())
                                }
                            )
                        )
                    }
                )
            }

            val followUpPayload = JSONObject().apply {
                put("model", trimmedModel)
                put("system_instruction", systemInstruction)
                put("tools", toolsJson)
                if (interactionId != null) {
                    put("previous_interaction_id", interactionId)
                }
                put("input", resultSteps)
            }

            responseJson = postInteraction(headers = headers, payload = followUpPayload)
            interactionId = responseJson.optTrimmedString("id") ?: interactionId
        }

        val finalSteps = responseJson.optJSONArray("steps") ?: JSONArray()
        val finalReply = extractModelOutputText(finalSteps)
            .ifBlank { "Exceeded max tool-calling rounds." }
        return AssistantTurnResult(
            replyText = finalReply,
            toolCalls = toolCallLogs,
            interactionId = interactionId
        )
    }

    private fun postInteraction(
        headers: Map<String, String>,
        payload: JSONObject
    ): JSONObject {
        val response = transport.postJson(
            url = endpoint,
            headers = headers,
            body = payload.toString()
        )
        if (response.statusCode !in 200..299) {
            throw GeminiApiException(
                statusCode = response.statusCode,
                message = parseErrorMessage(response.statusCode, response.body)
            )
        }
        return try {
            JSONObject(response.body)
        } catch (e: JSONException) {
            throw GeminiApiException(
                statusCode = response.statusCode,
                message = "Invalid JSON from Gemini API: ${e.message}"
            )
        }
    }

    private fun extractFunctionCalls(steps: JSONArray): List<ParsedFunctionCall> {
        val calls = mutableListOf<ParsedFunctionCall>()
        for (i in 0 until steps.length()) {
            val step = steps.optJSONObject(i) ?: continue
            if (step.optTrimmedString("type") == "function_call") {
                val id = step.optTrimmedString("id").orEmpty()
                val name = step.optTrimmedString("name").orEmpty()
                val (arguments, argumentError) = parseArguments(step.opt("arguments"))
                if (id.isNotBlank() && name.isNotBlank()) {
                    calls.add(
                        ParsedFunctionCall(
                            id = id,
                            name = name,
                            arguments = arguments,
                            argumentError = argumentError
                        )
                    )
                }
            }
        }
        return calls
    }

    private fun parseArguments(raw: Any?): Pair<JSONObject, String?> = when (raw) {
        is JSONObject -> raw to null
        is String -> {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                JSONObject() to null
            } else {
                try {
                    JSONObject(trimmed) to null
                } catch (e: JSONException) {
                    JSONObject() to "Malformed JSON arguments: ${e.message ?: "invalid JSON"}"
                }
            }
        }
        null, JSONObject.NULL -> JSONObject() to null
        else -> JSONObject() to "Malformed tool arguments: expected JSON object."
    }

    private fun extractModelOutputText(steps: JSONArray): String {
        val builder = StringBuilder()
        for (i in 0 until steps.length()) {
            val step = steps.optJSONObject(i) ?: continue
            if (step.optTrimmedString("type") != "model_output") continue
            val content = step.optJSONArray("content") ?: continue
            for (j in 0 until content.length()) {
                val item = content.optJSONObject(j) ?: continue
                if (item.optTrimmedString("type") == "text") {
                    val text = item.optNonNullString("text").orEmpty()
                    if (text.isNotEmpty()) {
                        if (builder.isNotEmpty()) builder.append('\n')
                        builder.append(text)
                    }
                }
            }
        }
        return builder.toString().trim()
    }

    private fun parseErrorMessage(statusCode: Int, body: String): String {
        if (body.isBlank()) return "HTTP $statusCode"
        return try {
            val json = JSONObject(body)
            val errObj = json.optJSONObject("error")
            val msg = errObj?.optNonNullString("message").orEmpty().ifBlank {
                json.optNonNullString("message").orEmpty()
            }
            if (msg.isNotBlank()) "HTTP $statusCode: $msg" else "HTTP $statusCode: ${body.take(240)}"
        } catch (_: JSONException) {
            "HTTP $statusCode: ${body.take(240)}"
        }
    }

    private data class ParsedFunctionCall(
        val id: String,
        val name: String,
        val arguments: JSONObject,
        val argumentError: String? = null
    )

    companion object {
        const val DEFAULT_ENDPOINT = "https://generativelanguage.googleapis.com/v1/interactions"
    }
}
