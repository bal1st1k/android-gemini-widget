package com.bal1st1k.geminiwidget.tools

import com.bal1st1k.geminiwidget.config.optTrimmedString
import com.bal1st1k.geminiwidget.notes.NoteRepository
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists a user note through [NoteRepository].
 */
class SaveNoteTool(
    private val repository: NoteRepository
) : AssistantTool {

    override val name: String = NAME

    override val description: String =
        "Saves a short text note or reminder to local storage."

    override fun parametersSchema(): JSONObject = JSONObject().apply {
        put("type", "object")
        put(
            "properties",
            JSONObject().apply {
                put(
                    "text",
                    JSONObject().apply {
                        put("type", "string")
                        put("description", "Clean note text to save without filler words.")
                    }
                )
            }
        )
        put("required", JSONArray().put("text"))
    }

    override fun execute(arguments: JSONObject): ToolExecutionResult {
        val text = arguments.optTrimmedString("text").orEmpty()
        if (text.isEmpty()) {
            return ToolExecutionResult(
                ok = false,
                payload = JSONObject().put("error", "Parameter 'text' must not be empty."),
                displaySummary = "empty note text"
            )
        }

        val saved = repository.save(text)
        val payload = JSONObject().apply {
            put("saved", true)
            put("id", saved.id)
            put("text", saved.text)
            put("created_at_ms", saved.createdAtMillis)
        }
        return ToolExecutionResult(
            ok = true,
            payload = payload,
            displaySummary = "note saved"
        )
    }

    companion object {
        const val NAME = "save_note"
    }
}
