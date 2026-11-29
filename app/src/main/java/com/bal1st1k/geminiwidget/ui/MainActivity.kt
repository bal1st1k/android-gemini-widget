package com.bal1st1k.geminiwidget.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.bal1st1k.geminiwidget.R
import com.bal1st1k.geminiwidget.calendar.AndroidCalendarClient
import com.bal1st1k.geminiwidget.config.AppConfig
import com.bal1st1k.geminiwidget.config.AssistantStyle
import com.bal1st1k.geminiwidget.config.ThemeConfig
import com.bal1st1k.geminiwidget.gemini.AssistantPrompt
import com.bal1st1k.geminiwidget.gemini.AssistantTurnResult
import com.bal1st1k.geminiwidget.gemini.GeminiInteractionsClient
import com.bal1st1k.geminiwidget.gemini.ToolCallLog
import com.bal1st1k.geminiwidget.gemini.UrlConnectionHttpTransport
import com.bal1st1k.geminiwidget.notes.LocalNoteRepository
import com.bal1st1k.geminiwidget.notes.NoteRepository
import com.bal1st1k.geminiwidget.security.SecureKeyStore
import com.bal1st1k.geminiwidget.tools.CreateCalendarEventTool
import com.bal1st1k.geminiwidget.tools.GetCalendarEventsTool
import com.bal1st1k.geminiwidget.tools.GetWeatherTool
import com.bal1st1k.geminiwidget.tools.SaveNoteTool
import com.bal1st1k.geminiwidget.tools.ToolRegistry
import com.bal1st1k.geminiwidget.tools.WakeLaptopTool
import com.bal1st1k.geminiwidget.weather.OpenMeteoClient
import com.bal1st1k.geminiwidget.widget.AssistantWidgetProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Minimalist command entry, themed chat/notes workspace, and response screen for Gemini Widget.
 */
class MainActivity : Activity() {

    private enum class ActiveTab { CHAT, NOTES }

    private sealed class ChatEntry {
        data class Welcome(val text: String) : ChatEntry()
        data class User(val text: String) : ChatEntry()
        data class Assistant(val text: String, val toolCalls: List<ToolCallLog>) : ChatEntry()
        data class Error(val text: String) : ChatEntry()
    }

    private lateinit var appConfig: AppConfig
    private lateinit var secureKeyStore: SecureKeyStore
    private lateinit var noteRepository: NoteRepository
    private lateinit var toolRegistry: ToolRegistry
    private val httpTransport = UrlConnectionHttpTransport()
    private val geminiClient = GeminiInteractionsClient(httpTransport)

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var rootView: View
    private lateinit var titleView: TextView
    private lateinit var statusView: TextView
    private lateinit var outputView: TextView
    private lateinit var scrollOutput: ScrollView
    private lateinit var messagesLayout: LinearLayout
    private lateinit var scrollNotes: ScrollView
    private lateinit var notesLayout: LinearLayout
    private lateinit var commandInput: EditText
    private lateinit var chatTabButton: Button
    private lateinit var notesTabButton: Button
    private lateinit var settingsButton: Button
    private lateinit var micButton: Button
    private lateinit var sendButton: Button

    private val chatEntries = mutableListOf<ChatEntry>()
    private var activeTab: ActiveTab = ActiveTab.CHAT
    private var appliedTheme: ThemeConfig? = null
    private var isBusy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        rootView = findViewById(R.id.root_main)
        rootView.applySystemAndImeInsets()

        appConfig = AppConfig(this)
        secureKeyStore = SecureKeyStore(this)
        noteRepository = LocalNoteRepository(File(filesDir, "notes.json"))
        val weatherClient = OpenMeteoClient(httpTransport)
        val calendarClient = AndroidCalendarClient(this)
        toolRegistry = ToolRegistry(
            listOf(
                WakeLaptopTool(
                    macProvider = { appConfig.laptopMac },
                    broadcastIpProvider = { appConfig.wolBroadcastIp },
                    portProvider = { appConfig.wolPort },
                    isWifiConnected = ::isWifiConnected
                ),
                SaveNoteTool(noteRepository),
                GetWeatherTool(
                    weatherClient = weatherClient,
                    defaultCityProvider = { appConfig.defaultCity }
                ),
                CreateCalendarEventTool(calendarClient),
                GetCalendarEventsTool(calendarClient)
            )
        )

