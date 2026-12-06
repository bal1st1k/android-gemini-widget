package com.bal1st1k.geminiwidget.notes

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * File-backed JSON implementation of [NoteRepository].
 */
class LocalNoteRepository(
    private val storageFile: File,
    private val clockMillis: () -> Long = System::currentTimeMillis
) : NoteRepository {

    private val lock = Any()

    override fun save(text: String): SavedNote {
        val normalized = text.trim()
        require(normalized.isNotEmpty()) { "Note text must not be blank" }

        synchronized(lock) {
            val notes = readAllLocked().toMutableList()
            val note = SavedNote(
                id = UUID.randomUUID().toString(),
                text = normalized,
                createdAtMillis = clockMillis()
            )
            notes.add(0, note)
            writeAllLocked(notes)
            return note
        }
    }

    override fun list(): List<SavedNote> = synchronized(lock) {
        readAllLocked()
    }

    override fun update(id: String, text: String): Boolean = synchronized(lock) {
        val normalized = text.trim()
        require(normalized.isNotEmpty()) { "Note text must not be blank" }

        val notes = readAllLocked()
        var found = false
        val updated = notes.map { note ->
            if (note.id == id) {
                found = true
                note.copy(text = normalized)
            } else {
                note
            }
        }
        if (!found) return false

        writeAllLocked(updated)
        true
    }

    override fun delete(id: String): Boolean = synchronized(lock) {
        val notes = readAllLocked()
        val remaining = notes.filterNot { it.id == id }
        if (remaining.size == notes.size) return false
        writeAllLocked(remaining)
        true
    }

    private fun readAllLocked(): List<SavedNote> {
        if (!storageFile.exists()) return emptyList()
        val raw = storageFile.readText(Charsets.UTF_8).trim()
        if (raw.isEmpty()) return emptyList()

        val array = JSONArray(raw)
        val result = ArrayList<SavedNote>(array.length())
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            result.add(
                SavedNote(
                    id = item.getString("id"),
                    text = item.getString("text"),
                    createdAtMillis = item.getLong("createdAtMillis")
                )
            )
        }
        return result
    }

    private fun writeAllLocked(notes: List<SavedNote>) {
        storageFile.parentFile?.mkdirs()
        val array = JSONArray()
        for (note in notes) {
            array.put(
                JSONObject().apply {
                    put("id", note.id)
                    put("text", note.text)
                    put("createdAtMillis", note.createdAtMillis)
                }
            )
        }
        val tmpFile = File(storageFile.parentFile, "${storageFile.name}.tmp")
        tmpFile.writeText(array.toString(), Charsets.UTF_8)
        if (!tmpFile.renameTo(storageFile)) {
            storageFile.writeText(array.toString(), Charsets.UTF_8)
            tmpFile.delete()
        }
    }
}
