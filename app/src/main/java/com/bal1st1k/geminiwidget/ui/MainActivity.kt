package com.bal1st1k.geminiwidget.ui

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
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
import com.bal1st1k.geminiwidget.config.AppConfig
import com.bal1st1k.geminiwidget.config.ThemeConfig
import com.bal1st1k.geminiwidget.config.optTrimmedString
import com.bal1st1k.geminiwidget.gemini.AssistantRunner
import com.bal1st1k.geminiwidget.gemini.AssistantTurnResult
import com.bal1st1k.geminiwidget.notes.NoteRepository
import com.bal1st1k.geminiwidget.tools.CreateCalendarEventTool
import com.bal1st1k.geminiwidget.tools.GetCalendarEventsTool
import com.bal1st1k.geminiwidget.widget.AssistantWidgetProvider

/**
 * Main assistant workspace adapting layout architecture, chrome, empty state, message rendering,
 * and input bar geometry to the selected [AssistantStyle].
 */
class MainActivity : Activity() {

    private enum class ActiveTab { CHAT, NOTES }

    private lateinit var assistantRunner: AssistantRunner
    private lateinit var appConfig: AppConfig
    private lateinit var noteRepository: NoteRepository
    private lateinit var chatSessionController: ChatSessionController
    private lateinit var toolConfirmationController: ToolConfirmationController
    private lateinit var mainChromeApplier: MainChromeApplier
    private lateinit var mainChatRenderer: MainChatRenderer
    private var waitingCalendarCreation: org.json.JSONObject? = null
    private var activeConfirmationDialog: AlertDialog? = null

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
    private lateinit var dayNightButton: Button
    private lateinit var settingsButton: Button
    private lateinit var micButton: Button
    private lateinit var sendButton: Button

    private var activeTab: ActiveTab = ActiveTab.CHAT
    private var appliedTheme: ThemeConfig? = null
    private var appliedHasKey: Boolean? = null
    private var keyboardFocusRunnable: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        rootView = findViewById(R.id.root_main)
        rootView.applySystemAndImeInsets()

        assistantRunner = AssistantRunner.getInstance(this)
        appConfig = assistantRunner.appConfig
        noteRepository = assistantRunner.noteRepository
        toolConfirmationController = ToolConfirmationController()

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
        dayNightButton = findViewById(R.id.btn_day_night)
        settingsButton = findViewById(R.id.btn_settings)
        micButton = findViewById(R.id.btn_mic)
        sendButton = findViewById(R.id.btn_send)
        chatSessionController = ChatSessionController(
            assistantRunner = assistantRunner,
            onStateChanged = ::renderChatSessionState,
            onAssistantSuccess = ::onAssistantSuccess
        )
        mainChromeApplier = MainChromeApplier(
            activity = this,
            appConfig = appConfig,
            assistantRunner = assistantRunner,
            session = chatSessionController,
            bindings = MainChromeBindings(headerLayout = headerLayout, dividerHeader = dividerHeader, tabsWrapper = tabsWrapper, tabsLayout = tabsLayout, dividerTabs = dividerTabs, titleView = titleView, statusView = statusView, scrollOutput = scrollOutput, messagesLayout = messagesLayout, scrollNotes = scrollNotes, notesLayout = notesLayout, dividerInputTop = dividerInputTop, inputOuter = inputOuter, inputBar = inputBar, inputPrefixView = inputPrefixView, commandInput = commandInput, chatTabButton = chatTabButton, notesTabButton = notesTabButton, dayNightButton = dayNightButton, settingsButton = settingsButton, micButton = micButton, sendButton = sendButton),
            isChatSelected = { activeTab == ActiveTab.CHAT }
        )
        mainChatRenderer = MainChatRenderer(
            messagesLayout = messagesLayout,
            scrollOutput = scrollOutput,
            notesLayout = notesLayout,
            noteRepository = noteRepository,
            resolveTheme = { appConfig.resolveActiveTheme(this) },
            context = this,
            onSubmitSuggestion = { suggestion -> submitCommand(suggestion, clearInput = true) },
            onPrefillNote = ::prefillNoteInput,
            hasApiKey = { assistantRunner.hasApiKey() }
        )

