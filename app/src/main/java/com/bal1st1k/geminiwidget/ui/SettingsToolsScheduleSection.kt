package com.bal1st1k.geminiwidget.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import com.bal1st1k.geminiwidget.config.AppConfig
import com.bal1st1k.geminiwidget.network.WakeOnLan
import com.bal1st1k.geminiwidget.notifications.ReminderScheduler
import com.bal1st1k.geminiwidget.schedule.ScheduleRepository

class SettingsToolsScheduleSection(
    private val appConfig: AppConfig,
    private val scheduleRepository: ScheduleRepository,
    private val macInput: EditText,
    private val broadcastInput: EditText,
    private val portInput: EditText,
    private val defaultCityInput: EditText,
    private val includeHolidaysCheck: CheckBox,
    private val notificationsStatusView: TextView,
    private val allowAlarmsButton: Button,
    private val scheduleRemindersCheck: CheckBox,
    private val scheduleMinutesInput: EditText,
    private val selectToolsTab: () -> Unit
) {
    private val context: Context
        get() = macInput.context

    init {
        includeHolidaysCheck.setOnCheckedChangeListener { _, checked ->
            appConfig.includeHolidayCalendars = checked
        }
        allowAlarmsButton.setOnClickListener { openNotificationOrAlarmSettings() }
    }

    fun load() {
        macInput.setText(appConfig.laptopMac)
        broadcastInput.setText(appConfig.wolBroadcastIp)
        portInput.setText(appConfig.wolPort.toString())
        defaultCityInput.setText(appConfig.defaultCity)
        includeHolidaysCheck.isChecked = appConfig.includeHolidayCalendars
        val scheduleConfig = scheduleRepository.loadConfig()
        scheduleRemindersCheck.isChecked = scheduleConfig.enabled
        scheduleMinutesInput.setText(scheduleConfig.remindMinutesBefore.toString())
        refreshPermissionStatus()
    }

    fun refreshPermissionStatus() {
        val notifOk = ReminderScheduler.canPostNotifications(context)
        val exactOk = ReminderScheduler.canScheduleExact(context)
        val notifLabel = if (notifOk) "Granted" else "Missing"
        val exactLabel = if (exactOk) "Allowed" else "Inexact fallback"
        notificationsStatusView.text = "Notifications: $notifLabel · Exact alarms: $exactLabel"
    }

    fun save(): Boolean {
        val mac = macInput.text.toString().trim()
        try {
            WakeOnLan.parseMac(mac)
        } catch (_: IllegalArgumentException) {
            selectToolsTab()
            Toast.makeText(context, "Invalid MAC address", Toast.LENGTH_SHORT).show()
            return false
        }
        val port = portInput.text.toString().trim().toIntOrNull()
        if (port == null || port !in 1..65535) {
            selectToolsTab()
            Toast.makeText(context, "Port must be between 1 and 65535", Toast.LENGTH_SHORT).show()
            return false
        }
        appConfig.laptopMac = mac
        appConfig.wolBroadcastIp = broadcastInput.text.toString()
        appConfig.wolPort = port
        appConfig.defaultCity = defaultCityInput.text.toString()
        appConfig.includeHolidayCalendars = includeHolidaysCheck.isChecked
        val scheduleConfig = scheduleRepository.loadConfig()
        val minutes = scheduleMinutesInput.text.toString().trim().toIntOrNull()?.coerceIn(0, 180)
            ?: scheduleConfig.remindMinutesBefore
        scheduleRepository.saveConfig(
            scheduleConfig.copy(
                enabled = scheduleRemindersCheck.isChecked,
                remindMinutesBefore = minutes
            )
        )
        ReminderScheduler.create(context).rescheduleAll()
        return true
    }

    private fun openNotificationOrAlarmSettings() {
        val intent = when {
            !ReminderScheduler.canPostNotifications(context) -> {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !ReminderScheduler.canScheduleExact(context) -> {
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
            }
            else -> {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            }
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to open system settings", Toast.LENGTH_SHORT).show()
        }
    }
}