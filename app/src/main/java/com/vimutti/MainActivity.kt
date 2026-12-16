package com.vimutti

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.NotificationManager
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
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val repository =
        "https://github.com/PedrobyJoao/vimutti-android"
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var statusText: TextView
    private lateinit var enableButton: Button
    private var setupStep: String? = null
    private var howExpanded = false
    private var permissionsExpanded = false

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

        setupStep = savedInstanceState?.getString("setup_step")
        howExpanded = savedInstanceState?.getBoolean("how_expanded") ?: false
        permissionsExpanded = savedInstanceState?.getBoolean("permissions_expanded") ?: false
        findViewById<TextView>(R.id.reminder_levels).text =
            ReminderConfig.SCHEDULE.enabledLevels.joinToString("\n") { level ->
                val timing = ReminderConfig.SCHEDULE[level]
                getString(
                    R.string.reminder_schedule,
                    levelName(level),
                    scheduleDuration(timing.durationMillis / 1_000, compound = true),
                    scheduleDuration(timing.intervalMillis / 1_000),
                )
            }
        statusText = findViewById(R.id.reminder_status)
        findViewById<View>(R.id.more_options).setOnClickListener { anchor ->
            PopupMenu(this, anchor).apply {
                menuInflater.inflate(R.menu.main_options, menu)
                setOnMenuItemClickListener { item ->
                    when (item.itemId) {
                        R.id.open_settings -> startActivity(
                            Intent(this@MainActivity, SettingsActivity::class.java),
                        )
                        R.id.footer_data_usage -> showSecurity()
                        R.id.footer_source_link -> openLink(repository)
                        R.id.report_link -> openLink("$repository/issues")
                        else -> return@setOnMenuItemClickListener false
                    }
                    true
                }
                show()
            }
        }
        enableButton = findViewById<Button>(R.id.enable_reminders)
            .apply { setOnClickListener { continueSetup() } }
        findViewById<View>(R.id.how_toggle).setOnClickListener {
            howExpanded = !howExpanded
            updateHow()
        }
        updateHow()
        findViewById<View>(R.id.permissions_toggle).setOnClickListener {
            permissionsExpanded = !permissionsExpanded
            updateStatus()
        }
        findViewById<View>(R.id.security_details)
            .setOnClickListener { showSecurity() }
        findViewById<View>(R.id.manage_overlay).setOnClickListener {
            openIntent(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")),
                R.string.settings_unavailable,
            )
        }
        findViewById<View>(R.id.manage_usage).setOnClickListener {
            manageUsageAccess()
        }
        findViewById<View>(R.id.manage_notifications).setOnClickListener {
            openIntent(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
                R.string.settings_unavailable,
            )
        }
        @Suppress("DEPRECATION")
        val version = packageManager.getPackageInfo(packageName, 0)
            .versionName.orEmpty()
        findViewById<TextView>(R.id.app_version).text = getString(
            R.string.app_version, version,
        )
    }

    private fun updateHow() {
        findViewById<View>(R.id.how_content).visibility =
            if (howExpanded) View.VISIBLE else View.GONE
        findViewById<Button>(R.id.how_toggle).apply {
            isActivated = howExpanded
            setText(if (howExpanded) R.string.how_expanded else R.string.how_collapsed)
            contentDescription = getString(
                if (howExpanded) R.string.how_collapse else R.string.how_expand,
            )
        }
    }

    private fun continueSetup() {
        val access = ReminderAccess.read(this)
        when {
            !access.overlay -> openSetup("overlay", Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"),
            ))
            !access.usage -> openSetup("usage", Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            else -> startReminders()
        }
    }

    private fun startReminders() {
        setupStep = null
        if (ReminderAccess.read(this).ready) {
            ReminderService.setEnabled(this, true)
            val started = ReminderService.status.connected || ReminderService.start(this)
            // Notification visibility is optional, never a prerequisite
            // for starting the foreground service.
            if (started && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                !getPreferences(MODE_PRIVATE).getBoolean("notifications_asked", false)
            ) {
                getPreferences(MODE_PRIVATE).edit().putBoolean("notifications_asked", true).apply()
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            }
            updateStatus()
        }
    }

    @Suppress("DEPRECATION")
    private fun openSetup(step: String, intent: Intent) {
        setupStep = step
        try {
            startActivityForResult(intent, 2)
        } catch (_: ActivityNotFoundException) {
            setupStep = null
            Toast.makeText(this, R.string.settings_unavailable, Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Uses the platform activity result API")
    public override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 2) return
        val step = setupStep ?: return
        setupStep = null
        val access = ReminderAccess.read(this)
        // Settings commonly returns RESULT_CANCELED even when access was granted.
        if ((step == "overlay" && access.overlay) || (step == "usage" && access.ready)) {
            continueSetup()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("setup_step", setupStep)
        outState.putBoolean("how_expanded", howExpanded)
        outState.putBoolean("permissions_expanded", permissionsExpanded)
        super.onSaveInstanceState(outState)
    }

    private fun showSecurity() {
        val dialog = AlertDialog.Builder(this)
            .setView(R.layout.dialog_security)
            .setPositiveButton(R.string.close_dialog, null)
            .show()
        dialog.window?.setTitle(getString(R.string.security_title))
        link(dialog.findViewById(R.id.source_link), repository)
    }

    private fun link(view: View, url: String) {
        view.setOnClickListener { openLink(url) }
    }

    private fun openLink(url: String) {
        openIntent(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)),
            R.string.browser_unavailable,
        )
    }

    private fun openIntent(intent: Intent, error: Int) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, error, Toast.LENGTH_LONG).show()
        }
    }

    private fun manageUsageAccess() {
        // App-specific Usage Access settings were added in Android 10.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                startActivity(Intent(
                    Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:$packageName"),
                ))
                return
            } catch (_: ActivityNotFoundException) {
                // Some devices only provide the generic list.
            }
        }
        openIntent(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS), R.string.settings_unavailable)
    }

    override fun onResume() {
        super.onResume()
        if (setupStep == null && ReminderAccess.read(this).ready) startReminders()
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
        val running = access.ready && enabled && state.connected && state.error == null
        findViewById<View>(R.id.next_reminder_card).visibility = if (running) View.VISIBLE else View.GONE
        findViewById<View>(R.id.permissions_heading).visibility = if (running) View.GONE else View.VISIBLE
        findViewById<Button>(R.id.permissions_toggle).apply {
            visibility = if (running) View.VISIBLE else View.GONE
            isActivated = permissionsExpanded
            setText(if (permissionsExpanded) R.string.permissions_expanded else R.string.permissions_collapsed)
            contentDescription = getString(
                if (permissionsExpanded) R.string.permissions_collapse else R.string.permissions_expand,
            )
        }
        findViewById<View>(R.id.permissions_content).visibility =
            if (!running || permissionsExpanded) View.VISIBLE else View.GONE
        findViewById<View>(R.id.permission_management).visibility = if (running) View.VISIBLE else View.GONE
        enableButton.visibility = if (running) View.GONE else View.VISIBLE
        statusText.visibility = if (running) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.manage_overlay).setText(
            if (access.overlay) R.string.overlay_allowed else R.string.overlay_not_allowed,
        )
        findViewById<TextView>(R.id.manage_usage).setText(
            if (access.usage) R.string.usage_allowed else R.string.usage_not_allowed,
        )
        findViewById<TextView>(R.id.manage_notifications).setText(
            if (getSystemService(NotificationManager::class.java).areNotificationsEnabled())
                R.string.notifications_allowed else R.string.notifications_not_allowed,
        )
        if (running) {
            findViewById<TextView>(R.id.next_reminder_label).text = getString(
                R.string.next_reminder_label, levelName(state.nextLevel),
            )
            val minutes = reminderMinutes(state.remainingSeconds)
            findViewById<TextView>(R.id.next_reminder_time).text = if (minutes == null) {
                getString(R.string.less_than_a_minute)
            } else {
                resources.getQuantityString(R.plurals.next_reminder_minutes, minutes.toInt(), minutes)
            }
        }
        statusText.text = when {
            !access.overlay -> getString(R.string.status_overlay_needed)
            !access.usage -> getString(R.string.status_usage_needed)
            !enabled -> getString(R.string.status_stopped)
            state.error != null -> state.error
            !state.connected -> getString(R.string.status_not_running)
            else -> ""
        }
    }

    private fun levelName(level: ReminderLevel): String = getString(
        when (level) {
            ReminderLevel.MINI -> R.string.reminder_level_mini
            ReminderLevel.LONG -> R.string.reminder_level_long
            ReminderLevel.REST -> R.string.reminder_level_rest
        },
    )

    private fun scheduleDuration(seconds: Long, compound: Boolean = false): String = when {
        seconds % 3_600 == 0L -> resources.getQuantityString(
            if (compound) R.plurals.break_hours else R.plurals.schedule_hours,
            (seconds / 3_600).toInt(), seconds / 3_600,
        )
        seconds % 60 == 0L -> resources.getQuantityString(
            if (compound) R.plurals.break_minutes else R.plurals.schedule_minutes,
            (seconds / 60).toInt(), seconds / 60,
        )
        else -> resources.getQuantityString(
            if (compound) R.plurals.break_seconds else R.plurals.schedule_seconds,
            seconds.toInt(), seconds,
        )
    }
}

/** Null selects the short, non-numeric label, including when a reminder is due. */
internal fun reminderMinutes(seconds: Long): Long? =
    if (seconds < 60) null else seconds / 60 + if (seconds % 60 == 0L) 0 else 1
