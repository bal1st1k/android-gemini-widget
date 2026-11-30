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
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Main assistant workspace adapting layout architecture, chrome, empty state, message rendering,
 * and input bar geometry to the selected [AssistantStyle].
 */
class MainActivity : Activity() {

    private enum class ActiveTab { CHAT, NOTES }

    private sealed class ChatEntry {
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
    private lateinit var headerLayout: LinearLayout
    private lateinit var dividerHeader: View
    private lateinit var tabsWrapper: LinearLayout
    private lateinit var tabsLayout: LinearLayout
    private lateinit var dividerTabs: View
    private lateinit var titleView: TextView
    private lateinit var statusView: TextView
    private lateinit var outputView: TextView
    private lateinit var scrollOutput: ScrollView
    private lateinit var messagesLayout: LinearLayout
    private lateinit var scrollNotes: ScrollView
    private lateinit var notesLayout: LinearLayout
    private lateinit var dividerInputTop: View
    private lateinit var inputOuter: LinearLayout
    private lateinit var inputBar: LinearLayout
    private lateinit var inputPrefixView: TextView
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
    private var hasLastError = false
    private var lastErrorMessage: String = ""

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

        headerLayout = findViewById(R.id.layout_header)
        dividerHeader = findViewById(R.id.divider_header)
        tabsWrapper = findViewById(R.id.layout_tabs_wrapper)
        tabsLayout = findViewById(R.id.layout_tabs)
        dividerTabs = findViewById(R.id.divider_tabs)
        titleView = findViewById(R.id.txt_app_title)
        statusView = findViewById(R.id.txt_status)
        outputView = findViewById(R.id.txt_output)
        scrollOutput = findViewById(R.id.scroll_output)
        messagesLayout = findViewById(R.id.layout_messages)
        scrollNotes = findViewById(R.id.scroll_notes)
        notesLayout = findViewById(R.id.layout_notes)
        dividerInputTop = findViewById(R.id.divider_input_top)
        inputOuter = findViewById(R.id.layout_input_outer)
        inputBar = findViewById(R.id.layout_input_bar)
        inputPrefixView = findViewById(R.id.txt_input_prefix)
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

        outputView.text = getString(R.string.welcome_text)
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

        applyHeaderAndTabsChrome(theme)
        applyScrollContainersChrome(theme)
        applyInputBarChrome(theme)

        updateStatusText()
        renderChatEntries()
        renderNotesTab()
    }

