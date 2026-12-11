package com.bal1st1k.geminiwidget.ui

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.bal1st1k.geminiwidget.config.AssistantStyle
import com.bal1st1k.geminiwidget.config.ThemeConfig
import com.bal1st1k.geminiwidget.notes.NoteRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal class MainChatRenderer(
    private val context: Context,
    private val messagesLayout: LinearLayout,
    private val scrollOutput: ScrollView,
    private val notesLayout: LinearLayout,
    private val noteRepository: NoteRepository,
    private val resolveTheme: () -> ThemeConfig,
    private val onSubmitSuggestion: (String) -> Unit,
    private val onPrefillNote: (String) -> Unit,
    private val hasApiKey: () -> Boolean
) {
    fun renderChatEntries(entries: List<ChatEntry>) {
        val theme = resolveTheme()
        messagesLayout.removeAllViews()

        if (entries.isEmpty()) {
            messagesLayout.addView(buildEmptyStateView(theme))
            return
        }

        for (entry in entries) {
            val view = when (entry) {
                is ChatEntry.User -> buildUserView(entry.text, theme)
                is ChatEntry.Assistant -> buildAssistantView(entry, theme)
                is ChatEntry.Error -> buildErrorView(entry.text, theme)
            }
            messagesLayout.addView(view)
        }

        scrollOutput.post { scrollOutput.fullScroll(View.FOCUS_DOWN) }
    }

    fun renderNotesTab() {
        val theme = resolveTheme()
        notesLayout.removeAllViews()
        val notes = noteRepository.list()

        if (notes.isEmpty()) {
            val emptyText = TextView(context).apply {
                text = "No notes yet. Ask AI Assist to save a note without a date or time."
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding(0, ThemeApplier.dpToPx(context, 24f), 0, 0)
                ThemeApplier.styleText(this, theme, secondary = true)
            }
            notesLayout.addView(emptyText)
            return
        }

        val formatter = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
        for (note in notes) {
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = marginParams(bottomDp = 10f)
                val pad = ThemeApplier.dpToPx(
                    context,
                    if (theme.style == AssistantStyle.CONSOLE || theme.style == AssistantStyle.AMBER_PHOSPHOR) 10f else 14f
                )
                setPadding(pad, pad, pad, pad)
            }
            when (theme.style) {
                AssistantStyle.CONSOLE -> {
                    ThemeApplier.styleSurface(
                        view = card,
                        theme = theme,
                        fillColor = theme.surfaceColor,
                        cornerRadiusDp = 2f,
                        strokeWidthDp = 1f
                    )
                }
                AssistantStyle.MINIMAL -> {
                    ThemeApplier.styleSurface(
                        view = card,
                        theme = theme,
                        fillColor = ThemeConfig.blendColors(theme.backgroundColor, theme.textColor, 0.04f),
                        cornerRadiusDp = 12f,
                        strokeWidthDp = 0f
                    )
                }
                AssistantStyle.AI_WEB,
                AssistantStyle.PAPER,
                AssistantStyle.AMBER_PHOSPHOR,
                AssistantStyle.BLUEPRINT,
                AssistantStyle.SAKURA,
                AssistantStyle.NOIR -> {
                    ThemeApplier.styleSurface(view = card, theme = theme)
                }
            }

            val dateView = TextView(context).apply {
                text = formatter.format(Date(note.createdAtMillis))
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 4f))
                ThemeApplier.styleText(this, theme, secondary = true)
            }
            val bodyView = TextView(context).apply {
                text = note.text
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
                setLineSpacing(ThemeApplier.dpToPx(context, 3f).toFloat(), 1f)
                setTextIsSelectable(true)
                ThemeApplier.styleText(this, theme)
            }

            card.addView(dateView)
            card.addView(bodyView)
            notesLayout.addView(card)
        }
    }

    fun itemSpacingDp(theme: ThemeConfig): Float = when (theme.style) {
        AssistantStyle.MINIMAL -> 18f
        AssistantStyle.CONSOLE, AssistantStyle.AMBER_PHOSPHOR -> 10f
        AssistantStyle.AI_WEB,
        AssistantStyle.PAPER,
        AssistantStyle.BLUEPRINT,
        AssistantStyle.SAKURA,
        AssistantStyle.NOIR -> 14f
    }

    fun marginParams(bottomDp: Float): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = ThemeApplier.dpToPx(context, bottomDp)
        }

    fun buildReplyBodyView(text: String, theme: ThemeConfig): TextView = TextView(context).apply {
        this.text = text
        setTextSize(
            TypedValue.COMPLEX_UNIT_SP,
            when (theme.style) {
                AssistantStyle.CONSOLE, AssistantStyle.AMBER_PHOSPHOR -> 13.5f
                AssistantStyle.BLUEPRINT -> 14f
                else -> 15f
            }
        )
        setLineSpacing(ThemeApplier.dpToPx(context, 4f).toFloat(), 1.08f)
        setTextIsSelectable(true)
        ThemeApplier.styleText(this, theme)
    }

    fun buildToolPill(call: com.bal1st1k.geminiwidget.gemini.ToolCallLog, theme: ThemeConfig): TextView {
        val tag = if (call.ok) "ok" else "err"
        val pillCorner = when (theme.style) {
            AssistantStyle.NOIR, AssistantStyle.AMBER_PHOSPHOR -> 0f
            AssistantStyle.BLUEPRINT -> 2f
            AssistantStyle.SAKURA -> 16f
            else -> 12f
        }
        return TextView(context).apply {
            text = "${call.name} · $tag · ${call.summary}"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            val padH = ThemeApplier.dpToPx(context, 9f)
            val padV = ThemeApplier.dpToPx(context, 4f)
            setPadding(padH, padV, padH, padV)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = ThemeApplier.dpToPx(context, 6f)
            }
            val pillFill = if (call.ok) {
                ThemeConfig.blendColors(theme.surfaceColor, theme.accentColor, 0.14f)
            } else {
                ThemeConfig.blendColors(theme.surfaceColor, theme.errorColor, 0.16f)
            }
            background = ThemeApplier.roundedDrawable(
                context = context,
                fillColor = pillFill,
                strokeColor = if (theme.style == AssistantStyle.NOIR || theme.style == AssistantStyle.BLUEPRINT) theme.borderColor else 0,
                cornerRadiusDp = pillCorner,
                strokeWidthDp = if (theme.style == AssistantStyle.NOIR || theme.style == AssistantStyle.BLUEPRINT) 1f else 0f
            )
            setTextColor(if (call.ok) theme.accentColor else theme.errorColor)
            typeface = ThemeApplier.typefaceFor(theme.style)
        }
    }

    fun buildErrorView(text: String, theme: ThemeConfig): View {
        val prefix = when (theme.style) {
            AssistantStyle.CONSOLE, AssistantStyle.AMBER_PHOSPHOR -> "[ERR] "
            AssistantStyle.BLUEPRINT -> "SYS // ERR: "
            else -> "Error: "
        }
        if (theme.style == AssistantStyle.CONSOLE || theme.style == AssistantStyle.MINIMAL) {
            return TextView(context).apply {
                this.text = "$prefix$text"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                setTextColor(theme.errorColor)
                typeface = ThemeApplier.typefaceFor(theme.style)
                setTextIsSelectable(true)
                layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
            }
        }
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
            val pad = ThemeApplier.dpToPx(context, 12f)
            setPadding(pad, pad, pad, pad)
        }
        ThemeApplier.styleSurface(
            view = card,
            theme = theme,
            fillColor = ThemeConfig.blendColors(theme.surfaceColor, theme.errorColor, 0.14f),
            strokeColor = theme.errorColor,
            strokeWidthDp = if (theme.style == AssistantStyle.SAKURA) 0f else theme.style.borderWidthDp.coerceAtLeast(1f)
        )
        card.addView(TextView(context).apply {
            this.text = "$prefix$text"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(theme.errorColor)
            typeface = ThemeApplier.typefaceFor(theme.style)
            setTextIsSelectable(true)
        })
        return card
    }

    private fun buildEmptyStateView(theme: ThemeConfig): View {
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
                        text = "[tools] wake_laptop, save_note, get_notes, delete_note, get_weather, create_calendar_event, get_calendar_events, save_class_schedule, get_class_schedule, toggle_schedule_reminders, schedule_notification"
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
                        "Save a note" to false,
                        "Wake laptop" to true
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
                        text = "> READY FOR COMMANDS: WEATHER / CALENDAR / NOTES / SCHEDULE / WOL"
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
                        text = "SPEC // INPUT -> TOOLS: WEATHER, CALENDAR, SCHEDULE, NOTES, WAKE_LAPTOP"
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
                        "Save a note" to false,
                        "Wake laptop" to true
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

    private fun buildUserView(text: String, theme: ThemeConfig): View {
        val wrapper = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
            gravity = if (theme.style == AssistantStyle.AI_WEB || theme.style == AssistantStyle.SAKURA) Gravity.END else Gravity.START
        }

        when (theme.style) {
            AssistantStyle.CONSOLE -> {
                val tv = TextView(context).apply {
                    this.text = "> $text"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    setTextColor(theme.accentColor)
                    setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                    setTextIsSelectable(true)
                }
                wrapper.addView(tv)
            }

            AssistantStyle.AI_WEB -> {
                val maxBubbleWidth = (context.resources.displayMetrics.widthPixels * 0.80f).toInt()
                val bubble = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    val padH = ThemeApplier.dpToPx(context, 14f)
                    val padV = ThemeApplier.dpToPx(context, 10f)
                    setPadding(padH, padV, padH, padV)
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                }
                ThemeApplier.styleSurface(view = bubble, theme = theme, fillColor = theme.userBubbleColor, cornerRadiusDp = 18f, strokeWidthDp = 0f)
                val tv = TextView(context).apply {
                    this.text = text
                    maxWidth = maxBubbleWidth
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    setTextIsSelectable(true)
                    ThemeApplier.styleText(this, theme)
                }
                bubble.addView(tv)
                wrapper.addView(bubble)
            }

            AssistantStyle.MINIMAL -> {
                val tv = TextView(context).apply {
                    this.text = text
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    setTextIsSelectable(true)
                    setPadding(0, ThemeApplier.dpToPx(context, 4f), 0, 0)
                    ThemeApplier.styleText(this, theme, bold = true)
                }
                wrapper.addView(tv)
            }

            AssistantStyle.PAPER -> {
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    val pad = ThemeApplier.dpToPx(context, 12f)
                    setPadding(pad, pad, pad, pad)
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                }
                ThemeApplier.styleSurface(view = card, theme = theme, fillColor = ThemeConfig.blendColors(theme.surfaceColor, theme.backgroundColor, 0.35f), cornerRadiusDp = 8f, strokeWidthDp = 1f)
                val label = TextView(context).apply {
                    this.text = "PROMPT"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                    setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 3f))
                    ThemeApplier.styleText(this, theme, secondary = true, bold = true)
                }
                val tv = TextView(context).apply {
                    this.text = text
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    setTextIsSelectable(true)
                    ThemeApplier.styleText(this, theme)
                }
                card.addView(label)
                card.addView(tv)
                wrapper.addView(card)
            }

            AssistantStyle.AMBER_PHOSPHOR -> {
                val tv = TextView(context).apply {
                    this.text = "> $text"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    setTextColor(theme.accentColor)
                    setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                    setTextIsSelectable(true)
                }
                wrapper.addView(tv)
            }

            AssistantStyle.BLUEPRINT -> {
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    val pad = ThemeApplier.dpToPx(context, 10f)
                    setPadding(pad, pad, pad, pad)
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                }
                ThemeApplier.styleSurface(view = card, theme = theme, fillColor = theme.userBubbleColor, cornerRadiusDp = 2f, strokeWidthDp = 1f, strokeColor = theme.borderColor)
                val label = TextView(context).apply {
                    this.text = "SPEC // INPUT"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                    setTextColor(theme.accentColor)
                    setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                    setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 3f))
                }
                val tv = TextView(context).apply {
                    this.text = text
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    setTextIsSelectable(true)
                    ThemeApplier.styleText(this, theme)
                }
                card.addView(label)
                card.addView(tv)
                wrapper.addView(card)
            }

            AssistantStyle.SAKURA -> {
                val maxBubbleWidth = (context.resources.displayMetrics.widthPixels * 0.80f).toInt()
                val bubble = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    val padH = ThemeApplier.dpToPx(context, 16f)
                    val padV = ThemeApplier.dpToPx(context, 11f)
                    setPadding(padH, padV, padH, padV)
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                }
                ThemeApplier.styleSurface(view = bubble, theme = theme, fillColor = theme.userBubbleColor, cornerRadiusDp = 20f, strokeWidthDp = 0f)
                val tv = TextView(context).apply {
                    this.text = text
                    maxWidth = maxBubbleWidth
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    setTextIsSelectable(true)
                    ThemeApplier.styleText(this, theme)
                }
                bubble.addView(tv)
                wrapper.addView(bubble)
            }

            AssistantStyle.NOIR -> {
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    val pad = ThemeApplier.dpToPx(context, 12f)
                    setPadding(pad, pad, pad, pad)
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                }
                ThemeApplier.styleSurface(view = card, theme = theme, fillColor = theme.userBubbleColor, cornerRadiusDp = 0f, strokeWidthDp = 1f, strokeColor = theme.borderColor)
                val label = TextView(context).apply {
                    this.text = "USER"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                    letterSpacing = 0.08f
                    setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 3f))
                    ThemeApplier.styleText(this, theme, secondary = true, bold = true)
                }
                val tv = TextView(context).apply {
                    this.text = text
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    setTextIsSelectable(true)
                    ThemeApplier.styleText(this, theme)
                }
                card.addView(label)
                card.addView(tv)
                wrapper.addView(card)
            }
        }
        return wrapper
    }

    private fun buildAssistantView(entry: ChatEntry.Assistant, theme: ThemeConfig): View {
        val visibleCalls = if (theme.style == AssistantStyle.MINIMAL) entry.toolCalls.filter { !it.ok } else entry.toolCalls

        return when (theme.style) {
            AssistantStyle.CONSOLE -> {
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
                    for (call in visibleCalls) {
                        val tag = if (call.ok) "OK" else "ERR"
                        val timing = if (call.durationMs > 0L) " · ${call.durationMs}ms" else ""
                        addView(TextView(context).apply {
                            text = "[$tag] ${call.name}$timing · ${call.summary}"
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                            setTextColor(if (call.ok) theme.accentColor else theme.errorColor)
                            typeface = Typeface.MONOSPACE
                            setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 3f))
                        })
                    }
                    addView(buildReplyBodyView(entry.text, theme))
                }
            }

            AssistantStyle.AI_WEB -> {
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
                    setPadding(0, ThemeApplier.dpToPx(context, 2f), 0, ThemeApplier.dpToPx(context, 4f))
                    addView(TextView(context).apply {
                        text = "AI"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 4f))
                        ThemeApplier.styleText(this, theme, secondary = true, bold = true)
                    })
                    for (call in visibleCalls) addView(buildToolPill(call, theme))
                    addView(buildReplyBodyView(entry.text, theme))
                }
            }

            AssistantStyle.MINIMAL -> {
                LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
                    setPadding(0, ThemeApplier.dpToPx(context, 2f), 0, ThemeApplier.dpToPx(context, 4f))
                    val leftBar = View(context).apply {
                        layoutParams = LinearLayout.LayoutParams(maxOf(1, ThemeApplier.dpToPx(context, 2f)), LinearLayout.LayoutParams.MATCH_PARENT).apply {
                            marginEnd = ThemeApplier.dpToPx(context, 12f)
                        }
                        setBackgroundColor(theme.accentColor)
                    }
                    val contentCol = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    for (call in visibleCalls) contentCol.addView(buildToolPill(call, theme))
                    contentCol.addView(buildReplyBodyView(entry.text, theme))
                    addView(leftBar)
                    addView(contentCol)
                }
            }

            AssistantStyle.PAPER -> {
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
                    val pad = ThemeApplier.dpToPx(context, 14f)
                    setPadding(pad, pad, pad, pad)
                    ThemeApplier.styleSurface(view = this, theme = theme, fillColor = theme.surfaceColor, cornerRadiusDp = 8f, strokeWidthDp = 1f)
                    addView(TextView(context).apply {
                        text = "RESPONSE"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                        setTextColor(theme.accentColor)
                        setTypeface(Typeface.SERIF, Typeface.BOLD)
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 4f))
                    })
                    for (call in visibleCalls) addView(TextView(context).apply {
                        val statusWord = if (call.ok) "ok" else "error"
                        text = "${call.name} ($statusWord): ${call.summary}"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        setTextColor(if (call.ok) theme.secondaryTextColor else theme.errorColor)
                        typeface = Typeface.SERIF
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 6f))
                    })
                    addView(buildReplyBodyView(entry.text, theme))
                }
            }

            AssistantStyle.AMBER_PHOSPHOR -> {
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
                    val pad = ThemeApplier.dpToPx(context, 10f)
                    setPadding(pad, pad, pad, pad)
                    ThemeApplier.styleSurface(view = this, theme = theme, fillColor = theme.surfaceColor, cornerRadiusDp = 0f, strokeWidthDp = 2f, strokeColor = theme.borderColor)
                    for (call in visibleCalls) {
                        val tag = if (call.ok) "OK" else "ERR"
                        val timing = if (call.durationMs > 0L) " · ${call.durationMs}ms" else ""
                        addView(TextView(context).apply {
                            text = "[$tag] ${call.name}$timing · ${call.summary}"
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                            setTextColor(if (call.ok) theme.accentColor else theme.errorColor)
                            typeface = Typeface.MONOSPACE
                            setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 4f))
                        })
                    }
                    addView(buildReplyBodyView(entry.text, theme))
                }
            }

            AssistantStyle.BLUEPRINT -> {
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
                    val pad = ThemeApplier.dpToPx(context, 12f)
                    setPadding(pad, pad, pad, pad)
                    ThemeApplier.styleSurface(view = this, theme = theme, fillColor = theme.surfaceColor, cornerRadiusDp = 2f, strokeWidthDp = 1f, strokeColor = theme.borderColor)
                    addView(TextView(context).apply {
                        text = "FIG.01 // OUTPUT"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                        setTextColor(theme.accentColor)
                        setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 4f))
                    })
                    for (call in visibleCalls) addView(buildToolPill(call, theme))
                    addView(buildReplyBodyView(entry.text, theme))
                }
            }

            AssistantStyle.SAKURA -> {
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
                    val pad = ThemeApplier.dpToPx(context, 14f)
                    setPadding(pad, pad, pad, pad)
                    ThemeApplier.styleSurface(view = this, theme = theme, fillColor = theme.surfaceColor, cornerRadiusDp = 20f, strokeWidthDp = 0f)
                    addView(TextView(context).apply {
                        text = "AI"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                        setTextColor(theme.accentColor)
                        setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 4f))
                    })
                    for (call in visibleCalls) addView(buildToolPill(call, theme))
                    addView(buildReplyBodyView(entry.text, theme))
                }
            }

            AssistantStyle.NOIR -> {
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = marginParams(bottomDp = itemSpacingDp(theme))
                    val pad = ThemeApplier.dpToPx(context, 14f)
                    setPadding(pad, pad, pad, pad)
                    ThemeApplier.styleSurface(view = this, theme = theme, fillColor = theme.surfaceColor, cornerRadiusDp = 0f, strokeWidthDp = 1f, strokeColor = theme.borderColor)
                    addView(TextView(context).apply {
                        text = "ASSISTANT"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                        letterSpacing = 0.08f
                        setPadding(0, 0, 0, ThemeApplier.dpToPx(context, 4f))
                        ThemeApplier.styleText(this, theme, secondary = true, bold = true)
                    })
                    for (call in visibleCalls) addView(buildToolPill(call, theme))
                    addView(buildReplyBodyView(entry.text, theme))
                }
            }
        }
    }
}