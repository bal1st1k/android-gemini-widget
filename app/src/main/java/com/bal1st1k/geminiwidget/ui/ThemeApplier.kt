package com.bal1st1k.geminiwidget.ui

import android.app.Activity
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import com.bal1st1k.geminiwidget.config.AssistantStyle
import com.bal1st1k.geminiwidget.config.ThemeConfig
import kotlin.math.roundToInt

/**
 * Applies [ThemeConfig] styling across Android views using standard [GradientDrawable] and [Typeface].
 */
object ThemeApplier {

    fun typefaceFor(style: AssistantStyle): Typeface = when (style) {
        AssistantStyle.CONSOLE -> Typeface.MONOSPACE
        AssistantStyle.PAPER -> Typeface.SERIF
        AssistantStyle.AI_WEB, AssistantStyle.MINIMAL -> Typeface.SANS_SERIF
    }

    fun dpToPx(context: Context, dp: Float): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp,
            context.resources.displayMetrics
        ).roundToInt()

    fun roundedDrawable(
        context: Context,
        fillColor: Int,
        strokeColor: Int = 0,
        cornerRadiusDp: Float = 8f,
        strokeWidthDp: Float = 0f
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        setColor(fillColor)
        cornerRadius = dpToPx(context, cornerRadiusDp).toFloat()
        if (strokeWidthDp > 0f && strokeColor != 0) {
            setStroke(maxOf(1, dpToPx(context, strokeWidthDp)), strokeColor)
        }
    }

    fun applySystemBars(activity: Activity, theme: ThemeConfig) {
        val window = activity.window
        window.statusBarColor = theme.backgroundColor
        window.navigationBarColor = theme.backgroundColor

        val isLight = theme.isLightBackground
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let { controller ->
                val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                val appearance = if (isLight) mask else 0
                controller.setSystemBarsAppearance(appearance, mask)
            }
        } else {
            @Suppress("DEPRECATION")
            var flags = window.decorView.systemUiVisibility
            flags = if (isLight) {
                flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            } else {
                flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv() and
                    View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
            }
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = flags
        }
    }

    fun styleSurface(
        view: View,
        theme: ThemeConfig,
        fillColor: Int = theme.surfaceColor,
        cornerRadiusDp: Float = theme.style.cornerRadiusDp,
        strokeWidthDp: Float = theme.style.borderWidthDp,
        strokeColor: Int = theme.borderColor
    ) {
        view.background = roundedDrawable(
            context = view.context,
            fillColor = fillColor,
            strokeColor = strokeColor,
            cornerRadiusDp = cornerRadiusDp,
            strokeWidthDp = strokeWidthDp
        )
    }

    fun stylePrimaryButton(button: Button, theme: ThemeConfig) {
        button.background = roundedDrawable(
            context = button.context,
            fillColor = theme.accentColor,
            cornerRadiusDp = theme.style.cornerRadiusDp,
            strokeWidthDp = 0f
        )
        button.setTextColor(theme.contrastOnAccent)
        button.typeface = typefaceFor(theme.style)
    }

    fun styleGhostButton(
        button: Button,
        theme: ThemeConfig,
        mutedText: Boolean = false
    ) {
        button.background = roundedDrawable(
            context = button.context,
            fillColor = theme.surfaceColor,
            strokeColor = theme.borderColor,
            cornerRadiusDp = theme.style.cornerRadiusDp,
            strokeWidthDp = maxOf(theme.style.borderWidthDp, if (theme.style == AssistantStyle.MINIMAL) 0.75f else 1f)
        )
        button.setTextColor(if (mutedText) theme.secondaryTextColor else theme.textColor)
        button.typeface = typefaceFor(theme.style)
    }

    fun styleTabButton(button: Button, selected: Boolean, theme: ThemeConfig) {
        if (selected) {
            button.background = roundedDrawable(
                context = button.context,
                fillColor = theme.accentColor,
                cornerRadiusDp = theme.style.cornerRadiusDp,
                strokeWidthDp = 0f
            )
            button.setTextColor(theme.contrastOnAccent)
            button.setTypeface(typefaceFor(theme.style), Typeface.BOLD)
        } else {
            button.background = roundedDrawable(
                context = button.context,
                fillColor = theme.surfaceColor,
                strokeColor = theme.borderColor,
                cornerRadiusDp = theme.style.cornerRadiusDp,
                strokeWidthDp = theme.style.borderWidthDp
            )
            button.setTextColor(theme.secondaryTextColor)
            button.setTypeface(typefaceFor(theme.style), Typeface.NORMAL)
        }
    }

    fun styleInput(editText: EditText, theme: ThemeConfig) {
        val strokeDp = if (theme.style == AssistantStyle.MINIMAL) 1f else theme.style.borderWidthDp
        styleSurface(
            view = editText,
            theme = theme,
            fillColor = theme.surfaceColor,
            cornerRadiusDp = theme.style.cornerRadiusDp,
            strokeWidthDp = strokeDp,
            strokeColor = theme.borderColor
        )
        editText.setTextColor(theme.textColor)
        editText.setHintTextColor(theme.hintTextColor)
        editText.typeface = typefaceFor(theme.style)
    }

    fun styleText(
        textView: TextView,
        theme: ThemeConfig,
        secondary: Boolean = false,
        bold: Boolean = false
    ) {
        textView.setTextColor(if (secondary) theme.secondaryTextColor else theme.textColor)
        textView.setTypeface(typefaceFor(theme.style), if (bold) Typeface.BOLD else Typeface.NORMAL)
    }
}
