package com.bal1st1k.geminiwidget.tools

import com.bal1st1k.geminiwidget.config.optTrimmedString
import com.bal1st1k.geminiwidget.notes.NoteRepository
import org.json.JSONArray
import org.json.JSONObject

/**
 * Updates a note by id or by a unique text query match.
 */
class UpdateNoteTool(
    private val repository: NoteRepository
) : AssistantTool {

    override val name: String = NAME

    override val description: String =
        "Updates a saved note by 'id' or by a unique 'query' text match."

    override fun parametersSchema(): JSONObject = JSONObject().apply {
        put("type", "object")
        put(
            "properties",
            JSONObject().apply {
                put("id", JSONObject().put("type", "string").put("description", "Note id from get_notes."))
                put("query", JSONObject().put("type", "string").put("description", "Unique current text match."))
                put("text", JSONObject().put("type", "string").put("description", "New note text."))
            }
        )
        put("required", JSONArray().put("text"))
    }

    override fun execute(arguments: JSONObject): ToolExecutionResult {
        val id = arguments.optTrimmedString("id").orEmpty()
        val query = arguments.optTrimmedString("query").orEmpty()
        val text = arguments.optTrimmedString("text").orEmpty()

        if (text.isEmpty()) {
            return fail("Parameter 'text' must not be empty.", "empty note text")
        }

        val note = if (id.isNotEmpty()) {
            repository.list().firstOrNull { it.id == id }
                ?: return fail("No note with id '$id'.", "note not found")
        } else {
            if (query.isEmpty()) {
                return fail("Provide 'id' or 'query'.", "missing id/query")
            }
            val matches = repository.list().filter { it.text.contains(query, ignoreCase = true) }
            when {
                matches.isEmpty() -> return fail("No note matches '$query'.", "no match")
                matches.size > 1 -> return ToolExecutionResult(
                    ok = false,
                    payload = JSONObject().apply {
                        put("error", "Query matches ${matches.size} notes; use a specific id.")
                        put("matches", JSONArray().also { array ->
                            matches.forEach {
                                array.put(JSONObject().put("id", it.id).put("text", it.text))
                            }
                        })
                    },
                    displaySummary = "ambiguous query"
                )
                else -> matches[0]
            }
        }

        val updated = repository.update(note.id, text)
        return if (updated) {
            ToolExecutionResult(
                ok = true,
                payload = JSONObject()
                    .put("updated", true)
                    .put("id", note.id)
                    .put("text", text),
                displaySummary = "note updated"
            )
        } else {
            fail("No note with id '${note.id}'.", "note not found")
        }
    }

    private fun fail(error: String, summary: String) = ToolExecutionResult(
        ok = false,
        payload = JSONObject().put("updated", false).put("error", error),
        displaySummary = summary
    )

    companion object {
        const val NAME = "update_note"
    }
}
