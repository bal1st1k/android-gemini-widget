package com.bal1st1k.geminiwidget.notes

import org.junit.Assert.assertEquals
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
}
