package com.bal1st1k.geminiwidget.ui

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.util.TypedValue
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.bal1st1k.geminiwidget.R
import com.bal1st1k.geminiwidget.config.AiProvider
import com.bal1st1k.geminiwidget.config.AppConfig
import com.bal1st1k.geminiwidget.config.ResponseLanguage
import com.bal1st1k.geminiwidget.security.SecureKeyStore

class SettingsAiKeysSection(
    private val appConfig: AppConfig,
    private val secureKeyStore: SecureKeyStore,
    private val providerButtons: Map<AiProvider, Button>,
    private val customEndpointLayout: View,
    private val customEndpointInput: EditText,
    private val modelPresetsLayout: LinearLayout,
    private val modelInput: EditText,
    private val apiKeyLabel: TextView,
    private val keyStatusView: TextView,
    private val apiKeyInput: EditText,
    private val languageButtons: Map<ResponseLanguage, Button>,
    clearKeyButton: View,
    keyLinks: Map<AiProvider, View>,
    private val onProviderChanged: () -> Unit
) {
    private val context: Context
        get() = providerButtons.values.first().context

    var draftProvider: AiProvider = AiProvider.GEMINI
        private set
    var draftLanguage: ResponseLanguage = ResponseLanguage.AUTO
        private set

    init {
        providerButtons.forEach { (provider, button) ->
            button.setOnClickListener { selectProvider(provider) }
        }
        languageButtons.forEach { (language, button) ->
            button.setOnClickListener {
                draftLanguage = language
                appConfig.responseLanguage = language
                refreshLanguageUi()
            }
        }
        clearKeyButton.setOnClickListener {
            secureKeyStore.clearApiKey(draftProvider)
            refreshKeyStatus()
            Toast.makeText(context, "${draftProvider.displayName} API key cleared", Toast.LENGTH_SHORT).show()
        }
        keyLinks.forEach { (provider, view) ->
            val url = when (provider) {
                AiProvider.GEMINI -> "https://aistudio.google.com/apikey"
                AiProvider.GROQ -> "https://console.groq.com/keys"
                AiProvider.OPENROUTER -> "https://openrouter.ai/keys"
                AiProvider.CUSTOM -> return@forEach
            }
            view.setOnClickListener { openUrl(url) }
        }
    }

    fun load() {
        draftProvider = appConfig.selectedProvider
        refreshProviderUi()
        draftLanguage = appConfig.responseLanguage
        refreshLanguageUi()
    }

    fun saveProviderFieldsToConfig(provider: AiProvider = draftProvider) {
        val enteredModel = modelInput.text.toString().trim()
        if (enteredModel.isNotEmpty()) appConfig.setModelForProvider(provider, enteredModel)
        if (provider == AiProvider.CUSTOM) {
            val endpoint = customEndpointInput.text.toString().trim()
            if (endpoint.isNotEmpty()) appConfig.customEndpointUrl = endpoint
        }
        val newKey = apiKeyInput.text.toString().trim()
        if (newKey.isNotEmpty()) {
            secureKeyStore.saveApiKey(provider, newKey)
            apiKeyInput.setText("")
        }
    }

    fun refreshKeyStatus() {
        when {
            secureKeyStore.hasApiKey(draftProvider) -> keyStatusView.setText(R.string.key_status_present)
            !draftProvider.requiresApiKey -> keyStatusView.text = "Status: optional for ${draftProvider.displayName} (no key saved)"
            else -> keyStatusView.setText(R.string.key_status_missing)
        }
    }

    private fun selectProvider(provider: AiProvider) {
        saveProviderFieldsToConfig(draftProvider)
        draftProvider = provider
        appConfig.selectedProvider = provider
        refreshProviderUi()
        onProviderChanged()
    }

    private fun refreshProviderUi() {
        providerButtons.forEach { (provider, button) ->
            val selected = provider == draftProvider
            button.setBackgroundResource(if (selected) R.drawable.bg_button_primary else R.drawable.bg_button_ghost)
            button.setTextColor(context.getColor(if (selected) R.color.accent_text else R.color.text_primary))
            button.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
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
        val dp4 = ThemeApplier.dpToPx(context, 4f)
        val dp8 = ThemeApplier.dpToPx(context, 8f)
        for (pair in provider.presetModels.chunked(2)) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp4 }
            }
            for (preset in pair) {
                val isSelected = preset == selectedModel
                val chip = Button(context).apply {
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
                    setBackgroundResource(if (isSelected) R.drawable.bg_button_primary else R.drawable.bg_button_ghost)
                    setTextColor(context.getColor(if (isSelected) R.color.accent_text else R.color.text_primary))
                    setTypeface(null, if (isSelected) Typeface.BOLD else Typeface.NORMAL)
                    setOnClickListener {
                        modelInput.setText(preset)
                        appConfig.setModelForProvider(provider, preset)
                        renderModelPresets(provider, preset)
                    }
                }
                row.addView(chip)
            }
            if (pair.size == 1) row.addView(View(context).apply {
                layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
            })
            modelPresetsLayout.addView(row)
        }
    }

    private fun refreshLanguageUi() {
        languageButtons.forEach { (language, button) ->
            val selected = language == draftLanguage
            button.setBackgroundResource(if (selected) R.drawable.bg_button_primary else R.drawable.bg_button_ghost)
            button.setTextColor(context.getColor(if (selected) R.color.accent_text else R.color.text_primary))
            button.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
        }
    }

    private fun openUrl(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(context, "No browser found to open $url", Toast.LENGTH_SHORT).show()
        }
    }
}