        chatTabButton.setOnClickListener { switchTab(ActiveTab.CHAT) }
        notesTabButton.setOnClickListener { switchTab(ActiveTab.NOTES) }
        dayNightButton.setOnClickListener {
            val toggledTheme = appConfig.toggleDayNight(this)
            applyCurrentTheme(force = true)
            AssistantWidgetProvider.updateAllWidgets(this)
            Toast.makeText(this, "Theme: ${toggledTheme.style.displayName}", Toast.LENGTH_SHORT).show()
        }
        settingsButton.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        micButton.setOnClickListener {
            VoiceInputHelper.launchSpeechRecognizer(this, getString(R.string.voice_prompt))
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
        handleLaunchIntent(intent, allowVoiceLaunch = savedInstanceState == null)
        requestStartupPermissionsIfNeeded()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        val currentTheme = appConfig.resolveActiveTheme(this)
        val currentHasKey = assistantRunner.hasApiKey()
        if (appliedTheme != currentTheme) {
            applyCurrentTheme(force = true)
        } else if (appliedHasKey != currentHasKey && chatSessionController.entries.isEmpty()) {
            appliedHasKey = currentHasKey
            renderChatEntries()
        }
        if (!chatSessionController.isBusy) {
            updateStatusText()
        }
        if (activeTab == ActiveTab.NOTES) {
            renderNotesTab()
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
                submitCommand(recognized, clearInput = true)
            }
        }
    }

    private fun applyCurrentTheme(force: Boolean = false) {
        val theme = appConfig.resolveActiveTheme(this)
        if (!force && appliedTheme == theme) return
        appliedTheme = theme
        appliedHasKey = assistantRunner.hasApiKey()

        ThemeApplier.applySystemBars(this, theme)
        rootView.setBackgroundColor(theme.backgroundColor)

        mainChromeApplier.applyHeaderAndTabsChrome(theme)
        mainChromeApplier.applyScrollContainersChrome(theme)
        mainChromeApplier.applyInputBarChrome(theme)

        updateStatusText()
        renderChatEntries()
        renderNotesTab()
    }




    private fun updateTabStyles(theme: ThemeConfig) {
        mainChromeApplier.updateTabStyles(theme)
    }

    private fun switchTab(tab: ActiveTab) {
        activeTab = tab
        val theme = appConfig.resolveActiveTheme(this)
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

    private fun handleLaunchIntent(intent: Intent?, allowVoiceLaunch: Boolean = true) {
        if (intent == null) return
        when {
            intent.getBooleanExtra(EXTRA_OPEN_NOTES, false) -> {
                switchTab(ActiveTab.NOTES)
            }
            intent.getBooleanExtra(EXTRA_MIC_ACTION, false) && allowVoiceLaunch -> {
                switchTab(ActiveTab.CHAT)
                VoiceInputHelper.launchSpeechRecognizer(this, getString(R.string.voice_prompt))
            }
            intent.getBooleanExtra(EXTRA_FOCUS_INPUT, false) -> {
                switchTab(ActiveTab.CHAT)
                focusCommandInput()
            }
        }
    }

    private fun focusCommandInput() {
        commandInput.requestFocus()
        keyboardFocusRunnable?.let { commandInput.removeCallbacks(it) }
        val runnable = Runnable {
            if (isFinishing || isDestroyed) return@Runnable
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(commandInput, InputMethodManager.SHOW_IMPLICIT)
        }
        keyboardFocusRunnable = runnable
        commandInput.postDelayed(runnable, 120)
    }

    private fun submitCommand(
        overrideCommand: String? = null,
        clearInput: Boolean = (overrideCommand == null)
    ) {
        if (chatSessionController.isBusy) return
        val command = (overrideCommand ?: commandInput.text.toString()).trim()
        if (command.isEmpty()) return

        if (activeTab != ActiveTab.CHAT) {
            switchTab(ActiveTab.CHAT)
        }

        val missingKeyMessage = if (assistantRunner.hasApiKey()) {
            null
        } else {
            AssistantRunner.missingKeyMessage(appConfig.selectedProvider)
        }
        if (clearInput && missingKeyMessage == null) {
            commandInput.setText("")
        }
        chatSessionController.submit(
            command = command,
            missingKeyMessage = missingKeyMessage
        )
    }

    private fun onAssistantSuccess(result: AssistantTurnResult) {
        if (isFinishing || isDestroyed) return
        val hasPendingCreateCalendar = result.toolCalls.any {
            it.name == CreateCalendarEventTool.NAME && it.payload?.optBoolean("requires_confirmation", false) == true
        }
        val needsCalendarPermission = result.toolCalls.any { call ->
            call.payload?.optBoolean("permission_required", false) == true &&
                (call.name == CreateCalendarEventTool.NAME || call.name == GetCalendarEventsTool.NAME)
        }
        toolConfirmationController.enqueue(result.toolCalls)
        if (needsCalendarPermission && !hasPendingCreateCalendar) {
            requestCalendarPermissionsIfNeeded()
        }
        showNextConfirmation()
    }

    private fun showNextConfirmation() {
        if (isFinishing || isDestroyed) return
        activeConfirmationDialog?.dismiss()
        activeConfirmationDialog = null
        when (val confirmation = toolConfirmationController.next() ?: return) {
            is ToolConfirmation.DeleteNote -> {
                activeConfirmationDialog = AlertDialog.Builder(this)
                    .setTitle("Удалить заметку?")
                    .setMessage(confirmation.text)
                    .setNegativeButton("Отмена") { _, _ -> showNextConfirmation() }
                    .setPositiveButton("Удалить") { _, _ ->
                        if (noteRepository.delete(confirmation.id)) {
                            renderNotesTab()
                            Toast.makeText(this, "Заметка удалена", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(this, "Заметка уже удалена или не найдена", Toast.LENGTH_SHORT).show()
                        }
                        showNextConfirmation()
                    }
                    .setOnCancelListener { showNextConfirmation() }
                    .show()
            }

            is ToolConfirmation.CreateCalendarEvent -> {
                val payload = confirmation.payload
                val title = payload.optTrimmedString("title").orEmpty().ifBlank { "Новое событие" }
                val startIso = payload.optTrimmedString("start_iso").orEmpty()
                val message = if (startIso.isNotBlank()) "$title\n$startIso" else title
                activeConfirmationDialog = AlertDialog.Builder(this)
                    .setTitle("Создать событие в календаре?")
                    .setMessage(message)
                    .setNegativeButton("Отмена") { _, _ -> showNextConfirmation() }
                    .setPositiveButton("Создать") { _, _ ->
                        waitingCalendarCreation = payload
                        createConfirmedCalendarEvent(payload)
                    }
                    .setOnCancelListener { showNextConfirmation() }
                    .show()
            }
        }
    }

    private fun renderChatSessionState() {
        if (isFinishing || isDestroyed) return
        sendButton.isEnabled = !chatSessionController.isBusy
        commandInput.isEnabled = !chatSessionController.isBusy
        updateStatusText()
        renderChatEntries()
    }

    private fun updateStatusText() {
        mainChromeApplier.updateStatusText()
    }

    private fun renderChatEntries() {
        mainChatRenderer.renderChatEntries(chatSessionController.entries)
    }




    private fun renderNotesTab() {
        mainChatRenderer.renderNotesTab()
    }


    private fun prefillNoteInput(text: String) {
        commandInput.setText(text)
        commandInput.setSelection(commandInput.text.length)
        commandInput.requestFocus()
    }

    private fun requestStartupPermissionsIfNeeded() {
        val needed = CALENDAR_PERMISSIONS.toMutableList()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = needed.filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), REQUEST_STARTUP_PERMISSIONS)
        }
    }

    private fun requestCalendarPermissionsIfNeeded(): Boolean {
        val missing = CALENDAR_PERMISSIONS.filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), REQUEST_CALENDAR_PERMISSIONS)
            return true
        }
        return false
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CALENDAR_PERMISSIONS) {
            val granted = grantResults.isNotEmpty() &&
                grantResults.all { it == PackageManager.PERMISSION_GRANTED }
            val payload = waitingCalendarCreation
            waitingCalendarCreation = null
            if (granted && payload != null) {
                createConfirmedCalendarEvent(payload)
            } else {
                if (payload != null) {
                    Toast.makeText(this, "Разрешение на календарь не выдано", Toast.LENGTH_LONG).show()
                }
                showNextConfirmation()
            }
        }
    }

    private fun createConfirmedCalendarEvent(calendarPayload: org.json.JSONObject) {
        toolConfirmationController.executeCalendarEvent(assistantRunner.toolRegistry, calendarPayload) { execution ->
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (execution.ok) {
                    waitingCalendarCreation = null
                    Toast.makeText(this, "Событие создано в календаре", Toast.LENGTH_SHORT).show()
                    showNextConfirmation()
                } else if (execution.payload.optBoolean("permission_required", false)) {
                    if (requestCalendarPermissionsIfNeeded()) {
                        waitingCalendarCreation = calendarPayload
                    } else {
                        waitingCalendarCreation = null
                        showNextConfirmation()
                    }
                } else {
                    waitingCalendarCreation = null
                    val error = execution.payload.optTrimmedString("error") ?: execution.displaySummary
                    Toast.makeText(this, error, Toast.LENGTH_LONG).show()
                    showNextConfirmation()
                }
            }
        }
    }

    override fun onDestroy() {
        keyboardFocusRunnable?.let { commandInput.removeCallbacks(it) }
        activeConfirmationDialog?.dismiss()
        activeConfirmationDialog = null
        if (::toolConfirmationController.isInitialized) {
            toolConfirmationController.close()
        }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_FOCUS_INPUT = "com.bal1st1k.geminiwidget.EXTRA_FOCUS_INPUT"
        const val EXTRA_OPEN_NOTES = "com.bal1st1k.geminiwidget.EXTRA_OPEN_NOTES"
        const val EXTRA_MIC_ACTION = "com.bal1st1k.geminiwidget.EXTRA_MIC_ACTION"
        private const val REQUEST_CALENDAR_PERMISSIONS = 1001
        private const val REQUEST_STARTUP_PERMISSIONS = 1002
        private val CALENDAR_PERMISSIONS = arrayOf(
            Manifest.permission.READ_CALENDAR,
            Manifest.permission.WRITE_CALENDAR
        )
    }
}
