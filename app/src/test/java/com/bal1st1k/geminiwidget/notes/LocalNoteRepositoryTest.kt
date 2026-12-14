package com.bal1st1k.geminiwidget.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LocalNoteRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun saveAndList_persistsUtf8NotesNewestFirst() {
        var now = 1_000L
        val file = File(tempFolder.root, "notes.json")
        val repo = LocalNoteRepository(file) {
            now += 100L
            now
        }

        repo.save("  Buy coffee beans  ")
        repo.save("Test note without special characters")
        repo.save("Just a neutral test note")

        val reloaded = LocalNoteRepository(file)
        val notes = reloaded.list()
        assertEquals(3, notes.size)
        assertEquals("Just a neutral test note", notes[0].text)
        assertEquals("Test note without special characters", notes[1].text)
        assertEquals("Buy coffee beans", notes[2].text)
        assertEquals(1_300L, notes[0].createdAtMillis)
        assertEquals(1_200L, notes[1].createdAtMillis)
        assertEquals(1_100L, notes[2].createdAtMillis)
    }

    @Test(expected = IllegalArgumentException::class)
    fun save_rejectsBlankNote() {
        val file = File(tempFolder.root, "notes.json")
        LocalNoteRepository(file).save("   ")
    }

    @Test
    fun update_changesTextAndPreservesCreatedAt() {
        val file = File(tempFolder.root, "notes.json")
        val repo = LocalNoteRepository(file) { 1_500L }
        val note = repo.save("Original text")

        assertTrue(repo.update(note.id, "  Updated text  "))

        val updated = repo.list().single()
        assertEquals("Updated text", updated.text)
        assertEquals(note.createdAtMillis, updated.createdAtMillis)
        assertFalse(repo.update("missing-id", "No update"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun update_rejectsBlankText() {
        val file = File(tempFolder.root, "notes.json")
        val repo = LocalNoteRepository(file)
        val note = repo.save("Original text")
        repo.update(note.id, "   ")
    }

    @Test
    fun list_recoversGracefullyFromCorruptedJsonFile() {
        val file = File(tempFolder.root, "notes.json")
        file.writeText("{not-valid-json", Charsets.UTF_8)

        val repo = LocalNoteRepository(file)
        assertTrue(repo.list().isEmpty())
    }

    @Test
    fun list_skipsSingleMalformedEntryWithoutDroppingValidNotes() {
        val file = File(tempFolder.root, "notes.json")
        file.writeText(
            """
            [
              {"id":"1","text":"Valid note","createdAtMillis":1000},
              {"id":"2","text":"Bad timestamp","createdAtMillis":null}
            ]
            """.trimIndent(),
            Charsets.UTF_8
        )

        val notes = LocalNoteRepository(file).list()
        assertEquals(1, notes.size)
        assertEquals("1", notes[0].id)
        assertEquals("Valid note", notes[0].text)
    }
}
