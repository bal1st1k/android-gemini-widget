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
        repo.save("Test Wake-on-LAN — check suspension mode")

        val reloaded = LocalNoteRepository(file)
        val notes = reloaded.list()
        assertEquals(2, notes.size)
        assertEquals("Test Wake-on-LAN — check suspension mode", notes[0].text)
        assertEquals("Buy coffee beans", notes[1].text)
        assertEquals(1_200L, notes[0].createdAtMillis)
        assertEquals(1_100L, notes[1].createdAtMillis)
    }

    @Test(expected = IllegalArgumentException::class)
    fun save_rejectsBlankNote() {
        val file = File(tempFolder.root, "notes.json")
        LocalNoteRepository(file).save("   ")
    }

    @Test
    fun save_updatesNoteButKeepsSameCreationTime() {
        var now = 1_000L
        val file = File(tempFolder.root, "notes.json")
        val repo = LocalNoteRepository(file) {
            now += 100L
            now
        }

        repo.save("  Buy coffee beans  ")
        val note = repo.save("Test Wake-on-LAN — check suspension mode")

        val updatedNote = repo.save("Test Wake-on-LAN — check suspension mode")
        assertEquals(note.createdAtMillis, updatedNote.createdAtMillis)
        assertTrue(updatedNote.text.trim().isNotEmpty())
        assertFalse(updatedNote.text.trim().equals("Test Wake-on-LAN — check suspension mode"))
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
}
