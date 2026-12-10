package com.bal1st1k.geminiwidget.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.bal1st1k.geminiwidget.R
import com.bal1st1k.geminiwidget.config.AssistantStyle
import com.bal1st1k.geminiwidget.config.ThemeConfig
import com.bal1st1k.geminiwidget.config.optTrimmedString
import com.bal1st1k.geminiwidget.gemini.AssistantRunner
import java.util.concurrent.Executors

/**
 * Floating translucent Quick Ask dialog docked above the keyboard so users can send text
 * or voice commands from the home screen without opening [MainActivity].
 */
class QuickAskActivity : Activity() {

    private lateinit var assistantRunner: AssistantRunner
    private val pendingCalendarQueue = mutableListOf<org.json.JSONObject>()
    private var waitingCalendarCreation: org.json.JSONObject? = null
    private var activeDialog: AlertDialog? = null
    private var isBusy: Boolean = false
    private var keyboardFocusRunnable: Runnable? = null
    private val calendarExecutor = Executors.newSingleThreadExecutor()

    private lateinit var rootView: View
    private lateinit var cardView: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var closeButton: Button
    private lateinit var inputBar: LinearLayout
    private lateinit var prefixView: TextView
    private lateinit var commandInput: EditText
    private lateinit var micButton: Button
    private lateinit var sendButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_quick_ask)

        assistantRunner = AssistantRunner.getInstance(this)

        rootView = findViewById(R.id.quick_ask_root)
        rootView.applySystemAndImeInsets()

        cardView = findViewById(R.id.quick_ask_card)
        titleView = findViewById(R.id.txt_quick_title)
        closeButton = findViewById(R.id.btn_quick_close)
        inputBar = findViewById(R.id.layout_quick_input_bar)
        prefixView = findViewById(R.id.txt_quick_prefix)
        commandInput = findViewById(R.id.edit_quick_command)
        micButton = findViewById(R.id.btn_quick_mic)
        sendButton = findViewById(R.id.btn_quick_send)

        rootView.setOnClickListener { dismissOverlay() }
        closeButton.setOnClickListener { dismissOverlay() }
        micButton.setOnClickListener {
            if (isBusy) return@setOnClickListener
            VoiceInputHelper.launchSpeechRecognizer(this, getString(R.string.voice_prompt))
        }
        sendButton.setOnClickListener {
            submitAndClose(commandInput.text.toString())
        }
        commandInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE) {
                submitAndClose(commandInput.text.toString())
                true
            } else {
                false
            }
        }

        applyTheme()
        handleIntent(intent, allowVoiceLaunch = savedInstanceState == null)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyTheme()
        if (!isBusy) {
            setBusy(false)
            handleIntent(intent, allowVoiceLaunch = true)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == VoiceInputHelper.REQUEST_CODE_VOICE) {
            val recognized = VoiceInputHelper.extractRecognizedText(resultCode, data)
            if (recognized != null) {
                commandInput.setText(recognized)
                commandInput.setSelection(recognized.length)
                submitAndClose(recognized)
            } else {
                focusInputAndShowKeyboard()
            }
        }
    }

    private fun handleIntent(intent: Intent?, allowVoiceLaunch: Boolean) {
        if (isBusy) return
        val startVoice = intent?.getBooleanExtra(EXTRA_START_VOICE, false) == true
        if (startVoice && allowVoiceLaunch) {
            val launched = VoiceInputHelper.launchSpeechRecognizer(this, getString(R.string.voice_prompt))
            if (!launched) {
                focusInputAndShowKeyboard()
            }
        } else {
            focusInputAndShowKeyboard()
        }
    }

    private fun focusInputAndShowKeyboard() {
        commandInput.requestFocus()
        keyboardFocusRunnable?.let { commandInput.removeCallbacks(it) }
        val runnable = Runnable {
            if (isFinishing || isDestroyed) return@Runnable
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(commandInput, InputMethodManager.SHOW_IMPLICIT)
        }
        keyboardFocusRunnable = runnable
        commandInput.postDelayed(runnable, 80)
    }

    private fun setBusy(busy: Boolean) {
        isBusy = busy
        sendButton.isEnabled = !busy
        commandInput.isEnabled = !busy
        micButton.isEnabled = !busy
    }

    private fun submitAndClose(rawQuery: String) {
        if (isBusy) return
        val query = rawQuery.trim()
        if (query.isEmpty()) return

        setBusy(true)
        val pendingDeletions = mutableListOf<PendingNoteDeletion>()
        assistantRunner.runCommandAsync(
            query,
            onSuccess = { result ->
                if (isFinishing || isDestroyed) return@runCommandAsync
                pendingDeletions.clear()
                pendingDeletions.addAll(collectPendingNoteDeletions(result.toolCalls))

                pendingCalendarQueue.clear()
                pendingCalendarQueue.addAll(collectPendingCalendarCreations(result.toolCalls))

                fun showNextDeletion() {
                    if (isFinishing || isDestroyed) return
                    val deletion = pendingDeletions.firstOrNull()
                    if (deletion == null) {
                        showNextCalendarCreation()
                        return
                    }
                    pendingDeletions.removeAt(0)
                    activeDialog?.dismiss()
                    activeDialog = AlertDialog.Builder(this)
                        .setTitle("Удалить заметку?")
                        .setMessage(deletion.text)
                        .setNegativeButton("Отмена") { _, _ -> showNextDeletion() }
                        .setPositiveButton("Удалить") { _, _ ->
                            if (assistantRunner.noteRepository.delete(deletion.id)) {
                                Toast.makeText(this, "Заметка удалена", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(this, "Заметка уже удалена или не найдена", Toast.LENGTH_SHORT).show()
                            }
                            showNextDeletion()
                        }
                        .setOnCancelListener { showNextDeletion() }
                        .show()
                }

                showNextDeletion()
            },
            onError = { message ->
                if (!isFinishing && !isDestroyed) {
                    setBusy(false)
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                    dismissOverlay()
                }
            }
        )
    }

    private fun showNextCalendarCreation() {
        if (isFinishing || isDestroyed) return
        val calendarPayload = pendingCalendarQueue.firstOrNull()
        if (calendarPayload == null) {
            setBusy(false)
            dismissOverlay()
            return
        }
        pendingCalendarQueue.removeAt(0)
        val title = calendarPayload.optTrimmedString("title").orEmpty().ifBlank { "Новое событие" }
        val startIso = calendarPayload.optTrimmedString("start_iso").orEmpty()
        val message = if (startIso.isNotBlank()) "$title\n$startIso" else title
        activeDialog?.dismiss()
        activeDialog = AlertDialog.Builder(this)
            .setTitle("Создать событие в календаре?")
            .setMessage(message)
            .setNegativeButton("Отмена") { _, _ -> showNextCalendarCreation() }
            .setPositiveButton("Создать") { _, _ ->
                createConfirmedCalendarEvent(calendarPayload)
            }
            .setOnCancelListener { showNextCalendarCreation() }
            .show()
    }

    private fun dismissOverlay() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(commandInput.windowToken, 0)
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private fun applyTheme() {
        val theme = assistantRunner.appConfig.resolveActiveTheme(this)
        val tf = ThemeApplier.typefaceFor(theme.style)

        ThemeApplier.styleSurface(
            view = cardView,
            theme = theme,
            fillColor = theme.backgroundColor,
            cornerRadiusDp = when (theme.style) {
                AssistantStyle.CONSOLE -> 2f
                AssistantStyle.AI_WEB -> 20f
                AssistantStyle.MINIMAL -> 14f
                AssistantStyle.PAPER -> 8f
                AssistantStyle.AMBER_PHOSPHOR -> 0f
                AssistantStyle.BLUEPRINT -> 2f
                AssistantStyle.SAKURA -> 20f
                AssistantStyle.NOIR -> 0f
            },
            strokeWidthDp = when (theme.style) {
                AssistantStyle.MINIMAL -> 0.75f
                AssistantStyle.SAKURA -> 0f
                else -> theme.style.borderWidthDp.coerceAtLeast(1f)
            },
            strokeColor = theme.borderColor
        )

        titleView.text = when (theme.style) {
            AssistantStyle.CONSOLE -> "> AI_CLI // QUICK_ASK"
            AssistantStyle.AI_WEB -> "Ask AI"
            AssistantStyle.MINIMAL -> "Quick Ask"
            AssistantStyle.PAPER -> "Quick Entry"
            AssistantStyle.AMBER_PHOSPHOR -> "CRT://AI-ASSIST"
            AssistantStyle.BLUEPRINT -> "SPEC // INPUT"
            AssistantStyle.SAKURA -> "Ask AI"
            AssistantStyle.NOIR -> "QUICK ASK"
        }
        titleView.setTextColor(
            when (theme.style) {
                AssistantStyle.CONSOLE, AssistantStyle.BLUEPRINT -> theme.accentColor
                else -> theme.textColor
            }
        )
        titleView.setTypeface(tf, Typeface.BOLD)

        closeButton.text = when (theme.style) {
            AssistantStyle.CONSOLE, AssistantStyle.AMBER_PHOSPHOR, AssistantStyle.BLUEPRINT -> "[X]"
            else -> "✕"
        }
        ThemeApplier.styleTextOnlyButton(closeButton, theme, textColor = theme.secondaryTextColor)

        commandInput.setTextColor(theme.textColor)
        commandInput.setHintTextColor(theme.hintTextColor)
        commandInput.typeface = tf

        when (theme.style) {
            AssistantStyle.CONSOLE -> {
                val padH = ThemeApplier.dpToPx(this, 8f)
                val padV = ThemeApplier.dpToPx(this, 2f)
                inputBar.setPadding(padH, padV, padH, padV)
                ThemeApplier.styleSurface(
                    view = inputBar,
                    theme = theme,
                    fillColor = theme.surfaceColor,
                    cornerRadiusDp = 2f,
                    strokeWidthDp = 1f,
                    strokeColor = theme.borderColor
                )
                prefixView.visibility = View.VISIBLE
                prefixView.text = ">_"
                prefixView.setTextColor(theme.accentColor)
                prefixView.setTypeface(tf, Typeface.BOLD)
                commandInput.hint = "command..."
                micButton.text = "[MIC]"
                ThemeApplier.styleTextOnlyButton(micButton, theme, textColor = theme.secondaryTextColor)
                sendButton.text = "[RUN]"
                ThemeApplier.styleTextOnlyButton(sendButton, theme, textColor = theme.accentColor, bold = true)
            }

            AssistantStyle.AI_WEB -> {
                val padStart = ThemeApplier.dpToPx(this, 14f)
                val padEnd = ThemeApplier.dpToPx(this, 6f)
                val padV = ThemeApplier.dpToPx(this, 4f)
                inputBar.setPadding(padStart, padV, padEnd, padV)
                ThemeApplier.styleSurface(
                    view = inputBar,
                    theme = theme,
                    fillColor = theme.surfaceColor,
                    cornerRadiusDp = 22f,
                    strokeWidthDp = 1f,
                    strokeColor = theme.borderColor
                )
                prefixView.visibility = View.GONE
                commandInput.hint = "Message AI..."
                micButton.text = getString(R.string.btn_mic)
                ThemeApplier.styleTextOnlyButton(micButton, theme, textColor = theme.secondaryTextColor)
                sendButton.text = "↑"
                ThemeApplier.stylePrimaryButton(sendButton, theme, cornerRadiusDp = 18f)
            }

            AssistantStyle.MINIMAL -> {
                inputBar.setPadding(0, 0, 0, 0)
                inputBar.setBackgroundColor(Color.TRANSPARENT)
                prefixView.visibility = View.GONE
                commandInput.hint = "Ask anything..."
                micButton.text = getString(R.string.btn_mic)
                ThemeApplier.styleTextOnlyButton(micButton, theme, textColor = theme.secondaryTextColor)
                sendButton.text = getString(R.string.btn_send)
                ThemeApplier.styleTextOnlyButton(sendButton, theme, textColor = theme.accentColor, bold = true)
            }

            AssistantStyle.PAPER -> {
                val padStart = ThemeApplier.dpToPx(this, 10f)
                val padEnd = ThemeApplier.dpToPx(this, 6f)
                val padV = ThemeApplier.dpToPx(this, 4f)
                inputBar.setPadding(padStart, padV, padEnd, padV)
                ThemeApplier.styleSurface(
                    view = inputBar,
                    theme = theme,
                    fillColor = theme.surfaceColor,
                    cornerRadiusDp = 8f,
                    strokeWidthDp = 1f,
                    strokeColor = theme.borderColor
                )
                prefixView.visibility = View.GONE
                commandInput.hint = "Write a command or note..."
                micButton.text = getString(R.string.btn_mic)
                ThemeApplier.styleTextOnlyButton(micButton, theme, textColor = theme.secondaryTextColor)
                sendButton.text = getString(R.string.btn_send)
                ThemeApplier.stylePrimaryButton(sendButton, theme, cornerRadiusDp = 6f)
            }

            AssistantStyle.AMBER_PHOSPHOR -> {
                val padH = ThemeApplier.dpToPx(this, 8f)
                val padV = ThemeApplier.dpToPx(this, 3f)
                inputBar.setPadding(padH, padV, padH, padV)
                ThemeApplier.styleSurface(
                    view = inputBar,
                    theme = theme,
                    fillColor = theme.surfaceColor,
                    cornerRadiusDp = 0f,
                    strokeWidthDp = 2f,
                    strokeColor = theme.borderColor
                )
                prefixView.visibility = View.VISIBLE
                prefixView.text = ">"
                prefixView.setTextColor(theme.accentColor)
                prefixView.setTypeface(tf, Typeface.BOLD)
                commandInput.hint = "CRT INPUT..."
                micButton.text = "[MIC]"
                ThemeApplier.styleTextOnlyButton(micButton, theme, textColor = theme.secondaryTextColor)
                sendButton.text = "[RUN]"
                ThemeApplier.styleTextOnlyButton(sendButton, theme, textColor = theme.textColor, bold = true)
            }

            AssistantStyle.BLUEPRINT -> {
                val padStart = ThemeApplier.dpToPx(this, 10f)
                val padEnd = ThemeApplier.dpToPx(this, 6f)
                val padV = ThemeApplier.dpToPx(this, 3f)
                inputBar.setPadding(padStart, padV, padEnd, padV)
                ThemeApplier.styleSurface(
                    view = inputBar,
                    theme = theme,
                    fillColor = theme.surfaceColor,
                    cornerRadiusDp = 2f,
                    strokeWidthDp = 1f,
                    strokeColor = theme.borderColor
                )
                prefixView.visibility = View.VISIBLE
                prefixView.text = "FIG.01"
                prefixView.setTextColor(theme.accentColor)
                prefixView.setTypeface(tf, Typeface.BOLD)
                commandInput.hint = "INPUT..."
                micButton.text = "[MIC]"
                ThemeApplier.styleTextOnlyButton(micButton, theme, textColor = theme.secondaryTextColor)
                sendButton.text = "[EXEC]"
                ThemeApplier.stylePrimaryButton(sendButton, theme, cornerRadiusDp = 2f)
            }

            AssistantStyle.SAKURA -> {
                val padStart = ThemeApplier.dpToPx(this, 16f)
                val padEnd = ThemeApplier.dpToPx(this, 6f)
                val padV = ThemeApplier.dpToPx(this, 5f)
                inputBar.setPadding(padStart, padV, padEnd, padV)
                ThemeApplier.styleSurface(
                    view = inputBar,
                    theme = theme,
                    fillColor = theme.surfaceColor,
                    cornerRadiusDp = 24f,
                    strokeWidthDp = 0f
                )
                prefixView.visibility = View.GONE
                commandInput.hint = "Message AI..."
                micButton.text = getString(R.string.btn_mic)
                ThemeApplier.styleTextOnlyButton(micButton, theme, textColor = theme.secondaryTextColor)
                sendButton.text = "↑"
                ThemeApplier.stylePrimaryButton(sendButton, theme, cornerRadiusDp = 20f)
            }

            AssistantStyle.NOIR -> {
                val padStart = ThemeApplier.dpToPx(this, 10f)
                val padEnd = ThemeApplier.dpToPx(this, 6f)
                val padV = ThemeApplier.dpToPx(this, 3f)
                inputBar.setPadding(padStart, padV, padEnd, padV)
                ThemeApplier.styleSurface(
                    view = inputBar,
                    theme = theme,
                    fillColor = theme.surfaceColor,
                    cornerRadiusDp = 0f,
                    strokeWidthDp = 1f,
                    strokeColor = theme.borderColor
                )
                prefixView.visibility = View.GONE
                commandInput.hint = "Enter prompt..."
                micButton.text = "MIC"
                ThemeApplier.styleTextOnlyButton(micButton, theme, textColor = theme.secondaryTextColor)
                sendButton.text = "→"
                ThemeApplier.stylePrimaryButton(sendButton, theme, cornerRadiusDp = 0f)
            }
        }
    }

    private fun createConfirmedCalendarEvent(calendarPayload: org.json.JSONObject) {
        val arguments = org.json.JSONObject(calendarPayload.toString())
        arguments.put("confirmed", true)
        calendarExecutor.execute {
            val execution = assistantRunner.toolRegistry.execute(
                com.bal1st1k.geminiwidget.tools.CreateCalendarEventTool.NAME,
                arguments
            )
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (execution.ok) {
                    waitingCalendarCreation = null
                    Toast.makeText(this, "Событие создано в календаре", Toast.LENGTH_SHORT).show()
                    showNextCalendarCreation()
                } else if (execution.payload.optBoolean("permission_required", false)) {
                    val missing = arrayOf(
                        android.Manifest.permission.READ_CALENDAR,
                        android.Manifest.permission.WRITE_CALENDAR
                    ).filter {
                        checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED
                    }
                    if (missing.isNotEmpty()) {
                        waitingCalendarCreation = calendarPayload
                        requestPermissions(missing.toTypedArray(), REQUEST_CALENDAR_PERMISSIONS)
                    } else {
                        waitingCalendarCreation = null
                        showNextCalendarCreation()
                    }
                } else {
                    waitingCalendarCreation = null
                    val error = execution.payload.optTrimmedString("error") ?: execution.displaySummary
                    Toast.makeText(this, error, Toast.LENGTH_LONG).show()
                    showNextCalendarCreation()
                }
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CALENDAR_PERMISSIONS) {
            val granted = grantResults.isNotEmpty() && grantResults.all {
                it == android.content.pm.PackageManager.PERMISSION_GRANTED
            }
            val payload = waitingCalendarCreation
            waitingCalendarCreation = null
            if (granted && payload != null) {
                createConfirmedCalendarEvent(payload)
            } else {
                if (payload != null) {
                    Toast.makeText(this, "Разрешение на календарь не выдано", Toast.LENGTH_LONG).show()
                }
                showNextCalendarCreation()
            }
        }
    }

    override fun onDestroy() {
        keyboardFocusRunnable?.let { commandInput.removeCallbacks(it) }
        activeDialog?.dismiss()
        activeDialog = null
        calendarExecutor.shutdownNow()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_START_VOICE = "com.bal1st1k.geminiwidget.EXTRA_START_VOICE"
        private const val REQUEST_CALENDAR_PERMISSIONS = 1001
    }
}
