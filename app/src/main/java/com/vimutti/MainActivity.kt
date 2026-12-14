package com.vimutti

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val repository =
        "https://github.com/PedrobyJoao/vimutti-android"
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var statusText: TextView
    private lateinit var enableButton: Button
    private lateinit var stopButton: Button

    private val refresh = object : Runnable {
        override fun run() {
            updateStatus()
            handler.postDelayed(
                this, ReminderConfig.UI_REFRESH_MILLIS,
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        val scroll = findViewById<ScrollView>(R.id.main_scroll)
        scroll.setOnApplyWindowInsetsListener { view, insets ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bars = insets.getInsets(
                    WindowInsets.Type.systemBars() or
                        WindowInsets.Type.displayCutout(),
                )
                view.setPadding(
                    bars.left, bars.top, bars.right, bars.bottom,
                )
            } else {
                @Suppress("DEPRECATION")
                view.setPadding(
                    insets.systemWindowInsetLeft,
                    insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight,
                    insets.systemWindowInsetBottom,
                )
            }
            insets
        }
        scroll.requestApplyInsets()

        findViewById<TextView>(R.id.introduction).text = getString(
            R.string.introduction,
            ReminderLevel.entries.joinToString("\n") { level ->
                val timing = ReminderConfig.SCHEDULE[level]
                getString(
                    R.string.reminder_schedule,
                    levelName(level),
                    duration(timing.intervalMillis / 1_000),
                    duration(timing.durationMillis / 1_000),
                )
            },
        )
        statusText = findViewById(R.id.reminder_status)
        enableButton = findViewById<Button>(R.id.enable_reminders)
            .apply { setOnClickListener { setupOrStart() } }
        stopButton = findViewById<Button>(R.id.stop_reminders).apply {
            setOnClickListener {
                ReminderService.setEnabled(this@MainActivity, false)
                stopService(Intent(this@MainActivity, ReminderService::class.java))
                updateStatus()
            }
        }
        findViewById<View>(R.id.manage_access)
            .setOnClickListener { showSetup() }
        findViewById<View>(R.id.security_details)
            .setOnClickListener { showSecurity() }
        link(findViewById(R.id.footer_source_link), repository)
        link(findViewById(R.id.report_link), "$repository/issues")
        @Suppress("DEPRECATION")
        val version = packageManager.getPackageInfo(packageName, 0)
            .versionName.orEmpty()
        findViewById<TextView>(R.id.app_version).text = getString(
            R.string.app_version, version,
        )
    }

    private fun showSetup() {
        AlertDialog.Builder(this)
            .setTitle(R.string.setup_title)
            .setMessage(R.string.setup_steps)
            .setNegativeButton(R.string.not_now, null)
            .setPositiveButton(R.string.overlay_settings) { _, _ ->
                openOverlaySettings()
            }
            .setNeutralButton(R.string.usage_settings) { _, _ -> openUsageSettings() }
            .show()
    }

    private fun setupOrStart() {
        val access = ReminderAccess.read(this)
        when {
            !access.overlay -> openOverlaySettings()
            !access.usage -> openUsageSettings()
            else -> {
                ReminderService.setEnabled(this, true)
                ReminderService.start(this)
                // Notification visibility is optional, never a prerequisite
                // for starting the foreground service.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                    !getPreferences(MODE_PRIVATE).getBoolean("notifications_asked", false)
                ) {
                    getPreferences(MODE_PRIVATE).edit().putBoolean("notifications_asked", true).apply()
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
                }
                updateStatus()
            }
        }
    }

    private fun showSecurity() {
        val dialog = AlertDialog.Builder(this)
            .setView(R.layout.dialog_security)
            .setPositiveButton(R.string.close_dialog, null)
            .show()
        dialog.window?.setTitle(getString(R.string.security_title))
        link(dialog.findViewById(R.id.source_link), repository)
        link(
            dialog.findViewById(R.id.configuration_link),
            "$repository/blob/main/app/src/main/AndroidManifest.xml",
        )
    }

    private fun openOverlaySettings() = openIntent(
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")),
        R.string.settings_unavailable,
    )

    private fun openUsageSettings() = openIntent(
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
        R.string.settings_unavailable,
    )

    private fun link(view: View, url: String) {
        view.setOnClickListener {
            openIntent(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)),
                R.string.browser_unavailable,
            )
        }
    }

    private fun openIntent(intent: Intent, error: Int) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, error, Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (ReminderService.enabled(this) && ReminderAccess.read(this).ready &&
            !ReminderService.status.connected
        ) ReminderService.start(this)
        handler.removeCallbacks(refresh)
        refresh.run()
    }

    override fun onPause() {
        handler.removeCallbacks(refresh)
        super.onPause()
    }

    private fun updateStatus() {
        val access = ReminderAccess.read(this)
        val state = ReminderService.status
        val enabled = ReminderService.enabled(this)
        enableButton.visibility = if (access.ready && enabled && state.connected) View.GONE else View.VISIBLE
        enableButton.setText(when {
            !access.overlay -> R.string.grant_overlay
            !access.usage -> R.string.grant_usage
            else -> R.string.start_reminders
        })
        stopButton.visibility = if (enabled) View.VISIBLE else View.GONE
        statusText.text = when {
            !access.overlay -> getString(R.string.status_overlay_needed)
            !access.usage -> getString(R.string.status_usage_needed)
            !enabled -> getString(R.string.status_stopped)
            state.error != null -> state.error
            !state.connected -> getString(R.string.status_not_running)
            state.showing -> {
                val message = when {
                    state.mapAppActive &&
                        state.screenState == ScreenState.ON_AND_UNLOCKED ->
                        R.string.status_maps_reminder
                    state.screenState == ScreenState.ON_AND_LOCKED ->
                        R.string.status_reminder_locked
                    state.screenState == ScreenState.OFF ->
                        R.string.status_reminder_hidden
                    state.countdownSeconds > 0 ->
                        R.string.status_reminder_active
                    else -> R.string.status_ready_to_dismiss
                }
                getString(
                    message, levelName(checkNotNull(state.activeLevel)),
                    duration(state.countdownSeconds),
                )
            }
            else -> {
                val message = when {
                    state.screenState != ScreenState.ON_AND_UNLOCKED ->
                        R.string.status_idle
                    state.mapAppActive -> R.string.status_maps_idle
                    else -> R.string.status_next_reminder
                }
                getString(
                    message, levelName(state.nextLevel),
                    duration(state.remainingSeconds),
                )
            }
        }
    }

    private fun levelName(level: ReminderLevel): String = getString(
        when (level) {
            ReminderLevel.MINI -> R.string.reminder_level_mini
            ReminderLevel.LONG -> R.string.reminder_level_long
            ReminderLevel.REST -> R.string.reminder_level_rest
        },
    )

    private fun duration(seconds: Long): String = when {
        seconds < 60 -> getString(R.string.duration_seconds, seconds)
        seconds % 3_600 == 0L ->
            getString(R.string.duration_hours, seconds / 3_600)
        seconds % 60 == 0L ->
            getString(R.string.duration_minutes, seconds / 60)
        else -> getString(
            R.string.duration_minutes_seconds,
            seconds / 60, seconds % 60,
        )
    }
}
