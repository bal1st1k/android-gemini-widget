package com.bal1st1k.geminiwidget.ui

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.bal1st1k.geminiwidget.R
import com.bal1st1k.geminiwidget.config.AppConfig
import com.bal1st1k.geminiwidget.config.AssistantStyle
import com.bal1st1k.geminiwidget.config.ThemeConfig
import com.bal1st1k.geminiwidget.gemini.AssistantRunner

internal data class MainChromeBindings(
    val headerLayout: LinearLayout,
    val dividerHeader: View,
    val tabsWrapper: LinearLayout,
    val tabsLayout: LinearLayout,
    val dividerTabs: View,
    val titleView: TextView,
    val statusView: TextView,
    val scrollOutput: ScrollView,
    val messagesLayout: LinearLayout,
    val scrollNotes: ScrollView,
    val notesLayout: LinearLayout,
    val dividerInputTop: View,
    val inputOuter: LinearLayout,
    val inputBar: LinearLayout,
    val inputPrefixView: TextView,
    val commandInput: EditText,
    val chatTabButton: Button,
    val notesTabButton: Button,
    val dayNightButton: Button,
    val settingsButton: Button,
    val micButton: Button,
    val sendButton: Button
)

internal class MainChromeApplier(
    private val activity: Activity,
    private val appConfig: AppConfig,
    private val assistantRunner: AssistantRunner,
    private val session: ChatSessionController,
    private val bindings: MainChromeBindings,
    private val isChatSelected: () -> Boolean
) {
    fun updateTabStyles(theme: ThemeConfig) {
        ThemeApplier.styleTabButton(bindings.chatTabButton, isChatSelected(), theme)
        ThemeApplier.styleTabButton(bindings.notesTabButton, !isChatSelected(), theme)
    }

    fun updateStatusText() {
        val theme = appConfig.resolveActiveTheme(activity)
        val hasKey = assistantRunner.hasApiKey()
        val statusView = bindings.statusView

        when (theme.style) {
            AssistantStyle.AI_WEB, AssistantStyle.MINIMAL, AssistantStyle.SAKURA -> {
                if (session.isBusy) {
                    statusView.visibility = View.VISIBLE
                    statusView.text = activity.getString(R.string.status_thinking)
                    statusView.setTextColor(theme.secondaryTextColor)
                } else if (session.hasLastError) {
                    statusView.visibility = View.VISIBLE
                    statusView.text = session.lastErrorMessage.ifBlank { "Error" }
                    statusView.setTextColor(theme.errorColor)
                } else {
                    statusView.visibility = View.GONE
                }
            }

            AssistantStyle.CONSOLE -> {
                statusView.visibility = View.VISIBLE
                val tag = when {
                    session.isBusy -> "THINKING..."
                    session.hasLastError -> "ERROR"
                    hasKey -> "READY"
                    else -> "NO_API_KEY"
                }
                statusView.text = "[$tag] · ${appConfig.model} · ${appConfig.defaultCity}"
                statusView.setTextColor(if (session.hasLastError) theme.errorColor else theme.secondaryTextColor)
            }

            AssistantStyle.PAPER -> {
                statusView.visibility = View.VISIBLE
                val state = when {
                    session.isBusy -> activity.getString(R.string.status_thinking)
                    session.hasLastError -> "Error: ${session.lastErrorMessage}"
                    hasKey -> activity.getString(R.string.status_ready)
                    else -> activity.getString(R.string.status_no_key)
                }
                statusView.text = "Status: $state"
                statusView.setTextColor(if (session.hasLastError) theme.errorColor else theme.secondaryTextColor)
            }

            AssistantStyle.AMBER_PHOSPHOR -> {
                statusView.visibility = View.VISIBLE
                val tag = when {
                    session.isBusy -> "BUSY"
                    session.hasLastError -> "ERR"
                    hasKey -> "OK"
                    else -> "NO_KEY"
                }
                statusView.text = "[$tag] · ${appConfig.model} · ${appConfig.defaultCity}"
                statusView.setTextColor(if (session.hasLastError) theme.errorColor else theme.accentColor)
            }

            AssistantStyle.BLUEPRINT -> {
                statusView.visibility = View.VISIBLE
                val tag = when {
                    session.isBusy -> "SYS // BUSY"
                    session.hasLastError -> "SYS // ERR"
                    hasKey -> "SYS // READY"
                    else -> "SYS // NO_KEY"
                }
                statusView.text = "$tag · ${appConfig.model}"
                statusView.setTextColor(if (session.hasLastError) theme.errorColor else theme.accentColor)
            }

            AssistantStyle.NOIR -> {
                statusView.visibility = View.VISIBLE
                val state = when {
                    session.isBusy -> "PROCESSING"
                    session.hasLastError -> "ERROR: ${session.lastErrorMessage}"
                    hasKey -> "READY"
                    else -> "NO API KEY"
                }
                statusView.text = "● $state · ${appConfig.model}"
                statusView.setTextColor(if (session.hasLastError) theme.errorColor else theme.secondaryTextColor)
            }
        }
    }

    fun applyHeaderAndTabsChrome(theme: ThemeConfig) {
        val tf = ThemeApplier.typefaceFor(theme.style)
        val hPad = ThemeApplier.dpToPx(activity, when (theme.style) {
            AssistantStyle.CONSOLE, AssistantStyle.AMBER_PHOSPHOR -> 12f
            AssistantStyle.BLUEPRINT -> 14f
            AssistantStyle.AI_WEB, AssistantStyle.SAKURA, AssistantStyle.NOIR -> 16f
            AssistantStyle.MINIMAL, AssistantStyle.PAPER -> 20f
        })
        val topPad = ThemeApplier.dpToPx(activity, if (theme.style == AssistantStyle.CONSOLE || theme.style == AssistantStyle.AMBER_PHOSPHOR) 8f else 12f)
        val bottomPad = ThemeApplier.dpToPx(activity, if (theme.style == AssistantStyle.CONSOLE || theme.style == AssistantStyle.AMBER_PHOSPHOR) 6f else 8f)
        val b = bindings
        b.headerLayout.setPadding(hPad, topPad, hPad, bottomPad)

        val compactNight = if (theme.isLightBackground) "[NGT]" else "[DAY]"
        val fullNight = if (theme.isLightBackground) "☾ Night" else "☀\uFE0E Day"
        when (theme.style) {
            AssistantStyle.CONSOLE -> {
                b.titleView.text = "ai@device:~$"; b.titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                b.titleView.setTextColor(theme.accentColor); b.titleView.setTypeface(tf, Typeface.BOLD); b.titleView.letterSpacing = 0f
                b.dayNightButton.text = compactNight; ThemeApplier.styleTextOnlyButton(b.dayNightButton, theme, textColor = theme.secondaryTextColor)
                b.settingsButton.text = "[cfg]"; ThemeApplier.styleTextOnlyButton(b.settingsButton, theme, textColor = theme.secondaryTextColor)
                b.dividerHeader.visibility = View.VISIBLE; b.dividerHeader.setBackgroundColor(theme.borderColor)
                b.dividerHeader.layoutParams = b.dividerHeader.layoutParams.apply { height = maxOf(1, ThemeApplier.dpToPx(activity, 1f)) }
                b.tabsWrapper.setPadding(hPad, ThemeApplier.dpToPx(activity, 4f), hPad, ThemeApplier.dpToPx(activity, 4f))
                b.tabsLayout.setBackgroundColor(Color.TRANSPARENT); b.tabsLayout.setPadding(0, 0, 0, 0); b.dividerTabs.visibility = View.GONE
                b.chatTabButton.text = "[ chat ]"; b.notesTabButton.text = "[ notes ]"
            }
            AssistantStyle.AI_WEB -> {
                b.titleView.text = activity.getString(R.string.app_name); b.titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f); ThemeApplier.styleText(b.titleView, theme, bold = true)
                b.dayNightButton.text = fullNight; ThemeApplier.styleGhostButton(b.dayNightButton, theme, cornerRadiusDp = 16f)
                b.settingsButton.text = activity.getString(R.string.btn_settings); ThemeApplier.styleGhostButton(b.settingsButton, theme, cornerRadiusDp = 16f)
                b.dividerHeader.visibility = View.GONE; b.dividerTabs.visibility = View.GONE
                b.tabsWrapper.setPadding(hPad, 0, hPad, ThemeApplier.dpToPx(activity, 8f)); ThemeApplier.styleSurface(b.tabsLayout, theme, theme.surfaceColor, 20f, 1f, theme.borderColor)
                val seg = ThemeApplier.dpToPx(activity, 3f); b.tabsLayout.setPadding(seg, seg, seg, seg)
                b.chatTabButton.text = activity.getString(R.string.btn_chat); b.notesTabButton.text = activity.getString(R.string.btn_notes)
            }
            AssistantStyle.MINIMAL -> {
                b.titleView.text = activity.getString(R.string.app_name); b.titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f); ThemeApplier.styleText(b.titleView, theme)
                b.dayNightButton.text = fullNight; ThemeApplier.styleTextOnlyButton(b.dayNightButton, theme, textColor = theme.secondaryTextColor)
                b.settingsButton.text = activity.getString(R.string.btn_settings); ThemeApplier.styleTextOnlyButton(b.settingsButton, theme, textColor = theme.secondaryTextColor)
                b.dividerHeader.visibility = View.GONE; b.dividerTabs.visibility = View.GONE
                b.tabsWrapper.setPadding(hPad, 0, hPad, ThemeApplier.dpToPx(activity, 8f)); b.tabsLayout.setBackgroundColor(Color.TRANSPARENT); b.tabsLayout.setPadding(0, 0, 0, 0)
                b.chatTabButton.text = activity.getString(R.string.btn_chat); b.notesTabButton.text = activity.getString(R.string.btn_notes)
            }
            AssistantStyle.PAPER -> {
                b.titleView.text = "AI Notebook"; b.titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f); ThemeApplier.styleText(b.titleView, theme, bold = true)
                b.dayNightButton.text = fullNight; ThemeApplier.styleTextOnlyButton(b.dayNightButton, theme, textColor = theme.secondaryTextColor)
                b.settingsButton.text = activity.getString(R.string.btn_settings); ThemeApplier.styleTextOnlyButton(b.settingsButton, theme, textColor = theme.secondaryTextColor)
                b.dividerHeader.visibility = View.VISIBLE; b.dividerHeader.setBackgroundColor(theme.textColor); b.dividerHeader.layoutParams = b.dividerHeader.layoutParams.apply { height = maxOf(1, ThemeApplier.dpToPx(activity, 1.5f)) }
                b.tabsWrapper.setPadding(hPad, ThemeApplier.dpToPx(activity, 6f), hPad, ThemeApplier.dpToPx(activity, 4f)); b.tabsLayout.setBackgroundColor(Color.TRANSPARENT); b.tabsLayout.setPadding(0, 0, 0, 0)
                b.dividerTabs.visibility = View.VISIBLE; b.dividerTabs.setBackgroundColor(theme.borderColor); b.dividerTabs.layoutParams = b.dividerTabs.layoutParams.apply { height = maxOf(1, ThemeApplier.dpToPx(activity, 1.5f)) }
                b.chatTabButton.text = activity.getString(R.string.btn_chat); b.notesTabButton.text = activity.getString(R.string.btn_notes)
            }
            AssistantStyle.AMBER_PHOSPHOR -> {
                b.titleView.text = "CRT://AI-ASSIST"; b.titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f); b.titleView.setTextColor(theme.textColor); b.titleView.setTypeface(tf, Typeface.BOLD); b.titleView.letterSpacing = 0.03f
                b.dayNightButton.text = compactNight; ThemeApplier.styleGhostButton(b.dayNightButton, theme, mutedText = true, cornerRadiusDp = 0f)
                b.settingsButton.text = "[CFG]"; ThemeApplier.styleGhostButton(b.settingsButton, theme, mutedText = true, cornerRadiusDp = 0f)
                b.dividerHeader.visibility = View.VISIBLE; b.dividerHeader.setBackgroundColor(theme.borderColor); b.dividerHeader.layoutParams = b.dividerHeader.layoutParams.apply { height = maxOf(2, ThemeApplier.dpToPx(activity, 2f)) }
                b.tabsWrapper.setPadding(hPad, ThemeApplier.dpToPx(activity, 6f), hPad, ThemeApplier.dpToPx(activity, 4f)); b.tabsLayout.setBackgroundColor(Color.TRANSPARENT); b.tabsLayout.setPadding(0, 0, 0, 0); b.dividerTabs.visibility = View.GONE
                b.chatTabButton.text = "[ CHAT ]"; b.notesTabButton.text = "[ NOTES ]"
            }
            AssistantStyle.BLUEPRINT -> {
                b.titleView.text = "SPEC // AI-ASSIST"; b.titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f); b.titleView.setTextColor(theme.accentColor); b.titleView.setTypeface(tf, Typeface.BOLD); b.titleView.letterSpacing = 0.04f
                b.dayNightButton.text = compactNight; ThemeApplier.styleGhostButton(b.dayNightButton, theme, mutedText = true, cornerRadiusDp = 2f)
                b.settingsButton.text = "[CFG]"; ThemeApplier.styleGhostButton(b.settingsButton, theme, mutedText = true, cornerRadiusDp = 2f)
                b.dividerHeader.visibility = View.VISIBLE; b.dividerHeader.setBackgroundColor(theme.borderColor); b.dividerHeader.layoutParams = b.dividerHeader.layoutParams.apply { height = maxOf(1, ThemeApplier.dpToPx(activity, 1f)) }
                b.tabsWrapper.setPadding(hPad, ThemeApplier.dpToPx(activity, 6f), hPad, ThemeApplier.dpToPx(activity, 6f)); ThemeApplier.styleSurface(b.tabsLayout, theme, theme.surfaceColor, 2f, 1f, theme.borderColor)
                val seg = ThemeApplier.dpToPx(activity, 2f); b.tabsLayout.setPadding(seg, seg, seg, seg); b.dividerTabs.visibility = View.GONE
                b.chatTabButton.text = "FIG.01 CHAT"; b.notesTabButton.text = "FIG.02 NOTES"
            }
            AssistantStyle.SAKURA -> {
                b.titleView.text = activity.getString(R.string.app_name); b.titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f); ThemeApplier.styleText(b.titleView, theme, bold = true)
                b.dayNightButton.text = fullNight; ThemeApplier.styleGhostButton(b.dayNightButton, theme, cornerRadiusDp = 20f)
                b.settingsButton.text = activity.getString(R.string.btn_settings); ThemeApplier.styleGhostButton(b.settingsButton, theme, cornerRadiusDp = 20f)
                b.dividerHeader.visibility = View.GONE; b.dividerTabs.visibility = View.GONE
                b.tabsWrapper.setPadding(hPad, 0, hPad, ThemeApplier.dpToPx(activity, 8f)); ThemeApplier.styleSurface(b.tabsLayout, theme, theme.surfaceColor, 22f, 0f)
                val seg = ThemeApplier.dpToPx(activity, 4f); b.tabsLayout.setPadding(seg, seg, seg, seg)
                b.chatTabButton.text = activity.getString(R.string.btn_chat); b.notesTabButton.text = activity.getString(R.string.btn_notes)
            }
            AssistantStyle.NOIR -> {
                b.titleView.text = "AI ASSIST"; b.titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f); ThemeApplier.styleText(b.titleView, theme, bold = true); b.titleView.letterSpacing = 0.08f
                b.dayNightButton.text = if (theme.isLightBackground) "NIGHT" else "DAY"; ThemeApplier.styleGhostButton(b.dayNightButton, theme, cornerRadiusDp = 0f)
                b.settingsButton.text = "CONFIG"; ThemeApplier.styleGhostButton(b.settingsButton, theme, cornerRadiusDp = 0f)
                b.dividerHeader.visibility = View.VISIBLE; b.dividerHeader.setBackgroundColor(theme.borderColor); b.dividerHeader.layoutParams = b.dividerHeader.layoutParams.apply { height = maxOf(1, ThemeApplier.dpToPx(activity, 1f)) }
                b.tabsWrapper.setPadding(hPad, ThemeApplier.dpToPx(activity, 8f), hPad, ThemeApplier.dpToPx(activity, 6f)); ThemeApplier.styleSurface(b.tabsLayout, theme, theme.surfaceColor, 0f, 1f, theme.borderColor)
                val seg = ThemeApplier.dpToPx(activity, 2f); b.tabsLayout.setPadding(seg, seg, seg, seg); b.dividerTabs.visibility = View.GONE
                b.chatTabButton.text = "CHAT"; b.notesTabButton.text = "NOTES"
            }
        }
        b.statusView.setPadding(hPad, ThemeApplier.dpToPx(activity, 4f), hPad, ThemeApplier.dpToPx(activity, 6f)); ThemeApplier.styleText(b.statusView, theme, secondary = true)
        updateTabStyles(theme)
    }

    fun applyScrollContainersChrome(theme: ThemeConfig) {
        val b = bindings
        b.scrollOutput.setBackgroundColor(Color.TRANSPARENT); b.scrollNotes.setBackgroundColor(Color.TRANSPARENT)
        val hPad = ThemeApplier.dpToPx(activity, when (theme.style) {
            AssistantStyle.CONSOLE, AssistantStyle.AMBER_PHOSPHOR -> 12f
            AssistantStyle.AI_WEB, AssistantStyle.BLUEPRINT, AssistantStyle.NOIR -> 14f
            AssistantStyle.SAKURA -> 16f
            AssistantStyle.MINIMAL, AssistantStyle.PAPER -> 20f
        })
        val vPad = ThemeApplier.dpToPx(activity, if (theme.style == AssistantStyle.MINIMAL || theme.style == AssistantStyle.SAKURA) 12f else 8f)
        b.messagesLayout.setPadding(hPad, vPad, hPad, vPad); b.notesLayout.setPadding(hPad, vPad, hPad, vPad)
    }

    fun applyInputBarChrome(theme: ThemeConfig) {
        val b = bindings
        val tf = ThemeApplier.typefaceFor(theme.style)
        b.commandInput.setTextColor(theme.textColor)
        b.commandInput.setHintTextColor(theme.hintTextColor)
        b.commandInput.typeface = tf

        when (theme.style) {
            AssistantStyle.CONSOLE -> {
                b.dividerInputTop.visibility = View.VISIBLE
                b.dividerInputTop.setBackgroundColor(theme.borderColor)
                b.inputOuter.setPadding(0, 0, 0, 0)

                val padH = ThemeApplier.dpToPx(activity, 12f)
                val padV = ThemeApplier.dpToPx(activity, 4f)
                b.inputBar.setPadding(padH, padV, padH, padV)
                b.inputBar.setBackgroundColor(theme.surfaceColor)

                b.inputPrefixView.visibility = View.VISIBLE
                b.inputPrefixView.text = ">_"
                b.inputPrefixView.setTextColor(theme.accentColor)
                b.inputPrefixView.setTypeface(tf, Typeface.BOLD)

                b.commandInput.hint = "command..."
                b.micButton.text = "[MIC]"
                ThemeApplier.styleTextOnlyButton(b.micButton, theme, textColor = theme.secondaryTextColor)

                b.sendButton.text = "[RUN]"
                ThemeApplier.styleTextOnlyButton(b.sendButton, theme, textColor = theme.accentColor, bold = true)
            }

            AssistantStyle.AI_WEB -> {
                b.dividerInputTop.visibility = View.GONE
                val outerH = ThemeApplier.dpToPx(activity, 14f)
                val outerV = ThemeApplier.dpToPx(activity, 10f)
                b.inputOuter.setPadding(outerH, ThemeApplier.dpToPx(activity, 4f), outerH, outerV)

                val padStart = ThemeApplier.dpToPx(activity, 16f)
                val padEnd = ThemeApplier.dpToPx(activity, 6f)
                val padV = ThemeApplier.dpToPx(activity, 5f)
                b.inputBar.setPadding(padStart, padV, padEnd, padV)
                ThemeApplier.styleSurface(
                    view = b.inputBar,
                    theme = theme,
                    fillColor = theme.surfaceColor,
                    cornerRadiusDp = 22f,
                    strokeWidthDp = 1f,
                    strokeColor = theme.borderColor
                )

                b.inputPrefixView.visibility = View.GONE
                b.commandInput.hint = "Message AI..."
                b.micButton.text = activity.getString(R.string.btn_mic)
                ThemeApplier.styleTextOnlyButton(b.micButton, theme, textColor = theme.secondaryTextColor)

                b.sendButton.text = "↑"
                ThemeApplier.stylePrimaryButton(b.sendButton, theme, cornerRadiusDp = 18f)
            }

            AssistantStyle.MINIMAL -> {
                b.dividerInputTop.visibility = View.VISIBLE
                b.dividerInputTop.setBackgroundColor(theme.borderColor)
                val outerH = ThemeApplier.dpToPx(activity, 16f)
                val outerV = ThemeApplier.dpToPx(activity, 6f)
                b.inputOuter.setPadding(outerH, outerV, outerH, outerV)

                b.inputBar.setPadding(0, 0, 0, 0)
                b.inputBar.setBackgroundColor(Color.TRANSPARENT)

                b.inputPrefixView.visibility = View.GONE
                b.commandInput.hint = "Ask anything..."
                b.micButton.text = activity.getString(R.string.btn_mic)
                ThemeApplier.styleTextOnlyButton(b.micButton, theme, textColor = theme.secondaryTextColor)

                b.sendButton.text = activity.getString(R.string.btn_send)
                ThemeApplier.styleTextOnlyButton(b.sendButton, theme, textColor = theme.accentColor, bold = true)
            }

            AssistantStyle.PAPER -> {
                b.dividerInputTop.visibility = View.GONE
                val outerH = ThemeApplier.dpToPx(activity, 18f)
                val outerV = ThemeApplier.dpToPx(activity, 10f)
                b.inputOuter.setPadding(outerH, ThemeApplier.dpToPx(activity, 4f), outerH, outerV)

                val padStart = ThemeApplier.dpToPx(activity, 12f)
                val padEnd = ThemeApplier.dpToPx(activity, 6f)
                val padV = ThemeApplier.dpToPx(activity, 5f)
                b.inputBar.setPadding(padStart, padV, padEnd, padV)
                ThemeApplier.styleSurface(
                    view = b.inputBar,
                    theme = theme,
                    fillColor = theme.surfaceColor,
                    cornerRadiusDp = 8f,
                    strokeWidthDp = 1f,
                    strokeColor = theme.borderColor
                )

                b.inputPrefixView.visibility = View.GONE
                b.commandInput.hint = "Write a command or note..."
                b.micButton.text = activity.getString(R.string.btn_mic)
                ThemeApplier.styleTextOnlyButton(b.micButton, theme, textColor = theme.secondaryTextColor)

                b.sendButton.text = activity.getString(R.string.btn_send)
                ThemeApplier.stylePrimaryButton(b.sendButton, theme, cornerRadiusDp = 6f)
            }

            AssistantStyle.AMBER_PHOSPHOR -> {
                b.dividerInputTop.visibility = View.GONE
                val outerH = ThemeApplier.dpToPx(activity, 12f)
                val outerV = ThemeApplier.dpToPx(activity, 8f)
                b.inputOuter.setPadding(outerH, ThemeApplier.dpToPx(activity, 4f), outerH, outerV)

                val padH = ThemeApplier.dpToPx(activity, 10f)
                val padV = ThemeApplier.dpToPx(activity, 4f)
                b.inputBar.setPadding(padH, padV, padH, padV)
                ThemeApplier.styleSurface(
                    view = b.inputBar,
                    theme = theme,
                    fillColor = theme.surfaceColor,
                    cornerRadiusDp = 0f,
                    strokeWidthDp = 2f,
                    strokeColor = theme.borderColor
                )

                b.inputPrefixView.visibility = View.VISIBLE
                b.inputPrefixView.text = ">"
                b.inputPrefixView.setTextColor(theme.accentColor)
                b.inputPrefixView.setTypeface(tf, Typeface.BOLD)

                b.commandInput.hint = "CRT INPUT..."
                b.micButton.text = "[MIC]"
                ThemeApplier.styleTextOnlyButton(b.micButton, theme, textColor = theme.secondaryTextColor)

                b.sendButton.text = "[RUN]"
                ThemeApplier.styleTextOnlyButton(b.sendButton, theme, textColor = theme.textColor, bold = true)
            }

            AssistantStyle.BLUEPRINT -> {
                b.dividerInputTop.visibility = View.GONE
                val outerH = ThemeApplier.dpToPx(activity, 14f)
                val outerV = ThemeApplier.dpToPx(activity, 8f)
                b.inputOuter.setPadding(outerH, ThemeApplier.dpToPx(activity, 4f), outerH, outerV)

                val padStart = ThemeApplier.dpToPx(activity, 10f)
                val padEnd = ThemeApplier.dpToPx(activity, 6f)
                val padV = ThemeApplier.dpToPx(activity, 4f)
                b.inputBar.setPadding(padStart, padV, padEnd, padV)
                ThemeApplier.styleSurface(
                    view = b.inputBar,
                    theme = theme,
                    fillColor = theme.surfaceColor,
                    cornerRadiusDp = 2f,
                    strokeWidthDp = 1f,
                    strokeColor = theme.borderColor
                )

                b.inputPrefixView.visibility = View.VISIBLE
                b.inputPrefixView.text = "SPEC //"
                b.inputPrefixView.setTextColor(theme.accentColor)
                b.inputPrefixView.setTypeface(tf, Typeface.BOLD)

                b.commandInput.hint = "INPUT..."
                b.micButton.text = "[MIC]"
                ThemeApplier.styleTextOnlyButton(b.micButton, theme, textColor = theme.secondaryTextColor)

                b.sendButton.text = "[EXEC]"
                ThemeApplier.stylePrimaryButton(b.sendButton, theme, cornerRadiusDp = 2f)
            }

            AssistantStyle.SAKURA -> {
                b.dividerInputTop.visibility = View.GONE
                val outerH = ThemeApplier.dpToPx(activity, 16f)
                val outerV = ThemeApplier.dpToPx(activity, 10f)
                b.inputOuter.setPadding(outerH, ThemeApplier.dpToPx(activity, 4f), outerH, outerV)

                val padStart = ThemeApplier.dpToPx(activity, 18f)
                val padEnd = ThemeApplier.dpToPx(activity, 6f)
                val padV = ThemeApplier.dpToPx(activity, 6f)
                b.inputBar.setPadding(padStart, padV, padEnd, padV)
                ThemeApplier.styleSurface(
                    view = b.inputBar,
                    theme = theme,
                    fillColor = theme.surfaceColor,
                    cornerRadiusDp = 24f,
                    strokeWidthDp = 0f
                )

                b.inputPrefixView.visibility = View.GONE
                b.commandInput.hint = "Message AI..."
                b.micButton.text = activity.getString(R.string.btn_mic)
                ThemeApplier.styleTextOnlyButton(b.micButton, theme, textColor = theme.secondaryTextColor)

                b.sendButton.text = "↑"
                ThemeApplier.stylePrimaryButton(b.sendButton, theme, cornerRadiusDp = 20f)
            }

            AssistantStyle.NOIR -> {
                b.dividerInputTop.visibility = View.GONE
                val outerH = ThemeApplier.dpToPx(activity, 14f)
                val outerV = ThemeApplier.dpToPx(activity, 8f)
                b.inputOuter.setPadding(outerH, ThemeApplier.dpToPx(activity, 4f), outerH, outerV)

                val padStart = ThemeApplier.dpToPx(activity, 12f)
                val padEnd = ThemeApplier.dpToPx(activity, 6f)
                val padV = ThemeApplier.dpToPx(activity, 4f)
                b.inputBar.setPadding(padStart, padV, padEnd, padV)
                ThemeApplier.styleSurface(
                    view = b.inputBar,
                    theme = theme,
                    fillColor = theme.surfaceColor,
                    cornerRadiusDp = 0f,
                    strokeWidthDp = 1f,
                    strokeColor = theme.borderColor
                )

                b.inputPrefixView.visibility = View.GONE
                b.commandInput.hint = "Enter prompt..."
                b.micButton.text = "MIC"
                ThemeApplier.styleTextOnlyButton(b.micButton, theme, textColor = theme.secondaryTextColor)

                b.sendButton.text = "→"
                ThemeApplier.stylePrimaryButton(b.sendButton, theme, cornerRadiusDp = 0f)
            }
        }
    }
}