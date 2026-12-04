package com.bal1st1k.geminiwidget.config

import org.json.JSONException
import org.json.JSONObject

/**
 * Supported visual style presets for the assistant UI and 4x2 home widget.
 */
enum class AssistantStyle(
    val displayName: String,
    val cornerRadiusDp: Float,
    val borderWidthDp: Float,
    val isDarkDefault: Boolean
) {
    CONSOLE(displayName = "Console", cornerRadiusDp = 2f, borderWidthDp = 1f, isDarkDefault = true),
    AI_WEB(displayName = "AI Web", cornerRadiusDp = 16f, borderWidthDp = 1f, isDarkDefault = true),
    MINIMAL(displayName = "Minimal", cornerRadiusDp = 14f, borderWidthDp = 0f, isDarkDefault = false),
    PAPER(displayName = "Paper", cornerRadiusDp = 8f, borderWidthDp = 1f, isDarkDefault = false),
    AMBER_PHOSPHOR(displayName = "Amber Phosphor", cornerRadiusDp = 0f, borderWidthDp = 2f, isDarkDefault = true),
    BLUEPRINT(displayName = "Blueprint", cornerRadiusDp = 2f, borderWidthDp = 1f, isDarkDefault = true),
    SAKURA(displayName = "Sakura", cornerRadiusDp = 20f, borderWidthDp = 0f, isDarkDefault = false),
    NOIR(displayName = "Noir", cornerRadiusDp = 0f, borderWidthDp = 1f, isDarkDefault = true);

    companion object {
        fun fromName(raw: String?): AssistantStyle {
            if (raw.isNullOrBlank()) return CONSOLE
            return values().firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: CONSOLE
        }
    }
}

/**
 * Customizable appearance configuration shared across MainActivity, SettingsActivity, and Widget.
 * Pure Kotlin (no Android framework types) so it can be unit-tested on the JVM.
 */
