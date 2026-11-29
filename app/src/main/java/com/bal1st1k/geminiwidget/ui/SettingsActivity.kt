package com.bal1st1k.geminiwidget.ui

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.bal1st1k.geminiwidget.R
import com.bal1st1k.geminiwidget.config.AppConfig
import com.bal1st1k.geminiwidget.config.AssistantStyle
import com.bal1st1k.geminiwidget.config.ThemeConfig
import com.bal1st1k.geminiwidget.network.WakeOnLan
import com.bal1st1k.geminiwidget.security.SecureKeyStore
import com.bal1st1k.geminiwidget.widget.AssistantWidgetProvider

/**
 * Settings form for Gemini API key, Wake-on-LAN, default weather city, and live Appearance customization.
 */
class SettingsActivity : Activity() {

    private lateinit var appConfig: AppConfig
    private lateinit var secureKeyStore: SecureKeyStore

    private lateinit var keyStatusView: TextView
    private lateinit var apiKeyInput: EditText
    private lateinit var modelInput: EditText
    private lateinit var macInput: EditText
    private lateinit var broadcastInput: EditText
    private lateinit var portInput: EditText
    private lateinit var defaultCityInput: EditText

    private lateinit var styleButtons: Map<AssistantStyle, Button>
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
    private lateinit var previewCard: LinearLayout
    private lateinit var previewMeta: TextView
    private lateinit var previewUser: TextView
    private lateinit var previewReply: TextView
    private lateinit var previewBadge: TextView

    private lateinit var draftTheme: ThemeConfig

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        findViewById<View>(R.id.root_settings).applySystemAndImeInsets()

        appConfig = AppConfig(this)
        secureKeyStore = SecureKeyStore(this)

        keyStatusView = findViewById(R.id.txt_key_status)
        apiKeyInput = findViewById(R.id.edit_api_key)
        modelInput = findViewById(R.id.edit_model)
        macInput = findViewById(R.id.edit_mac)
        broadcastInput = findViewById(R.id.edit_broadcast)
        portInput = findViewById(R.id.edit_port)
        defaultCityInput = findViewById(R.id.edit_default_city)

