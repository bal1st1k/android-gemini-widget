package com.bal1st1k.geminiwidget.ui

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import com.bal1st1k.geminiwidget.config.AssistantStyle
import com.bal1st1k.geminiwidget.config.ThemeConfig
import kotlin.math.roundToInt

/**
 * Applies [ThemeConfig] styling across Android views using standard [GradientDrawable],
 * [LayerDrawable], and [Typeface].
 */
object ThemeApplier {

    fun typefaceFor(style: AssistantStyle): Typeface = when (style) {
        AssistantStyle.CONSOLE,
        AssistantStyle.AMBER_PHOSPHOR,
        AssistantStyle.BLUEPRINT -> Typeface.MONOSPACE
        AssistantStyle.PAPER -> Typeface.SERIF
        AssistantStyle.AI_WEB,
        AssistantStyle.MINIMAL,
        AssistantStyle.SAKURA,
        AssistantStyle.NOIR -> Typeface.SANS_SERIF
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

    fun underlineDrawable(
        context: Context,
        lineColor: Int,
        thicknessDp: Float = 2f
    ): Drawable {
        val bar = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(lineColor)
        }
        return LayerDrawable(arrayOf(bar)).apply {
            setLayerGravity(0, Gravity.BOTTOM or Gravity.FILL_HORIZONTAL)
            setLayerHeight(0, maxOf(1, dpToPx(context, thicknessDp)))
        }
    }

