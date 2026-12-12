package com.bal1st1k.geminiwidget.ui

import android.app.Activity
import android.app.Dialog
import android.graphics.Typeface
import android.os.Bundle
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
import com.bal1st1k.geminiwidget.config.NightModePolicy
import com.bal1st1k.geminiwidget.config.ResponseLanguage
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
    private lateinit var aiKeysSection: SettingsAiKeysSection
    private lateinit var appearanceSection: SettingsAppearanceSection
    private lateinit var toolsScheduleSection: SettingsToolsScheduleSection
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
    private lateinit var previewRenderer: SettingsPreviewRenderer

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
        previewRenderer = SettingsPreviewRenderer(previewBg)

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



        aiKeysSection = SettingsAiKeysSection(
            appConfig = appConfig,
            secureKeyStore = secureKeyStore,
            providerButtons = providerButtons,
            customEndpointLayout = customEndpointLayout,
            customEndpointInput = customEndpointInput,
            modelPresetsLayout = modelPresetsLayout,
            modelInput = modelInput,
            apiKeyLabel = apiKeyLabel,
            keyStatusView = keyStatusView,
            apiKeyInput = apiKeyInput,
            languageButtons = languageButtons,
            clearKeyButton = findViewById(R.id.btn_clear_key),
            keyLinks = mapOf(
                AiProvider.GEMINI to findViewById(R.id.link_key_gemini),
                AiProvider.GROQ to findViewById(R.id.link_key_groq),
                AiProvider.OPENROUTER to findViewById(R.id.link_key_openrouter)
            ),
            onProviderChanged = { AssistantWidgetProvider.updateAllWidgets(this) }
        )
        appearanceSection = SettingsAppearanceSection(
            appConfig = appConfig,
            renderer = previewRenderer,
            dayNightActiveView = dayNightActiveView,
            modeButtons = modeButtons,
            scheduleHoursLayout = scheduleHoursLayout,
            nightStartHourBtn = nightStartHourBtn,
            nightEndHourBtn = nightEndHourBtn,
            pickDayThemeBtn = pickDayThemeBtn,
            pickNightThemeBtn = pickNightThemeBtn,
            themeGridLayout = themeGridLayout,
            swatches = mapOf(
                "background" to (swatchBg to hexBg),
                "surface" to (swatchSurface to hexSurface),
                "text" to (swatchText to hexText),
                "accent" to (swatchAccent to hexAccent)
            ),
            widgetAlphaLabel = widgetAlphaLabel,
            widgetAlphaSeek = widgetAlphaSeek,
            previewBg = previewBg,
            colorRows = mapOf(
                "background" to findViewById(R.id.row_color_bg),
                "surface" to findViewById(R.id.row_color_surface),
                "text" to findViewById(R.id.row_color_text),
                "accent" to findViewById(R.id.row_color_accent)
            ),
            resetButton = findViewById(R.id.btn_reset_style),
            dismissActiveDialog = { activeDialog?.dismiss() },
            onDialogCreated = { activeDialog = it },
            updateWidgets = { AssistantWidgetProvider.updateAllWidgets(this) }
        )
        toolsScheduleSection = SettingsToolsScheduleSection(
            appConfig = appConfig,
            scheduleRepository = scheduleRepository,
            macInput = macInput,
            broadcastInput = broadcastInput,
            portInput = portInput,
            defaultCityInput = defaultCityInput,
            includeHolidaysCheck = includeHolidaysCheck,
            notificationsStatusView = notificationsStatusView,
            allowAlarmsButton = allowAlarmsButton,
            scheduleRemindersCheck = scheduleRemindersCheck,
            scheduleMinutesInput = scheduleMinutesInput,
            selectToolsTab = { switchTab(SettingsTab.TOOLS) }
        )

        aiKeysSection.load()
        appearanceSection.load()
        toolsScheduleSection.load()
        switchTab(SettingsTab.AI_KEYS)
    }

    override fun onResume() {
        super.onResume()
        toolsScheduleSection.refreshPermissionStatus()
    }

    override fun onDestroy() {
        activeDialog?.dismiss()
        activeDialog = null
        super.onDestroy()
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

    private fun saveSettings() {
        if (!toolsScheduleSection.save()) return
        appConfig.selectedProvider = aiKeysSection.draftProvider
        aiKeysSection.saveProviderFieldsToConfig()
        appConfig.responseLanguage = aiKeysSection.draftLanguage
        appearanceSection.save()
        AssistantWidgetProvider.updateAllWidgets(this)
        aiKeysSection.refreshKeyStatus()
        Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        finish()
    }
}