package com.bal1st1k.geminiwidget.ui

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import com.bal1st1k.geminiwidget.R
import com.bal1st1k.geminiwidget.config.AppConfig
import com.bal1st1k.geminiwidget.network.WakeOnLan
import com.bal1st1k.geminiwidget.security.SecureKeyStore

/**
 * Minimal settings form for the encrypted Gemini API key and Wake-on-LAN target.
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

        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<Button>(R.id.btn_clear_key).setOnClickListener {
            secureKeyStore.clearApiKey()
            refreshKeyStatus()
            Toast.makeText(this, "API key cleared", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btn_save).setOnClickListener { saveSettings() }

        loadValues()
    }

    private fun loadValues() {
        refreshKeyStatus()
        modelInput.setText(appConfig.model)
        macInput.setText(appConfig.laptopMac)
        broadcastInput.setText(appConfig.wolBroadcastIp)
        portInput.setText(appConfig.wolPort.toString())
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

        refreshKeyStatus()
        Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        finish()
    }
}
