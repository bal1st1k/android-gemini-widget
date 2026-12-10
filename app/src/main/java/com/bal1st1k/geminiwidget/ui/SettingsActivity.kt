package com.bal1st1k.geminiwidget.ui

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.app.TimePickerDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.bal1st1k.geminiwidget.R
import com.bal1st1k.geminiwidget.config.AiProvider
import com.bal1st1k.geminiwidget.config.AppConfig
import com.bal1st1k.geminiwidget.config.AssistantStyle
import com.bal1st1k.geminiwidget.config.NightModePolicy
import com.bal1st1k.geminiwidget.config.ResponseLanguage
import com.bal1st1k.geminiwidget.config.ThemeConfig
import java.util.Locale
import com.bal1st1k.geminiwidget.network.WakeOnLan
import com.bal1st1k.geminiwidget.notifications.ReminderScheduler
import com.bal1st1k.geminiwidget.schedule.JsonScheduleRepository
import com.bal1st1k.geminiwidget.security.SecureKeyStore
import com.bal1st1k.geminiwidget.widget.AssistantWidgetProvider
import java.io.File

/**
 * Tabbed settings form (AI & Keys, Appearance, Tools, Schedule) with pinned header Save,
 * multi-provider model presets, free API keys guide, and live Appearance preview.
 */
class SettingsActivity : Activity() {

    private enum class SettingsTab { AI_KEYS, APPEARANCE, TOOLS, SCHEDULE }

    private lateinit var appConfig: AppConfig
    private lateinit var secureKeyStore: SecureKeyStore
    private lateinit var scheduleRepository: JsonScheduleRepository
    private var activeDialog: Dialog? = null

    private lateinit var scrollSettings: ScrollView
    private lateinit var tabButtons: Map<SettingsTab, Button>
    private lateinit var tabPanels: Map<SettingsTab, View>

    // AI & Keys tab
    private lateinit var providerButtons: Map<AiProvider, Button>
    private lateinit var customEndpointLayout: View
    private lateinit var customEndpointInput: EditText
    private lateinit var modelPresetsLayout: LinearLayout
    private lateinit var modelInput: EditText
    private lateinit var apiKeyLabel: TextView
    private lateinit var keyStatusView: TextView
    private lateinit var apiKeyInput: EditText
    private lateinit var languageButtons: Map<ResponseLanguage, Button>
    private var draftProvider: AiProvider = AiProvider.GEMINI
    private var draftLanguage: ResponseLanguage = ResponseLanguage.AUTO

    // Appearance tab
    private lateinit var dayNightActiveView: TextView
    private lateinit var modeButtons: Map<NightModePolicy, Button>
    private lateinit var scheduleHoursLayout: View
    private lateinit var nightStartHourBtn: Button
    private lateinit var nightEndHourBtn: Button
    private lateinit var pickDayThemeBtn: Button
    private lateinit var pickNightThemeBtn: Button
    private lateinit var themeGridLayout: LinearLayout
    private lateinit var swatchBg: View
    private lateinit var swatchSurface: View
    private lateinit var swatchText: View
    private lateinit var swatchAccent: View
    private lateinit var hexBg: TextView
    private lateinit var hexSurface: TextView
    private lateinit var hexText: TextView
    private lateinit var hexAccent: TextView
    private lateinit var widgetAlphaLabel: TextView
    private lateinit var widgetAlphaSeek: SeekBar
    private lateinit var previewBg: LinearLayout
    private lateinit var draftTheme: ThemeConfig
    private var draftNightPolicy: NightModePolicy = NightModePolicy.MANUAL
    private var draftDayStyle: AssistantStyle = AssistantStyle.SAKURA
    private var draftNightStyle: AssistantStyle = AssistantStyle.NOIR
    private var draftNightStartHour: Int = AppConfig.DEFAULT_NIGHT_START_HOUR
    private var draftNightEndHour: Int = AppConfig.DEFAULT_NIGHT_END_HOUR

    // Tools tab
    private lateinit var macInput: EditText
    private lateinit var broadcastInput: EditText
    private lateinit var portInput: EditText
    private lateinit var defaultCityInput: EditText
    private lateinit var includeHolidaysCheck: CheckBox

    // Schedule tab
    private lateinit var notificationsStatusView: TextView
    private lateinit var allowAlarmsButton: Button
    private lateinit var scheduleRemindersCheck: CheckBox
    private lateinit var scheduleMinutesInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        findViewById<View>(R.id.root_settings).applySystemAndImeInsets()

        appConfig = AppConfig(this)
        secureKeyStore = SecureKeyStore(this)
        scheduleRepository = JsonScheduleRepository(File(applicationContext.filesDir, "schedule.json"))

        scrollSettings = findViewById(R.id.scroll_settings)
        tabButtons = mapOf(
            SettingsTab.AI_KEYS to findViewById(R.id.tab_ai_keys),
            SettingsTab.APPEARANCE to findViewById(R.id.tab_appearance),
            SettingsTab.TOOLS to findViewById(R.id.tab_tools),
            SettingsTab.SCHEDULE to findViewById(R.id.tab_schedule)
        )
        tabPanels = mapOf(
            SettingsTab.AI_KEYS to findViewById(R.id.panel_ai_keys),
            SettingsTab.APPEARANCE to findViewById(R.id.panel_appearance),
            SettingsTab.TOOLS to findViewById(R.id.panel_tools),
            SettingsTab.SCHEDULE to findViewById(R.id.panel_schedule)
        )