    private fun applyHeaderAndTabsChrome(theme: ThemeConfig) {
        val tf = ThemeApplier.typefaceFor(theme.style)
        val hPad = ThemeApplier.dpToPx(
            this,
            when (theme.style) {
                AssistantStyle.CONSOLE -> 12f
                AssistantStyle.AI_WEB -> 16f
                AssistantStyle.MINIMAL, AssistantStyle.PAPER -> 20f
            }
        )
        val topPad = ThemeApplier.dpToPx(this, if (theme.style == AssistantStyle.CONSOLE) 8f else 12f)
        val bottomPad = ThemeApplier.dpToPx(this, if (theme.style == AssistantStyle.CONSOLE) 6f else 8f)
        headerLayout.setPadding(hPad, topPad, hPad, bottomPad)

        when (theme.style) {
            AssistantStyle.CONSOLE -> {
                titleView.text = "gemini@device:~$"
                titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                titleView.setTextColor(theme.accentColor)
                titleView.setTypeface(tf, Typeface.BOLD)

                settingsButton.text = "[cfg]"
                ThemeApplier.styleTextOnlyButton(settingsButton, theme, textColor = theme.secondaryTextColor)

                dividerHeader.visibility = View.VISIBLE
                dividerHeader.setBackgroundColor(theme.borderColor)
                dividerHeader.layoutParams = dividerHeader.layoutParams.apply {
                    height = maxOf(1, ThemeApplier.dpToPx(this@MainActivity, 1f))
                }

                tabsWrapper.setPadding(hPad, ThemeApplier.dpToPx(this, 4f), hPad, ThemeApplier.dpToPx(this, 4f))
                tabsLayout.setBackgroundColor(Color.TRANSPARENT)
                tabsLayout.setPadding(0, 0, 0, 0)
                dividerTabs.visibility = View.GONE

                chatTabButton.text = "[ chat ]"
                notesTabButton.text = "[ notes ]"
            }

            AssistantStyle.AI_WEB -> {
                titleView.text = getString(R.string.app_name)
                titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
                ThemeApplier.styleText(titleView, theme, bold = true)

                settingsButton.text = getString(R.string.btn_settings)
                ThemeApplier.styleGhostButton(settingsButton, theme, cornerRadiusDp = 16f)

                dividerHeader.visibility = View.GONE
                dividerTabs.visibility = View.GONE

                tabsWrapper.setPadding(hPad, 0, hPad, ThemeApplier.dpToPx(this, 8f))
                ThemeApplier.styleSurface(
                    view = tabsLayout,
                    theme = theme,
                    fillColor = theme.surfaceColor,
                    cornerRadiusDp = 20f,
                    strokeWidthDp = 1f,
                    strokeColor = theme.borderColor
                )
                val segPad = ThemeApplier.dpToPx(this, 3f)
                tabsLayout.setPadding(segPad, segPad, segPad, segPad)

                chatTabButton.text = getString(R.string.btn_chat)
                notesTabButton.text = getString(R.string.btn_notes)
            }

            AssistantStyle.MINIMAL -> {
                titleView.text = "Gemini"
                titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                ThemeApplier.styleText(titleView, theme, bold = false)

                settingsButton.text = getString(R.string.btn_settings)
                ThemeApplier.styleTextOnlyButton(settingsButton, theme, textColor = theme.secondaryTextColor)

                dividerHeader.visibility = View.GONE
                dividerTabs.visibility = View.GONE

                tabsWrapper.setPadding(hPad, 0, hPad, ThemeApplier.dpToPx(this, 8f))
                tabsLayout.setBackgroundColor(Color.TRANSPARENT)
                tabsLayout.setPadding(0, 0, 0, 0)

                chatTabButton.text = getString(R.string.btn_chat)
                notesTabButton.text = getString(R.string.btn_notes)
            }

            AssistantStyle.PAPER -> {
                titleView.text = "Gemini Notebook"
                titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                ThemeApplier.styleText(titleView, theme, bold = true)

                settingsButton.text = getString(R.string.btn_settings)
                ThemeApplier.styleTextOnlyButton(settingsButton, theme, textColor = theme.secondaryTextColor)

                dividerHeader.visibility = View.VISIBLE
                dividerHeader.setBackgroundColor(theme.textColor)
                dividerHeader.layoutParams = dividerHeader.layoutParams.apply {
                    height = maxOf(1, ThemeApplier.dpToPx(this@MainActivity, 1.5f))
                }

                tabsWrapper.setPadding(hPad, ThemeApplier.dpToPx(this, 6f), hPad, ThemeApplier.dpToPx(this, 4f))
                tabsLayout.setBackgroundColor(Color.TRANSPARENT)
                tabsLayout.setPadding(0, 0, 0, 0)

                dividerTabs.visibility = View.VISIBLE
                dividerTabs.setBackgroundColor(theme.borderColor)
                dividerTabs.layoutParams = dividerTabs.layoutParams.apply {
                    height = maxOf(1, ThemeApplier.dpToPx(this@MainActivity, 1.5f))
                }

                chatTabButton.text = getString(R.string.btn_chat)
                notesTabButton.text = getString(R.string.btn_notes)
            }
        }

        statusView.setPadding(
            hPad,
            ThemeApplier.dpToPx(this, 4f),
            hPad,
            ThemeApplier.dpToPx(this, 6f)
        )
        ThemeApplier.styleText(statusView, theme, secondary = true)

        updateTabStyles(theme)
    }

    private fun applyScrollContainersChrome(theme: ThemeConfig) {
        // No giant outer bordered box around chat/notes lists; let content breathe across the screen.
        scrollOutput.setBackgroundColor(Color.TRANSPARENT)
        scrollNotes.setBackgroundColor(Color.TRANSPARENT)

        val hPad = ThemeApplier.dpToPx(
            this,
            when (theme.style) {
                AssistantStyle.CONSOLE -> 12f
                AssistantStyle.AI_WEB -> 14f
                AssistantStyle.MINIMAL, AssistantStyle.PAPER -> 20f
            }
        )
        val vPad = ThemeApplier.dpToPx(this, if (theme.style == AssistantStyle.MINIMAL) 12f else 8f)
        messagesLayout.setPadding(hPad, vPad, hPad, vPad)
        notesLayout.setPadding(hPad, vPad, hPad, vPad)
    }

