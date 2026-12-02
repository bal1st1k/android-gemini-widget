package com.bal1st1k.geminiwidget.config

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import java.time.LocalTime

/**
 * Supported AI API providers (native Gemini Interactions API + OpenAI-compatible chat/completions).
 */
enum class AiProvider(
    val displayName: String,
    val defaultModel: String,
    val presetModels: List<String>,
    val defaultEndpointUrl: String,
    val requiresApiKey: Boolean = true
) {
    GEMINI(
        displayName = "Gemini",
        defaultModel = "gemini-3.8-flash",
        presetModels = listOf(
            "gemini-3.8-flash",
            "gemini-3.5-flash-lite",
            "gemini-3.6-flash",
            "gemini-4-hydrogen",
            "gemini-2.5-flash-lite"
        ),
        defaultEndpointUrl = "https://generativelanguage.googleapis.com/v1/interactions",
        requiresApiKey = true
    ),
    GROQ(
        displayName = "Groq",
        defaultModel = "llama-3.3-70b-versatile",
        presetModels = listOf(
            "llama-3.3-70b-versatile",
            "openai/gpt-oss-120b",
            "openai/gpt-oss-20b"
        ),
        defaultEndpointUrl = "https://api.groq.com/openai/v1/chat/completions",
        requiresApiKey = true
    ),
    OPENROUTER(
        displayName = "OpenRouter",
        defaultModel = "openrouter/free",
        presetModels = listOf(
            "openrouter/free",
            "meta-llama/llama-3.3-70b-instruct:free",
            "openai/gpt-oss-120b:free",
            "nvidia/nemotron-3-super-120b-a12b:free",
            "qwen/qwen3-coder:free"
        ),
        defaultEndpointUrl = "https://openrouter.ai/api/v1/chat/completions",
        requiresApiKey = true
    ),
    CUSTOM(
        displayName = "Custom",
        defaultModel = "local-model",
        presetModels = emptyList(),
        defaultEndpointUrl = "http://192.168.1.100:1234/v1/chat/completions",
        requiresApiKey = false
    );

    companion object {
        fun fromName(raw: String?): AiProvider {
            if (raw.isNullOrBlank()) return GEMINI
            return values().firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: GEMINI
        }
    }
}

/**
 * Policy controlling whether the active UI theme is chosen manually, follows system dark mode,
 * or switches automatically on a configured hourly schedule.
 */
enum class NightModePolicy(val displayName: String) {
    MANUAL("Manual"),
    FOLLOW_SYSTEM("System"),
    SCHEDULE("Schedule");

    companion object {
        fun fromName(raw: String?): NightModePolicy {
            if (raw.isNullOrBlank()) return MANUAL
            return values().firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: MANUAL
        }
    }
}

/**
 * Preferred response language for AI Assist replies and weather geocoding.
 */
enum class ResponseLanguage(
    val displayName: String,
    val englishLabel: String?,
    val geocodingLangCode: String
) {
    AUTO(displayName = "Auto", englishLabel = null, geocodingLangCode = "en"),
    ENGLISH(displayName = "English", englishLabel = "English", geocodingLangCode = "en"),
    RUSSIAN(displayName = "Russian", englishLabel = "Russian", geocodingLangCode = "ru"),
    UKRAINIAN(displayName = "Ukrainian", englishLabel = "Ukrainian", geocodingLangCode = "uk");

    companion object {
        fun fromName(raw: String?): ResponseLanguage {
            if (raw.isNullOrBlank()) return AUTO
            return values().firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: AUTO
        }
    }
}

/**
 * Stores non-secret runtime settings for AI Assist (provider, models, WoL, weather city, theme).
 */
