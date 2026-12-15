package com.bal1st1k.geminiwidget.gemini

import com.bal1st1k.geminiwidget.config.optNonNullString
import com.bal1st1k.geminiwidget.config.optTrimmedString
import com.bal1st1k.geminiwidget.tools.ToolExecutionResult
import com.bal1st1k.geminiwidget.tools.ToolRegistry
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Zero-dependency OpenAI-compatible `/chat/completions` client supporting Groq, OpenRouter,
 * and custom OpenAI-compatible endpoints with multi-turn `tool_calls` function calling.
 */
class OpenAiCompatibleClient(
    private val transport: HttpTransport = UrlConnectionHttpTransport()
) {

    fun sendCommand(
        endpoint: String,
        apiKey: String?,
        model: String,
        userText: String,
        systemInstruction: String,
        toolRegistry: ToolRegistry,
        maxToolRounds: Int = 5
    ): AssistantTurnResult {
        val normalizedEndpoint = endpoint.trim()
        validateEndpointSecurity(normalizedEndpoint, hasApiKey = !apiKey.isNullOrBlank())
        require(normalizedEndpoint.isNotBlank()) { "Endpoint URL is not set" }
        require(model.isNotBlank()) { "Model ID is not set" }
        require(userText.isNotBlank()) { "Empty command" }

        val headers = buildMap {
            put("Content-Type", "application/json")
            if (!apiKey.isNullOrBlank()) {
                put("Authorization", "Bearer ${apiKey.trim()}")
            }
            if (endpoint.contains("openrouter.ai", ignoreCase = true)) {
                put("X-Title", "AI Assist")
            }
        }

        val toolsJson = toolRegistry.toOpenAiToolsJsonArray()
        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemInstruction))
            put(JSONObject().put("role", "user").put("content", userText.trim()))
        }
        val toolCallLogs = mutableListOf<ToolCallLog>()
        var lastId: String? = null

        for (round in 0 until maxToolRounds) {
            val payload = JSONObject().apply {
                put("model", model.trim())
                put("messages", messages)
                if (toolsJson.length() > 0) {
                    put("tools", toolsJson)
                    put("tool_choice", "auto")
                }
            }

            val responseJson = postChatCompletion(normalizedEndpoint, headers, payload)
            lastId = responseJson.optTrimmedString("id") ?: lastId

            val choices = responseJson.optJSONArray("choices")
            if (choices == null || choices.length() == 0) {
                throw GeminiApiException(200, "Missing 'choices' in chat completion response.")
            }

            val messageObj = choices.optJSONObject(0)?.optJSONObject("message")
                ?: throw GeminiApiException(200, "Missing 'message' in chat completion response.")

            val toolCalls = messageObj.optJSONArray("tool_calls")
            if (toolCalls == null || toolCalls.length() == 0) {
                val reply = extractContentText(messageObj).ifBlank { "Done." }
                return AssistantTurnResult(
                    replyText = reply,
                    toolCalls = toolCallLogs,
                    interactionId = lastId
                )
            }

            messages.put(messageObj)

            for (i in 0 until toolCalls.length()) {
                val callObj = toolCalls.optJSONObject(i) ?: continue
                val callId = callObj.optTrimmedString("id") ?: "call_${round}_$i"
                val fnObj = callObj.optJSONObject("function")
                val fnName = fnObj?.optTrimmedString("name").orEmpty()
                if (fnObj == null || fnName.isBlank()) {
                    messages.put(
                        JSONObject().apply {
                            put("role", "tool")
                            put("tool_call_id", callId)
                            put("content", JSONObject().put("error", "Malformed tool call: missing function name").toString())
                        }
                    )
                    continue
                }

                val (argsJson, argError) = parseArguments(fnObj.opt("arguments"))
                val startNs = System.nanoTime()
                val execResult = if (argError != null) {
                    ToolExecutionResult(
                        ok = false,
                        payload = JSONObject().put("error", argError),
                        displaySummary = "invalid arguments"
                    )
                } else {
                    toolRegistry.execute(fnName, argsJson)
                }
                val durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

                toolCallLogs.add(
                    ToolCallLog(
                        name = fnName,
                        ok = execResult.ok,
                        summary = execResult.displaySummary,
                        durationMs = durationMs,
                        payload = execResult.payload
                    )
                )

                messages.put(
                    JSONObject().apply {
                        put("role", "tool")
                        put("tool_call_id", callId)
                        put("content", execResult.payload.toString())
                    }
                )
            }
        }

        // Final request without forcing more tool rounds if loop reached maxToolRounds
        val finalPayload = JSONObject().apply {
            put("model", model.trim())
            put("messages", messages)
        }
        val finalJson = postChatCompletion(endpoint.trim(), headers, finalPayload)
        lastId = finalJson.optTrimmedString("id") ?: lastId
        val finalMsg = finalJson.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
        val finalReply = finalMsg?.let { extractContentText(it) }.orEmpty()
            .ifBlank { "Exceeded max tool-calling rounds." }

        return AssistantTurnResult(
            replyText = finalReply,
            toolCalls = toolCallLogs,
            interactionId = lastId
        )
    }

    private fun postChatCompletion(
        endpoint: String,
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
                message = "Invalid JSON from AI API: ${e.message}"
            )
        }
    }

    private fun parseArguments(raw: Any?): Pair<JSONObject, String?> {
        return when (raw) {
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
    }

    private fun extractContentText(messageObj: JSONObject): String {
        val raw = messageObj.opt("content")
        return when (raw) {
            is String -> raw.trim()
            is JSONArray -> {
                val sb = StringBuilder()
                for (i in 0 until raw.length()) {
                    val part = raw.optJSONObject(i) ?: continue
                    val text = part.optNonNullString("text").orEmpty()
                    if (text.isNotEmpty()) {
                        if (sb.isNotEmpty()) sb.append('\n')
                        sb.append(text)
                    }
                }
                sb.toString().trim()
            }
            else -> ""
        }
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

    private fun validateEndpointSecurity(endpoint: String, hasApiKey: Boolean) {
        require(endpoint.isNotBlank()) { "Endpoint URL is not set" }
        val parsed = try {
            java.net.URI(endpoint)
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid endpoint URL", e)
        }
        val scheme = parsed.scheme?.lowercase().orEmpty()
        require(scheme == "https" || scheme == "http") {
            "Endpoint URL must use https:// (or http:// for local LAN without an API key)"
        }
        if (scheme == "http") {
            val host = parsed.host?.lowercase().orEmpty()
            require(!hasApiKey) {
                "API keys cannot be sent over cleartext http:// endpoints; use https://"
            }
            require(isPrivateOrLoopbackHost(host)) {
                "Cleartext http:// endpoints are only permitted for local/LAN hosts"
            }
        }
    }

    private fun isPrivateOrLoopbackHost(host: String): Boolean {
        if (host == "localhost" || host == "127.0.0.1" || host == "::1" || host == "[::1]") {
            return true
        }
        if (host.startsWith("10.") || host.startsWith("192.168.")) return true
        if (host.startsWith("172.")) {
            val secondOctet = host.removePrefix("172.").substringBefore('.').toIntOrNull()
            if (secondOctet != null && secondOctet in 16..31) return true
        }
        return false
    }
}