    fun applySystemBars(activity: Activity, theme: ThemeConfig) {
        val window = activity.window
        @Suppress("DEPRECATION")
        window.statusBarColor = theme.backgroundColor
        @Suppress("DEPRECATION")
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

    fun stylePrimaryButton(
        button: Button,
        theme: ThemeConfig,
        cornerRadiusDp: Float = theme.style.cornerRadiusDp
    ) {
        button.background = roundedDrawable(
            context = button.context,
            fillColor = theme.accentColor,
            cornerRadiusDp = cornerRadiusDp,
            strokeWidthDp = 0f
        )
        button.setTextColor(theme.contrastOnAccent)
        button.setTypeface(typefaceFor(theme.style), Typeface.BOLD)
    }

    fun styleGhostButton(
        button: Button,
        theme: ThemeConfig,
        mutedText: Boolean = false,
        cornerRadiusDp: Float = theme.style.cornerRadiusDp
    ) {
        val strokeDp = if (theme.style == AssistantStyle.SAKURA) 0f else maxOf(theme.style.borderWidthDp, 1f)
        button.background = roundedDrawable(
            context = button.context,
            fillColor = theme.surfaceColor,
            strokeColor = theme.borderColor,
            cornerRadiusDp = cornerRadiusDp,
            strokeWidthDp = strokeDp
        )
        button.setTextColor(if (mutedText) theme.secondaryTextColor else theme.textColor)
        button.setTypeface(typefaceFor(theme.style), Typeface.NORMAL)
    }

    fun styleTextOnlyButton(
        button: Button,
        theme: ThemeConfig,
        textColor: Int = theme.textColor,
        bold: Boolean = false
    ) {
        button.setBackgroundColor(Color.TRANSPARENT)
        button.setTextColor(textColor)
        button.setTypeface(typefaceFor(theme.style), if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    fun styleTabButton(button: Button, selected: Boolean, theme: ThemeConfig) {
        val tf = typefaceFor(theme.style)
        when (theme.style) {
            AssistantStyle.CONSOLE -> {
                button.background = if (selected) {
                    underlineDrawable(button.context, theme.accentColor, thicknessDp = 2f)
                } else {
                    null
                }
                if (!selected) button.setBackgroundColor(Color.TRANSPARENT)
                button.setTextColor(if (selected) theme.accentColor else theme.secondaryTextColor)
                button.setTypeface(tf, if (selected) Typeface.BOLD else Typeface.NORMAL)
            }

            AssistantStyle.AI_WEB -> {
                if (selected) {
                    button.background = roundedDrawable(
                        context = button.context,
                        fillColor = theme.accentColor,
                        cornerRadiusDp = 16f
                    )
                    button.setTextColor(theme.contrastOnAccent)
                    button.setTypeface(tf, Typeface.BOLD)
                } else {
                    button.setBackgroundColor(Color.TRANSPARENT)
                    button.setTextColor(theme.secondaryTextColor)
                    button.setTypeface(tf, Typeface.NORMAL)
                }
            }

            AssistantStyle.MINIMAL -> {
                if (selected) {
                    button.background = underlineDrawable(button.context, theme.accentColor, thicknessDp = 2f)
                    button.setTextColor(theme.textColor)
                    button.setTypeface(tf, Typeface.BOLD)
                } else {
                    button.setBackgroundColor(Color.TRANSPARENT)
                    button.setTextColor(theme.secondaryTextColor)
                    button.setTypeface(tf, Typeface.NORMAL)
                }
            }

            AssistantStyle.PAPER -> {
                if (selected) {
                    button.background = underlineDrawable(button.context, theme.accentColor, thicknessDp = 2f)
                    button.setTextColor(theme.textColor)
                    button.setTypeface(tf, Typeface.BOLD)
                } else {
                    button.setBackgroundColor(Color.TRANSPARENT)
                    button.setTextColor(theme.secondaryTextColor)
                    button.setTypeface(tf, Typeface.NORMAL)
                }
            }

            AssistantStyle.AMBER_PHOSPHOR -> {
                if (selected) {
                    button.background = roundedDrawable(
                        context = button.context,
                        fillColor = ThemeConfig.blendColors(theme.surfaceColor, theme.accentColor, 0.20f),
                        strokeColor = theme.borderColor,
                        cornerRadiusDp = 0f,
                        strokeWidthDp = 2f
                    )
                    button.setTextColor(theme.accentColor)
                    button.setTypeface(tf, Typeface.BOLD)
                } else {
                    button.setBackgroundColor(Color.TRANSPARENT)
                    button.setTextColor(theme.secondaryTextColor)
                    button.setTypeface(tf, Typeface.NORMAL)
                }
            }

            AssistantStyle.BLUEPRINT -> {
                if (selected) {
                    button.background = roundedDrawable(
                        context = button.context,
                        fillColor = ThemeConfig.blendColors(theme.surfaceColor, theme.accentColor, 0.18f),
                        strokeColor = theme.accentColor,
                        cornerRadiusDp = 2f,
                        strokeWidthDp = 1f
                    )
                    button.setTextColor(theme.accentColor)
                    button.setTypeface(tf, Typeface.BOLD)
                } else {
                    button.setBackgroundColor(Color.TRANSPARENT)
                    button.setTextColor(theme.secondaryTextColor)
                    button.setTypeface(tf, Typeface.NORMAL)
                }
            }

            AssistantStyle.SAKURA -> {
                if (selected) {
                    button.background = roundedDrawable(
                        context = button.context,
                        fillColor = theme.accentColor,
                        cornerRadiusDp = 20f,
                        strokeWidthDp = 0f
                    )
                    button.setTextColor(theme.contrastOnAccent)
                    button.setTypeface(tf, Typeface.BOLD)
                } else {
                    button.setBackgroundColor(Color.TRANSPARENT)
                    button.setTextColor(theme.secondaryTextColor)
                    button.setTypeface(tf, Typeface.NORMAL)
                }
            }

            AssistantStyle.NOIR -> {
                if (selected) {
                    button.background = roundedDrawable(
                        context = button.context,
                        fillColor = theme.textColor,
                        cornerRadiusDp = 0f,
                        strokeWidthDp = 0f
                    )
                    button.setTextColor(theme.backgroundColor)
                    button.setTypeface(tf, Typeface.BOLD)
                } else {
                    button.setBackgroundColor(Color.TRANSPARENT)
                    button.setTextColor(theme.secondaryTextColor)
                    button.setTypeface(tf, Typeface.NORMAL)
                }
            }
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
