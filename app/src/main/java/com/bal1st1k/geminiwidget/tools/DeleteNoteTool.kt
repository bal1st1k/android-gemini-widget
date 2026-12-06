package com.bal1st1k.geminiwidget.tools

import com.bal1st1k.geminiwidget.config.optTrimmedString
import com.bal1st1k.geminiwidget.notes.NoteRepository
import org.json.JSONObject

/**
 * Deletes a note by id, or by a unique text query match.
 */
class DeleteNoteTool(
    private val repository: NoteRepository
) : AssistantTool {

    override val name: String = NAME

    override val description: String =
        "Deletes a saved note by 'id' or by 'query' (text match; must match exactly one note)."

    override fun parametersSchema(): JSONObject = JSONObject().apply {
        put("type", "object")
        put(
            "properties",
            JSONObject().apply {
                put("id", JSONObject().put("type", "string").put("description", "Note id from get_notes."))
                put(
                    "query",
                    JSONObject().put("type", "string")
                        .put("description", "Substring of the note text if the id is unknown.")
                )
            }
        )
    }

    override fun execute(arguments: JSONObject): ToolExecutionResult {
        val id = arguments.optTrimmedString("id").orEmpty()
        val query = arguments.optTrimmedString("query").orEmpty()

        if (id.isNotEmpty()) {
            val note = repository.list().firstOrNull { it.id == id }
                ?: return fail("No note with id '$id'.", "note not found")

            return confirmationRequired(note.id, note.text)
        }

        if (query.isEmpty()) {
            return fail("Provide 'id' or 'query'.", "missing id/query")
        }

        val matches = repository.list().filter {
            it.text.contains(query, ignoreCase = true)
        }

        return when {
            matches.isEmpty() ->
                fail("No note matches '$query'.", "no match")

            matches.size > 1 -> ToolExecutionResult(
                ok = false,
                payload = JSONObject().apply {
                    put("error", "Query matches ${matches.size} notes; use a specific id.")
                    put("matches", org.json.JSONArray().also { arr ->
                        matches.forEach {
                            arr.put(
                                JSONObject()
                                    .put("id", it.id)
                                    .put("text", it.text)
                            )
                        }
                    })
                },
                displaySummary = "ambiguous query"
            )

            else -> confirmationRequired(matches[0].id, matches[0].text)
        }
    }

    private fun confirmationRequired(id: String, text: String) = ToolExecutionResult(
        ok = false,
        payload = JSONObject().apply {
            put("confirmation_required", true)
            put("action", "delete_note")
            put("id", id)
            put("text", text)
        },
        displaySummary = "requires confirmation"
    )

    private fun ok(id: String) = ToolExecutionResult(
        ok = true,
        payload = JSONObject().put("deleted", true).put("id", id),
        displaySummary = "note deleted"
    )

    private fun fail(error: String, summary: String) = ToolExecutionResult(
        ok = false,
        payload = JSONObject().put("deleted", false).put("error", error),
        displaySummary = summary
    )

    companion object {
        const val NAME = "delete_note"
    }
}