class AppConfig(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var selectedProvider: AiProvider
        get() = AiProvider.fromName(prefs.getString(KEY_PROVIDER, AiProvider.GEMINI.name))
        set(value) {
            prefs.edit().putString(KEY_PROVIDER, value.name).apply()
        }

    var model: String
        get() = getModelForProvider(selectedProvider)
        set(value) = setModelForProvider(selectedProvider, value)

    fun getModelForProvider(provider: AiProvider): String {
        val perProvider = prefs.getString(modelKey(provider), null)?.takeIf { it.isNotBlank() }
        if (perProvider != null) return perProvider
        if (provider == AiProvider.GEMINI) {
            val legacy = prefs.getString(KEY_LEGACY_GEMINI_MODEL, null)?.takeIf { it.isNotBlank() }
            if (legacy != null) return legacy
        }
        return provider.defaultModel
    }

    fun setModelForProvider(provider: AiProvider, value: String) {
        val safe = value.trim().ifEmpty { provider.defaultModel }
        prefs.edit().putString(modelKey(provider), safe).apply()
    }

    var customEndpointUrl: String
        get() = prefs.getString(KEY_CUSTOM_ENDPOINT, AiProvider.CUSTOM.defaultEndpointUrl)
            ?.takeIf { it.isNotBlank() } ?: AiProvider.CUSTOM.defaultEndpointUrl
        set(value) {
            prefs.edit().putString(
                KEY_CUSTOM_ENDPOINT,
                value.trim().ifEmpty { AiProvider.CUSTOM.defaultEndpointUrl }
            ).apply()
        }

    fun resolvedEndpointUrl(provider: AiProvider = selectedProvider): String =
        if (provider == AiProvider.CUSTOM) customEndpointUrl else provider.defaultEndpointUrl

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

    var defaultCity: String
        get() = prefs.getString(KEY_DEFAULT_CITY, DEFAULT_CITY)
            ?.takeIf { it.isNotBlank() } ?: DEFAULT_CITY
        set(value) {
            prefs.edit().putString(KEY_DEFAULT_CITY, value.trim().ifEmpty { DEFAULT_CITY }).apply()
        }

    var responseLanguage: ResponseLanguage
        get() = ResponseLanguage.fromName(prefs.getString(KEY_RESPONSE_LANGUAGE, ResponseLanguage.AUTO.name))
        set(value) {
            prefs.edit().putString(KEY_RESPONSE_LANGUAGE, value.name).apply()
        }

    var includeHolidayCalendars: Boolean
        get() = prefs.getBoolean(KEY_INCLUDE_HOLIDAY_CALENDARS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_INCLUDE_HOLIDAY_CALENDARS, value).apply()
        }

    var selectedStyle: AssistantStyle
        get() = AssistantStyle.fromName(prefs.getString(KEY_ACTIVE_STYLE, AssistantStyle.CONSOLE.name))
        set(value) {
            prefs.edit().putString(KEY_ACTIVE_STYLE, value.name).apply()
        }

    var nightModePolicy: NightModePolicy
        get() = NightModePolicy.fromName(prefs.getString(KEY_NIGHT_MODE_POLICY, NightModePolicy.MANUAL.name))
        set(value) {
            prefs.edit().putString(KEY_NIGHT_MODE_POLICY, value.name).apply()
        }

    var dayStyle: AssistantStyle
        get() = AssistantStyle.fromName(prefs.getString(KEY_DAY_STYLE, AssistantStyle.SAKURA.name))
        set(value) {
            prefs.edit().putString(KEY_DAY_STYLE, value.name).apply()
        }

    var nightStyle: AssistantStyle
        get() = AssistantStyle.fromName(prefs.getString(KEY_NIGHT_STYLE, AssistantStyle.NOIR.name))
        set(value) {
            prefs.edit().putString(KEY_NIGHT_STYLE, value.name).apply()
        }

    var nightStartHour: Int
        get() = prefs.getInt(KEY_NIGHT_START_HOUR, DEFAULT_NIGHT_START_HOUR).coerceIn(0, 23)
        set(value) {
            prefs.edit().putInt(KEY_NIGHT_START_HOUR, value.coerceIn(0, 23)).apply()
        }

    var nightEndHour: Int
        get() = prefs.getInt(KEY_NIGHT_END_HOUR, DEFAULT_NIGHT_END_HOUR).coerceIn(0, 23)
        set(value) {
            prefs.edit().putInt(KEY_NIGHT_END_HOUR, value.coerceIn(0, 23)).apply()
        }

    var themeConfig: ThemeConfig
        get() = getThemeForStyle(selectedStyle)
        set(value) {
            prefs.edit()
                .putString(KEY_ACTIVE_STYLE, value.style.name)
                .putString(styleKey(value.style), value.toJsonString())
                .apply()
        }

    fun saveThemeForStyle(theme: ThemeConfig) {
        prefs.edit()
            .putString(styleKey(theme.style), theme.toJsonString())
            .apply()
    }

    fun getThemeForStyle(style: AssistantStyle): ThemeConfig {
        val raw = prefs.getString(styleKey(style), null)
        return ThemeConfig.fromJsonString(raw, fallbackStyle = style)
    }

    fun resetThemeToDefaults(style: AssistantStyle = selectedStyle): ThemeConfig {
        val defaults = ThemeConfig.resetToDefaults(style)
        prefs.edit()
            .remove(styleKey(style))
            .apply()
        return defaults
    }

    fun resolveActiveStyle(context: Context): AssistantStyle {
        val isSystemNight =
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        val currentHour = LocalTime.now().hour
        return resolveStyle(
            policy = nightModePolicy,
            manualStyle = selectedStyle,
            dayStyle = dayStyle,
            nightStyle = nightStyle,
            isSystemNight = isSystemNight,
            currentHour = currentHour,
            startHour = nightStartHour,
            endHour = nightEndHour
        )
    }

    fun resolveActiveTheme(context: Context): ThemeConfig =
        getThemeForStyle(resolveActiveStyle(context))

    fun toggleDayNight(context: Context): ThemeConfig {
        val current = resolveActiveTheme(context)
        val target = computeToggledStyle(
            currentActiveStyle = current.style,
            isCurrentLightBackground = current.isLightBackground,
            dayStyle = dayStyle,
            nightStyle = nightStyle
        )
        nightModePolicy = NightModePolicy.MANUAL
        selectedStyle = target
        return getThemeForStyle(target)
    }

    var lastAssistantPreview: String
        get() = prefs.getString(KEY_LAST_ASSISTANT_PREVIEW, "").orEmpty()
        set(value) {
            prefs.edit().putString(KEY_LAST_ASSISTANT_PREVIEW, value.trim()).apply()
        }

    private fun modelKey(provider: AiProvider): String = "$KEY_MODEL_PREFIX${provider.name}"
    private fun styleKey(style: AssistantStyle): String = "$KEY_THEME_PREFIX${style.name}"

    companion object {
        private const val PREFS_NAME = "gemini_widget_config"
        private const val KEY_PROVIDER = "ai_provider"
        private const val KEY_LEGACY_GEMINI_MODEL = "gemini_model"
        private const val KEY_MODEL_PREFIX = "ai_model_"
        private const val KEY_CUSTOM_ENDPOINT = "custom_endpoint_url"
        private const val KEY_LAPTOP_MAC = "laptop_mac"
        private const val KEY_WOL_BROADCAST_IP = "wol_broadcast_ip"
        private const val KEY_WOL_PORT = "wol_port"
        private const val KEY_DEFAULT_CITY = "default_city"
        private const val KEY_RESPONSE_LANGUAGE = "response_language"
        private const val KEY_INCLUDE_HOLIDAY_CALENDARS = "include_holiday_calendars"
        private const val KEY_ACTIVE_STYLE = "active_assistant_style"
        private const val KEY_NIGHT_MODE_POLICY = "night_mode_policy"
        private const val KEY_DAY_STYLE = "day_assistant_style"
        private const val KEY_NIGHT_STYLE = "night_assistant_style"
        private const val KEY_NIGHT_START_HOUR = "night_start_hour"
        private const val KEY_NIGHT_END_HOUR = "night_end_hour"
        private const val KEY_THEME_PREFIX = "theme_override_"
        private const val KEY_LAST_ASSISTANT_PREVIEW = "last_assistant_preview"

        const val DEFAULT_LAPTOP_MAC = "d4:25:8b:dc:4c:cc"
        const val DEFAULT_BROADCAST_IP = "255.255.255.255"
        const val DEFAULT_WOL_PORT = 9
        const val DEFAULT_CITY = "Kyiv"
        const val DEFAULT_NIGHT_START_HOUR = 20
        const val DEFAULT_NIGHT_END_HOUR = 7

        fun isNightHour(currentHour: Int, startHour: Int, endHour: Int): Boolean {
            val hour = currentHour.coerceIn(0, 23)
            val start = startHour.coerceIn(0, 23)
            val end = endHour.coerceIn(0, 23)
            return when {
                start == end -> false
                start < end -> hour in start until end
                else -> hour >= start || hour < end
            }
        }

        fun resolveStyle(
            policy: NightModePolicy,
            manualStyle: AssistantStyle,
            dayStyle: AssistantStyle,
            nightStyle: AssistantStyle,
            isSystemNight: Boolean,
            currentHour: Int,
            startHour: Int = DEFAULT_NIGHT_START_HOUR,
            endHour: Int = DEFAULT_NIGHT_END_HOUR
        ): AssistantStyle = when (policy) {
            NightModePolicy.MANUAL -> manualStyle
            NightModePolicy.FOLLOW_SYSTEM -> if (isSystemNight) nightStyle else dayStyle
            NightModePolicy.SCHEDULE -> if (isNightHour(currentHour, startHour, endHour)) nightStyle else dayStyle
        }

        fun computeToggledStyle(
            currentActiveStyle: AssistantStyle,
            isCurrentLightBackground: Boolean,
            dayStyle: AssistantStyle,
            nightStyle: AssistantStyle
        ): AssistantStyle = when (currentActiveStyle) {
            nightStyle -> dayStyle
            dayStyle -> nightStyle
            else -> if (isCurrentLightBackground) nightStyle else dayStyle
        }
    }
}
