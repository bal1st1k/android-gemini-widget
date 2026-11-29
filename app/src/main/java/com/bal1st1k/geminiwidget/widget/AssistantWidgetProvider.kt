package com.bal1st1k.geminiwidget.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.bal1st1k.geminiwidget.R
import com.bal1st1k.geminiwidget.config.AppConfig
import com.bal1st1k.geminiwidget.config.AssistantStyle
import com.bal1st1k.geminiwidget.config.ThemeConfig
import com.bal1st1k.geminiwidget.security.SecureKeyStore
import com.bal1st1k.geminiwidget.ui.MainActivity

/**
 * 4x2 themed home-screen widget displaying the latest assistant response and quick action triggers.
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
            val theme = appConfig.themeConfig
            val hasKey = SecureKeyStore(context).hasApiKey()

            val shapeRes = shapeDrawableFor(theme.style)
            val bgAlpha = (theme.safeWidgetAlphaPercent * 255) / 100
            val cardAlpha = if (theme.style == AssistantStyle.MINIMAL) {
                (bgAlpha * 0.72f).toInt().coerceIn(0, 255)
            } else {
                bgAlpha
            }

            val views = RemoteViews(context.packageName, R.layout.widget_assistant)

            // Background layers via RemoteViews-safe ImageView resource + color filter + image alpha
            views.setImageViewResource(R.id.widget_bg, shapeRes)
            views.setInt(R.id.widget_bg, "setColorFilter", theme.backgroundColor)
            views.setInt(R.id.widget_bg, "setImageAlpha", bgAlpha)

            views.setImageViewResource(R.id.widget_preview_bg, shapeRes)
            views.setInt(R.id.widget_preview_bg, "setColorFilter", theme.surfaceColor)
            views.setInt(R.id.widget_preview_bg, "setImageAlpha", cardAlpha)

            views.setImageViewResource(R.id.widget_ask_bg, shapeRes)
            views.setInt(R.id.widget_ask_bg, "setColorFilter", theme.surfaceColor)
            views.setInt(R.id.widget_ask_bg, "setImageAlpha", cardAlpha)

            views.setImageViewResource(R.id.widget_mic_bg, shapeRes)
            views.setInt(R.id.widget_mic_bg, "setColorFilter", theme.surfaceColor)
            views.setInt(R.id.widget_mic_bg, "setImageAlpha", cardAlpha)

            views.setImageViewResource(R.id.widget_notes_bg, shapeRes)
            views.setInt(R.id.widget_notes_bg, "setColorFilter", theme.accentColor)
            views.setInt(R.id.widget_notes_bg, "setImageAlpha", maxOf(bgAlpha, 210))

            // Text & accent coloring
            val titleText = if (theme.style == AssistantStyle.CONSOLE) {
                "> GEMINI WIDGET"
            } else {
                context.getString(R.string.app_name)
            }
            val badgeText = if (theme.style == AssistantStyle.CONSOLE) {
                "[${theme.style.name}]"
            } else {
                theme.style.displayName
            }
            val previewText = appConfig.lastAssistantPreview.ifBlank {
                if (hasKey) {
                    context.getString(R.string.widget_empty_preview)
                } else {
                    context.getString(R.string.missing_key_hint)
                }
            }

            views.setTextViewText(R.id.widget_title, titleText)
            views.setTextColor(R.id.widget_title, theme.textColor)

            views.setTextViewText(R.id.widget_style_badge, badgeText)
            views.setTextColor(
                R.id.widget_style_badge,
                if (theme.style == AssistantStyle.CONSOLE) theme.accentColor else theme.secondaryTextColor
            )

            views.setTextViewText(R.id.widget_preview, previewText)
            views.setTextColor(R.id.widget_preview, theme.textColor)

            views.setTextViewText(
                R.id.widget_ask_text,
                if (theme.style == AssistantStyle.CONSOLE) "> Ask..." else context.getString(R.string.widget_ask)
            )
            views.setTextColor(R.id.widget_ask_text, theme.hintTextColor)

            views.setTextColor(R.id.widget_mic_text, theme.textColor)
            views.setTextColor(R.id.widget_notes_text, theme.contrastOnAccent)

            // Click actions
            val askIntent = buildLaunchIntent(context, MainActivity.EXTRA_FOCUS_INPUT, REQUEST_ASK + appWidgetId * 10)
            val micIntent = buildLaunchIntent(context, MainActivity.EXTRA_MIC_ACTION, REQUEST_MIC + appWidgetId * 10)
            val notesIntent = buildLaunchIntent(context, MainActivity.EXTRA_OPEN_NOTES, REQUEST_NOTES + appWidgetId * 10)

            views.setOnClickPendingIntent(R.id.widget_preview_container, askIntent)
            views.setOnClickPendingIntent(R.id.widget_ask_btn, askIntent)
            views.setOnClickPendingIntent(R.id.widget_mic_btn, micIntent)
            views.setOnClickPendingIntent(R.id.widget_notes_btn, notesIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun buildLaunchIntent(
            context: Context,
            extraKey: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(extraKey, true)
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        internal fun shapeDrawableFor(style: AssistantStyle): Int = when (style) {
            AssistantStyle.CONSOLE -> R.drawable.widget_bg_sharp
            AssistantStyle.PAPER -> R.drawable.widget_bg_medium
            AssistantStyle.AI_WEB, AssistantStyle.MINIMAL -> R.drawable.widget_bg_soft
        }
    }
}
