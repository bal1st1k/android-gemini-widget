package com.bal1st1k.geminiwidget.notes

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * File-backed JSON implementation of [NoteRepository].
 */
class LocalNoteRepository(
    private val storageFile: File,
    private val clockMillis: () -> Long = System::currentTimeMillis
) : NoteRepository {

    private val lock = lockFor(storageFile)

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

        return try {
            val array = JSONArray(raw)
            val result = ArrayList<SavedNote>(array.length())
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val id = item.optString("id", "").trim()
                val text = item.optString("text", "")
                val createdAtMillis = item.optLong("createdAtMillis", -1L)
                if (id.isEmpty() || createdAtMillis < 0L) continue
                result.add(
                    SavedNote(
                        id = id,
                        text = text,
                        createdAtMillis = createdAtMillis
                    )
                )
            }
            result
        } catch (_: JSONException) {
            emptyList()
        }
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
        try {
            Files.move(
                tmpFile.toPath(),
                storageFile.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(
                tmpFile.toPath(),
                storageFile.toPath(),
                StandardCopyOption.REPLACE_EXISTING
            )
        }
    }

    companion object {
        private val locks = ConcurrentHashMap<String, Any>()

        private fun lockFor(file: File): Any {
            val key = try {
                file.canonicalPath
            } catch (_: Exception) {
                file.absolutePath
            }
            return locks.computeIfAbsent(key) { Any() }
        }
    }
}
