package com.bal1st1k.geminiwidget.notes

/**
 * Represents a persisted assistant note.
 */
data class SavedNote(
    val id: String,
    val text: String,
    val createdAtMillis: Long
)

/**
 * Storage abstraction so local persistence can later be swapped to a remote backend (e.g. Telegram bot).
 */
interface NoteRepository {
    fun save(text: String): SavedNote
    fun list(): List<SavedNote>
    fun update(id: String, text: String): Boolean
    fun delete(id: String): Boolean
}
