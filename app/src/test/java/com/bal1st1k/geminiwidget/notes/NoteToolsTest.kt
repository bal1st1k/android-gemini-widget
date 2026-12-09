package com.bal1st1k.geminiwidget.notes

import com.bal1st1k.geminiwidget.tools.DeleteNoteTool
import com.bal1st1k.geminiwidget.tools.GetNotesTool
import com.bal1st1k.geminiwidget.tools.UpdateNoteTool
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class NoteToolsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun getNotesTool_returnsAllAndFiltersByQuery() {
        val repo = LocalNoteRepository(File(tempFolder.root, "notes.json"))
        repo.save("Buy milk and coffee")
        repo.save("Read physics chapter 4")

        val tool = GetNotesTool(repo)
        val allResult = tool.execute(JSONObject())
        assertTrue(allResult.ok)
        assertEquals(2, allResult.payload.getInt("count"))

        val filteredResult = tool.execute(JSONObject().put("query", "physics"))
        assertTrue(filteredResult.ok)
        assertEquals(1, filteredResult.payload.getInt("count"))
        assertEquals(
            "Read physics chapter 4",
            filteredResult.payload.getJSONArray("notes").getJSONObject(0).getString("text")
        )
    }

    @Test
    fun deleteNoteTool_requiresConfirmationForIdAndUniqueQuery() {
        val repo = LocalNoteRepository(File(tempFolder.root, "notes.json"))
        val note1 = repo.save("Buy coffee beans")
        repo.save("Buy tea")
        repo.save("Call dentist")

        val tool = DeleteNoteTool(repo)

        val byId = tool.execute(JSONObject().put("id", note1.id))
        assertFalse(byId.ok)
        assertEquals(3, repo.list().size)
        assertTrue(byId.payload.getBoolean("confirmation_required"))
        assertEquals("delete_note", byId.payload.getString("action"))
        assertEquals(note1.id, byId.payload.getString("id"))
        assertEquals("Buy coffee beans", byId.payload.getString("text"))

        val byQuery = tool.execute(JSONObject().put("query", "dentist"))
        assertFalse(byQuery.ok)
        assertEquals(3, repo.list().size)
        assertTrue(byQuery.payload.getBoolean("confirmation_required"))
        assertEquals("Call dentist", byQuery.payload.getString("text"))

        val ambiguous = tool.execute(JSONObject().put("query", "Buy"))
        assertFalse(ambiguous.ok)
        assertFalse(ambiguous.payload.optBoolean("confirmation_required", false))
        assertEquals(2, ambiguous.payload.getJSONArray("matches").length())
        assertEquals(3, repo.list().size)

        val missing = tool.execute(JSONObject().put("id", "nonexistent"))
        assertFalse(missing.ok)
        assertEquals(3, repo.list().size)
    }

    @Test
    fun deleteNoteTool_requiresConfirmationAndHandlesInvalidArguments() {
        val repo = LocalNoteRepository(File(tempFolder.root, "notes-confirmation.json"))
        val note = repo.save("Купить молоко")
        repo.save("Купить хлеб")
        val tool = DeleteNoteTool(repo)

        val missingArguments = tool.execute(JSONObject())
        assertFalse(missingArguments.ok)
        assertFalse(missingArguments.payload.optBoolean("confirmation_required", false))
        assertEquals(2, repo.list().size)

        val blankArguments = tool.execute(
            JSONObject()
                .put("id", "  ")
                .put("query", "  ")
        )
        assertFalse(blankArguments.ok)
        assertEquals(2, repo.list().size)

        val caseInsensitiveQuery = tool.execute(JSONObject().put("query", "МОЛОКО"))
        assertFalse(caseInsensitiveQuery.ok)
        assertTrue(caseInsensitiveQuery.payload.optBoolean("confirmation_required", false))
        assertEquals("delete_note", caseInsensitiveQuery.payload.optString("action"))
        assertEquals(note.id, caseInsensitiveQuery.payload.optString("id"))
        assertEquals(2, repo.list().size)

        val noMatch = tool.execute(JSONObject().put("query", "несуществующая заметка"))
        assertFalse(noMatch.ok)
        assertFalse(noMatch.payload.optBoolean("confirmation_required", false))
        assertEquals(2, repo.list().size)

        val idTakesPriority = tool.execute(
            JSONObject()
                .put("id", " ${note.id} ")
                .put("query", "несуществующая заметка")
        )
        assertFalse(idTakesPriority.ok)
        assertTrue(idTakesPriority.payload.optBoolean("confirmation_required", false))
        assertEquals(note.id, idTakesPriority.payload.optString("id"))
        assertEquals(2, repo.list().size)
    }

    @Test
    fun noteTools_handleJsonNullOptionalParameters() {
        val repo = LocalNoteRepository(File(tempFolder.root, "notes.json"))
        repo.save("Buy coffee beans")

        val allViaNull = GetNotesTool(repo).execute(JSONObject().put("query", JSONObject.NULL))
        assertTrue(allViaNull.ok)
        assertEquals(1, allViaNull.payload.getInt("count"))

        val deleteViaQuery = DeleteNoteTool(repo).execute(
            JSONObject()
                .put("id", JSONObject.NULL)
                .put("query", "coffee")
        )
        assertFalse(deleteViaQuery.ok)
        assertTrue(deleteViaQuery.payload.getBoolean("confirmation_required"))
        assertEquals(1, repo.list().size)
    }

    @Test
    fun updateNoteTool_updatesByIdAndUniqueQuery() {
        val repo = LocalNoteRepository(File(tempFolder.root, "notes.json"))
        val note1 = repo.save("Buy coffee beans")
        repo.save("Buy tea")

        val tool = UpdateNoteTool(repo)

        val byId = tool.execute(
            JSONObject()
                .put("id", note1.id)
                .put("text", "Buy coffee and milk")
        )
        assertTrue(byId.ok)
        assertEquals("Buy coffee and milk", repo.list().first { it.id == note1.id }.text)

        val byQuery = tool.execute(
            JSONObject()
                .put("query", "Buy tea")
                .put("text", "Buy green tea")
        )
        assertTrue(byQuery.ok)
        assertEquals("Buy green tea", repo.list().first { it.text == "Buy green tea" }.text)

        val ambiguous = tool.execute(
            JSONObject()
                .put("query", "Buy")
                .put("text", "Ambiguous update")
        )
        assertFalse(ambiguous.ok)
        assertEquals(2, ambiguous.payload.getJSONArray("matches").length())

        val missing = tool.execute(
            JSONObject()
                .put("id", "missing")
                .put("text", "Should not save")
        )
        assertFalse(missing.ok)
    }
}