        titleView = findViewById(R.id.txt_app_title)
        statusView = findViewById(R.id.txt_status)
        outputView = findViewById(R.id.txt_output)
        scrollOutput = findViewById(R.id.scroll_output)
        messagesLayout = findViewById(R.id.layout_messages)
        scrollNotes = findViewById(R.id.scroll_notes)
        notesLayout = findViewById(R.id.layout_notes)
        commandInput = findViewById(R.id.edit_command)
        chatTabButton = findViewById(R.id.btn_chat)
        notesTabButton = findViewById(R.id.btn_notes)
        settingsButton = findViewById(R.id.btn_settings)
        micButton = findViewById(R.id.btn_mic)
        sendButton = findViewById(R.id.btn_send)

        chatTabButton.setOnClickListener { switchTab(ActiveTab.CHAT) }
        notesTabButton.setOnClickListener { switchTab(ActiveTab.NOTES) }
        settingsButton.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        micButton.setOnClickListener {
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
        applyCurrentTheme(force = true)
        handleLaunchIntent(intent)
        requestCalendarPermissionsIfNeeded()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        val currentTheme = appConfig.themeConfig
        if (appliedTheme != currentTheme) {
            applyCurrentTheme(force = true)
        }
        if (!isBusy) {
            updateStatusText()
        }
        if (activeTab == ActiveTab.NOTES) {
            renderNotesTab()
        }
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }

    private fun applyCurrentTheme(force: Boolean = false) {
        val theme = appConfig.themeConfig
        if (!force && appliedTheme == theme) return
        appliedTheme = theme

        ThemeApplier.applySystemBars(this, theme)
        rootView.setBackgroundColor(theme.backgroundColor)

        ThemeApplier.styleText(titleView, theme, secondary = false, bold = true)
        ThemeApplier.styleText(statusView, theme, secondary = true)

        ThemeApplier.styleGhostButton(settingsButton, theme)
        ThemeApplier.styleGhostButton(micButton, theme, mutedText = true)
        ThemeApplier.stylePrimaryButton(sendButton, theme)
        ThemeApplier.styleInput(commandInput, theme)

        updateTabStyles(theme)
        styleOutputContainer(scrollOutput, theme)
        styleOutputContainer(scrollNotes, theme)

        updateStatusText()
        renderChatEntries()
        renderNotesTab()
    }

    private fun styleOutputContainer(scrollView: ScrollView, theme: ThemeConfig) {
        if (theme.style == AssistantStyle.MINIMAL) {
            scrollView.setBackgroundColor(Color.TRANSPARENT)
        } else {
            ThemeApplier.styleSurface(
                view = scrollView,
                theme = theme,
                fillColor = theme.surfaceColor,
                cornerRadiusDp = theme.style.cornerRadiusDp,
                strokeWidthDp = theme.style.borderWidthDp
            )
        }
    }

    private fun updateTabStyles(theme: ThemeConfig) {
        ThemeApplier.styleTabButton(chatTabButton, activeTab == ActiveTab.CHAT, theme)
        ThemeApplier.styleTabButton(notesTabButton, activeTab == ActiveTab.NOTES, theme)
    }

    private fun switchTab(tab: ActiveTab) {
        activeTab = tab
        val theme = appConfig.themeConfig
        updateTabStyles(theme)
        if (tab == ActiveTab.CHAT) {
            scrollOutput.visibility = View.VISIBLE
            scrollNotes.visibility = View.GONE
        } else {
            scrollOutput.visibility = View.GONE
            scrollNotes.visibility = View.VISIBLE
            renderNotesTab()
        }
    }