data class ThemeConfig(
    val style: AssistantStyle,
    val backgroundColor: Int,
    val surfaceColor: Int,
    val textColor: Int,
    val accentColor: Int,
    val widgetAlphaPercent: Int = DEFAULT_WIDGET_ALPHA_PERCENT
) {
    val safeWidgetAlphaPercent: Int
        get() = widgetAlphaPercent.coerceIn(0, 100)

    val secondaryTextColor: Int
        get() = withAlpha(textColor, 0.68f)

    val hintTextColor: Int
        get() = withAlpha(textColor, 0.48f)

    val borderColor: Int
        get() = when (style) {
            AssistantStyle.SAKURA -> 0x00000000
            AssistantStyle.MINIMAL -> withAlpha(textColor, 0.08f)
            AssistantStyle.AMBER_PHOSPHOR -> blendColors(surfaceColor, accentColor, 0.72f)
            AssistantStyle.BLUEPRINT -> blendColors(surfaceColor, accentColor, 0.48f)
            AssistantStyle.NOIR -> blendColors(surfaceColor, textColor, 0.26f)
            else -> blendColors(surfaceColor, textColor, 0.16f)
        }

    val userBubbleColor: Int
        get() = when (style) {
            AssistantStyle.SAKURA -> blendColors(surfaceColor, accentColor, 0.24f)
            AssistantStyle.NOIR -> blendColors(surfaceColor, accentColor, 0.22f)
            AssistantStyle.BLUEPRINT -> blendColors(surfaceColor, accentColor, 0.20f)
            AssistantStyle.AMBER_PHOSPHOR -> blendColors(surfaceColor, accentColor, 0.16f)
            else -> blendColors(surfaceColor, accentColor, 0.18f)
        }

    val contrastOnAccent: Int
        get() = if (isLightColor(accentColor)) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()

    val errorColor: Int
        get() = if (isLightColor(backgroundColor)) 0xFFB91C1C.toInt() else 0xFFF87171.toInt()

    val isLightBackground: Boolean
        get() = isLightColor(backgroundColor)

    fun toJson(): JSONObject = JSONObject().apply {
        put(KEY_STYLE, style.name)
        put(KEY_BACKGROUND, formatHexColor(backgroundColor))
        put(KEY_SURFACE, formatHexColor(surfaceColor))
        put(KEY_TEXT, formatHexColor(textColor))
        put(KEY_ACCENT, formatHexColor(accentColor))
        put(KEY_WIDGET_ALPHA, safeWidgetAlphaPercent)
    }

    fun toJsonString(): String = toJson().toString()

    companion object {
        const val DEFAULT_WIDGET_ALPHA_PERCENT = 94

        private const val KEY_STYLE = "style"
        private const val KEY_BACKGROUND = "backgroundColor"
        private const val KEY_SURFACE = "surfaceColor"
        private const val KEY_TEXT = "textColor"
        private const val KEY_ACCENT = "accentColor"
        private const val KEY_WIDGET_ALPHA = "widgetAlphaPercent"

        fun defaultsFor(style: AssistantStyle): ThemeConfig = when (style) {
            AssistantStyle.CONSOLE -> ThemeConfig(
                style = AssistantStyle.CONSOLE,
                backgroundColor = 0xFF0E0E10.toInt(),
                surfaceColor = 0xFF18181C.toInt(),
                textColor = 0xFFF2F2F5.toInt(),
                accentColor = 0xFF4ADE80.toInt(),
                widgetAlphaPercent = DEFAULT_WIDGET_ALPHA_PERCENT
            )

            AssistantStyle.AI_WEB -> ThemeConfig(
                style = AssistantStyle.AI_WEB,
                backgroundColor = 0xFF0F172A.toInt(),
                surfaceColor = 0xFF1E293B.toInt(),
                textColor = 0xFFF8FAFC.toInt(),
                accentColor = 0xFF38BDF8.toInt(),
                widgetAlphaPercent = DEFAULT_WIDGET_ALPHA_PERCENT
            )

            AssistantStyle.MINIMAL -> ThemeConfig(
                style = AssistantStyle.MINIMAL,
                backgroundColor = 0xFFFAFAFA.toInt(),
                surfaceColor = 0xFFFFFFFF.toInt(),
                textColor = 0xFF18181B.toInt(),
                accentColor = 0xFF2563EB.toInt(),
                widgetAlphaPercent = DEFAULT_WIDGET_ALPHA_PERCENT
            )

            AssistantStyle.PAPER -> ThemeConfig(
                style = AssistantStyle.PAPER,
                backgroundColor = 0xFFF5F0E6.toInt(),
                surfaceColor = 0xFFEDE5D5.toInt(),
                textColor = 0xFF1F1D1A.toInt(),
                accentColor = 0xFF9A3412.toInt(),
                widgetAlphaPercent = DEFAULT_WIDGET_ALPHA_PERCENT
            )

            AssistantStyle.AMBER_PHOSPHOR -> ThemeConfig(
                style = AssistantStyle.AMBER_PHOSPHOR,
                backgroundColor = 0xFF0A0806.toInt(),
                surfaceColor = 0xFF15110A.toInt(),
                textColor = 0xFFFFB000.toInt(),
                accentColor = 0xFFFF8C00.toInt(),
                widgetAlphaPercent = DEFAULT_WIDGET_ALPHA_PERCENT
            )

            AssistantStyle.BLUEPRINT -> ThemeConfig(
                style = AssistantStyle.BLUEPRINT,
                backgroundColor = 0xFF0B1D33.toInt(),
                surfaceColor = 0xFF102844.toInt(),
                textColor = 0xFFE6F1FF.toInt(),
                accentColor = 0xFF22D3EE.toInt(),
                widgetAlphaPercent = DEFAULT_WIDGET_ALPHA_PERCENT
            )

            AssistantStyle.SAKURA -> ThemeConfig(
                style = AssistantStyle.SAKURA,
                backgroundColor = 0xFFFDF6F0.toInt(),
                surfaceColor = 0xFFFFFFFF.toInt(),
                textColor = 0xFF3A2E2C.toInt(),
                accentColor = 0xFFD08C8C.toInt(),
                widgetAlphaPercent = DEFAULT_WIDGET_ALPHA_PERCENT
            )

            AssistantStyle.NOIR -> ThemeConfig(
                style = AssistantStyle.NOIR,
                backgroundColor = 0xFF000000.toInt(),
                surfaceColor = 0xFF121212.toInt(),
                textColor = 0xFFFFFFFF.toInt(),
                accentColor = 0xFF9CA3AF.toInt(),
                widgetAlphaPercent = DEFAULT_WIDGET_ALPHA_PERCENT
            )
        }

        fun resetToDefaults(style: AssistantStyle): ThemeConfig = defaultsFor(style)

        fun fromJsonString(raw: String?, fallbackStyle: AssistantStyle = AssistantStyle.CONSOLE): ThemeConfig {
            if (raw.isNullOrBlank()) return defaultsFor(fallbackStyle)
            return try {
                fromJson(JSONObject(raw), fallbackStyle)
            } catch (_: JSONException) {
                defaultsFor(fallbackStyle)
            }
        }

        fun fromJson(json: JSONObject, fallbackStyle: AssistantStyle = AssistantStyle.CONSOLE): ThemeConfig {
            val rawStyle = json.optTrimmedString(KEY_STYLE)
            val style = if (rawStyle != null) {
                AssistantStyle.fromName(rawStyle)
            } else {
                fallbackStyle
            }
            val defaults = defaultsFor(style)
            val bg = parseColorField(json, KEY_BACKGROUND) ?: defaults.backgroundColor
            val surface = parseColorField(json, KEY_SURFACE) ?: defaults.surfaceColor
            val text = parseColorField(json, KEY_TEXT) ?: defaults.textColor
            val accent = parseColorField(json, KEY_ACCENT) ?: defaults.accentColor
            val alpha = if (json.has(KEY_WIDGET_ALPHA)) {
                json.optInt(KEY_WIDGET_ALPHA, defaults.widgetAlphaPercent).coerceIn(0, 100)
            } else {
                defaults.widgetAlphaPercent
            }
            return ThemeConfig(
                style = style,
                backgroundColor = bg,
                surfaceColor = surface,
                textColor = text,
                accentColor = accent,
                widgetAlphaPercent = alpha
            )
        }

        private fun parseColorField(json: JSONObject, key: String): Int? {
            if (!json.has(key) || json.isNull(key)) return null
            val raw = json.opt(key)
            return when (raw) {
                is Number -> (raw.toInt() or 0xFF000000.toInt())
                is String -> parseHexColor(raw)
                else -> null
            }
        }

        fun formatHexColor(color: Int): String {
            val rgb = color and 0x00FFFFFF
            return String.format("#%06X", rgb)
        }

        fun parseHexColor(hex: String): Int? {
            val cleaned = hex.trim().removePrefix("#")
            return when (cleaned.length) {
                6 -> cleaned.toLongOrNull(16)?.let { (0xFF000000L or it).toInt() }
                8 -> cleaned.toLongOrNull(16)?.toInt()
                else -> null
            }
        }

        fun withAlpha(color: Int, factor: Float): Int {
            val alpha = (factor.coerceIn(0f, 1f) * 255f).toInt() and 0xFF
            return (alpha shl 24) or (color and 0x00FFFFFF)
        }

        fun blendColors(from: Int, to: Int, ratio: Float): Int {
            val t = ratio.coerceIn(0f, 1f)
            val inv = 1f - t
            val r = (((from ushr 16) and 0xFF) * inv + ((to ushr 16) and 0xFF) * t).toInt().coerceIn(0, 255)
            val g = (((from ushr 8) and 0xFF) * inv + ((to ushr 8) and 0xFF) * t).toInt().coerceIn(0, 255)
            val b = ((from and 0xFF) * inv + (to and 0xFF) * t).toInt().coerceIn(0, 255)
            return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

        fun isLightColor(color: Int): Boolean {
            val r = (color ushr 16) and 0xFF
            val g = (color ushr 8) and 0xFF
            val b = color and 0xFF
            val luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
            return luminance >= 0.55
        }
    }
}

internal fun JSONObject.optNonNullString(key: String): String? {
    if (!has(key) || isNull(key)) return null
    return optString(key, "").takeIf { it.isNotEmpty() }
}

internal fun JSONObject.optTrimmedString(key: String): String? =
    optNonNullString(key)?.trim()?.takeIf { it.isNotEmpty() }
