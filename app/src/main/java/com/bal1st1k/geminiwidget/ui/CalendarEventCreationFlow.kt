package com.bal1st1k.geminiwidget.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import com.bal1st1k.geminiwidget.tools.ToolRegistry
import org.json.JSONObject

internal class CalendarEventCreationFlow(
    private val activity: Activity,
    private val confirmations: ToolConfirmationController,
    private val toolRegistry: ToolRegistry,
    private val onCreated: () -> Unit,
    private val onError: (String) -> Unit
) {
    private var waitingPayload: JSONObject? = null

    fun create(payload: JSONObject) = execute(payload)

    /** Returns true when this result belonged to a pending event creation. */
    fun onPermissionResult(grantResults: IntArray): Boolean {
        val payload = waitingPayload ?: return false
        waitingPayload = null
        if (grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            execute(payload)
        } else {
            onError("Разрешение на календарь не выдано")
        }
        return true
    }

    private fun execute(payload: JSONObject) {
        confirmations.executeCalendarEvent(toolRegistry, payload) { result ->
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                when {
                    result.ok -> onCreated()
                    result.payload.optBoolean("permission_required", false) -> {
                        val missing = missingCalendarPermissions(activity)
                        if (missing.isEmpty()) {
                            onError(result.payload.optString("error").ifBlank { result.displaySummary })
                        } else {
                            waitingPayload = payload
                            activity.requestPermissions(missing.toTypedArray(), REQUEST_CALENDAR_PERMISSIONS)
                        }
                    }
                    else -> onError(result.payload.optString("error").ifBlank { result.displaySummary })
                }
            }
        }
    }

    companion object {
        const val REQUEST_CALENDAR_PERMISSIONS = 1001
        private val CALENDAR_PERMISSIONS = arrayOf(
            Manifest.permission.READ_CALENDAR,
            Manifest.permission.WRITE_CALENDAR
        )

        fun missingCalendarPermissions(activity: Activity): List<String> = CALENDAR_PERMISSIONS.filter {
            activity.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }

        fun calendarPermissions(): Array<String> = CALENDAR_PERMISSIONS.copyOf()
    }
}
