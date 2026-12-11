package com.bal1st1k.geminiwidget.ui

import android.app.Activity
import android.view.View
import android.widget.Button
import android.widget.TextView
import com.bal1st1k.geminiwidget.R
import com.bal1st1k.geminiwidget.config.AppConfig
import com.bal1st1k.geminiwidget.config.AssistantStyle
import com.bal1st1k.geminiwidget.config.ThemeConfig
import com.bal1st1k.geminiwidget.gemini.AssistantRunner

internal class MainChromeApplier(
    private val activity: Activity,
    private val appConfig: AppConfig,
    private val assistantRunner: AssistantRunner,
    private val session: ChatSessionController,
    private val statusView: TextView,
    private val chatTabButton: Button,
    private val notesTabButton: Button,
    private val isChatSelected: () -> Boolean
) {
    fun updateTabStyles(theme: ThemeConfig) {
        ThemeApplier.styleTabButton(chatTabButton, isChatSelected(), theme)
        ThemeApplier.styleTabButton(notesTabButton, !isChatSelected(), theme)
    }

    fun updateStatusText() {
        val theme = appConfig.resolveActiveTheme(activity)
        val hasKey = assistantRunner.hasApiKey()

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
}