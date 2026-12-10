package com.bal1st1k.geminiwidget.ui

import android.os.Build
import android.view.View
import android.view.WindowInsets

/**
 * Applies system bar and IME bottom insets so edge-to-edge on API 35 never overlaps controls.
 */
fun View.applySystemAndImeInsets() {
    val initialLeft = paddingLeft
    val initialTop = paddingTop
    val initialRight = paddingRight
    val initialBottom = paddingBottom

    setOnApplyWindowInsetsListener { v, insets ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bars = insets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime()
            )
            v.setPadding(
                initialLeft + bars.left,
                initialTop + bars.top,
                initialRight + bars.right,
                initialBottom + bars.bottom
            )
        } else {
            @Suppress("DEPRECATION")
            v.setPadding(
                initialLeft + insets.systemWindowInsetLeft,
                initialTop + insets.systemWindowInsetTop,
                initialRight + insets.systemWindowInsetRight,
                initialBottom + insets.systemWindowInsetBottom
            )
        }
        insets
    }
    requestApplyInsets()
}
