package com.bal1st1k.geminiwidget.ui

import android.app.AlertDialog
import android.content.Context
import com.bal1st1k.geminiwidget.config.optTrimmedString
import org.json.JSONObject

internal object ToolConfirmationDialog {
    fun create(
        context: Context,
        confirmation: ToolConfirmation,
        onCancel: () -> Unit,
        onDeleteNote: (id: String) -> Unit,
        onCreateCalendarEvent: (payload: JSONObject) -> Unit
    ): AlertDialog = when (confirmation) {
        is ToolConfirmation.DeleteNote -> AlertDialog.Builder(context)
            .setTitle("Удалить заметку?")
            .setMessage(confirmation.text)
            .setNegativeButton("Отмена") { _, _ -> onCancel() }
            .setPositiveButton("Удалить") { _, _ -> onDeleteNote(confirmation.id) }
            .setOnCancelListener { onCancel() }
            .create()

        is ToolConfirmation.CreateCalendarEvent -> {
            val payload = confirmation.payload
            val title = payload.optTrimmedString("title").orEmpty().ifBlank { "Новое событие" }
            val startIso = payload.optTrimmedString("start_iso").orEmpty()
            val message = if (startIso.isNotBlank()) "$title\n$startIso" else title
            AlertDialog.Builder(context)
                .setTitle("Создать событие в календаре?")
                .setMessage(message)
                .setNegativeButton("Отмена") { _, _ -> onCancel() }
                .setPositiveButton("Создать") { _, _ -> onCreateCalendarEvent(payload) }
                .setOnCancelListener { onCancel() }
                .create()
        }
    }
}
