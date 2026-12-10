package com.bal1st1k.geminiwidget.ui

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.bal1st1k.geminiwidget.config.ThemeConfig

/**
 * Zero-dependency AlertDialog color picker with preset swatches, RGB SeekBars, and HEX input.
 */
object ColorPickerDialog {

    private val PRESET_SWATCHES = intArrayOf(
        0xFF0E0E10.toInt(),
        0xFF18181C.toInt(),
        0xFF0F172A.toInt(),
        0xFF1E293B.toInt(),
        0xFFF5F0E6.toInt(),
        0xFFFFFFFF.toInt(),
        0xFFF2F2F5.toInt(),
        0xFF1F1D1A.toInt(),
        0xFF4ADE80.toInt(),
        0xFF38BDF8.toInt(),
        0xFF2563EB.toInt(),
        0xFF9A3412.toInt()
    )

    fun show(
        context: Context,
        title: String,
        initialColor: Int,
        onColorSelected: (Int) -> Unit
    ): AlertDialog {
        var currentColor = initialColor or 0xFF000000.toInt()
        var isSyncing = false

        val dp8 = ThemeApplier.dpToPx(context, 8f)
        val dp12 = ThemeApplier.dpToPx(context, 12f)
        val dp16 = ThemeApplier.dpToPx(context, 16f)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp16, dp12, dp16, dp8)
        }

        val previewCard = TextView(context).apply {
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp12, dp12, dp12, dp12)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ThemeApplier.dpToPx(context, 48f)
            ).apply {
                bottomMargin = dp12
            }
        }
        root.addView(previewCard)

        val hexInput = EditText(context).apply {
            hint = "#RRGGBB"
            setSingleLine(true)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp12
            }
        }
        root.addView(hexInput)

        val redRow = buildChannelRow(context, "R")
        val greenRow = buildChannelRow(context, "G")
        val blueRow = buildChannelRow(context, "B")
        root.addView(redRow.container)
        root.addView(greenRow.container)
        root.addView(blueRow.container)

        val swatchLabel = TextView(context).apply {
            text = "Presets"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, dp8, 0, dp8)
        }
        root.addView(swatchLabel)

        fun updateUi(updateHex: Boolean, updateSliders: Boolean) {
            isSyncing = true
            val hex = ThemeConfig.formatHexColor(currentColor)
            previewCard.background = ThemeApplier.roundedDrawable(
                context = context,
                fillColor = currentColor,
                strokeColor = 0x44888888,
                cornerRadiusDp = 8f,
                strokeWidthDp = 1f
            )
            previewCard.text = hex
            previewCard.setTextColor(
                if (ThemeConfig.isLightColor(currentColor)) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()
            )

            val r = Color.red(currentColor)
            val g = Color.green(currentColor)
            val b = Color.blue(currentColor)
            redRow.valueView.text = r.toString()
            greenRow.valueView.text = g.toString()
            blueRow.valueView.text = b.toString()

            if (updateSliders) {
                redRow.seekBar.progress = r
                greenRow.seekBar.progress = g
                blueRow.seekBar.progress = b
            }
            if (updateHex) {
                hexInput.setText(hex)
                hexInput.setSelection(hex.length)
            }
            isSyncing = false
        }

        val swatchRows = 2
        val perRow = 6
        for (rowIdx in 0 until swatchRows) {
            val rowLayout = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp8
                }
            }
            for (colIdx in 0 until perRow) {
                val color = PRESET_SWATCHES[rowIdx * perRow + colIdx]
                val swatch = View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ThemeApplier.dpToPx(context, 32f), 1f).apply {
                        val gap = ThemeApplier.dpToPx(context, 3f)
                        setMargins(gap, 0, gap, 0)
                    }
                    background = ThemeApplier.roundedDrawable(
                        context = context,
                        fillColor = color,
                        strokeColor = 0x55888888,
                        cornerRadiusDp = 6f,
                        strokeWidthDp = 1f
                    )
                    setOnClickListener {
                        currentColor = color
                        updateUi(updateHex = true, updateSliders = true)
                    }
                }
                rowLayout.addView(swatch)
            }
            root.addView(rowLayout)
        }

        val sliderListener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (isSyncing || !fromUser) return
                currentColor = Color.rgb(
                    redRow.seekBar.progress,
                    greenRow.seekBar.progress,
                    blueRow.seekBar.progress
                )
                updateUi(updateHex = true, updateSliders = false)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        }
        redRow.seekBar.setOnSeekBarChangeListener(sliderListener)
        greenRow.seekBar.setOnSeekBarChangeListener(sliderListener)
        blueRow.seekBar.setOnSeekBarChangeListener(sliderListener)

        hexInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (isSyncing) return
                val parsed = ThemeConfig.parseHexColor(s?.toString().orEmpty()) ?: return
                currentColor = parsed or 0xFF000000.toInt()
                updateUi(updateHex = false, updateSliders = true)
            }
        })

        updateUi(updateHex = true, updateSliders = true)

        return AlertDialog.Builder(context)
            .setTitle(title)
            .setView(root)
            .setPositiveButton("Apply") { _, _ -> onColorSelected(currentColor) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private data class ChannelRow(
        val container: LinearLayout,
        val seekBar: SeekBar,
        val valueView: TextView
    )

    private fun buildChannelRow(context: Context, label: String): ChannelRow {
        val dp4 = ThemeApplier.dpToPx(context, 4f)
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp4, 0, dp4)
        }
        val labelView = TextView(context).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            layoutParams = LinearLayout.LayoutParams(
                ThemeApplier.dpToPx(context, 22f),
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val seekBar = SeekBar(context).apply {
            max = 255
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
        }
        val valueView = TextView(context).apply {
            gravity = Gravity.END
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            layoutParams = LinearLayout.LayoutParams(
                ThemeApplier.dpToPx(context, 34f),
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        container.addView(labelView)
        container.addView(seekBar)
        container.addView(valueView)
        return ChannelRow(container, seekBar, valueView)
    }
}
