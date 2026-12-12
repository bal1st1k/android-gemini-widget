package com.bal1st1k.geminiwidget.ui

import android.app.AlertDialog
import android.app.Dialog
import android.app.TimePickerDialog
import android.content.Context
import android.graphics.Typeface
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.bal1st1k.geminiwidget.R
import com.bal1st1k.geminiwidget.config.AppConfig
import com.bal1st1k.geminiwidget.config.AssistantStyle
import com.bal1st1k.geminiwidget.config.NightModePolicy
import com.bal1st1k.geminiwidget.config.ThemeConfig
import com.bal1st1k.geminiwidget.widget.AssistantWidgetProvider
import java.util.Locale

class SettingsAppearanceSection(
    private val appConfig: AppConfig,
    private val renderer: SettingsPreviewRenderer,
    private val dayNightActiveView: TextView,
    private val modeButtons: Map<NightModePolicy, Button>,
    private val scheduleHoursLayout: View,
    private val nightStartHourBtn: Button,
    private val nightEndHourBtn: Button,
    private val pickDayThemeBtn: Button,
    private val pickNightThemeBtn: Button,
    private val themeGridLayout: LinearLayout,
    private val swatches: Map<String, Pair<View, TextView>>,
    private val widgetAlphaLabel: TextView,
    private val widgetAlphaSeek: SeekBar,
    private val previewBg: LinearLayout,
    private val colorRows: Map<String, View>,
    private val resetButton: View,
    private val dismissActiveDialog: () -> Unit,
    private val onDialogCreated: (Dialog) -> Unit,
    private val updateWidgets: () -> Unit
) {
    private val context: Context
        get() = previewBg.context

    lateinit var draftTheme: ThemeConfig
        private set
    var draftNightPolicy = NightModePolicy.MANUAL
        private set
    private var draftDayStyle = AssistantStyle.SAKURA
    private var draftNightStyle = AssistantStyle.NOIR
    private var draftNightStartHour = AppConfig.DEFAULT_NIGHT_START_HOUR
    private var draftNightEndHour = AppConfig.DEFAULT_NIGHT_END_HOUR

    init {
        modeButtons.forEach { (policy, button) ->
            button.setOnClickListener {
                draftNightPolicy = policy
                appConfig.nightModePolicy = policy
                draftTheme = appConfig.resolveActiveTheme(context)
                updateWidgets()
                refreshAppearanceUi()
            }
        }
        nightStartHourBtn.setOnClickListener { showTimePicker(isStart = true) }
        nightEndHourBtn.setOnClickListener { showTimePicker(isStart = false) }
        pickDayThemeBtn.setOnClickListener { showStylePicker(isDay = true) }
        pickNightThemeBtn.setOnClickListener { showStylePicker(isDay = false) }
        colorRows.forEach { (key, row) ->
            row.setOnClickListener {
                dismissActiveDialog()
                val color = when (key) {
                    "background" -> draftTheme.backgroundColor
                    "surface" -> draftTheme.surfaceColor
                    "text" -> draftTheme.textColor
                    else -> draftTheme.accentColor
                }
                val title = when (key) {
                    "background" -> "Background color"
                    "surface" -> "Surface color"
                    "text" -> "Text color"
                    else -> "Accent color"
                }
                onDialogCreated(ColorPickerDialog.show(context, title, color) { picked ->
                    draftTheme = when (key) {
                        "background" -> draftTheme.copy(backgroundColor = picked)
                        "surface" -> draftTheme.copy(surfaceColor = picked)
                        "text" -> draftTheme.copy(textColor = picked)
                        else -> draftTheme.copy(accentColor = picked)
                    }
                    persistAppearanceLive()
                    refreshAppearanceUi()
                })
            }
        }
        widgetAlphaSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                draftTheme = draftTheme.copy(widgetAlphaPercent = progress)
                widgetAlphaLabel.text = "${context.getString(R.string.label_widget_alpha)}: ${draftTheme.safeWidgetAlphaPercent}%"
                renderer.renderLivePreview(previewBg, draftTheme)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = persistAppearanceLive()
        })
        resetButton.setOnClickListener {
            draftTheme = appConfig.resetThemeToDefaults(draftTheme.style)
            updateWidgets()
            refreshAppearanceUi()
            Toast.makeText(context, "${draftTheme.style.displayName} defaults restored", Toast.LENGTH_SHORT).show()
        }
    }

    fun load() {
        draftNightPolicy = appConfig.nightModePolicy
        draftDayStyle = appConfig.dayStyle
        draftNightStyle = appConfig.nightStyle
        draftNightStartHour = appConfig.nightStartHour
        draftNightEndHour = appConfig.nightEndHour
        draftTheme = appConfig.resolveActiveTheme(context)
        refreshAppearanceUi()
    }

    fun save() {
        appConfig.nightModePolicy = draftNightPolicy
        appConfig.dayStyle = draftDayStyle
        appConfig.nightStyle = draftNightStyle
        appConfig.nightStartHour = draftNightStartHour
        appConfig.nightEndHour = draftNightEndHour
        appConfig.saveThemeForStyle(draftTheme)
        if (draftNightPolicy == NightModePolicy.MANUAL) appConfig.selectedStyle = draftTheme.style
    }

    private fun showTimePicker(isStart: Boolean) {
        dismissActiveDialog()
        val hour = if (isStart) draftNightStartHour else draftNightEndHour
        onDialogCreated(TimePickerDialog(context, { _, hourOfDay, _ ->
            if (isStart) {
                draftNightStartHour = hourOfDay.coerceIn(0, 23)
                appConfig.nightStartHour = draftNightStartHour
            } else {
                draftNightEndHour = hourOfDay.coerceIn(0, 23)
                appConfig.nightEndHour = draftNightEndHour
            }
            if (draftNightPolicy == NightModePolicy.SCHEDULE) draftTheme = appConfig.resolveActiveTheme(context)
            updateWidgets()
            refreshAppearanceUi()
        }, hour, 0, true).also { it.show() })
    }

    private fun showStylePicker(isDay: Boolean) {
        val styles = AssistantStyle.values()
        val labels = styles.map { style ->
            val tone = if (appConfig.getThemeForStyle(style).isLightBackground) "Light" else "Dark"
            "${style.displayName} ($tone)"
        }.toTypedArray()
        val current = if (isDay) draftDayStyle else draftNightStyle
        val checkedIndex = styles.indexOf(current).coerceAtLeast(0)
        dismissActiveDialog()
        val dialog = AlertDialog.Builder(context)
            .setTitle(if (isDay) "Select Day Theme" else "Select Night Theme")
            .setSingleChoiceItems(labels, checkedIndex) { selectedDialog, which ->
                val picked = styles[which]
                if (isDay) {
                    draftDayStyle = picked
                    appConfig.dayStyle = picked
                } else {
                    draftNightStyle = picked
                    appConfig.nightStyle = picked
                }
                if (draftNightPolicy != NightModePolicy.MANUAL) draftTheme = appConfig.resolveActiveTheme(context)
                updateWidgets()
                refreshAppearanceUi()
                selectedDialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
        onDialogCreated(dialog)
    }

    private fun persistAppearanceLive() {
        appConfig.saveThemeForStyle(draftTheme)
        if (draftNightPolicy == NightModePolicy.MANUAL) appConfig.selectedStyle = draftTheme.style
        updateWidgets()
    }

    private fun refreshAppearanceUi(updateSeekBar: Boolean = true) {
        dayNightActiveView.text = "Active: ${draftTheme.style.displayName}"
        modeButtons.forEach { (policy, button) ->
            val selected = policy == draftNightPolicy
            button.setBackgroundResource(if (selected) R.drawable.bg_button_primary else R.drawable.bg_button_ghost)
            button.setTextColor(context.getColor(if (selected) R.color.accent_text else R.color.text_primary))
            button.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
        }
        scheduleHoursLayout.visibility = if (draftNightPolicy == NightModePolicy.SCHEDULE) View.VISIBLE else View.GONE
        nightStartHourBtn.text = String.format(Locale.US, "Start: %02d:00", draftNightStartHour)
        nightEndHourBtn.text = String.format(Locale.US, "End: %02d:00", draftNightEndHour)
        pickDayThemeBtn.text = "Day: ${draftDayStyle.displayName}"
        pickNightThemeBtn.text = "Night: ${draftNightStyle.displayName}"
        renderer.renderThemeGrid(themeGridLayout, draftTheme, appConfig) { style ->
            draftNightPolicy = NightModePolicy.MANUAL
            appConfig.nightModePolicy = NightModePolicy.MANUAL
            appConfig.selectedStyle = style
            draftTheme = appConfig.getThemeForStyle(style)
            persistAppearanceLive()
            refreshAppearanceUi()
        }
        swatches.forEach { (key, pair) ->
            val color = when (key) {
                "background" -> draftTheme.backgroundColor
                "surface" -> draftTheme.surfaceColor
                "text" -> draftTheme.textColor
                else -> draftTheme.accentColor
            }
            renderer.bindSwatch(pair.first, pair.second, color)
        }
        val alpha = draftTheme.safeWidgetAlphaPercent
        if (updateSeekBar) widgetAlphaSeek.progress = alpha
        widgetAlphaLabel.text = "${context.getString(R.string.label_widget_alpha)}: $alpha%"
        renderer.renderLivePreview(previewBg, draftTheme)
    }
}