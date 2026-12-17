package com.bal1st1k.geminiwidget.ui

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.bal1st1k.geminiwidget.config.AssistantStyle
import com.bal1st1k.geminiwidget.config.ThemeConfig
import java.util.Locale

internal class ChatEmptyStateRenderer(
    private val context: Context,
    private val onSubmitSuggestion: (String) -> Unit,
    private val onPrefillNote: (String) -> Unit,
    private val hasApiKey: () -> Boolean
) {
    fun build(theme: ThemeConfig): View {
        val tf = ThemeApplier.typefaceFor(theme.style)
        val hasKey = hasApiKey()

        return when (theme.style) {
            AssistantStyle.CONSOLE -> {
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(0, ThemeApplier.dpToPx(context, 8f), 0, ThemeApplier.dpToPx(context, 8f))

                    addView(TextView(context).apply {
                        text = if (hasKey) "AI_CLI // READY" else "AI_CLI // API_KEY_MISSING"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                        setTextColor(if (hasKey) theme.accentColor else theme.errorColor)
                        setTypeface(tf, Typeface.BOLD)
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 6f))
                    })
                    addView(TextView(context).apply {
                        text = "[tools] save_note, get_notes, delete_note, get_weather, create_calendar_event, get_calendar_events, save_class_schedule, get_class_schedule, toggle_schedule_reminders, schedule_notification"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        setTextColor(theme.secondaryTextColor)
                        typeface = tf
                        setLineSpacing(ThemeApplier.dpToPx(context, 3f).toFloat(), 1f)
                    })
                    if (!hasKey) {
                        addView(TextView(context).apply {
                            text = "[hint] Tap [cfg] to configure provider & API key."
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                            setTextColor(theme.hintTextColor)
                            typeface = tf
                            setPadding(0, ThemeApplier.dpToPx(context, 6f), 0, 0)
                        })
                    }
                }
            }

            AssistantStyle.AI_WEB -> {
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(0, ThemeApplier.dpToPx(context, 48f), 0, ThemeApplier.dpToPx(context, 24f))

                    addView(TextView(context).apply {
                        text = "How can I help?"
                        gravity = Gravity.CENTER
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
                        ThemeApplier.styleText(this, theme, bold = true)
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 18f))
                    })

                    val chips = listOf(
                        "Weather today" to true,
                        "Plans for tomorrow" to true,
                        "Save a note" to false
                    )
                    for (rowPair in chips.chunked(2)) {
                        val row = LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_HORIZONTAL
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply {
                                bottomMargin = ThemeApplier.dpToPx(context, 8f)
                            }
                        }
                        for ((label, autoSubmit) in rowPair) {
                            val chip = TextView(context).apply {
                                text = label
                                gravity = Gravity.CENTER
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                                ThemeApplier.styleText(this, theme)
                                val padH = ThemeApplier.dpToPx(context, 14f)
                                val padV = ThemeApplier.dpToPx(context, 9f)
                                setPadding(padH, padV, padH, padV)
                                layoutParams = LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.WRAP_CONTENT,
                                    LinearLayout.LayoutParams.WRAP_CONTENT
                                ).apply {
                                    val m = ThemeApplier.dpToPx(context, 4f)
                                    setMargins(m, 0, m, 0)
                                }
                                background = ThemeApplier.roundedDrawable(
                                    context = context,
                                    fillColor = theme.surfaceColor,
                                    strokeColor = theme.borderColor,
                                    cornerRadiusDp = 18f,
                                    strokeWidthDp = 1f
                                )
                                setOnClickListener {
                                    if (autoSubmit) {
                                        onSubmitSuggestion(label)
                                    } else {
                                        onPrefillNote("Save a note: ")
                                    }
                                }
                            }
                            row.addView(chip)
                        }
                        addView(row)
                    }

                    if (!hasKey) {
                        addView(TextView(context).apply {
                            text = context.getString(com.bal1st1k.geminiwidget.R.string.missing_key_hint)
                            gravity = Gravity.CENTER
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                            ThemeApplier.styleText(this, theme, secondary = true)
                            setPadding(0, ThemeApplier.dpToPx(context, 12f), 0, 0)
                        })
                    }
                }
            }

            AssistantStyle.MINIMAL -> {
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(0, ThemeApplier.dpToPx(context, 96f), 0, ThemeApplier.dpToPx(context, 48f))

                    addView(TextView(context).apply {
                        text = if (hasKey) "Ask anything." else context.getString(com.bal1st1k.geminiwidget.R.string.missing_key_hint)
                        gravity = Gravity.CENTER
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                        ThemeApplier.styleText(this, theme, secondary = true)
                    })
                }
            }

            AssistantStyle.PAPER -> {
                val dateHeader = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH))
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(0, ThemeApplier.dpToPx(context, 14f), 0, ThemeApplier.dpToPx(context, 14f))

                    addView(TextView(context).apply {
                        text = dateHeader
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                        ThemeApplier.styleText(this, theme, bold = true)
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 6f))
                    })
                    addView(TextView(context).apply {
                        text = if (hasKey) {
                            "Write a question, schedule a dated reminder into your calendar, check the weather, or jot down a timeless note."
                        } else {
                            context.getString(com.bal1st1k.geminiwidget.R.string.missing_key_hint)
                        }
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                        setLineSpacing(ThemeApplier.dpToPx(context, 4f).toFloat(), 1.05f)
                        ThemeApplier.styleText(this, theme, secondary = true)
                    })
                }
            }

            AssistantStyle.AMBER_PHOSPHOR -> {
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(
                        ThemeApplier.dpToPx(context, 12f),
                        ThemeApplier.dpToPx(context, 12f),
                        ThemeApplier.dpToPx(context, 12f),
                        ThemeApplier.dpToPx(context, 12f)
                    )
                    ThemeApplier.styleSurface(
                        view = this,
                        theme = theme,
                        fillColor = theme.surfaceColor,
                        cornerRadiusDp = 0f,
                        strokeWidthDp = 2f,
                        strokeColor = theme.borderColor
                    )

                    addView(TextView(context).apply {
                        text = if (hasKey) "CRT://AI-ASSIST [OK]" else "CRT://AI-ASSIST [NO_KEY]"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                        setTextColor(if (hasKey) theme.textColor else theme.errorColor)
                        setTypeface(tf, Typeface.BOLD)
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 6f))
                    })
                    addView(TextView(context).apply {
                        text = "> READY FOR COMMANDS: WEATHER / CALENDAR / NOTES / SCHEDULE"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        setTextColor(theme.secondaryTextColor)
                        typeface = tf
                        setLineSpacing(ThemeApplier.dpToPx(context, 3f).toFloat(), 1f)
                    })
                    if (!hasKey) {
                        addView(TextView(context).apply {
                            text = "> TAP [CFG] TO SAVE PROVIDER API KEY."
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                            setTextColor(theme.accentColor)
                            typeface = tf
                            setPadding(0, ThemeApplier.dpToPx(context, 6f), 0, 0)
                        })
                    }
                }
            }

            AssistantStyle.BLUEPRINT -> {
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(
                        ThemeApplier.dpToPx(context, 14f),
                        ThemeApplier.dpToPx(context, 12f),
                        ThemeApplier.dpToPx(context, 14f),
                        ThemeApplier.dpToPx(context, 12f)
                    )
                    ThemeApplier.styleSurface(
                        view = this,
                        theme = theme,
                        fillColor = theme.surfaceColor,
                        cornerRadiusDp = 2f,
                        strokeWidthDp = 1f,
                        strokeColor = theme.borderColor
                    )

                    addView(TextView(context).apply {
                        text = if (hasKey) "FIG.01 // SYSTEM SCHEMATIC READY" else "FIG.01 // API KEY REQUIRED"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                        setTextColor(if (hasKey) theme.accentColor else theme.errorColor)
                        setTypeface(tf, Typeface.BOLD)
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 6f))
                    })
                    addView(TextView(context).apply {
                        text = "SPEC // INPUT -> TOOLS: WEATHER, CALENDAR, SCHEDULE, NOTES"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        setTextColor(theme.secondaryTextColor)
                        typeface = tf
                        setLineSpacing(ThemeApplier.dpToPx(context, 3f).toFloat(), 1f)
                    })
                }
            }

            AssistantStyle.SAKURA -> {
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(0, ThemeApplier.dpToPx(context, 44f), 0, ThemeApplier.dpToPx(context, 24f))

                    addView(TextView(context).apply {
                        text = "Hello! How can I help?"
                        gravity = Gravity.CENTER
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
                        ThemeApplier.styleText(this, theme, bold = true)
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 16f))
                    })

                    val chips = listOf(
                        "Weather today" to true,
                        "Plans for tomorrow" to true,
                        "Save a note" to false
                    )
                    for (rowPair in chips.chunked(2)) {
                        val row = LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_HORIZONTAL
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply {
                                bottomMargin = ThemeApplier.dpToPx(context, 8f)
                            }
                        }
                        for ((label, autoSubmit) in rowPair) {
                            val chip = TextView(context).apply {
                                text = label
                                gravity = Gravity.CENTER
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                                ThemeApplier.styleText(this, theme)
                                val padH = ThemeApplier.dpToPx(context, 16f)
                                val padV = ThemeApplier.dpToPx(context, 10f)
                                setPadding(padH, padV, padH, padV)
                                layoutParams = LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.WRAP_CONTENT,
                                    LinearLayout.LayoutParams.WRAP_CONTENT
                                ).apply {
                                    val m = ThemeApplier.dpToPx(context, 4f)
                                    setMargins(m, 0, m, 0)
                                }
                                background = ThemeApplier.roundedDrawable(
                                    context = context,
                                    fillColor = theme.surfaceColor,
                                    cornerRadiusDp = 20f,
                                    strokeWidthDp = 0f
                                )
                                setOnClickListener {
                                    if (autoSubmit) {
                                        onSubmitSuggestion(label)
                                    } else {
                                        onPrefillNote("Save a note: ")
                                    }
                                }
                            }
                            row.addView(chip)
                        }
                        addView(row)
                    }

                    if (!hasKey) {
                        addView(TextView(context).apply {
                            text = context.getString(com.bal1st1k.geminiwidget.R.string.missing_key_hint)
                            gravity = Gravity.CENTER
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                            ThemeApplier.styleText(this, theme, secondary = true)
                            setPadding(0, ThemeApplier.dpToPx(context, 12f), 0, 0)
                        })
                    }
                }
            }

            AssistantStyle.NOIR -> {
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(
                        ThemeApplier.dpToPx(context, 14f),
                        ThemeApplier.dpToPx(context, 16f),
                        ThemeApplier.dpToPx(context, 14f),
                        ThemeApplier.dpToPx(context, 16f)
                    )
                    ThemeApplier.styleSurface(
                        view = this,
                        theme = theme,
                        fillColor = theme.surfaceColor,
                        cornerRadiusDp = 0f,
                        strokeWidthDp = 1f,
                        strokeColor = theme.borderColor
                    )

                    addView(TextView(context).apply {
                        text = "AI ASSIST"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                        letterSpacing = 0.08f
                        ThemeApplier.styleText(this, theme, bold = true)
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 6f))
                    })
                    addView(TextView(context).apply {
                        text = if (hasKey) {
                            "Monochrome workspace ready. Ask a question or run a local tool."
                        } else {
                            context.getString(com.bal1st1k.geminiwidget.R.string.missing_key_hint)
                        }
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                        setLineSpacing(ThemeApplier.dpToPx(context, 3f).toFloat(), 1.05f)
                        ThemeApplier.styleText(this, theme, secondary = true)
                    })
                }
            }
        }
    }
}
