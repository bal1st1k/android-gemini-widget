package com.bal1st1k.geminiwidget.notes

import com.bal1st1k.geminiwidget.tools.DeleteNoteTool
import com.bal1st1k.geminiwidget.tools.GetNotesTool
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
    fun deleteNoteTool_deletesByIdAndUniqueQueryAndRejectsAmbiguousQuery() {
        val repo = LocalNoteRepository(File(tempFolder.root, "notes.json"))
        val note1 = repo.save("Buy coffee beans")
        repo.save("Buy tea")
        repo.save("Call dentist")

        val tool = DeleteNoteTool(repo)

        val byId = tool.execute(JSONObject().put("id", note1.id))
        assertTrue(byId.ok)
        assertEquals(2, repo.list().size)

        val byQuery = tool.execute(JSONObject().put("query", "dentist"))
        assertTrue(byQuery.ok)
        assertEquals(1, repo.list().size)
        assertEquals("Buy tea", repo.list()[0].text)

        repo.save("Buy bread")
        val ambiguous = tool.execute(JSONObject().put("query", "Buy"))
        assertFalse(ambiguous.ok)
        assertEquals(2, repo.list().size)

        val missing = tool.execute(JSONObject().put("id", "nonexistent"))
        assertFalse(missing.ok)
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
        assertTrue(deleteViaQuery.ok)
        assertTrue(repo.list().isEmpty())
    }
}