    private fun renderInitialMessage() {
        chatEntries.clear()
        val welcome = buildString {
            append(getString(R.string.welcome_text))
            if (!secureKeyStore.hasApiKey()) {
                append("\n\n").append(getString(R.string.missing_key_hint))
            }
        }
        chatEntries.add(ChatEntry.Welcome(welcome))
        outputView.text = welcome
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        when {
            intent.getBooleanExtra(EXTRA_OPEN_NOTES, false) -> {
                switchTab(ActiveTab.NOTES)
            }
            intent.getBooleanExtra(EXTRA_MIC_ACTION, false) -> {
                switchTab(ActiveTab.CHAT)
                Toast.makeText(this, R.string.voice_stage_two, Toast.LENGTH_SHORT).show()
            }
            intent.getBooleanExtra(EXTRA_FOCUS_INPUT, false) -> {
                switchTab(ActiveTab.CHAT)
                commandInput.requestFocus()
                commandInput.postDelayed({
                    val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.showSoftInput(commandInput, InputMethodManager.SHOW_IMPLICIT)
                }, 120)
            }
        }
    }

    private fun submitCommand() {
        if (isBusy) return
        val command = commandInput.text.toString().trim()
        if (command.isEmpty()) return

        if (activeTab != ActiveTab.CHAT) {
            switchTab(ActiveTab.CHAT)
        }

        val apiKey = secureKeyStore.getApiKey()
        if (apiKey.isNullOrBlank()) {
            chatEntries.add(ChatEntry.User(command))
            chatEntries.add(ChatEntry.Error("Save your Gemini API key in Settings first."))
            renderChatEntries()
            return
        }

        commandInput.setText("")
        setBusy(true)
        chatEntries.add(ChatEntry.User(command))
        renderChatEntries()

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
        var needsCalendarPermission = false
        for (call in result.toolCalls) {
            if (!call.ok && (call.name == CreateCalendarEventTool.NAME || call.name == GetCalendarEventsTool.NAME)) {
                needsCalendarPermission = true
            }
        }
        chatEntries.add(ChatEntry.Assistant(result.replyText, result.toolCalls))
        renderChatEntries()

        appConfig.lastAssistantPreview = result.replyText
        AssistantWidgetProvider.updateAllWidgets(this)

        setBusy(false)
        if (needsCalendarPermission) {
            requestCalendarPermissionsIfNeeded()
        }
    }

    private fun onAssistantError(message: String) {
        chatEntries.add(ChatEntry.Error(message))
        renderChatEntries()
        setBusy(false)
    }

    private fun setBusy(busy: Boolean) {
        isBusy = busy
        sendButton.isEnabled = !busy
        commandInput.isEnabled = !busy
        updateStatusText()
    }

    private fun updateStatusText() {
        val theme = appConfig.themeConfig
        val raw = when {
            isBusy -> getString(R.string.status_thinking)
            secureKeyStore.hasApiKey() -> getString(R.string.status_ready)
            else -> getString(R.string.status_no_key)
        }
        statusView.text = if (theme.style == AssistantStyle.CONSOLE) {
            "[${raw.uppercase(Locale.US)}] · ${theme.style.name}"
        } else {
            raw
        }
    }

    private fun renderChatEntries() {
        val theme = appConfig.themeConfig
        messagesLayout.removeAllViews()

        for (entry in chatEntries) {
            val view = when (entry) {
                is ChatEntry.Welcome -> buildWelcomeView(entry.text, theme)
                is ChatEntry.User -> buildUserView(entry.text, theme)
                is ChatEntry.Assistant -> buildAssistantView(entry, theme)
                is ChatEntry.Error -> buildErrorView(entry.text, theme)
            }
            messagesLayout.addView(view)
        }

        scrollOutput.post { scrollOutput.fullScroll(View.FOCUS_DOWN) }
    }

