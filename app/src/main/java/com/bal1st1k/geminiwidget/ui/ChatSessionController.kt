package com.bal1st1k.geminiwidget.ui

import com.bal1st1k.geminiwidget.gemini.AssistantRunner
import com.bal1st1k.geminiwidget.gemini.AssistantTurnResult
import com.bal1st1k.geminiwidget.gemini.ToolCallLog

internal sealed class ChatEntry {
    data class User(val text: String) : ChatEntry()
    data class Assistant(val text: String, val toolCalls: List<ToolCallLog>) : ChatEntry()
    data class Error(val text: String) : ChatEntry()
}

internal class ChatSessionController(
    private val assistantRunner: AssistantRunner,
    private val onStateChanged: () -> Unit,
    private val onAssistantSuccess: (AssistantTurnResult) -> Unit
) {
    private val mutableEntries = mutableListOf<ChatEntry>()

    val entries: List<ChatEntry>
        get() = mutableEntries.toList()

    var isBusy: Boolean = false
        private set

    var hasLastError: Boolean = false
        private set

    var lastErrorMessage: String = ""
        private set

    fun submit(command: String, missingKeyMessage: String?): Boolean {
        if (isBusy || command.isBlank()) return false

        mutableEntries.add(ChatEntry.User(command))
        if (missingKeyMessage != null) {
            hasLastError = true
            lastErrorMessage = missingKeyMessage
            mutableEntries.add(ChatEntry.Error(missingKeyMessage))
            onStateChanged()
            return true
        }

        hasLastError = false
        lastErrorMessage = ""
        isBusy = true
        onStateChanged()
        assistantRunner.runCommandAsync(
            command = command,
            onSuccess = { result ->
                mutableEntries.add(ChatEntry.Assistant(result.replyText, result.toolCalls))
                isBusy = false
                hasLastError = false
                lastErrorMessage = ""
                onStateChanged()
                onAssistantSuccess(result)
            },
            onError = { message ->
                mutableEntries.add(ChatEntry.Error(message))
                isBusy = false
                hasLastError = true
                lastErrorMessage = message
                onStateChanged()
            }
        )
        return true
    }
}