package com.bal1st1k.geminiwidget.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.bal1st1k.geminiwidget.R
import com.bal1st1k.geminiwidget.config.AppConfig
import com.bal1st1k.geminiwidget.config.AssistantStyle
import com.bal1st1k.geminiwidget.security.SecureKeyStore
import com.bal1st1k.geminiwidget.ui.MainActivity
import com.bal1st1k.geminiwidget.ui.QuickAskActivity

/**
 * 4x2 themed home-screen widget routing Ask/Mic taps to the floating [QuickAskActivity] overlay
 * and response/Notes taps to [MainActivity].
 */
class AssistantWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        private const val REQUEST_ASK = 101
        private const val REQUEST_MIC = 102
        private const val REQUEST_NOTES = 103
        private const val REQUEST_OPEN_CHAT = 104

        fun updateAllWidgets(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val component = ComponentName(appContext, AssistantWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            for (id in ids) {
                updateAppWidget(appContext, manager, id)
            }
        }

        private fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val appConfig = AppConfig(context)
            val theme = appConfig.resolveActiveTheme(context)
            val provider = appConfig.selectedProvider
            val hasKey = !provider.requiresApiKey || SecureKeyStore(context).hasApiKey(provider)

            val shapeRes = shapeDrawableFor(theme.style)
            val strokeRes = strokeDrawableFor(theme.style)
            val bgAlpha = (theme.safeWidgetAlphaPercent * 255) / 100
            val previewCardAlpha = when (theme.style) {
                AssistantStyle.MINIMAL -> 0
                AssistantStyle.CONSOLE -> (bgAlpha * 0.65f).toInt().coerceIn(0, 255)
                AssistantStyle.AI_WEB,
                AssistantStyle.PAPER,
                AssistantStyle.AMBER_PHOSPHOR,
                AssistantStyle.BLUEPRINT,
                AssistantStyle.SAKURA,
                AssistantStyle.NOIR -> bgAlpha
            }
            val barAlpha = if (theme.style == AssistantStyle.MINIMAL) {
                (bgAlpha * 0.55f).toInt().coerceIn(0, 255)
            } else {
                bgAlpha
            }
            val strokeRgb = theme.borderColor or 0xFF000000.toInt()
            val borderAlpha = maxOf(bgAlpha, 180).coerceIn(0, 255)

            val views = RemoteViews(context.packageName, R.layout.widget_assistant)

            // Background + optional stroke layers via RemoteViews-safe ImageView resources
            bindLayeredBox(
                views = views,
                fillId = R.id.widget_bg,
                borderId = R.id.widget_bg_border,
                fillRes = shapeRes,
                strokeRes = strokeRes,
                fillColor = theme.backgroundColor,
                fillAlpha = bgAlpha,
                borderColor = strokeRgb,
                borderAlpha = borderAlpha
            )

            bindLayeredBox(
                views = views,
                fillId = R.id.widget_preview_bg,
                borderId = R.id.widget_preview_border,
                fillRes = shapeRes,
                strokeRes = if (previewCardAlpha > 0) strokeRes else null,
                fillColor = theme.surfaceColor,
                fillAlpha = previewCardAlpha,
                borderColor = strokeRgb,
                borderAlpha = borderAlpha
            )

            bindLayeredBox(
                views = views,
                fillId = R.id.widget_ask_bg,
                borderId = R.id.widget_ask_border,
                fillRes = shapeRes,
                strokeRes = strokeRes,
                fillColor = theme.surfaceColor,
                fillAlpha = barAlpha,
                borderColor = strokeRgb,
                borderAlpha = borderAlpha
            )

            bindLayeredBox(
                views = views,
                fillId = R.id.widget_mic_bg,
                borderId = R.id.widget_mic_border,
                fillRes = shapeRes,
                strokeRes = strokeRes,
                fillColor = theme.surfaceColor,
                fillAlpha = barAlpha,
                borderColor = strokeRgb,
                borderAlpha = borderAlpha
            )

            views.setImageViewResource(R.id.widget_notes_bg, shapeRes)
            views.setInt(R.id.widget_notes_bg, "setColorFilter", theme.accentColor)
            views.setInt(R.id.widget_notes_bg, "setImageAlpha", maxOf(bgAlpha, 210))

            // Style-specific divider and chrome
            val showDivider = theme.style == AssistantStyle.CONSOLE ||
                theme.style == AssistantStyle.PAPER ||
                theme.style == AssistantStyle.AMBER_PHOSPHOR ||
                theme.style == AssistantStyle.BLUEPRINT ||
                theme.style == AssistantStyle.NOIR
            views.setViewVisibility(R.id.widget_divider, if (showDivider) View.VISIBLE else View.GONE)
            if (showDivider) {
                val dividerColor = if (theme.style == AssistantStyle.PAPER) theme.textColor else strokeRgb
                views.setInt(R.id.widget_divider, "setColorFilter", dividerColor)
                views.setInt(R.id.widget_divider, "setImageAlpha", bgAlpha)
            }

            val titleText = when (theme.style) {
                AssistantStyle.CONSOLE -> "> AI_CLI"
                AssistantStyle.AI_WEB -> context.getString(R.string.app_name)
                AssistantStyle.MINIMAL -> context.getString(R.string.app_name)
                AssistantStyle.PAPER -> "AI Notebook"
                AssistantStyle.AMBER_PHOSPHOR -> "CRT://AI-ASSIST"
                AssistantStyle.BLUEPRINT -> "SYS // READY"
                AssistantStyle.SAKURA -> context.getString(R.string.app_name)
                AssistantStyle.NOIR -> "AI ASSIST"
            }
            val badgeText = when (theme.style) {
                AssistantStyle.CONSOLE -> "[CONSOLE]"
                AssistantStyle.AMBER_PHOSPHOR -> if (hasKey) "[OK]" else "[NO_KEY]"
                AssistantStyle.BLUEPRINT -> "FIG.01"
                AssistantStyle.NOIR -> "NOIR"
                else -> theme.style.displayName
            }
            val rawPreview = appConfig.lastAssistantPreview.ifBlank {
                if (hasKey) {
                    context.getString(R.string.widget_empty_preview)
                } else {
                    context.getString(R.string.missing_key_hint)
                }
            }
            val previewText = if (
                (theme.style == AssistantStyle.CONSOLE || theme.style == AssistantStyle.AMBER_PHOSPHOR) &&
                !rawPreview.startsWith(">")
            ) {
                "> $rawPreview"
            } else {
                rawPreview
            }

            val askPrompt = when (theme.style) {
                AssistantStyle.CONSOLE -> ">_ Ask..."
                AssistantStyle.AI_WEB -> "Message AI..."
                AssistantStyle.MINIMAL -> "Ask anything..."
                AssistantStyle.PAPER -> "Write an entry..."
                AssistantStyle.AMBER_PHOSPHOR -> "> Ask..."
                AssistantStyle.BLUEPRINT -> "SPEC // INPUT"
                AssistantStyle.SAKURA -> "Message AI..."
                AssistantStyle.NOIR -> "Enter prompt..."
            }

            views.setTextViewText(R.id.widget_title, titleText)
            views.setTextColor(
                R.id.widget_title,
                when (theme.style) {
                    AssistantStyle.CONSOLE, AssistantStyle.BLUEPRINT -> theme.accentColor
                    else -> theme.textColor
                }
            )

            views.setTextViewText(R.id.widget_style_badge, badgeText)
            views.setTextColor(
                R.id.widget_style_badge,
                when (theme.style) {
                    AssistantStyle.CONSOLE, AssistantStyle.AMBER_PHOSPHOR, AssistantStyle.BLUEPRINT -> theme.accentColor
                    else -> theme.secondaryTextColor
                }
            )

            views.setTextViewText(R.id.widget_preview, previewText)
            views.setTextColor(R.id.widget_preview, theme.textColor)

            views.setTextViewText(R.id.widget_ask_text, askPrompt)
            views.setTextColor(R.id.widget_ask_text, theme.hintTextColor)

            val showAskArrow = theme.style == AssistantStyle.AI_WEB ||
                theme.style == AssistantStyle.SAKURA ||
                theme.style == AssistantStyle.NOIR
            views.setViewVisibility(R.id.widget_ask_arrow, if (showAskArrow) View.VISIBLE else View.GONE)
            if (showAskArrow) {
                views.setTextViewText(R.id.widget_ask_arrow, if (theme.style == AssistantStyle.NOIR) "→" else "↑")
                views.setTextColor(R.id.widget_ask_arrow, theme.accentColor)
            }

            views.setTextViewText(
                R.id.widget_mic_text,
                when (theme.style) {
                    AssistantStyle.CONSOLE, AssistantStyle.AMBER_PHOSPHOR, AssistantStyle.BLUEPRINT -> "[MIC]"
                    AssistantStyle.NOIR -> "MIC"
                    else -> context.getString(R.string.btn_mic)
                }
            )
            views.setTextColor(R.id.widget_mic_text, theme.textColor)

            views.setTextViewText(
                R.id.widget_notes_text,
                when (theme.style) {
                    AssistantStyle.CONSOLE, AssistantStyle.AMBER_PHOSPHOR, AssistantStyle.BLUEPRINT -> "[NOTES]"
                    AssistantStyle.NOIR -> "NOTES"
                    else -> context.getString(R.string.btn_notes)
                }
            )
            views.setTextColor(R.id.widget_notes_text, theme.contrastOnAccent)

            // Click routing:
            // - Ask bar -> QuickAskActivity (text mode)
            // - Mic -> QuickAskActivity (voice mode)
            // - Notes -> MainActivity (Notes tab)
            // - Response preview / header -> MainActivity (Chat tab)
            val askIntent = buildQuickAskIntent(
                context = context,
                startVoice = false,
                requestCode = REQUEST_ASK + appWidgetId * 10
            )
            val micIntent = buildQuickAskIntent(
                context = context,
                startVoice = true,
                requestCode = REQUEST_MIC + appWidgetId * 10
            )
            val notesIntent = buildMainActivityIntent(
                context = context,
                extraKey = MainActivity.EXTRA_OPEN_NOTES,
                requestCode = REQUEST_NOTES + appWidgetId * 10
            )
            val openChatIntent = buildMainActivityIntent(
                context = context,
                extraKey = null,
                requestCode = REQUEST_OPEN_CHAT + appWidgetId * 10
            )

            views.setOnClickPendingIntent(R.id.widget_root, openChatIntent)
            views.setOnClickPendingIntent(R.id.widget_header, openChatIntent)
            views.setOnClickPendingIntent(R.id.widget_preview_container, openChatIntent)
            views.setOnClickPendingIntent(R.id.widget_ask_btn, askIntent)
            views.setOnClickPendingIntent(R.id.widget_mic_btn, micIntent)
            views.setOnClickPendingIntent(R.id.widget_notes_btn, notesIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun buildQuickAskIntent(
            context: Context,
            startVoice: Boolean,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, QuickAskActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(QuickAskActivity.EXTRA_START_VOICE, startVoice)
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun buildMainActivityIntent(
            context: Context,
            extraKey: String?,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                if (extraKey != null) {
                    putExtra(extraKey, true)
                }
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun bindLayeredBox(
            views: RemoteViews,
            fillId: Int,
            borderId: Int,
            fillRes: Int,
            strokeRes: Int?,
            fillColor: Int,
            fillAlpha: Int,
            borderColor: Int,
            borderAlpha: Int
        ) {
            views.setImageViewResource(fillId, fillRes)
            views.setInt(fillId, "setColorFilter", fillColor)
            views.setInt(fillId, "setImageAlpha", fillAlpha)

            if (strokeRes != null && borderAlpha > 0) {
                views.setViewVisibility(borderId, View.VISIBLE)
                views.setImageViewResource(borderId, strokeRes)
                views.setInt(borderId, "setColorFilter", borderColor)
                views.setInt(borderId, "setImageAlpha", borderAlpha)
            } else {
                views.setViewVisibility(borderId, View.GONE)
            }
        }

        internal fun shapeDrawableFor(style: AssistantStyle): Int = when (style) {
            AssistantStyle.AMBER_PHOSPHOR, AssistantStyle.NOIR -> R.drawable.widget_bg_zero
            AssistantStyle.CONSOLE, AssistantStyle.BLUEPRINT -> R.drawable.widget_bg_sharp
            AssistantStyle.PAPER -> R.drawable.widget_bg_medium
            AssistantStyle.AI_WEB, AssistantStyle.MINIMAL -> R.drawable.widget_bg_soft
            AssistantStyle.SAKURA -> R.drawable.widget_bg_extra_soft
        }

        internal fun strokeDrawableFor(style: AssistantStyle): Int? = when (style) {
            AssistantStyle.AMBER_PHOSPHOR -> R.drawable.widget_stroke_0dp_2dp
            AssistantStyle.NOIR -> R.drawable.widget_stroke_0dp_1dp
            AssistantStyle.CONSOLE, AssistantStyle.BLUEPRINT -> R.drawable.widget_stroke_2dp_1dp
            AssistantStyle.PAPER -> R.drawable.widget_stroke_8dp_1dp
            AssistantStyle.AI_WEB -> R.drawable.widget_stroke_16dp_1dp
            AssistantStyle.MINIMAL, AssistantStyle.SAKURA -> null
        }
    }
}
