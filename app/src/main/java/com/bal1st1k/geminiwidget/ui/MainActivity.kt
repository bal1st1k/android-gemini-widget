package com.bal1st1k.geminiwidget.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.bal1st1k.geminiwidget.R
import com.bal1st1k.geminiwidget.config.AppConfig
import com.bal1st1k.geminiwidget.gemini.AssistantPrompt
import com.bal1st1k.geminiwidget.gemini.AssistantTurnResult
import com.bal1st1k.geminiwidget.gemini.GeminiInteractionsClient
import com.bal1st1k.geminiwidget.notes.LocalNoteRepository
import com.bal1st1k.geminiwidget.notes.NoteRepository
import com.bal1st1k.geminiwidget.security.SecureKeyStore
import com.bal1st1k.geminiwidget.tools.SaveNoteTool
import com.bal1st1k.geminiwidget.tools.ToolRegistry
import com.bal1st1k.geminiwidget.tools.WakeLaptopTool
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Minimalist command entry and response screen for Gemini Widget.
 */
class MainActivity : Activity() {

    private lateinit var appConfig: AppConfig
    private lateinit var secureKeyStore: SecureKeyStore
    private lateinit var noteRepository: NoteRepository
    private lateinit var toolRegistry: ToolRegistry
    private val geminiClient = GeminiInteractionsClient()

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var statusView: TextView
    private lateinit var outputView: TextView
    private lateinit var scrollOutput: ScrollView
    private lateinit var commandInput: EditText
    private lateinit var sendButton: Button

    private val transcriptBuilder = StringBuilder()
    private var isBusy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        findViewById<View>(R.id.root_main).applySystemAndImeInsets()

        appConfig = AppConfig(this)
        secureKeyStore = SecureKeyStore(this)
        noteRepository = LocalNoteRepository(File(filesDir, "notes.json"))
        toolRegistry = ToolRegistry(
            listOf(
                WakeLaptopTool(
                    macProvider = { appConfig.laptopMac },
                    broadcastIpProvider = { appConfig.wolBroadcastIp },
                    portProvider = { appConfig.wolPort },
                    isWifiConnected = ::isWifiConnected
                ),
                SaveNoteTool(noteRepository)
            )
        )

        statusView = findViewById(R.id.txt_status)
        outputView = findViewById(R.id.txt_output)
        scrollOutput = findViewById(R.id.scroll_output)
        commandInput = findViewById(R.id.edit_command)
        sendButton = findViewById(R.id.btn_send)

        findViewById<Button>(R.id.btn_notes).setOnClickListener { showNotesDialog() }
        findViewById<Button>(R.id.btn_settings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<Button>(R.id.btn_mic).setOnClickListener {
            Toast.makeText(this, R.string.voice_stage_two, Toast.LENGTH_SHORT).show()
        }

        sendButton.setOnClickListener { submitCommand() }
        commandInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE) {
                submitCommand()
                true
            } else {
                false
            }
        }

        renderInitialMessage()
        handleWidgetFocusIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetFocusIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        if (!isBusy) {
            statusView.text = if (secureKeyStore.hasApiKey()) {
                getString(R.string.status_ready)
            } else {
                getString(R.string.status_no_key)
            }
        }
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }

    private fun renderInitialMessage() {
        transcriptBuilder.clear()
        transcriptBuilder.append(getString(R.string.welcome_text))
        if (!secureKeyStore.hasApiKey()) {
            transcriptBuilder.append("\n\n").append(getString(R.string.missing_key_hint))
        }
        outputView.text = transcriptBuilder.toString()
    }

    private fun handleWidgetFocusIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_FOCUS_INPUT, false) == true) {
            commandInput.requestFocus()
            commandInput.postDelayed({
                val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showSoftInput(commandInput, InputMethodManager.SHOW_IMPLICIT)
            }, 120)
        }
    }

    private fun submitCommand() {
        if (isBusy) return
        val command = commandInput.text.toString().trim()
        if (command.isEmpty()) return

        val apiKey = secureKeyStore.getApiKey()
        if (apiKey.isNullOrBlank()) {
            appendTranscript("> $command\n[error] Save your Gemini API key in Settings first.")
            return
        }

        commandInput.setText("")
        setBusy(true)
        appendTranscript("> $command")

        val model = appConfig.model
        executor.execute {
            try {
                val result = geminiClient.sendCommand(
                    apiKey = apiKey,
                    model = model,
                    userText = command,
                    systemInstruction = AssistantPrompt.SYSTEM_INSTRUCTION,
                    toolRegistry = toolRegistry
                )
                mainHandler.post {
                    onAssistantSuccess(result)
                }
            } catch (e: Exception) {
                val msg = e.message ?: e::class.java.simpleName
                mainHandler.post {
                    onAssistantError(msg)
                }
            }
        }
    }

    private fun onAssistantSuccess(result: AssistantTurnResult) {
        val block = StringBuilder()
        for (call in result.toolCalls) {
            val tag = if (call.ok) "ok" else "err"
            block.append("[${call.name}: $tag] ${call.summary}\n")
        }
        block.append(result.replyText)
        appendTranscript(block.toString())
        setBusy(false)
    }

    private fun onAssistantError(message: String) {
        appendTranscript("[error] $message")
        setBusy(false)
    }

    private fun setBusy(busy: Boolean) {
        isBusy = busy
        sendButton.isEnabled = !busy
        commandInput.isEnabled = !busy
        statusView.text = if (busy) {
            getString(R.string.status_thinking)
        } else if (secureKeyStore.hasApiKey()) {
            getString(R.string.status_ready)
        } else {
            getString(R.string.status_no_key)
        }
    }

    private fun appendTranscript(entry: String) {
        if (transcriptBuilder.isNotEmpty()) {
            transcriptBuilder.append("\n\n")
        }
        transcriptBuilder.append(entry)
        outputView.text = transcriptBuilder.toString()
        scrollOutput.post { scrollOutput.fullScroll(View.FOCUS_DOWN) }
    }

    private fun showNotesDialog() {
        val notes = noteRepository.list()
        val message = if (notes.isEmpty()) {
            "No notes yet."
        } else {
            val formatter = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
            notes.joinToString("\n\n") { note ->
                "${formatter.format(Date(note.createdAtMillis))} — ${note.text}"
            }
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.btn_notes)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun isWifiConnected(): Boolean {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    companion object {
        const val EXTRA_FOCUS_INPUT = "com.bal1st1k.geminiwidget.EXTRA_FOCUS_INPUT"
    }
}
