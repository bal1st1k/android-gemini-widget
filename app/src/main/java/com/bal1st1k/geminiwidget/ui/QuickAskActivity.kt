package com.bal1st1k.geminiwidget.ui

import android.app.Activity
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
import com.bal1st1k.geminiwidget.R
import com.bal1st1k.geminiwidget.config.AssistantStyle
import com.bal1st1k.geminiwidget.config.ThemeConfig
import com.bal1st1k.geminiwidget.gemini.AssistantRunner

/**
 * Floating translucent Quick Ask dialog docked above the keyboard so users can send text
 * or voice commands from the home screen without opening [MainActivity].
 */
class QuickAskActivity : Activity() {

    private lateinit var assistantRunner: AssistantRunner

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
        handleIntent(intent, allowVoiceLaunch = true)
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
        commandInput.postDelayed({
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(commandInput, InputMethodManager.SHOW_IMPLICIT)
        }, 80)
    }

    private fun submitAndClose(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isEmpty()) return
        assistantRunner.runQuickAskInBackground(query)
        dismissOverlay()
    }

    private fun dismissOverlay() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(commandInput.windowToken, 0)
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private fun applyTheme() {
        val theme = assistantRunner.appConfig.themeConfig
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
            },
            strokeWidthDp = if (theme.style == AssistantStyle.MINIMAL) 0.75f else 1f,
            strokeColor = theme.borderColor
        )

        titleView.text = when (theme.style) {
            AssistantStyle.CONSOLE -> "> GEMINI_CLI // QUICK_ASK"
            AssistantStyle.AI_WEB -> "Ask Gemini"
            AssistantStyle.MINIMAL -> "Quick Ask"
            AssistantStyle.PAPER -> "Quick Entry"
        }
        titleView.setTextColor(if (theme.style == AssistantStyle.CONSOLE) theme.accentColor else theme.textColor)
        titleView.setTypeface(tf, Typeface.BOLD)

        closeButton.text = if (theme.style == AssistantStyle.CONSOLE) "[X]" else "✕"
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
                commandInput.hint = "Message Gemini..."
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
        }
    }

    companion object {
        const val EXTRA_START_VOICE = "com.bal1st1k.geminiwidget.EXTRA_START_VOICE"
    }
}