        providerButtons = mapOf(
            AiProvider.GEMINI to findViewById(R.id.btn_provider_gemini),
            AiProvider.GROQ to findViewById(R.id.btn_provider_groq),
            AiProvider.OPENROUTER to findViewById(R.id.btn_provider_openrouter),
            AiProvider.CUSTOM to findViewById(R.id.btn_provider_custom)
        )
        customEndpointLayout = findViewById(R.id.layout_custom_endpoint)
        customEndpointInput = findViewById(R.id.edit_custom_endpoint)
        modelPresetsLayout = findViewById(R.id.layout_model_presets)
        modelInput = findViewById(R.id.edit_model)
        apiKeyLabel = findViewById(R.id.txt_api_key_label)
        keyStatusView = findViewById(R.id.txt_key_status)
        apiKeyInput = findViewById(R.id.edit_api_key)
        languageButtons = mapOf(
            ResponseLanguage.AUTO to findViewById(R.id.btn_lang_auto),
            ResponseLanguage.ENGLISH to findViewById(R.id.btn_lang_en),
            ResponseLanguage.RUSSIAN to findViewById(R.id.btn_lang_ru),
            ResponseLanguage.UKRAINIAN to findViewById(R.id.btn_lang_uk)
        )

        dayNightActiveView = findViewById(R.id.txt_day_night_active)
        modeButtons = mapOf(
            NightModePolicy.MANUAL to findViewById(R.id.btn_mode_manual),
            NightModePolicy.FOLLOW_SYSTEM to findViewById(R.id.btn_mode_system),
            NightModePolicy.SCHEDULE to findViewById(R.id.btn_mode_schedule)
        )
        scheduleHoursLayout = findViewById(R.id.layout_night_schedule_hours)
        nightStartHourBtn = findViewById(R.id.btn_night_start_hour)
        nightEndHourBtn = findViewById(R.id.btn_night_end_hour)
        pickDayThemeBtn = findViewById(R.id.btn_pick_day_theme)
        pickNightThemeBtn = findViewById(R.id.btn_pick_night_theme)
        themeGridLayout = findViewById(R.id.layout_theme_grid)
        swatchBg = findViewById(R.id.swatch_bg)
        swatchSurface = findViewById(R.id.swatch_surface)
        swatchText = findViewById(R.id.swatch_text)
        swatchAccent = findViewById(R.id.swatch_accent)
        hexBg = findViewById(R.id.txt_hex_bg)
        hexSurface = findViewById(R.id.txt_hex_surface)
        hexText = findViewById(R.id.txt_hex_text)
        hexAccent = findViewById(R.id.txt_hex_accent)
        widgetAlphaLabel = findViewById(R.id.txt_widget_alpha_label)
        widgetAlphaSeek = findViewById(R.id.seek_widget_alpha)
        previewBg = findViewById(R.id.layout_preview_bg)

        macInput = findViewById(R.id.edit_mac)
        broadcastInput = findViewById(R.id.edit_broadcast)
        portInput = findViewById(R.id.edit_port)
        defaultCityInput = findViewById(R.id.edit_default_city)
        includeHolidaysCheck = findViewById(R.id.check_include_holidays)

        notificationsStatusView = findViewById(R.id.txt_notifications_status)
        allowAlarmsButton = findViewById(R.id.btn_allow_alarms)
        scheduleRemindersCheck = findViewById(R.id.check_schedule_reminders)
        scheduleMinutesInput = findViewById(R.id.edit_schedule_minutes)

        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<Button>(R.id.btn_save).setOnClickListener { saveSettings() }

        for ((tab, button) in tabButtons) {
            button.setOnClickListener { switchTab(tab) }
        }

        for ((provider, button) in providerButtons) {
            button.setOnClickListener { selectProvider(provider) }
        }

        for ((language, button) in languageButtons) {
            button.setOnClickListener {
                draftLanguage = language
                appConfig.responseLanguage = language
                refreshLanguageUi()
            }
        }

        includeHolidaysCheck.setOnCheckedChangeListener { _, isChecked ->
            appConfig.includeHolidayCalendars = isChecked
        }

