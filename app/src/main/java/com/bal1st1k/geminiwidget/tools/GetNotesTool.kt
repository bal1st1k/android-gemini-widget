package com.bal1st1k.geminiwidget.tools

import com.bal1st1k.geminiwidget.config.optTrimmedString
import com.bal1st1k.geminiwidget.notes.NoteRepository
import org.json.JSONArray
import org.json.JSONObject

/**
 * Returns saved notes, optionally filtered by a case-insensitive text query.
 */
class GetNotesTool(
    private val repository: NoteRepository
) : AssistantTool {

    override val name: String = NAME

    override val description: String =
        "Reads saved notes (id, text, created_at_ms), newest first. Optional 'query' filters by text."

    override fun parametersSchema(): JSONObject = JSONObject().apply {
        put("type", "object")
        put(
            "properties",
            JSONObject().put(
                "query",
                JSONObject().apply {
                    put("type", "string")
                    put("description", "Optional case-insensitive substring filter.")
                }
            )
        )
    }

    override fun execute(arguments: JSONObject): ToolExecutionResult {
        val query = arguments.optTrimmedString("query").orEmpty()
        val notes = repository.list().filter {
            query.isEmpty() || it.text.contains(query, ignoreCase = true)
        }
        val array = JSONArray()
        for (note in notes) {
            array.put(
                JSONObject().apply {
                    put("id", note.id)
                    put("text", note.text)
                    put("created_at_ms", note.createdAtMillis)
                }
            )
        }
        return ToolExecutionResult(
            ok = true,
            payload = JSONObject().put("count", notes.size).put("notes", array),
            displaySummary = "${notes.size} note(s)"
        )
    }

    companion object {
        const val NAME = "get_notes"
    }
}