    private fun buildWelcomeView(text: String, theme: ThemeConfig): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
            val pad = ThemeApplier.dpToPx(context, if (theme.style == AssistantStyle.MINIMAL) 4f else 12f)
            setPadding(pad, pad, pad, pad)
        }
        if (theme.style != AssistantStyle.MINIMAL && theme.style != AssistantStyle.CONSOLE) {
            ThemeApplier.styleSurface(
                view = card,
                theme = theme,
                fillColor = ThemeConfig.blendColors(theme.surfaceColor, theme.backgroundColor, 0.35f)
            )
        }
        val tv = TextView(this).apply {
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setLineSpacing(ThemeApplier.dpToPx(context, 4f).toFloat(), 1f)
            setTextIsSelectable(true)
            ThemeApplier.styleText(this, theme, secondary = true)
        }
        card.addView(tv)
        return card
    }

    private fun buildUserView(text: String, theme: ThemeConfig): View {
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
            gravity = if (theme.style == AssistantStyle.AI_WEB) Gravity.END else Gravity.START
        }

        when (theme.style) {
            AssistantStyle.CONSOLE -> {
                val tv = TextView(this).apply {
                    this.text = "> $text"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    setTextColor(theme.accentColor)
                    setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                    setTextIsSelectable(true)
                }
                wrapper.addView(tv)
            }

            AssistantStyle.AI_WEB -> {
                val bubble = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    val padH = ThemeApplier.dpToPx(context, 14f)
                    val padV = ThemeApplier.dpToPx(context, 10f)
                    setPadding(padH, padV, padH, padV)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                }
                ThemeApplier.styleSurface(
                    view = bubble,
                    theme = theme,
                    fillColor = theme.userBubbleColor,
                    cornerRadiusDp = 16f,
                    strokeWidthDp = 1f
                )
                val tv = TextView(this).apply {
                    this.text = text
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    setTextIsSelectable(true)
                    ThemeApplier.styleText(this, theme)
                }
                bubble.addView(tv)
                wrapper.addView(bubble)
            }

            AssistantStyle.MINIMAL -> {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    val padV = ThemeApplier.dpToPx(context, 4f)
                    setPadding(0, padV, 0, padV)
                }
                val bar = View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ThemeApplier.dpToPx(context, 3f),
                        LinearLayout.LayoutParams.MATCH_PARENT
                    ).apply {
                        marginEnd = ThemeApplier.dpToPx(context, 10f)
                    }
                    setBackgroundColor(theme.accentColor)
                }
                val tv = TextView(this).apply {
                    this.text = text
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    setTextIsSelectable(true)
                    ThemeApplier.styleText(this, theme, bold = true)
                }
                row.addView(bar)
                row.addView(tv)
                wrapper.addView(row)
            }

            AssistantStyle.PAPER -> {
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    val pad = ThemeApplier.dpToPx(context, 12f)
                    setPadding(pad, pad, pad, pad)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                }
                ThemeApplier.styleSurface(
                    view = card,
                    theme = theme,
                    fillColor = ThemeConfig.blendColors(theme.surfaceColor, theme.accentColor, 0.08f)
                )
                val label = TextView(this).apply {
                    this.text = "You"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    ThemeApplier.styleText(this, theme, secondary = true, bold = true)
                }
                val tv = TextView(this).apply {
                    this.text = text
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    setTextIsSelectable(true)
                    ThemeApplier.styleText(this, theme)
                }
                card.addView(label)
                card.addView(tv)
                wrapper.addView(card)
            }
        }
        return wrapper
    }

    private fun buildAssistantView(entry: ChatEntry.Assistant, theme: ThemeConfig): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
        }

        val visibleCalls = if (theme.style == AssistantStyle.MINIMAL) {
            entry.toolCalls.filter { !it.ok }
        } else {
            entry.toolCalls
        }

        when (theme.style) {
            AssistantStyle.CONSOLE -> {
                val pad = ThemeApplier.dpToPx(this, 10f)
                card.setPadding(pad, pad, pad, pad)
                ThemeApplier.styleSurface(
                    view = card,
                    theme = theme,
                    fillColor = ThemeConfig.blendColors(theme.backgroundColor, theme.surfaceColor, 0.7f),
                    cornerRadiusDp = 2f,
                    strokeWidthDp = 1f
                )
                for (call in visibleCalls) {
                    val tag = if (call.ok) "OK" else "ERR"
                    val badge = TextView(this).apply {
                        text = "[${call.name}: $tag] ${call.summary}"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        setTextColor(if (call.ok) theme.accentColor else theme.errorColor)
                        typeface = Typeface.MONOSPACE
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 4f))
                    }
                    card.addView(badge)
                }
            }

            AssistantStyle.AI_WEB -> {
                val pad = ThemeApplier.dpToPx(this, 14f)
                card.setPadding(pad, pad, pad, pad)
                ThemeApplier.styleSurface(
                    view = card,
                    theme = theme,
                    fillColor = theme.surfaceColor,
                    cornerRadiusDp = 16f,
                    strokeWidthDp = 1f
                )
                for (call in visibleCalls) {
                    card.addView(buildToolPill(call, theme))
                }
            }

            AssistantStyle.MINIMAL -> {
                val padV = ThemeApplier.dpToPx(this, 6f)
                card.setPadding(0, padV, 0, padV)
                for (call in visibleCalls) {
                    card.addView(buildToolPill(call, theme))
                }
            }

            AssistantStyle.PAPER -> {
                val pad = ThemeApplier.dpToPx(this, 14f)
                card.setPadding(pad, pad, pad, pad)
                ThemeApplier.styleSurface(
                    view = card,
                    theme = theme,
                    fillColor = theme.surfaceColor,
                    cornerRadiusDp = 8f,
                    strokeWidthDp = 1f
                )
                for (call in visibleCalls) {
                    val caption = TextView(this).apply {
                        val statusWord = if (call.ok) "ok" else "error"
                        text = "${call.name} ($statusWord): ${call.summary}"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        setTextColor(if (call.ok) theme.secondaryTextColor else theme.errorColor)
                        typeface = Typeface.SERIF
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 6f))
                    }
                    card.addView(caption)
                }
            }
        }

        val body = TextView(this).apply {
            text = entry.text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setLineSpacing(ThemeApplier.dpToPx(context, 4f).toFloat(), 1.05f)
            setTextIsSelectable(true)
            ThemeApplier.styleText(this, theme)
        }
        card.addView(body)
        return card
    }

    private fun buildToolPill(call: ToolCallLog, theme: ThemeConfig): TextView {
        val tag = if (call.ok) "ok" else "err"
        return TextView(this).apply {
            text = "${call.name} · $tag · ${call.summary}"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            val padH = ThemeApplier.dpToPx(context, 8f)
            val padV = ThemeApplier.dpToPx(context, 4f)
            setPadding(padH, padV, padH, padV)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = ThemeApplier.dpToPx(context, 6f)
            }
            val pillFill = if (call.ok) {
                ThemeConfig.blendColors(theme.surfaceColor, theme.accentColor, 0.14f)
            } else {
                ThemeConfig.blendColors(theme.surfaceColor, theme.errorColor, 0.16f)
            }
            background = ThemeApplier.roundedDrawable(
                context = context,
                fillColor = pillFill,
                cornerRadiusDp = minOf(theme.style.cornerRadiusDp, 12f)
            )
            setTextColor(if (call.ok) theme.accentColor else theme.errorColor)
            typeface = ThemeApplier.typefaceFor(theme.style)
        }
    }

    private fun buildErrorView(text: String, theme: ThemeConfig): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
            val pad = ThemeApplier.dpToPx(context, 10f)
            setPadding(pad, pad, pad, pad)
        }
        ThemeApplier.styleSurface(
            view = card,
            theme = theme,
            fillColor = ThemeConfig.blendColors(theme.surfaceColor, theme.errorColor, 0.14f),
            strokeColor = theme.errorColor,
            strokeWidthDp = if (theme.style == AssistantStyle.MINIMAL) 0f else 1f
        )
        val prefix = if (theme.style == AssistantStyle.CONSOLE) "[ERR] " else "Error: "
        val tv = TextView(this).apply {
            this.text = "$prefix$text"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(theme.errorColor)
            typeface = ThemeApplier.typefaceFor(theme.style)
            setTextIsSelectable(true)
        }
        card.addView(tv)
        return card
    }

    private fun renderNotesTab() {
        val theme = appConfig.themeConfig
        notesLayout.removeAllViews()
        val notes = noteRepository.list()

        if (notes.isEmpty()) {
            val emptyCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                val pad = ThemeApplier.dpToPx(context, 16f)
                setPadding(pad, pad, pad, pad)
            }
            ThemeApplier.styleSurface(emptyCard, theme)
            val emptyText = TextView(this).apply {
                text = "No notes yet. Ask Gemini to save a note without a date or time."
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                ThemeApplier.styleText(this, theme, secondary = true)
            }
            emptyCard.addView(emptyText)
            notesLayout.addView(emptyCard)
            return
        }

        val formatter = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
        for (note in notes) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = marginParams(bottomDp = 10f)
                val pad = ThemeApplier.dpToPx(context, 14f)
                setPadding(pad, pad, pad, pad)
            }
            ThemeApplier.styleSurface(
                view = card,
                theme = theme,
                fillColor = if (theme.style == AssistantStyle.MINIMAL) {
                    ThemeConfig.blendColors(theme.surfaceColor, theme.textColor, 0.03f)
                } else {
                    theme.surfaceColor
                },
                strokeWidthDp = if (theme.style == AssistantStyle.MINIMAL) 0f else theme.style.borderWidthDp
            )

            val dateView = TextView(this).apply {
                text = formatter.format(Date(note.createdAtMillis))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 4f))
                ThemeApplier.styleText(this, theme, secondary = true)
            }
            val bodyView = TextView(this).apply {
                text = note.text
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setLineSpacing(ThemeApplier.dpToPx(context, 3f).toFloat(), 1f)
                setTextIsSelectable(true)
                ThemeApplier.styleText(this, theme)
            }

            card.addView(dateView)
            card.addView(bodyView)
            notesLayout.addView(card)
        }
    }

    private fun itemSpacingDp(theme: ThemeConfig): Float = when (theme.style) {
        AssistantStyle.MINIMAL -> 16f
        AssistantStyle.CONSOLE -> 10f
        AssistantStyle.AI_WEB, AssistantStyle.PAPER -> 12f
    }

    private fun marginParams(bottomDp: Float): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = ThemeApplier.dpToPx(this@MainActivity, bottomDp)
        }

    private fun requestCalendarPermissionsIfNeeded() {
        val missing = CALENDAR_PERMISSIONS.filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), REQUEST_CALENDAR_PERMISSIONS)
        }
    }

    private fun isWifiConnected(): Boolean {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    companion object {
        const val EXTRA_FOCUS_INPUT = "com.bal1st1k.geminiwidget.EXTRA_FOCUS_INPUT"
        const val EXTRA_OPEN_NOTES = "com.bal1st1k.geminiwidget.EXTRA_OPEN_NOTES"
        const val EXTRA_MIC_ACTION = "com.bal1st1k.geminiwidget.EXTRA_MIC_ACTION"
        private const val REQUEST_CALENDAR_PERMISSIONS = 1001
        private val CALENDAR_PERMISSIONS = arrayOf(
            Manifest.permission.READ_CALENDAR,
            Manifest.permission.WRITE_CALENDAR
        )
    }
}