        findViewById<Button>(R.id.btn_clear_key).setOnClickListener {
            secureKeyStore.clearApiKey(draftProvider)
            refreshKeyStatus()
            Toast.makeText(this, "${draftProvider.displayName} API key cleared", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.link_key_gemini).setOnClickListener { openUrl("https://aistudio.google.com/apikey") }
        findViewById<View>(R.id.link_key_groq).setOnClickListener { openUrl("https://console.groq.com/keys") }
        findViewById<View>(R.id.link_key_openrouter).setOnClickListener { openUrl("https://openrouter.ai/keys") }

        for ((policy, button) in modeButtons) {
            button.setOnClickListener {
                draftNightPolicy = policy
                appConfig.nightModePolicy = policy
                draftTheme = appConfig.resolveActiveTheme(this)
                AssistantWidgetProvider.updateAllWidgets(this)
                refreshAppearanceUi()
            }
        }

        nightStartHourBtn.setOnClickListener {
            activeDialog?.dismiss()
            activeDialog = TimePickerDialog(
                this,
                { _, hourOfDay, _ ->
                    draftNightStartHour = hourOfDay.coerceIn(0, 23)
                    appConfig.nightStartHour = draftNightStartHour
                    if (draftNightPolicy == NightModePolicy.SCHEDULE) {
                        draftTheme = appConfig.resolveActiveTheme(this)
                    }
                    AssistantWidgetProvider.updateAllWidgets(this)
                    refreshAppearanceUi()
                },
                draftNightStartHour,
                0,
                true
            ).also { it.show() }
        }

        nightEndHourBtn.setOnClickListener {
            activeDialog?.dismiss()
            activeDialog = TimePickerDialog(
                this,
                { _, hourOfDay, _ ->
                    draftNightEndHour = hourOfDay.coerceIn(0, 23)
                    appConfig.nightEndHour = draftNightEndHour
                    if (draftNightPolicy == NightModePolicy.SCHEDULE) {
                        draftTheme = appConfig.resolveActiveTheme(this)
                    }
                    AssistantWidgetProvider.updateAllWidgets(this)
                    refreshAppearanceUi()
                },
                draftNightEndHour,
                0,
                true
            ).also { it.show() }
        }

        pickDayThemeBtn.setOnClickListener { showStylePickerDialog(isDay = true) }
        pickNightThemeBtn.setOnClickListener { showStylePickerDialog(isDay = false) }

        findViewById<View>(R.id.row_color_bg).setOnClickListener {
            activeDialog?.dismiss()
            activeDialog = ColorPickerDialog.show(this, "Background color", draftTheme.backgroundColor) { color ->
                draftTheme = draftTheme.copy(backgroundColor = color)
                persistAppearanceLive()
                refreshAppearanceUi()
            }
        }
        findViewById<View>(R.id.row_color_surface).setOnClickListener {
            activeDialog?.dismiss()
            activeDialog = ColorPickerDialog.show(this, "Surface color", draftTheme.surfaceColor) { color ->
                draftTheme = draftTheme.copy(surfaceColor = color)
                persistAppearanceLive()
                refreshAppearanceUi()
            }
        }
        findViewById<View>(R.id.row_color_text).setOnClickListener {
            activeDialog?.dismiss()
            activeDialog = ColorPickerDialog.show(this, "Text color", draftTheme.textColor) { color ->
                draftTheme = draftTheme.copy(textColor = color)
                persistAppearanceLive()
                refreshAppearanceUi()
            }
        }
        findViewById<View>(R.id.row_color_accent).setOnClickListener {
            activeDialog?.dismiss()
            activeDialog = ColorPickerDialog.show(this, "Accent color", draftTheme.accentColor) { color ->
                draftTheme = draftTheme.copy(accentColor = color)
                persistAppearanceLive()
                refreshAppearanceUi()
            }
        }

        widgetAlphaSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                draftTheme = draftTheme.copy(widgetAlphaPercent = progress)
                widgetAlphaLabel.text = "${getString(R.string.label_widget_alpha)}: ${draftTheme.safeWidgetAlphaPercent}%"
                renderLivePreview()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                persistAppearanceLive()
            }
        })

        findViewById<Button>(R.id.btn_reset_style).setOnClickListener {
            draftTheme = appConfig.resetThemeToDefaults(draftTheme.style)
            AssistantWidgetProvider.updateAllWidgets(this)
            refreshAppearanceUi()
            Toast.makeText(this, "${draftTheme.style.displayName} defaults restored", Toast.LENGTH_SHORT).show()
        }

        allowAlarmsButton.setOnClickListener { openNotificationOrAlarmSettings() }

        loadValues()
        switchTab(SettingsTab.AI_KEYS)
    }

    override fun onResume() {
        super.onResume()
        refreshNotificationsStatus()
    }

    private fun switchTab(selected: SettingsTab) {
        for ((tab, button) in tabButtons) {
            val active = tab == selected
            if (active) {
                button.setBackgroundResource(R.drawable.bg_button_primary)
                button.setTextColor(getColor(R.color.accent_text))
                button.setTypeface(null, Typeface.BOLD)
            } else {
                button.setBackgroundResource(R.drawable.bg_button_ghost)
                button.setTextColor(getColor(R.color.text_primary))
                button.setTypeface(null, Typeface.NORMAL)
            }
        }
        for ((tab, panel) in tabPanels) {
            panel.visibility = if (tab == selected) View.VISIBLE else View.GONE
        }
        scrollSettings.scrollTo(0, 0)
    }

    private fun selectProvider(provider: AiProvider) {
        // Persist in-progress model/key/endpoint for the previous provider before switching
        saveProviderFieldsToConfig(draftProvider)
        draftProvider = provider
        appConfig.selectedProvider = provider
        refreshProviderUi()
        AssistantWidgetProvider.updateAllWidgets(this)
    }

    private fun saveProviderFieldsToConfig(provider: AiProvider) {
        if (::modelInput.isInitialized) {
            val enteredModel = modelInput.text.toString().trim()
            if (enteredModel.isNotEmpty()) {
                appConfig.setModelForProvider(provider, enteredModel)
            }
        }
        if (provider == AiProvider.CUSTOM && ::customEndpointInput.isInitialized) {
            val endpoint = customEndpointInput.text.toString().trim()
            if (endpoint.isNotEmpty()) {
                appConfig.customEndpointUrl = endpoint
            }
        }
        if (::apiKeyInput.isInitialized) {
            val newKey = apiKeyInput.text.toString().trim()
            if (newKey.isNotEmpty()) {
                secureKeyStore.saveApiKey(provider, newKey)
                apiKeyInput.setText("")
            }
        }
    }

    private fun refreshProviderUi() {
        for ((provider, button) in providerButtons) {
            val selected = provider == draftProvider
            if (selected) {
                button.setBackgroundResource(R.drawable.bg_button_primary)
                button.setTextColor(getColor(R.color.accent_text))
                button.setTypeface(null, Typeface.BOLD)
            } else {
                button.setBackgroundResource(R.drawable.bg_button_ghost)
                button.setTextColor(getColor(R.color.text_primary))
                button.setTypeface(null, Typeface.NORMAL)
            }
        }

        customEndpointLayout.visibility = if (draftProvider == AiProvider.CUSTOM) View.VISIBLE else View.GONE
        customEndpointInput.setText(appConfig.customEndpointUrl)

        val currentModel = appConfig.getModelForProvider(draftProvider)
        modelInput.setText(currentModel)
        renderModelPresets(draftProvider, currentModel)

        apiKeyLabel.text = "${draftProvider.displayName} API key"
        apiKeyInput.setText("")
        refreshKeyStatus()
    }

    private fun renderModelPresets(provider: AiProvider, selectedModel: String) {
        modelPresetsLayout.removeAllViews()
        if (provider.presetModels.isEmpty()) {
            modelPresetsLayout.visibility = View.GONE
            return
        }
        modelPresetsLayout.visibility = View.VISIBLE

        val dp4 = ThemeApplier.dpToPx(this, 4f)
        val dp8 = ThemeApplier.dpToPx(this, 8f)
        for (pair in provider.presetModels.chunked(2)) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp4 }
            }
            for (preset in pair) {
                val isSelected = preset == selectedModel
                val chip = Button(this).apply {
                    text = preset
                    isAllCaps = false
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    setPadding(dp8, dp4, dp8, dp4)
                    minHeight = 0
                    minimumHeight = 0
                    stateListAnimator = null
                    layoutParams = LinearLayout.LayoutParams(0, ThemeApplier.dpToPx(context, 34f), 1f).apply {
                        setMargins(dp4 / 2, 0, dp4 / 2, 0)
                    }
                    if (isSelected) {
                        setBackgroundResource(R.drawable.bg_button_primary)
                        setTextColor(getColor(R.color.accent_text))
                        setTypeface(null, Typeface.BOLD)
                    } else {
                        setBackgroundResource(R.drawable.bg_button_ghost)
                        setTextColor(getColor(R.color.text_primary))
                        setTypeface(null, Typeface.NORMAL)
                    }
                    setOnClickListener {
                        modelInput.setText(preset)
                        appConfig.setModelForProvider(provider, preset)
                        renderModelPresets(provider, preset)
                    }
                }
                row.addView(chip)
            }
            if (pair.size == 1) {
                row.addView(View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                })
            }
            modelPresetsLayout.addView(row)
        }
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(this, "No browser found to open $url", Toast.LENGTH_SHORT).show()
        }
    }

    private fun persistAppearanceLive() {
        appConfig.saveThemeForStyle(draftTheme)
        if (draftNightPolicy == NightModePolicy.MANUAL) {
            appConfig.selectedStyle = draftTheme.style
        }
        AssistantWidgetProvider.updateAllWidgets(this)
    }

    private fun refreshLanguageUi() {
        for ((language, button) in languageButtons) {
            val selected = language == draftLanguage
            if (selected) {
                button.setBackgroundResource(R.drawable.bg_button_primary)
                button.setTextColor(getColor(R.color.accent_text))
                button.setTypeface(null, Typeface.BOLD)
            } else {
                button.setBackgroundResource(R.drawable.bg_button_ghost)
                button.setTextColor(getColor(R.color.text_primary))
                button.setTypeface(null, Typeface.NORMAL)
            }
        }
    }

    private fun loadValues() {
        draftProvider = appConfig.selectedProvider
        refreshProviderUi()
        draftLanguage = appConfig.responseLanguage
        refreshLanguageUi()

        macInput.setText(appConfig.laptopMac)
        broadcastInput.setText(appConfig.wolBroadcastIp)
        portInput.setText(appConfig.wolPort.toString())
        defaultCityInput.setText(appConfig.defaultCity)
        includeHolidaysCheck.isChecked = appConfig.includeHolidayCalendars

        val scheduleConfig = scheduleRepository.loadConfig()
        scheduleRemindersCheck.isChecked = scheduleConfig.enabled
        scheduleMinutesInput.setText(scheduleConfig.remindMinutesBefore.toString())
        refreshNotificationsStatus()

        draftNightPolicy = appConfig.nightModePolicy
        draftDayStyle = appConfig.dayStyle
        draftNightStyle = appConfig.nightStyle
        draftNightStartHour = appConfig.nightStartHour
        draftNightEndHour = appConfig.nightEndHour
        draftTheme = appConfig.resolveActiveTheme(this)
        refreshAppearanceUi()
    }

    private fun refreshNotificationsStatus() {
        val notifOk = ReminderScheduler.canPostNotifications(this)
        val exactOk = ReminderScheduler.canScheduleExact(this)
        val notifLabel = if (notifOk) "Granted" else "Missing"
        val exactLabel = if (exactOk) "Allowed" else "Inexact fallback"
        notificationsStatusView.text = "Notifications: $notifLabel · Exact alarms: $exactLabel"
    }

    private fun openNotificationOrAlarmSettings() {
        val intent = when {
            !ReminderScheduler.canPostNotifications(this) -> {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                }
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !ReminderScheduler.canScheduleExact(this) -> {
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.parse("package:$packageName")
                }
            }
            else -> {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                }
            }
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "Unable to open system settings", Toast.LENGTH_SHORT).show()
        }
    }

    private fun refreshAppearanceUi(updateSeekBar: Boolean = true) {
        refreshDayNightUi()
        renderThemeGrid()

        bindSwatch(swatchBg, hexBg, draftTheme.backgroundColor)
        bindSwatch(swatchSurface, hexSurface, draftTheme.surfaceColor)
        bindSwatch(swatchText, hexText, draftTheme.textColor)
        bindSwatch(swatchAccent, hexAccent, draftTheme.accentColor)

        val alpha = draftTheme.safeWidgetAlphaPercent
        if (updateSeekBar) {
            widgetAlphaSeek.progress = alpha
        }
        widgetAlphaLabel.text = "${getString(R.string.label_widget_alpha)}: $alpha%"

        renderLivePreview()
    }

    private fun refreshDayNightUi() {
        dayNightActiveView.text = "Active: ${draftTheme.style.displayName}"

        for ((policy, button) in modeButtons) {
            val selected = policy == draftNightPolicy
            if (selected) {
                button.setBackgroundResource(R.drawable.bg_button_primary)
                button.setTextColor(getColor(R.color.accent_text))
                button.setTypeface(null, Typeface.BOLD)
            } else {
                button.setBackgroundResource(R.drawable.bg_button_ghost)
                button.setTextColor(getColor(R.color.text_primary))
                button.setTypeface(null, Typeface.NORMAL)
            }
        }

        scheduleHoursLayout.visibility = if (draftNightPolicy == NightModePolicy.SCHEDULE) View.VISIBLE else View.GONE
        nightStartHourBtn.text = String.format(Locale.US, "Start: %02d:00", draftNightStartHour)
        nightEndHourBtn.text = String.format(Locale.US, "End: %02d:00", draftNightEndHour)
        pickDayThemeBtn.text = "Day: ${draftDayStyle.displayName}"
        pickNightThemeBtn.text = "Night: ${draftNightStyle.displayName}"
    }

    private fun showStylePickerDialog(isDay: Boolean) {
        val styles = AssistantStyle.values()
        val labels = styles.map { style ->
            val tone = if (appConfig.getThemeForStyle(style).isLightBackground) "Light" else "Dark"
            "${style.displayName} ($tone)"
        }.toTypedArray()
        val currentSelection = if (isDay) draftDayStyle else draftNightStyle
        val checkedIndex = styles.indexOf(currentSelection).coerceAtLeast(0)

        activeDialog?.dismiss()
        activeDialog = AlertDialog.Builder(this)
            .setTitle(if (isDay) "Select Day Theme" else "Select Night Theme")
            .setSingleChoiceItems(labels, checkedIndex) { dialog, which ->
                val picked = styles[which]
                if (isDay) {
                    draftDayStyle = picked
                    appConfig.dayStyle = picked
                } else {
                    draftNightStyle = picked
                    appConfig.nightStyle = picked
                }
                if (draftNightPolicy != NightModePolicy.MANUAL) {
                    draftTheme = appConfig.resolveActiveTheme(this)
                }
                AssistantWidgetProvider.updateAllWidgets(this)
                refreshAppearanceUi()
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroy() {
        activeDialog?.dismiss()
        activeDialog = null
        super.onDestroy()
    }

    private fun renderThemeGrid() {
        themeGridLayout.removeAllViews()
        val dp2 = ThemeApplier.dpToPx(this, 2.5f)
        val dp4 = ThemeApplier.dpToPx(this, 4f)
        val dp6 = ThemeApplier.dpToPx(this, 6f)
        val dp8 = ThemeApplier.dpToPx(this, 8f)
        val dp10 = ThemeApplier.dpToPx(this, 10f)
        val dotSize = ThemeApplier.dpToPx(this, 10f)

        for (pair in AssistantStyle.values().toList().chunked(2)) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp8 }
            }

            for ((colIdx, style) in pair.withIndex()) {
                val isSelected = style == draftTheme.style
                val cardTheme = if (isSelected) draftTheme else appConfig.getThemeForStyle(style)
                val tf = ThemeApplier.typefaceFor(style)

                val ringFrame = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp2, dp2, dp2, dp2)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (colIdx == 0) marginEnd = dp4 else marginStart = dp4
                    }
                    if (isSelected) {
                        background = ThemeApplier.roundedDrawable(
                            context = this@SettingsActivity,
                            fillColor = Color.TRANSPARENT,
                            strokeColor = 0xFFE6E6EC.toInt(),
                            cornerRadiusDp = style.cornerRadiusDp + 3f,
                            strokeWidthDp = 2f
                        )
                    }
                }

                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp10, dp8, dp10, dp8)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    ThemeApplier.styleSurface(
                        view = this,
                        theme = cardTheme,
                        fillColor = cardTheme.backgroundColor,
                        cornerRadiusDp = style.cornerRadiusDp,
                        strokeWidthDp = style.borderWidthDp,
                        strokeColor = cardTheme.borderColor
                    )
                    setOnClickListener {
                        draftNightPolicy = NightModePolicy.MANUAL
                        appConfig.nightModePolicy = NightModePolicy.MANUAL
                        appConfig.selectedStyle = style
                        draftTheme = appConfig.getThemeForStyle(style)
                        persistAppearanceLive()
                        refreshAppearanceUi()
                    }
                }

                // Header row: Theme name + Light/Dark tag
                val titleRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp6 }
                }

                titleRow.addView(TextView(this).apply {
                    text = if (isSelected) "✓ ${style.displayName}" else style.displayName
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    setTextColor(cardTheme.textColor)
                    setTypeface(tf, Typeface.BOLD)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp4
                    }
                })

                val tagLabel = if (cardTheme.isLightBackground) "Light" else "Dark"
                titleRow.addView(TextView(this).apply {
                    text = tagLabel
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                    setTextColor(cardTheme.secondaryTextColor)
                    setTypeface(tf, Typeface.NORMAL)
                    setPadding(dp6, dp2 / 2, dp6, dp2 / 2)
                    background = ThemeApplier.roundedDrawable(
                        context = this@SettingsActivity,
                        fillColor = cardTheme.surfaceColor,
                        strokeColor = cardTheme.borderColor,
                        cornerRadiusDp = minOf(style.cornerRadiusDp, 10f),
                        strokeWidthDp = if (style.borderWidthDp > 0f) 1f else 0f
                    )
                })
                card.addView(titleRow)

                // Mini surface preview bar: font sample + bg/text/accent color dots
                val surfaceBar = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp8, dp6, dp8, dp6)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    ThemeApplier.styleSurface(
                        view = this,
                        theme = cardTheme,
                        fillColor = cardTheme.surfaceColor,
                        cornerRadiusDp = minOf(style.cornerRadiusDp, 12f),
                        strokeWidthDp = style.borderWidthDp,
                        strokeColor = cardTheme.borderColor
                    )
                }

                val fontSample = when (style) {
                    AssistantStyle.CONSOLE -> ">_ cli"
                    AssistantStyle.AMBER_PHOSPHOR -> "CRT >_"
                    AssistantStyle.BLUEPRINT -> "FIG.01"
                    AssistantStyle.PAPER -> "Aa · Serif"
                    AssistantStyle.NOIR -> "MONO"
                    AssistantStyle.AI_WEB, AssistantStyle.MINIMAL, AssistantStyle.SAKURA -> "Aa · Sans"
                }
                surfaceBar.addView(TextView(this).apply {
                    text = fontSample
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    setTextColor(cardTheme.accentColor)
                    setTypeface(tf, Typeface.BOLD)
                    maxLines = 1
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })

                val dots = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                for (dotColor in listOf(cardTheme.backgroundColor, cardTheme.textColor, cardTheme.accentColor)) {
                    dots.addView(View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(dotSize, dotSize).apply {
                            marginStart = dp4
                        }
                        background = ThemeApplier.roundedDrawable(
                            context = this@SettingsActivity,
                            fillColor = dotColor,
                            strokeColor = 0x66888888,
                            cornerRadiusDp = 5f,
                            strokeWidthDp = 0.75f
                        )
                    })
                }
                surfaceBar.addView(dots)
                card.addView(surfaceBar)

                ringFrame.addView(card)
                row.addView(ringFrame)
            }

            if (pair.size == 1) {
                row.addView(View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(0, 1, 1f).apply { marginStart = dp4 }
                })
            }
            themeGridLayout.addView(row)
        }
    }

    private fun bindSwatch(swatch: View, hexView: TextView, color: Int) {
        swatch.background = ThemeApplier.roundedDrawable(
            context = this,
            fillColor = color,
            strokeColor = 0x66888888,
            cornerRadiusDp = 4f,
            strokeWidthDp = 1f
        )
        hexView.text = ThemeConfig.formatHexColor(color)
    }

    private fun renderLivePreview() {
        val t = draftTheme
        val tf = ThemeApplier.typefaceFor(t.style)
        val dp4 = ThemeApplier.dpToPx(this, 4f)
        val dp6 = ThemeApplier.dpToPx(this, 6f)
        val dp8 = ThemeApplier.dpToPx(this, 8f)
        val dp10 = ThemeApplier.dpToPx(this, 10f)
        val dp12 = ThemeApplier.dpToPx(this, 12f)

        previewBg.removeAllViews()
        ThemeApplier.styleSurface(
            view = previewBg,
            theme = t,
            fillColor = t.backgroundColor,
            cornerRadiusDp = t.style.cornerRadiusDp,
            strokeWidthDp = if (t.style == AssistantStyle.SAKURA) 0f else t.style.borderWidthDp.coerceAtLeast(1f),
            strokeColor = t.borderColor
        )

        when (t.style) {
            AssistantStyle.CONSOLE -> {
                previewBg.addView(previewLabel("ai@device:~$   [ chat ]  [ notes ]", 11f, t.secondaryTextColor, tf))
                previewBg.addView(previewDivider(t.borderColor, dp4, dp6))
                previewBg.addView(previewLabel("> Weather in Kyiv?", 12f, t.accentColor, tf, bold = true))
                previewBg.addView(previewLabel("[OK] get_weather · 180ms", 11f, t.accentColor, tf))
                previewBg.addView(previewLabel("Kyiv: +4°C, light rain.", 12.5f, t.textColor, tf, bottomPad = dp8))
                previewBg.addView(previewDivider(t.borderColor, 0, dp6))
                val bar = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                bar.addView(previewLabel(">_ Ask...", 12f, t.hintTextColor, tf).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                bar.addView(previewLabel("[RUN]", 11.5f, t.accentColor, tf, bold = true))
                previewBg.addView(bar)
            }

            AssistantStyle.AI_WEB -> {
                val topRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, 0, 0, dp8)
                }
                topRow.addView(previewLabel("AI Assist", 12f, t.textColor, tf, bold = true).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                val segPill = TextView(this).apply {
                    text = "Chat  |  Notes"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    setTextColor(t.secondaryTextColor)
                    typeface = tf
                    setPadding(dp8, dp4, dp8, dp4)
                    background = ThemeApplier.roundedDrawable(this@SettingsActivity, t.surfaceColor, t.borderColor, 14f, 1f)
                }
                topRow.addView(segPill)
                previewBg.addView(topRow)

                val userRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.END
                    setPadding(0, 0, 0, dp8)
                }
                val bubble = TextView(this).apply {
                    text = "Weather in Kyiv?"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTextColor(t.textColor)
                    typeface = tf
                    setPadding(dp10, dp6, dp10, dp6)
                    background = ThemeApplier.roundedDrawable(this@SettingsActivity, t.userBubbleColor, t.borderColor, 16f, 1f)
                }
                userRow.addView(bubble)
                previewBg.addView(userRow)

                previewBg.addView(previewLabel("AI", 11f, t.secondaryTextColor, tf, bold = true, bottomPad = dp4))
                val toolChip = TextView(this).apply {
                    text = "get_weather · Kyiv: 4°C"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    setTextColor(t.accentColor)
                    typeface = tf
                    setPadding(dp8, dp4 / 2, dp8, dp4 / 2)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp4 }
                    background = ThemeApplier.roundedDrawable(
                        this@SettingsActivity,
                        ThemeConfig.blendColors(t.surfaceColor, t.accentColor, 0.14f),
                        cornerRadiusDp = 12f
                    )
                }
                previewBg.addView(toolChip)
                previewBg.addView(previewLabel("Kyiv: +4°C, light rain.", 12.5f, t.textColor, tf, bottomPad = dp8))

                val pillBar = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp12, dp6, dp6, dp6)
                    background = ThemeApplier.roundedDrawable(this@SettingsActivity, t.surfaceColor, t.borderColor, 22f, 1f)
                }
                pillBar.addView(previewLabel("Message AI...", 12f, t.hintTextColor, tf).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                val sendDot = TextView(this).apply {
                    text = "↑"
                    gravity = Gravity.CENTER
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setTextColor(t.contrastOnAccent)
                    setTypeface(tf, Typeface.BOLD)
                    setPadding(dp8, dp4 / 2, dp8, dp4 / 2)
                    background = ThemeApplier.roundedDrawable(this@SettingsActivity, t.accentColor, cornerRadiusDp = 16f)
                }
                pillBar.addView(sendDot)
                previewBg.addView(pillBar)
            }

            AssistantStyle.MINIMAL -> {
                previewBg.addView(previewLabel("Chat    Notes", 11.5f, t.textColor, tf, bold = true, bottomPad = dp10))
                previewBg.addView(previewLabel("Weather in Kyiv?", 12.5f, t.textColor, tf, bold = true, bottomPad = dp8))
                val replyRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, 0, 0, dp10)
                }
                val bar = View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ThemeApplier.dpToPx(this@SettingsActivity, 2f),
                        LinearLayout.LayoutParams.MATCH_PARENT
                    ).apply { marginEnd = dp8 }
                    setBackgroundColor(t.accentColor)
                }
                replyRow.addView(bar)
                replyRow.addView(previewLabel("Kyiv: +4°C, light rain.", 12.5f, t.textColor, tf))
                previewBg.addView(replyRow)
                previewBg.addView(previewDivider(t.borderColor, 0, dp6))
                val bottom = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                bottom.addView(previewLabel("Ask anything...", 12f, t.hintTextColor, tf).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                bottom.addView(previewLabel("→", 14f, t.accentColor, tf, bold = true))
                previewBg.addView(bottom)
            }

            AssistantStyle.PAPER -> {
                previewBg.addView(previewLabel("AI Notebook · ${t.safeWidgetAlphaPercent}%", 12f, t.textColor, tf, bold = true))
                previewBg.addView(previewDivider(t.textColor, dp4, dp8, heightDp = 1.5f))
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp10, dp8, dp10, dp8)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp8 }
                }
                ThemeApplier.styleSurface(card, t, fillColor = t.surfaceColor, cornerRadiusDp = 8f, strokeWidthDp = 1f)
                card.addView(previewLabel("PROMPT", 9.5f, t.secondaryTextColor, tf, bold = true))
                card.addView(previewLabel("Weather in Kyiv?", 12f, t.textColor, tf, bottomPad = dp6))
                card.addView(previewLabel("RESPONSE", 9.5f, t.accentColor, tf, bold = true))
                card.addView(previewLabel("Kyiv: +4°C, light rain.", 12.5f, t.textColor, tf))
                previewBg.addView(card)

                val formCard = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp10, dp6, dp6, dp6)
                }
                ThemeApplier.styleSurface(formCard, t, fillColor = t.surfaceColor, cornerRadiusDp = 8f, strokeWidthDp = 1f)
                formCard.addView(previewLabel("Write an entry...", 12f, t.hintTextColor, tf).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                val sendBtn = TextView(this).apply {
                    text = "→"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTextColor(t.contrastOnAccent)
                    setTypeface(tf, Typeface.BOLD)
                    setPadding(dp8, dp4 / 2, dp8, dp4 / 2)
                    background = ThemeApplier.roundedDrawable(this@SettingsActivity, t.accentColor, cornerRadiusDp = 6f)
                }
                formCard.addView(sendBtn)
                previewBg.addView(formCard)
            }

            AssistantStyle.AMBER_PHOSPHOR -> {
                previewBg.addView(previewLabel("CRT://AI-ASSIST          [CFG]", 11.5f, t.textColor, tf, bold = true))
                previewBg.addView(previewDivider(t.borderColor, dp4, dp6, heightDp = 2f))
                previewBg.addView(previewLabel("> Weather in Kyiv?", 12f, t.accentColor, tf, bold = true))
                val respCard = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp8, dp6, dp8, dp6)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = dp4
                        bottomMargin = dp6
                    }
                }
                ThemeApplier.styleSurface(respCard, t, fillColor = t.surfaceColor, cornerRadiusDp = 0f, strokeWidthDp = 2f)
                respCard.addView(previewLabel("[OK] get_weather · 180ms", 10.5f, t.accentColor, tf))
                respCard.addView(previewLabel("Kyiv: +4°C, light rain.", 12f, t.textColor, tf))
                previewBg.addView(respCard)
                val bar = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp8, dp4, dp8, dp4)
                }
                ThemeApplier.styleSurface(bar, t, fillColor = t.surfaceColor, cornerRadiusDp = 0f, strokeWidthDp = 2f)
                bar.addView(previewLabel("> CRT INPUT...", 11.5f, t.hintTextColor, tf).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                bar.addView(previewLabel("[RUN]", 11.5f, t.textColor, tf, bold = true))
                previewBg.addView(bar)
            }

            AssistantStyle.BLUEPRINT -> {
                previewBg.addView(previewLabel("SPEC // AI-ASSIST    FIG.01", 11f, t.accentColor, tf, bold = true))
                previewBg.addView(previewDivider(t.borderColor, dp4, dp6))
                val inCard = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp8, dp6, dp8, dp6)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp6 }
                }
                ThemeApplier.styleSurface(inCard, t, fillColor = t.userBubbleColor, cornerRadiusDp = 2f, strokeWidthDp = 1f)
                inCard.addView(previewLabel("SPEC // INPUT", 9.5f, t.accentColor, tf, bold = true))
                inCard.addView(previewLabel("Weather in Kyiv?", 12f, t.textColor, tf))
                previewBg.addView(inCard)
                val outCard = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp8, dp6, dp8, dp6)
                }
                ThemeApplier.styleSurface(outCard, t, fillColor = t.surfaceColor, cornerRadiusDp = 2f, strokeWidthDp = 1f)
                outCard.addView(previewLabel("SYS // READY", 9.5f, t.accentColor, tf, bold = true))
                outCard.addView(previewLabel("Kyiv: +4°C, light rain.", 12f, t.textColor, tf))
                previewBg.addView(outCard)
            }

            AssistantStyle.SAKURA -> {
                val userRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.END
                    setPadding(0, 0, 0, dp8)
                }
                val bubble = TextView(this).apply {
                    text = "Weather in Kyiv?"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTextColor(t.textColor)
                    typeface = tf
                    setPadding(dp10, dp6, dp10, dp6)
                    background = ThemeApplier.roundedDrawable(this@SettingsActivity, t.userBubbleColor, cornerRadiusDp = 20f)
                }
                userRow.addView(bubble)
                previewBg.addView(userRow)

                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp10, dp8, dp10, dp8)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp8 }
                    background = ThemeApplier.roundedDrawable(this@SettingsActivity, t.surfaceColor, cornerRadiusDp = 20f)
                }
                card.addView(previewLabel("AI", 10.5f, t.accentColor, tf, bold = true, bottomPad = dp4 / 2))
                card.addView(previewLabel("Kyiv: +4°C, light rain.", 12f, t.textColor, tf))
                previewBg.addView(card)

                val pillBar = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp12, dp6, dp6, dp6)
                    background = ThemeApplier.roundedDrawable(this@SettingsActivity, t.surfaceColor, cornerRadiusDp = 24f)
                }
                pillBar.addView(previewLabel("Message AI...", 12f, t.hintTextColor, tf).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                pillBar.addView(TextView(this).apply {
                    text = "↑"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    setTextColor(t.contrastOnAccent)
                    setTypeface(tf, Typeface.BOLD)
                    setPadding(dp8, dp4 / 2, dp8, dp4 / 2)
                    background = ThemeApplier.roundedDrawable(this@SettingsActivity, t.accentColor, cornerRadiusDp = 20f)
                })
                previewBg.addView(pillBar)
            }

            AssistantStyle.NOIR -> {
                previewBg.addView(previewLabel("AI ASSIST", 12f, t.textColor, tf, bold = true))
                previewBg.addView(previewDivider(t.borderColor, dp4, dp8))
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp10, dp8, dp10, dp8)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp8 }
                }
                ThemeApplier.styleSurface(card, t, fillColor = t.surfaceColor, cornerRadiusDp = 0f, strokeWidthDp = 1f)
                card.addView(previewLabel("USER", 9.5f, t.secondaryTextColor, tf, bold = true))
                card.addView(previewLabel("Weather in Kyiv?", 12f, t.textColor, tf, bottomPad = dp6))
                card.addView(previewLabel("ASSISTANT", 9.5f, t.secondaryTextColor, tf, bold = true))
                card.addView(previewLabel("Kyiv: +4°C, light rain.", 12f, t.textColor, tf))
                previewBg.addView(card)

                val bar = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp10, dp6, dp6, dp6)
                }
                ThemeApplier.styleSurface(bar, t, fillColor = t.surfaceColor, cornerRadiusDp = 0f, strokeWidthDp = 1f)
                bar.addView(previewLabel("Enter prompt...", 12f, t.hintTextColor, tf).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                bar.addView(TextView(this).apply {
                    text = "→"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTextColor(t.contrastOnAccent)
                    setTypeface(tf, Typeface.BOLD)
                    setPadding(dp8, dp4 / 2, dp8, dp4 / 2)
                    background = ThemeApplier.roundedDrawable(this@SettingsActivity, t.accentColor, cornerRadiusDp = 0f)
                })
                previewBg.addView(bar)
            }
        }
    }

    private fun previewLabel(
        text: String,
        sizeSp: Float,
        color: Int,
        tf: Typeface,
        bold: Boolean = false,
        bottomPad: Int = 0
    ): TextView = TextView(this).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        setTextColor(color)
        setTypeface(tf, if (bold) Typeface.BOLD else Typeface.NORMAL)
        if (bottomPad > 0) setPadding(0, 0, 0, bottomPad)
    }

    private fun previewDivider(color: Int, topMargin: Int, bottomMargin: Int, heightDp: Float = 1f): View =
        View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                maxOf(1, ThemeApplier.dpToPx(this@SettingsActivity, heightDp))
            ).apply {
                this.topMargin = topMargin
                this.bottomMargin = bottomMargin
            }
            setBackgroundColor(color)
        }

    private fun refreshKeyStatus() {
        val hasKey = secureKeyStore.hasApiKey(draftProvider)
        if (hasKey) {
            keyStatusView.setText(R.string.key_status_present)
        } else if (!draftProvider.requiresApiKey) {
            keyStatusView.text = "Status: optional for ${draftProvider.displayName} (no key saved)"
        } else {
            keyStatusView.setText(R.string.key_status_missing)
        }
    }

    private fun saveSettings() {
        val mac = macInput.text.toString().trim()
        try {
            WakeOnLan.parseMac(mac)
        } catch (_: IllegalArgumentException) {
            switchTab(SettingsTab.TOOLS)
            Toast.makeText(this, "Invalid MAC address", Toast.LENGTH_SHORT).show()
            return
        }

        val port = portInput.text.toString().trim().toIntOrNull()
        if (port == null || port !in 1..65535) {
            switchTab(SettingsTab.TOOLS)
            Toast.makeText(this, "Port must be between 1 and 65535", Toast.LENGTH_SHORT).show()
            return
        }

        appConfig.selectedProvider = draftProvider
        saveProviderFieldsToConfig(draftProvider)
        appConfig.responseLanguage = draftLanguage

        appConfig.laptopMac = mac
        appConfig.wolBroadcastIp = broadcastInput.text.toString()
        appConfig.wolPort = port
        appConfig.defaultCity = defaultCityInput.text.toString()
        appConfig.includeHolidayCalendars = includeHolidaysCheck.isChecked
        appConfig.nightModePolicy = draftNightPolicy
        appConfig.dayStyle = draftDayStyle
        appConfig.nightStyle = draftNightStyle
        appConfig.nightStartHour = draftNightStartHour
        appConfig.nightEndHour = draftNightEndHour
        appConfig.saveThemeForStyle(draftTheme)
        if (draftNightPolicy == NightModePolicy.MANUAL) {
            appConfig.selectedStyle = draftTheme.style
        }

        val scheduleConfig = scheduleRepository.loadConfig()
        val minutes = scheduleMinutesInput.text.toString().trim().toIntOrNull()?.coerceIn(0, 180)
            ?: scheduleConfig.remindMinutesBefore
        scheduleRepository.saveConfig(
            scheduleConfig.copy(
                enabled = scheduleRemindersCheck.isChecked,
                remindMinutesBefore = minutes
            )
        )
        ReminderScheduler.create(this).rescheduleAll()

        AssistantWidgetProvider.updateAllWidgets(this)

        refreshKeyStatus()
        Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        finish()
    }
}