    private fun applyInputBarChrome(theme: ThemeConfig) {
        val tf = ThemeApplier.typefaceFor(theme.style)
        commandInput.setTextColor(theme.textColor)
        commandInput.setHintTextColor(theme.hintTextColor)
        commandInput.typeface = tf

        when (theme.style) {
            AssistantStyle.CONSOLE -> {
                dividerInputTop.visibility = View.VISIBLE
                dividerInputTop.setBackgroundColor(theme.borderColor)
                inputOuter.setPadding(0, 0, 0, 0)

                val padH = ThemeApplier.dpToPx(this, 12f)
                val padV = ThemeApplier.dpToPx(this, 4f)
                inputBar.setPadding(padH, padV, padH, padV)
                inputBar.setBackgroundColor(theme.surfaceColor)

                inputPrefixView.visibility = View.VISIBLE
                inputPrefixView.text = ">_"
                inputPrefixView.setTextColor(theme.accentColor)
                inputPrefixView.setTypeface(tf, Typeface.BOLD)

                commandInput.hint = "command..."
                micButton.text = "[MIC]"
                ThemeApplier.styleTextOnlyButton(micButton, theme, textColor = theme.secondaryTextColor)

                sendButton.text = "[RUN]"
                ThemeApplier.styleTextOnlyButton(sendButton, theme, textColor = theme.accentColor, bold = true)
            }

            AssistantStyle.AI_WEB -> {
                dividerInputTop.visibility = View.GONE
                val outerH = ThemeApplier.dpToPx(this, 14f)
                val outerV = ThemeApplier.dpToPx(this, 10f)
                inputOuter.setPadding(outerH, ThemeApplier.dpToPx(this, 4f), outerH, outerV)

                val padStart = ThemeApplier.dpToPx(this, 16f)
                val padEnd = ThemeApplier.dpToPx(this, 6f)
                val padV = ThemeApplier.dpToPx(this, 5f)
                inputBar.setPadding(padStart, padV, padEnd, padV)
                ThemeApplier.styleSurface(
                    view = inputBar,
                    theme = theme,
                    fillColor = theme.surfaceColor,
                    cornerRadiusDp = 22f,
                    strokeWidthDp = 1f,
                    strokeColor = theme.borderColor
                )

                inputPrefixView.visibility = View.GONE
                commandInput.hint = "Message Gemini..."
                micButton.text = getString(R.string.btn_mic)
                ThemeApplier.styleTextOnlyButton(micButton, theme, textColor = theme.secondaryTextColor)

                sendButton.text = "↑"
                ThemeApplier.stylePrimaryButton(sendButton, theme, cornerRadiusDp = 18f)
            }

            AssistantStyle.MINIMAL -> {
                dividerInputTop.visibility = View.VISIBLE
                dividerInputTop.setBackgroundColor(theme.borderColor)
                val outerH = ThemeApplier.dpToPx(this, 16f)
                val outerV = ThemeApplier.dpToPx(this, 6f)
                inputOuter.setPadding(outerH, outerV, outerH, outerV)

                inputBar.setPadding(0, 0, 0, 0)
                inputBar.setBackgroundColor(Color.TRANSPARENT)

                inputPrefixView.visibility = View.GONE
                commandInput.hint = "Ask anything..."
                micButton.text = getString(R.string.btn_mic)
                ThemeApplier.styleTextOnlyButton(micButton, theme, textColor = theme.secondaryTextColor)

                sendButton.text = getString(R.string.btn_send)
                ThemeApplier.styleTextOnlyButton(sendButton, theme, textColor = theme.accentColor, bold = true)
            }

            AssistantStyle.PAPER -> {
                dividerInputTop.visibility = View.GONE
                val outerH = ThemeApplier.dpToPx(this, 18f)
                val outerV = ThemeApplier.dpToPx(this, 10f)
                inputOuter.setPadding(outerH, ThemeApplier.dpToPx(this, 4f), outerH, outerV)

                val padStart = ThemeApplier.dpToPx(this, 12f)
                val padEnd = ThemeApplier.dpToPx(this, 6f)
                val padV = ThemeApplier.dpToPx(this, 5f)
                inputBar.setPadding(padStart, padV, padEnd, padV)
                ThemeApplier.styleSurface(
                    view = inputBar,
                    theme = theme,
                    fillColor = theme.surfaceColor,
                    cornerRadiusDp = 8f,
                    strokeWidthDp = 1f,
                    strokeColor = theme.borderColor
                )

                inputPrefixView.visibility = View.GONE
                commandInput.hint = "Write a command or note..."
                micButton.text = getString(R.string.btn_mic)
                ThemeApplier.styleTextOnlyButton(micButton, theme, textColor = theme.secondaryTextColor)

                sendButton.text = getString(R.string.btn_send)
                ThemeApplier.stylePrimaryButton(sendButton, theme, cornerRadiusDp = 6f)
            }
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
                focusCommandInput()
            }
        }
    }

    private fun focusCommandInput() {
        commandInput.requestFocus()
        commandInput.postDelayed({
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(commandInput, InputMethodManager.SHOW_IMPLICIT)
        }, 120)
    }

    private fun submitCommand(overrideCommand: String? = null) {
        if (isBusy) return
        val command = (overrideCommand ?: commandInput.text.toString()).trim()
        if (command.isEmpty()) return

        if (activeTab != ActiveTab.CHAT) {
            switchTab(ActiveTab.CHAT)
        }

        val apiKey = secureKeyStore.getApiKey()
        if (apiKey.isNullOrBlank()) {
            hasLastError = true
            lastErrorMessage = "Save your Gemini API key in Settings first."
            chatEntries.add(ChatEntry.User(command))
            chatEntries.add(ChatEntry.Error(lastErrorMessage))
            updateStatusText()
            renderChatEntries()
            return
        }

        if (overrideCommand == null) {
            commandInput.setText("")
        }
        hasLastError = false
        lastErrorMessage = ""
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
        hasLastError = false
        lastErrorMessage = ""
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
        hasLastError = true
        lastErrorMessage = message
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
        val hasKey = secureKeyStore.hasApiKey()

        when (theme.style) {
            AssistantStyle.AI_WEB, AssistantStyle.MINIMAL -> {
                if (isBusy) {
                    statusView.visibility = View.VISIBLE
                    statusView.text = getString(R.string.status_thinking)
                    statusView.setTextColor(theme.secondaryTextColor)
                } else if (hasLastError) {
                    statusView.visibility = View.VISIBLE
                    statusView.text = lastErrorMessage.ifBlank { "Error" }
                    statusView.setTextColor(theme.errorColor)
                } else {
                    statusView.visibility = View.GONE
                }
            }

            AssistantStyle.CONSOLE -> {
                statusView.visibility = View.VISIBLE
                val tag = when {
                    isBusy -> "THINKING..."
                    hasLastError -> "ERROR"
                    hasKey -> "READY"
                    else -> "NO_API_KEY"
                }
                statusView.text = "[$tag] · ${appConfig.model} · ${appConfig.defaultCity}"
                statusView.setTextColor(if (hasLastError) theme.errorColor else theme.secondaryTextColor)
            }

            AssistantStyle.PAPER -> {
                statusView.visibility = View.VISIBLE
                val state = when {
                    isBusy -> getString(R.string.status_thinking)
                    hasLastError -> "Error: $lastErrorMessage"
                    hasKey -> getString(R.string.status_ready)
                    else -> getString(R.string.status_no_key)
                }
                statusView.text = "Status: $state"
                statusView.setTextColor(if (hasLastError) theme.errorColor else theme.secondaryTextColor)
            }
        }
    }

    private fun renderChatEntries() {
        val theme = appConfig.themeConfig
        messagesLayout.removeAllViews()

        if (chatEntries.isEmpty()) {
            messagesLayout.addView(buildEmptyStateView(theme))
            return
        }

        for (entry in chatEntries) {
            val view = when (entry) {
                is ChatEntry.User -> buildUserView(entry.text, theme)
                is ChatEntry.Assistant -> buildAssistantView(entry, theme)
                is ChatEntry.Error -> buildErrorView(entry.text, theme)
            }
            messagesLayout.addView(view)
        }

        scrollOutput.post { scrollOutput.fullScroll(View.FOCUS_DOWN) }
    }

    private fun buildEmptyStateView(theme: ThemeConfig): View {
        val tf = ThemeApplier.typefaceFor(theme.style)
        val hasKey = secureKeyStore.hasApiKey()

        return when (theme.style) {
            AssistantStyle.CONSOLE -> {
                LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(0, ThemeApplier.dpToPx(context, 8f), 0, ThemeApplier.dpToPx(context, 8f))

                    addView(TextView(context).apply {
                        text = if (hasKey) "GEMINI_CLI // READY" else "GEMINI_CLI // API_KEY_MISSING"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                        setTextColor(if (hasKey) theme.accentColor else theme.errorColor)
                        setTypeface(tf, Typeface.BOLD)
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 6f))
                    })
                    addView(TextView(context).apply {
                        text = "[tools] wake_laptop, save_note, get_weather, create_calendar_event, get_calendar_events"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        setTextColor(theme.secondaryTextColor)
                        typeface = tf
                        setLineSpacing(ThemeApplier.dpToPx(context, 3f).toFloat(), 1f)
                    })
                    if (!hasKey) {
                        addView(TextView(context).apply {
                            text = "[hint] Tap [cfg] to store your Gemini API key."
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                            setTextColor(theme.hintTextColor)
                            typeface = tf
                            setPadding(0, ThemeApplier.dpToPx(context, 6f), 0, 0)
                        })
                    }
                }
            }

            AssistantStyle.AI_WEB -> {
                LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(0, ThemeApplier.dpToPx(context, 48f), 0, ThemeApplier.dpToPx(context, 24f))

                    addView(TextView(context).apply {
                        text = "How can I help?"
                        gravity = Gravity.CENTER
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
                        ThemeApplier.styleText(this, theme, bold = true)
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 18f))
                    })

                    val chips = listOf(
                        "Weather today" to true,
                        "Plans for tomorrow" to true,
                        "Save a note" to false,
                        "Wake laptop" to true
                    )
                    for (rowPair in chips.chunked(2)) {
                        val row = LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_HORIZONTAL
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply {
                                bottomMargin = ThemeApplier.dpToPx(context, 8f)
                            }
                        }
                        for ((label, autoSubmit) in rowPair) {
                            val chip = TextView(context).apply {
                                text = label
                                gravity = Gravity.CENTER
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                                ThemeApplier.styleText(this, theme)
                                val padH = ThemeApplier.dpToPx(context, 14f)
                                val padV = ThemeApplier.dpToPx(context, 9f)
                                setPadding(padH, padV, padH, padV)
                                layoutParams = LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.WRAP_CONTENT,
                                    LinearLayout.LayoutParams.WRAP_CONTENT
                                ).apply {
                                    val m = ThemeApplier.dpToPx(context, 4f)
                                    setMargins(m, 0, m, 0)
                                }
                                background = ThemeApplier.roundedDrawable(
                                    context = context,
                                    fillColor = theme.surfaceColor,
                                    strokeColor = theme.borderColor,
                                    cornerRadiusDp = 18f,
                                    strokeWidthDp = 1f
                                )
                                setOnClickListener {
                                    if (autoSubmit) {
                                        submitCommand(label)
                                    } else {
                                        commandInput.setText("Save a note: ")
                                        commandInput.setSelection(commandInput.text.length)
                                        focusCommandInput()
                                    }
                                }
                            }
                            row.addView(chip)
                        }
                        addView(row)
                    }

                    if (!hasKey) {
                        addView(TextView(context).apply {
                            text = getString(R.string.missing_key_hint)
                            gravity = Gravity.CENTER
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                            ThemeApplier.styleText(this, theme, secondary = true)
                            setPadding(0, ThemeApplier.dpToPx(context, 12f), 0, 0)
                        })
                    }
                }
            }

            AssistantStyle.MINIMAL -> {
                LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(0, ThemeApplier.dpToPx(context, 96f), 0, ThemeApplier.dpToPx(context, 48f))

                    addView(TextView(context).apply {
                        text = if (hasKey) "Ask anything." else getString(R.string.missing_key_hint)
                        gravity = Gravity.CENTER
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                        ThemeApplier.styleText(this, theme, secondary = true)
                    })
                }
            }

            AssistantStyle.PAPER -> {
                val dateHeader = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH))
                LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(0, ThemeApplier.dpToPx(context, 14f), 0, ThemeApplier.dpToPx(context, 14f))

                    addView(TextView(context).apply {
                        text = dateHeader
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                        ThemeApplier.styleText(this, theme, bold = true)
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 6f))
                    })
                    addView(TextView(context).apply {
                        text = if (hasKey) {
                            "Write a question, schedule a dated reminder into your calendar, check the weather, or jot down a timeless note."
                        } else {
                            getString(R.string.missing_key_hint)
                        }
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                        setLineSpacing(ThemeApplier.dpToPx(context, 4f).toFloat(), 1.05f)
                        ThemeApplier.styleText(this, theme, secondary = true)
                    })
                }
            }
        }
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
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    setTextColor(theme.accentColor)
                    setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                    setTextIsSelectable(true)
                }
                wrapper.addView(tv)
            }

            AssistantStyle.AI_WEB -> {
                val maxBubbleWidth = (resources.displayMetrics.widthPixels * 0.80f).toInt()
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
                    cornerRadiusDp = 18f,
                    strokeWidthDp = 0f
                )
                val tv = TextView(this).apply {
                    this.text = text
                    maxWidth = maxBubbleWidth
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    setTextIsSelectable(true)
                    ThemeApplier.styleText(this, theme)
                }
                bubble.addView(tv)
                wrapper.addView(bubble)
            }

            AssistantStyle.MINIMAL -> {
                val tv = TextView(this).apply {
                    this.text = text
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    setTextIsSelectable(true)
                    setPadding(0, ThemeApplier.dpToPx(context, 4f), 0, 0)
                    ThemeApplier.styleText(this, theme, bold = true)
                }
                wrapper.addView(tv)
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
                    fillColor = ThemeConfig.blendColors(theme.surfaceColor, theme.backgroundColor, 0.35f),
                    cornerRadiusDp = 8f,
                    strokeWidthDp = 1f
                )
                val label = TextView(this).apply {
                    this.text = "PROMPT"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                    setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 3f))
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
        val visibleCalls = if (theme.style == AssistantStyle.MINIMAL) {
            entry.toolCalls.filter { !it.ok }
        } else {
            entry.toolCalls
        }

        return when (theme.style) {
            AssistantStyle.CONSOLE -> {
                LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
                    for (call in visibleCalls) {
                        val tag = if (call.ok) "OK" else "ERR"
                        val timing = if (call.durationMs > 0L) " · ${call.durationMs}ms" else ""
                        addView(TextView(this@MainActivity).apply {
                            text = "[$tag] ${call.name}$timing · ${call.summary}"
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                            setTextColor(if (call.ok) theme.accentColor else theme.errorColor)
                            typeface = Typeface.MONOSPACE
                            setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 3f))
                        })
                    }
                    addView(buildReplyBodyView(entry.text, theme))
                }
            }

            AssistantStyle.AI_WEB -> {
                LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
                    setPadding(0, ThemeApplier.dpToPx(context, 2f), 0, ThemeApplier.dpToPx(context, 4f))

                    addView(TextView(this@MainActivity).apply {
                        text = "Gemini"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 4f))
                        ThemeApplier.styleText(this, theme, secondary = true, bold = true)
                    })
                    for (call in visibleCalls) {
                        addView(buildToolPill(call, theme))
                    }
                    addView(buildReplyBodyView(entry.text, theme))
                }
            }

            AssistantStyle.MINIMAL -> {
                LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
                    setPadding(0, ThemeApplier.dpToPx(context, 2f), 0, ThemeApplier.dpToPx(context, 4f))

                    val leftBar = View(this@MainActivity).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            maxOf(1, ThemeApplier.dpToPx(context, 2f)),
                            LinearLayout.LayoutParams.MATCH_PARENT
                        ).apply {
                            marginEnd = ThemeApplier.dpToPx(context, 12f)
                        }
                        setBackgroundColor(theme.accentColor)
                    }
                    val contentCol = LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    for (call in visibleCalls) {
                        contentCol.addView(buildToolPill(call, theme))
                    }
                    contentCol.addView(buildReplyBodyView(entry.text, theme))

                    addView(leftBar)
                    addView(contentCol)
                }
            }

            AssistantStyle.PAPER -> {
                LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
                    val pad = ThemeApplier.dpToPx(context, 14f)
                    setPadding(pad, pad, pad, pad)
                    ThemeApplier.styleSurface(
                        view = this,
                        theme = theme,
                        fillColor = theme.surfaceColor,
                        cornerRadiusDp = 8f,
                        strokeWidthDp = 1f
                    )

                    addView(TextView(this@MainActivity).apply {
                        text = "RESPONSE"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                        setTextColor(theme.accentColor)
                        setTypeface(Typeface.SERIF, Typeface.BOLD)
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 4f))
                    })
                    for (call in visibleCalls) {
                        addView(TextView(this@MainActivity).apply {
                            val statusWord = if (call.ok) "ok" else "error"
                            text = "${call.name} ($statusWord): ${call.summary}"
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                            setTextColor(if (call.ok) theme.secondaryTextColor else theme.errorColor)
                            typeface = Typeface.SERIF
                            setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 6f))
                        })
                    }
                    addView(buildReplyBodyView(entry.text, theme))
                }
            }
        }
    }

    private fun buildReplyBodyView(text: String, theme: ThemeConfig): TextView = TextView(this).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, if (theme.style == AssistantStyle.CONSOLE) 13.5f else 15f)
        setLineSpacing(ThemeApplier.dpToPx(context, 4f).toFloat(), 1.08f)
        setTextIsSelectable(true)
        ThemeApplier.styleText(this, theme)
    }

    private fun buildToolPill(call: ToolCallLog, theme: ThemeConfig): TextView {
        val tag = if (call.ok) "ok" else "err"
        return TextView(this).apply {
            text = "${call.name} · $tag · ${call.summary}"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            val padH = ThemeApplier.dpToPx(context, 9f)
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
                cornerRadiusDp = 12f
            )
            setTextColor(if (call.ok) theme.accentColor else theme.errorColor)
            typeface = ThemeApplier.typefaceFor(theme.style)
        }
    }

    private fun buildErrorView(text: String, theme: ThemeConfig): View {
        val prefix = if (theme.style == AssistantStyle.CONSOLE) "[ERR] " else "Error: "
        if (theme.style == AssistantStyle.CONSOLE || theme.style == AssistantStyle.MINIMAL) {
            return TextView(this).apply {
                this.text = "$prefix$text"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                setTextColor(theme.errorColor)
                typeface = ThemeApplier.typefaceFor(theme.style)
                setTextIsSelectable(true)
                layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
            }
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
            val pad = ThemeApplier.dpToPx(context, 12f)
            setPadding(pad, pad, pad, pad)
        }
        ThemeApplier.styleSurface(
            view = card,
            theme = theme,
            fillColor = ThemeConfig.blendColors(theme.surfaceColor, theme.errorColor, 0.14f),
            strokeColor = theme.errorColor,
            strokeWidthDp = 1f
        )
        card.addView(TextView(this).apply {
            this.text = "$prefix$text"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(theme.errorColor)
            typeface = ThemeApplier.typefaceFor(theme.style)
            setTextIsSelectable(true)
        })
        return card
    }

    private fun renderNotesTab() {
        val theme = appConfig.themeConfig
        notesLayout.removeAllViews()
        val notes = noteRepository.list()

        if (notes.isEmpty()) {
            val emptyText = TextView(this).apply {
                text = "No notes yet. Ask Gemini to save a note without a date or time."
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding(0, ThemeApplier.dpToPx(context, 24f), 0, 0)
                ThemeApplier.styleText(this, theme, secondary = true)
            }
            notesLayout.addView(emptyText)
            return
        }

        val formatter = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
        for (note in notes) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = marginParams(bottomDp = 10f)
                val pad = ThemeApplier.dpToPx(context, if (theme.style == AssistantStyle.CONSOLE) 8f else 14f)
                setPadding(pad, pad, pad, pad)
            }
            when (theme.style) {
                AssistantStyle.CONSOLE -> {
                    ThemeApplier.styleSurface(
                        view = card,
                        theme = theme,
                        fillColor = theme.surfaceColor,
                        cornerRadiusDp = 2f,
                        strokeWidthDp = 1f
                    )
                }
                AssistantStyle.MINIMAL -> {
                    ThemeApplier.styleSurface(
                        view = card,
                        theme = theme,
                        fillColor = ThemeConfig.blendColors(theme.backgroundColor, theme.textColor, 0.04f),
                        cornerRadiusDp = 12f,
                        strokeWidthDp = 0f
                    )
                }
                AssistantStyle.AI_WEB, AssistantStyle.PAPER -> {
                    ThemeApplier.styleSurface(view = card, theme = theme)
                }
            }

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
        AssistantStyle.MINIMAL -> 18f
        AssistantStyle.CONSOLE -> 10f
        AssistantStyle.AI_WEB -> 14f
        AssistantStyle.PAPER -> 14f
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
