package com.bal1st1k.geminiwidget.config

import android.content.Context
import android.content.SharedPreferences

/**
 * Stores non-secret runtime settings for the assistant (model and Wake-on-LAN target).
 */
class AppConfig(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var model: String
        get() = prefs.getString(KEY_MODEL, DEFAULT_MODEL)?.takeIf { it.isNotBlank() } ?: DEFAULT_MODEL
        set(value) {
            prefs.edit().putString(KEY_MODEL, value.trim().ifEmpty { DEFAULT_MODEL }).apply()
        }

    var laptopMac: String
        get() = prefs.getString(KEY_LAPTOP_MAC, DEFAULT_LAPTOP_MAC)
            ?.takeIf { it.isNotBlank() } ?: DEFAULT_LAPTOP_MAC
        set(value) {
            prefs.edit().putString(KEY_LAPTOP_MAC, value.trim().ifEmpty { DEFAULT_LAPTOP_MAC }).apply()
        }

    var wolBroadcastIp: String
        get() = prefs.getString(KEY_WOL_BROADCAST_IP, DEFAULT_BROADCAST_IP)
            ?.takeIf { it.isNotBlank() } ?: DEFAULT_BROADCAST_IP
        set(value) {
            prefs.edit().putString(KEY_WOL_BROADCAST_IP, value.trim().ifEmpty { DEFAULT_BROADCAST_IP }).apply()
        }

    var wolPort: Int
        get() = prefs.getInt(KEY_WOL_PORT, DEFAULT_WOL_PORT).takeIf { it in 1..65535 } ?: DEFAULT_WOL_PORT
        set(value) {
            val safePort = if (value in 1..65535) value else DEFAULT_WOL_PORT
            prefs.edit().putInt(KEY_WOL_PORT, safePort).apply()
        }

    companion object {
        private const val PREFS_NAME = "gemini_widget_config"
        private const val KEY_MODEL = "gemini_model"
        private const val KEY_LAPTOP_MAC = "laptop_mac"
        private const val KEY_WOL_BROADCAST_IP = "wol_broadcast_ip"
        private const val KEY_WOL_PORT = "wol_port"

        const val DEFAULT_MODEL = "gemini-4-hydrogen"
        const val DEFAULT_LAPTOP_MAC = "d4:25:8b:dc:4c:cc"
        const val DEFAULT_BROADCAST_IP = "255.255.255.255"
        const val DEFAULT_WOL_PORT = 9
    }
}
