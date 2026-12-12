package com.bal1st1k.geminiwidget.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.bal1st1k.geminiwidget.config.AppConfig
import com.bal1st1k.geminiwidget.config.AssistantStyle
import com.bal1st1k.geminiwidget.config.ThemeConfig

class SettingsPreviewRenderer(private val previewContextView: View) {
    private val context: Context
        get() = previewContextView.context

    fun renderThemeGrid(themeGridLayout: LinearLayout, draftTheme: ThemeConfig, appConfig: AppConfig, onStyleSelected: (AssistantStyle) -> Unit) {
        themeGridLayout.removeAllViews()
        val dp2 = ThemeApplier.dpToPx(context, 2.5f)
        val dp4 = ThemeApplier.dpToPx(context, 4f)
        val dp6 = ThemeApplier.dpToPx(context, 6f)
        val dp8 = ThemeApplier.dpToPx(context, 8f)
        val dp10 = ThemeApplier.dpToPx(context, 10f)
        val dotSize = ThemeApplier.dpToPx(context, 10f)

        for (pair in AssistantStyle.values().toList().chunked(2)) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp8 }
            }

            for ((colIdx, style) in pair.withIndex()) {
                val isSelected = style == draftTheme.style
                val cardTheme = if (isSelected) draftTheme else appConfig.getThemeForStyle(style)
                val tf = ThemeApplier.typefaceFor(style)

                val ringFrame = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp2, dp2, dp2, dp2)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (colIdx == 0) marginEnd = dp4 else marginStart = dp4
                    }
                    if (isSelected) {
                        background = ThemeApplier.roundedDrawable(
                            context = context,
                            fillColor = Color.TRANSPARENT,
                            strokeColor = 0xFFE6E6EC.toInt(),
                            cornerRadiusDp = style.cornerRadiusDp + 3f,
                            strokeWidthDp = 2f
                        )
                    }
                }

                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp10, dp8, dp10, dp8)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    ThemeApplier.styleSurface(
                        view = this,
                        theme = cardTheme,
                        fillColor = cardTheme.backgroundColor,
                        cornerRadiusDp = style.cornerRadiusDp,
                        strokeWidthDp = style.borderWidthDp,
                        strokeColor = cardTheme.borderColor
                    )
                    setOnClickListener {
                        onStyleSelected(style)
                    }
                }

                // Header row: Theme name + Light/Dark tag
                val titleRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp6 }
                }

                titleRow.addView(TextView(context).apply {
                    text = if (isSelected) "✓ ${style.displayName}" else style.displayName
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    setTextColor(cardTheme.textColor)
                    setTypeface(tf, Typeface.BOLD)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp4
                    }
                })

                val tagLabel = if (cardTheme.isLightBackground) "Light" else "Dark"
                titleRow.addView(TextView(context).apply {
                    text = tagLabel
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                    setTextColor(cardTheme.secondaryTextColor)
                    setTypeface(tf, Typeface.NORMAL)
                    setPadding(dp6, dp2 / 2, dp6, dp2 / 2)
                    background = ThemeApplier.roundedDrawable(
                        context = context,
                        fillColor = cardTheme.surfaceColor,
                        strokeColor = cardTheme.borderColor,
                        cornerRadiusDp = minOf(style.cornerRadiusDp, 10f),
                        strokeWidthDp = if (style.borderWidthDp > 0f) 1f else 0f
                    )
                })
                card.addView(titleRow)

                // Mini surface preview bar: font sample + bg/text/accent color dots
                val surfaceBar = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp8, dp6, dp8, dp6)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    ThemeApplier.styleSurface(
                        view = this,
                        theme = cardTheme,
                        fillColor = cardTheme.surfaceColor,
                        cornerRadiusDp = minOf(style.cornerRadiusDp, 12f),
                        strokeWidthDp = style.borderWidthDp,
                        strokeColor = cardTheme.borderColor
                    )
                }

                val fontSample = when (style) {
                    AssistantStyle.CONSOLE -> ">_ cli"
                    AssistantStyle.AMBER_PHOSPHOR -> "CRT >_"
                    AssistantStyle.BLUEPRINT -> "FIG.01"
                    AssistantStyle.PAPER -> "Aa · Serif"
                    AssistantStyle.NOIR -> "MONO"
                    AssistantStyle.AI_WEB, AssistantStyle.MINIMAL, AssistantStyle.SAKURA -> "Aa · Sans"
                }
                surfaceBar.addView(TextView(context).apply {
                    text = fontSample
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    setTextColor(cardTheme.accentColor)
                    setTypeface(tf, Typeface.BOLD)
                    maxLines = 1
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })

                val dots = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                for (dotColor in listOf(cardTheme.backgroundColor, cardTheme.textColor, cardTheme.accentColor)) {
                    dots.addView(View(context).apply {
                        layoutParams = LinearLayout.LayoutParams(dotSize, dotSize).apply {
                            marginStart = dp4
                        }
                        background = ThemeApplier.roundedDrawable(
                            context = context,
                            fillColor = dotColor,
                            strokeColor = 0x66888888,
                            cornerRadiusDp = 5f,
                            strokeWidthDp = 0.75f
                        )
                    })
                }
                surfaceBar.addView(dots)
                card.addView(surfaceBar)

                ringFrame.addView(card)
                row.addView(ringFrame)
            }

            if (pair.size == 1) {
                row.addView(View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, 1, 1f).apply { marginStart = dp4 }
                })
            }
            themeGridLayout.addView(row)
        }
    }

    fun bindSwatch(swatch: View, hexView: TextView, color: Int) {
        swatch.background = ThemeApplier.roundedDrawable(
            context = context,
            fillColor = color,
            strokeColor = 0x66888888,
            cornerRadiusDp = 4f,
            strokeWidthDp = 1f
        )
        hexView.text = ThemeConfig.formatHexColor(color)
    }

    fun renderLivePreview(previewBg: LinearLayout, draftTheme: ThemeConfig) {
        val t = draftTheme
        val tf = ThemeApplier.typefaceFor(t.style)
        val dp4 = ThemeApplier.dpToPx(context, 4f)
        val dp6 = ThemeApplier.dpToPx(context, 6f)
        val dp8 = ThemeApplier.dpToPx(context, 8f)
        val dp10 = ThemeApplier.dpToPx(context, 10f)
        val dp12 = ThemeApplier.dpToPx(context, 12f)

        previewBg.removeAllViews()
        ThemeApplier.styleSurface(
            view = previewBg,
            theme = t,
            fillColor = t.backgroundColor,
            cornerRadiusDp = t.style.cornerRadiusDp,
            strokeWidthDp = if (t.style == AssistantStyle.SAKURA) 0f else t.style.borderWidthDp.coerceAtLeast(1f),
            strokeColor = t.borderColor
        )

        when (t.style) {
            AssistantStyle.CONSOLE -> {
                previewBg.addView(previewLabel("ai@device:~$   [ chat ]  [ notes ]", 11f, t.secondaryTextColor, tf))
                previewBg.addView(previewDivider(t.borderColor, dp4, dp6))
                previewBg.addView(previewLabel("> Weather in Kyiv?", 12f, t.accentColor, tf, bold = true))
                previewBg.addView(previewLabel("[OK] get_weather · 180ms", 11f, t.accentColor, tf))
                previewBg.addView(previewLabel("Kyiv: +4°C, light rain.", 12.5f, t.textColor, tf, bottomPad = dp8))
                previewBg.addView(previewDivider(t.borderColor, 0, dp6))
                val bar = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                bar.addView(previewLabel(">_ Ask...", 12f, t.hintTextColor, tf).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                bar.addView(previewLabel("[RUN]", 11.5f, t.accentColor, tf, bold = true))
                previewBg.addView(bar)
            }

            AssistantStyle.AI_WEB -> {
                val topRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, 0, 0, dp8)
                }
                topRow.addView(previewLabel("AI Assist", 12f, t.textColor, tf, bold = true).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                val segPill = TextView(context).apply {
                    text = "Chat  |  Notes"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    setTextColor(t.secondaryTextColor)
                    typeface = tf
                    setPadding(dp8, dp4, dp8, dp4)
                    background = ThemeApplier.roundedDrawable(context, t.surfaceColor, t.borderColor, 14f, 1f)
                }
                topRow.addView(segPill)
                previewBg.addView(topRow)

                val userRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.END
                    setPadding(0, 0, 0, dp8)
                }
                val bubble = TextView(context).apply {
                    text = "Weather in Kyiv?"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTextColor(t.textColor)
                    typeface = tf
                    setPadding(dp10, dp6, dp10, dp6)
                    background = ThemeApplier.roundedDrawable(context, t.userBubbleColor, t.borderColor, 16f, 1f)
                }
                userRow.addView(bubble)
                previewBg.addView(userRow)

                previewBg.addView(previewLabel("AI", 11f, t.secondaryTextColor, tf, bold = true, bottomPad = dp4))
                val toolChip = TextView(context).apply {
                    text = "get_weather · Kyiv: 4°C"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    setTextColor(t.accentColor)
                    typeface = tf
                    setPadding(dp8, dp4 / 2, dp8, dp4 / 2)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp4 }
                    background = ThemeApplier.roundedDrawable(
                        context,
                        ThemeConfig.blendColors(t.surfaceColor, t.accentColor, 0.14f),
                        cornerRadiusDp = 12f
                    )
                }
                previewBg.addView(toolChip)
                previewBg.addView(previewLabel("Kyiv: +4°C, light rain.", 12.5f, t.textColor, tf, bottomPad = dp8))

                val pillBar = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp12, dp6, dp6, dp6)
                    background = ThemeApplier.roundedDrawable(context, t.surfaceColor, t.borderColor, 22f, 1f)
                }
                pillBar.addView(previewLabel("Message AI...", 12f, t.hintTextColor, tf).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                val sendDot = TextView(context).apply {
                    text = "↑"
                    gravity = Gravity.CENTER
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setTextColor(t.contrastOnAccent)
                    setTypeface(tf, Typeface.BOLD)
                    setPadding(dp8, dp4 / 2, dp8, dp4 / 2)
                    background = ThemeApplier.roundedDrawable(context, t.accentColor, cornerRadiusDp = 16f)
                }
                pillBar.addView(sendDot)
                previewBg.addView(pillBar)
            }

            AssistantStyle.MINIMAL -> {
                previewBg.addView(previewLabel("Chat    Notes", 11.5f, t.textColor, tf, bold = true, bottomPad = dp10))
                previewBg.addView(previewLabel("Weather in Kyiv?", 12.5f, t.textColor, tf, bold = true, bottomPad = dp8))
                val replyRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, 0, 0, dp10)
                }
                val bar = View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ThemeApplier.dpToPx(context, 2f),
                        LinearLayout.LayoutParams.MATCH_PARENT
                    ).apply { marginEnd = dp8 }
                    setBackgroundColor(t.accentColor)
                }
                replyRow.addView(bar)
                replyRow.addView(previewLabel("Kyiv: +4°C, light rain.", 12.5f, t.textColor, tf))
                previewBg.addView(replyRow)
                previewBg.addView(previewDivider(t.borderColor, 0, dp6))
                val bottom = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                bottom.addView(previewLabel("Ask anything...", 12f, t.hintTextColor, tf).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                bottom.addView(previewLabel("→", 14f, t.accentColor, tf, bold = true))
                previewBg.addView(bottom)
            }

            AssistantStyle.PAPER -> {
                previewBg.addView(previewLabel("AI Notebook · ${t.safeWidgetAlphaPercent}%", 12f, t.textColor, tf, bold = true))
                previewBg.addView(previewDivider(t.textColor, dp4, dp8, heightDp = 1.5f))
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp10, dp8, dp10, dp8)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp8 }
                }
                ThemeApplier.styleSurface(card, t, fillColor = t.surfaceColor, cornerRadiusDp = 8f, strokeWidthDp = 1f)
                card.addView(previewLabel("PROMPT", 9.5f, t.secondaryTextColor, tf, bold = true))
                card.addView(previewLabel("Weather in Kyiv?", 12f, t.textColor, tf, bottomPad = dp6))
                card.addView(previewLabel("RESPONSE", 9.5f, t.accentColor, tf, bold = true))
                card.addView(previewLabel("Kyiv: +4°C, light rain.", 12.5f, t.textColor, tf))
                previewBg.addView(card)

                val formCard = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp10, dp6, dp6, dp6)
                }
                ThemeApplier.styleSurface(formCard, t, fillColor = t.surfaceColor, cornerRadiusDp = 8f, strokeWidthDp = 1f)
                formCard.addView(previewLabel("Write an entry...", 12f, t.hintTextColor, tf).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                val sendBtn = TextView(context).apply {
                    text = "→"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTextColor(t.contrastOnAccent)
                    setTypeface(tf, Typeface.BOLD)
                    setPadding(dp8, dp4 / 2, dp8, dp4 / 2)
                    background = ThemeApplier.roundedDrawable(context, t.accentColor, cornerRadiusDp = 6f)
                }
                formCard.addView(sendBtn)
                previewBg.addView(formCard)
            }

            AssistantStyle.AMBER_PHOSPHOR -> {
                previewBg.addView(previewLabel("CRT://AI-ASSIST          [CFG]", 11.5f, t.textColor, tf, bold = true))
                previewBg.addView(previewDivider(t.borderColor, dp4, dp6, heightDp = 2f))
                previewBg.addView(previewLabel("> Weather in Kyiv?", 12f, t.accentColor, tf, bold = true))
                val respCard = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp8, dp6, dp8, dp6)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = dp4
                        bottomMargin = dp6
                    }
                }
                ThemeApplier.styleSurface(respCard, t, fillColor = t.surfaceColor, cornerRadiusDp = 0f, strokeWidthDp = 2f)
                respCard.addView(previewLabel("[OK] get_weather · 180ms", 10.5f, t.accentColor, tf))
                respCard.addView(previewLabel("Kyiv: +4°C, light rain.", 12f, t.textColor, tf))
                previewBg.addView(respCard)
                val bar = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp8, dp4, dp8, dp4)
                }
                ThemeApplier.styleSurface(bar, t, fillColor = t.surfaceColor, cornerRadiusDp = 0f, strokeWidthDp = 2f)
                bar.addView(previewLabel("> CRT INPUT...", 11.5f, t.hintTextColor, tf).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                bar.addView(previewLabel("[RUN]", 11.5f, t.textColor, tf, bold = true))
                previewBg.addView(bar)
            }

            AssistantStyle.BLUEPRINT -> {
                previewBg.addView(previewLabel("SPEC // AI-ASSIST    FIG.01", 11f, t.accentColor, tf, bold = true))
                previewBg.addView(previewDivider(t.borderColor, dp4, dp6))
                val inCard = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp8, dp6, dp8, dp6)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp6 }
                }
                ThemeApplier.styleSurface(inCard, t, fillColor = t.userBubbleColor, cornerRadiusDp = 2f, strokeWidthDp = 1f)
                inCard.addView(previewLabel("SPEC // INPUT", 9.5f, t.accentColor, tf, bold = true))
                inCard.addView(previewLabel("Weather in Kyiv?", 12f, t.textColor, tf))
                previewBg.addView(inCard)
                val outCard = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp8, dp6, dp8, dp6)
                }
                ThemeApplier.styleSurface(outCard, t, fillColor = t.surfaceColor, cornerRadiusDp = 2f, strokeWidthDp = 1f)
                outCard.addView(previewLabel("SYS // READY", 9.5f, t.accentColor, tf, bold = true))
                outCard.addView(previewLabel("Kyiv: +4°C, light rain.", 12f, t.textColor, tf))
                previewBg.addView(outCard)
            }

            AssistantStyle.SAKURA -> {
                val userRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.END
                    setPadding(0, 0, 0, dp8)
                }
                val bubble = TextView(context).apply {
                    text = "Weather in Kyiv?"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTextColor(t.textColor)
                    typeface = tf
                    setPadding(dp10, dp6, dp10, dp6)
                    background = ThemeApplier.roundedDrawable(context, t.userBubbleColor, cornerRadiusDp = 20f)
                }
                userRow.addView(bubble)
                previewBg.addView(userRow)

                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp10, dp8, dp10, dp8)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp8 }
                    background = ThemeApplier.roundedDrawable(context, t.surfaceColor, cornerRadiusDp = 20f)
                }
                card.addView(previewLabel("AI", 10.5f, t.accentColor, tf, bold = true, bottomPad = dp4 / 2))
                card.addView(previewLabel("Kyiv: +4°C, light rain.", 12f, t.textColor, tf))
                previewBg.addView(card)

                val pillBar = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp12, dp6, dp6, dp6)
                    background = ThemeApplier.roundedDrawable(context, t.surfaceColor, cornerRadiusDp = 24f)
                }
                pillBar.addView(previewLabel("Message AI...", 12f, t.hintTextColor, tf).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                pillBar.addView(TextView(context).apply {
                    text = "↑"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    setTextColor(t.contrastOnAccent)
                    setTypeface(tf, Typeface.BOLD)
                    setPadding(dp8, dp4 / 2, dp8, dp4 / 2)
                    background = ThemeApplier.roundedDrawable(context, t.accentColor, cornerRadiusDp = 20f)
                })
                previewBg.addView(pillBar)
            }

            AssistantStyle.NOIR -> {
                previewBg.addView(previewLabel("AI ASSIST", 12f, t.textColor, tf, bold = true))
                previewBg.addView(previewDivider(t.borderColor, dp4, dp8))
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp10, dp8, dp10, dp8)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp8 }
                }
                ThemeApplier.styleSurface(card, t, fillColor = t.surfaceColor, cornerRadiusDp = 0f, strokeWidthDp = 1f)
                card.addView(previewLabel("USER", 9.5f, t.secondaryTextColor, tf, bold = true))
                card.addView(previewLabel("Weather in Kyiv?", 12f, t.textColor, tf, bottomPad = dp6))
                card.addView(previewLabel("ASSISTANT", 9.5f, t.secondaryTextColor, tf, bold = true))
                card.addView(previewLabel("Kyiv: +4°C, light rain.", 12f, t.textColor, tf))
                previewBg.addView(card)

                val bar = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp10, dp6, dp6, dp6)
                }
                ThemeApplier.styleSurface(bar, t, fillColor = t.surfaceColor, cornerRadiusDp = 0f, strokeWidthDp = 1f)
                bar.addView(previewLabel("Enter prompt...", 12f, t.hintTextColor, tf).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                bar.addView(TextView(context).apply {
                    text = "→"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTextColor(t.contrastOnAccent)
                    setTypeface(tf, Typeface.BOLD)
                    setPadding(dp8, dp4 / 2, dp8, dp4 / 2)
                    background = ThemeApplier.roundedDrawable(context, t.accentColor, cornerRadiusDp = 0f)
                })
                previewBg.addView(bar)
            }
        }
    }

    private fun previewLabel(
        text: String,
        sizeSp: Float,
        color: Int,
        tf: Typeface,
        bold: Boolean = false,
        bottomPad: Int = 0
    ): TextView = TextView(context).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        setTextColor(color)
        setTypeface(tf, if (bold) Typeface.BOLD else Typeface.NORMAL)
        if (bottomPad > 0) setPadding(0, 0, 0, bottomPad)
    }

    private fun previewDivider(color: Int, topMargin: Int, bottomMargin: Int, heightDp: Float = 1f): View =
        View(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                maxOf(1, ThemeApplier.dpToPx(context, heightDp))
            ).apply {
                this.topMargin = topMargin
                this.bottomMargin = bottomMargin
            }
            setBackgroundColor(color)
        }

}
