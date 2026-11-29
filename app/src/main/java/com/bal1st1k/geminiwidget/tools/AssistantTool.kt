package com.bal1st1k.geminiwidget.tools

import org.json.JSONObject

/**
 * Structured result returned by an assistant tool back to Gemini and the UI log.
 */
data class ToolExecutionResult(
    val ok: Boolean,
    val payload: JSONObject,
    val displaySummary: String
)

/**
 * Contract for local client-side tools exposed to Gemini via function calling.
 */
interface AssistantTool {
    val name: String
    val description: String
    fun parametersSchema(): JSONObject
    fun execute(arguments: JSONObject): ToolExecutionResult
}
