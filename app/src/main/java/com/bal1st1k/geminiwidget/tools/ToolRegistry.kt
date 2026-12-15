package com.bal1st1k.geminiwidget.tools

import org.json.JSONArray
import org.json.JSONObject

/**
 * Holds all available [AssistantTool] instances, exports Gemini tool declarations, and dispatches calls.
 */
class ToolRegistry(tools: List<AssistantTool>) {

    private val toolsByName: Map<String, AssistantTool> = tools.associateBy { it.name }

    fun toToolsJsonArray(): JSONArray {
        val array = JSONArray()
        for (tool in toolsByName.values) {
            array.put(
                JSONObject().apply {
                    put("type", "function")
                    put("name", tool.name)
                    put("description", tool.description)
                    put("parameters", tool.parametersSchema())
                }
            )
        }
        return array
    }

    fun toOpenAiToolsJsonArray(): JSONArray {
        val array = JSONArray()
        for (tool in toolsByName.values) {
            array.put(
                JSONObject().apply {
                    put("type", "function")
                    put(
                        "function",
                        JSONObject().apply {
                            put("name", tool.name)
                            put("description", tool.description)
                            put("parameters", tool.parametersSchema())
                        }
                    )
                }
            )
        }
        return array
    }

    fun execute(
        name: String,
        arguments: JSONObject,
        allowConfirmed: Boolean = false
    ): ToolExecutionResult {
        val tool = toolsByName[name]
            ?: return ToolExecutionResult(
                ok = false,
                payload = JSONObject().put("error", "Unknown tool: $name"),
                displaySummary = "unknown tool $name"
            )
        val sanitizedArgs = if (allowConfirmed || !arguments.has("confirmed")) {
            arguments
        } else {
            JSONObject(arguments.toString()).apply { remove("confirmed") }
        }
        return try {
            tool.execute(sanitizedArgs)
        } catch (e: Exception) {
            val message = e.message ?: e::class.java.simpleName
            ToolExecutionResult(
                ok = false,
                payload = JSONObject().put("error", message),
                displaySummary = "error: $message"
            )
        }
    }
}