        styleButtons = mapOf(
            AssistantStyle.CONSOLE to findViewById(R.id.btn_style_console),
            AssistantStyle.AI_WEB to findViewById(R.id.btn_style_ai_web),
            AssistantStyle.MINIMAL to findViewById(R.id.btn_style_minimal),
            AssistantStyle.PAPER to findViewById(R.id.btn_style_paper)
        )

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
        previewCard = findViewById(R.id.layout_preview_card)
        previewMeta = findViewById(R.id.txt_preview_meta)
        previewUser = findViewById(R.id.txt_preview_user)
        previewReply = findViewById(R.id.txt_preview_reply)
        previewBadge = findViewById(R.id.txt_preview_badge)

        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<Button>(R.id.btn_clear_key).setOnClickListener {
            secureKeyStore.clearApiKey()
            refreshKeyStatus()
            Toast.makeText(this, "API key cleared", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btn_save).setOnClickListener { saveSettings() }

        for ((style, button) in styleButtons) {
            button.setOnClickListener {
                draftTheme = appConfig.getThemeForStyle(style)
                refreshAppearanceUi()
            }
        }

        findViewById<View>(R.id.row_color_bg).setOnClickListener {
            ColorPickerDialog.show(this, "Background color", draftTheme.backgroundColor) { color ->
                draftTheme = draftTheme.copy(backgroundColor = color)
                refreshAppearanceUi()
            }
        }
        findViewById<View>(R.id.row_color_surface).setOnClickListener {
            ColorPickerDialog.show(this, "Surface color", draftTheme.surfaceColor) { color ->
                draftTheme = draftTheme.copy(surfaceColor = color)
                refreshAppearanceUi()
            }
        }
        findViewById<View>(R.id.row_color_text).setOnClickListener {
            ColorPickerDialog.show(this, "Text color", draftTheme.textColor) { color ->
                draftTheme = draftTheme.copy(textColor = color)
                refreshAppearanceUi()
            }
        }
        findViewById<View>(R.id.row_color_accent).setOnClickListener {
            ColorPickerDialog.show(this, "Accent color", draftTheme.accentColor) { color ->
                draftTheme = draftTheme.copy(accentColor = color)
                refreshAppearanceUi()
            }
        }

        widgetAlphaSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                draftTheme = draftTheme.copy(widgetAlphaPercent = progress)
                refreshAppearanceUi()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })

        findViewById<Button>(R.id.btn_reset_style).setOnClickListener {
            draftTheme = appConfig.resetThemeToDefaults(draftTheme.style)
            AssistantWidgetProvider.updateAllWidgets(this)
            refreshAppearanceUi()
            Toast.makeText(this, "${draftTheme.style.displayName} defaults restored", Toast.LENGTH_SHORT).show()
        }

        loadValues()
    }

    private fun loadValues() {
        refreshKeyStatus()
        modelInput.setText(appConfig.model)
        macInput.setText(appConfig.laptopMac)
        broadcastInput.setText(appConfig.wolBroadcastIp)
        portInput.setText(appConfig.wolPort.toString())
        defaultCityInput.setText(appConfig.defaultCity)
        draftTheme = appConfig.themeConfig
        refreshAppearanceUi()
    }

    private fun refreshAppearanceUi() {
        for ((style, button) in styleButtons) {
            val selected = style == draftTheme.style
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

        bindSwatch(swatchBg, hexBg, draftTheme.backgroundColor)
        bindSwatch(swatchSurface, hexSurface, draftTheme.surfaceColor)
        bindSwatch(swatchText, hexText, draftTheme.textColor)
        bindSwatch(swatchAccent, hexAccent, draftTheme.accentColor)

        val alpha = draftTheme.safeWidgetAlphaPercent
        widgetAlphaSeek.progress = alpha
        widgetAlphaLabel.text = "${getString(R.string.label_widget_alpha)}: $alpha%"

        renderLivePreview()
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
        ThemeApplier.styleSurface(
            view = previewBg,
            theme = t,
            fillColor = t.backgroundColor,
            cornerRadiusDp = t.style.cornerRadiusDp,
            strokeWidthDp = 1f,
            strokeColor = t.borderColor
        )
        ThemeApplier.styleSurface(
            view = previewCard,
            theme = t,
            fillColor = t.surfaceColor,
            cornerRadiusDp = t.style.cornerRadiusDp,
            strokeWidthDp = t.style.borderWidthDp,
            strokeColor = t.borderColor
        )

        previewMeta.text = "${t.style.displayName} · ${t.safeWidgetAlphaPercent}% widget opacity"
        ThemeApplier.styleText(previewMeta, t, secondary = true)

        previewUser.text = when (t.style) {
            AssistantStyle.CONSOLE -> "> Weather in Kyiv?"
            AssistantStyle.AI_WEB -> "Weather in Kyiv?"
            AssistantStyle.MINIMAL -> "Weather in Kyiv?"
            AssistantStyle.PAPER -> "Prompt: Weather in Kyiv?"
        }
        previewUser.setTextColor(
            if (t.style == AssistantStyle.CONSOLE || t.style == AssistantStyle.MINIMAL) {
                t.accentColor
            } else {
                t.secondaryTextColor
            }
        )
        previewUser.typeface = ThemeApplier.typefaceFor(t.style)

        previewReply.text = "Kyiv: +4°C, light rain."
        ThemeApplier.styleText(previewReply, t)

        previewBadge.background = ThemeApplier.roundedDrawable(
            context = this,
            fillColor = t.accentColor,
            cornerRadiusDp = t.style.cornerRadiusDp
        )
        previewBadge.setTextColor(t.contrastOnAccent)
        previewBadge.setTypeface(ThemeApplier.typefaceFor(t.style), Typeface.BOLD)
    }

    private fun refreshKeyStatus() {
        keyStatusView.setText(
            if (secureKeyStore.hasApiKey()) {
                R.string.key_status_present
            } else {
                R.string.key_status_missing
            }
        )
    }

    private fun saveSettings() {
        val mac = macInput.text.toString().trim()
        try {
            WakeOnLan.parseMac(mac)
        } catch (_: IllegalArgumentException) {
            Toast.makeText(this, "Invalid MAC address", Toast.LENGTH_SHORT).show()
            return
        }

        val port = portInput.text.toString().trim().toIntOrNull()
        if (port == null || port !in 1..65535) {
            Toast.makeText(this, "Port must be between 1 and 65535", Toast.LENGTH_SHORT).show()
            return
        }

        val newApiKey = apiKeyInput.text.toString().trim()
        if (newApiKey.isNotEmpty()) {
            secureKeyStore.saveApiKey(newApiKey)
            apiKeyInput.setText("")
        }

        appConfig.model = modelInput.text.toString()
        appConfig.laptopMac = mac
        appConfig.wolBroadcastIp = broadcastInput.text.toString()
        appConfig.wolPort = port
        appConfig.defaultCity = defaultCityInput.text.toString()
        appConfig.themeConfig = draftTheme

        AssistantWidgetProvider.updateAllWidgets(this)

        refreshKeyStatus()
        Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        finish()
    }
}
