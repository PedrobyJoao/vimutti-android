package com.vimutti

import android.Manifest
import android.app.AppOpsManager
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.content.pm.ServiceInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager

data class ReminderStatus(
    val connected: Boolean = false,
    val screenState: ScreenState = ScreenState.ON_AND_LOCKED,
    val idleAppActive: Boolean = false,
    val activeLevel: ReminderLevel? = null,
    val nextLevel: ReminderLevel = ReminderLevel.MINI,
    val remainingSeconds: Long = 0,
    val countdownSeconds: Long = 0,
    val error: String? = null,
    internal val canTriggerNow: Boolean = false,
) {
    val showing: Boolean get() = activeLevel != null
}

class ReminderService : Service() {
    companion object {
        private const val ACTION_TRIGGER_NOW = "com.vimutti.action.DEBUG_TRIGGER_REMINDER"

        // Main-thread only. No timing or status is persisted.
        var status = ReminderStatus()
            private set

        fun enabled(context: Context): Boolean = context
            .getSharedPreferences("reminders", MODE_PRIVATE)
            .getBoolean("enabled", false)

        fun setEnabled(context: Context, enabled: Boolean) {
            context.getSharedPreferences("reminders", MODE_PRIVATE)
                .edit().putBoolean("enabled", enabled).apply()
        }

        fun start(context: Context): Boolean = start(context, null)

        internal fun triggerNow(context: Context) {
            if (BuildConfig.DEBUG && status.connected) start(context, ACTION_TRIGGER_NOW)
        }

        private fun start(context: Context, action: String?): Boolean {
            if (!ReminderAccess.read(context).ready) return false
            return try {
                context.startForegroundService(Intent(context, ReminderService::class.java).setAction(action))
                true
            } catch (_: IllegalStateException) {
                status = ReminderStatus(error = context.getString(R.string.service_start_failed))
                false
            } catch (_: SecurityException) {
                status = ReminderStatus(error = context.getString(R.string.service_start_failed))
                false
            }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var session = newSession()
    private lateinit var windows: WindowManager
    private lateinit var foreground: ForegroundUsage
    private lateinit var appOps: AppOpsManager
    private var nextUsageCheck = 0L
    private var overlay: ReminderOverlay? = null
    private var message: String? = null
    private var connected = false
    private var receiverRegistered = false
    private var error: String? = null
    private var notifiedLevel: ReminderLevel? = null

    private val accessChanged = AppOpsManager.OnOpChangedListener { _, _ ->
        handler.post {
            if (connected) {
                if (ReminderAccess.read(this).ready) updateReminder()
                else stopWithError(R.string.status_access_needed)
            }
        }
    }

    private val update = Runnable { updateReminder() }
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            // Trust screen transitions even if the power manager has
            // not exposed the new state yet.
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF ->
                    updateReminder(ScreenState.OFF)
                Intent.ACTION_SCREEN_ON -> updateReminder(
                    currentScreenState(screenOn = true),
                )
                Intent.ACTION_USER_PRESENT -> updateReminder()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        windows = getSystemService(WindowManager::class.java)
        foreground = ForegroundUsage(AndroidUsageEvents(this)::read)
        appOps = getSystemService(AppOpsManager::class.java)
        appOps.startWatchingMode(AppOpsManager.OPSTR_GET_USAGE_STATS, packageName, accessChanged)
        appOps.startWatchingMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, packageName, accessChanged)
        session = newSession()
        clearAdvanceNotification()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // USER_PRESENT can come from System UI, not the system
            // UID. All three actions are protected system broadcasts;
            // ordinary apps cannot spoof them.
            registerReceiver(
                screenReceiver, filter, RECEIVER_EXPORTED,
            )
        } else {
            registerReceiver(screenReceiver, filter)
        }
        receiverRegistered = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!enabled(this) || !ReminderAccess.read(this).ready) {
            stopWithError(R.string.status_access_needed)
            return START_NOT_STICKY
        }
        val triggerNow = BuildConfig.DEBUG && connected && intent?.action == ACTION_TRIGGER_NOW
        if (!connected) {
            try {
                showNotification()
            } catch (_: RuntimeException) {
                stopWithError(R.string.service_start_failed)
                return START_NOT_STICKY
            }
            connected = true
        }
        updateReminder(triggerNow = triggerNow)
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun showNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = "reminders"
        manager.createNotificationChannel(NotificationChannel(
            channel, getString(R.string.notification_channel), NotificationManager.IMPORTANCE_LOW,
        ))
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.notification_running))
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notification)
        }
    }

    private fun stopWithError(reason: Int) {
        error = getString(reason)
        connected = false
        handler.removeCallbacks(update)
        removeOverlay()
        clearAdvanceNotification()
        status = ReminderStatus(error = error)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun checkForeground(): Boolean {
        if (!ReminderAccess.read(this).ready) {
            stopWithError(R.string.status_access_needed)
            return false
        }
        return try {
            foreground.check()
            nextUsageCheck = SystemClock.elapsedRealtime() + ReminderConfig.APP_USAGE_POLL_MILLIS
            true
        } catch (_: RuntimeException) {
            // Never display a reminder based on stale detection after failure.
            stopWithError(R.string.usage_check_failed)
            false
        }
    }

    private fun isScreenOn(): Boolean =
        getSystemService(PowerManager::class.java).isInteractive

    private fun isUnlocked(): Boolean =
        !getSystemService(KeyguardManager::class.java)
            .isKeyguardLocked

    private fun currentScreenState(
        screenOn: Boolean = isScreenOn(),
    ): ScreenState = when {
        !screenOn -> ScreenState.OFF
        !isUnlocked() -> ScreenState.ON_AND_LOCKED
        else -> ScreenState.ON_AND_UNLOCKED
    }

    private fun updateReminder(
        screenState: ScreenState = currentScreenState(),
        triggerNow: Boolean = false,
    ) {
        handler.removeCallbacks(update)
        if (!connected) return
        val unlocked = screenState == ScreenState.ON_AND_UNLOCKED
        var checked = false
        if (unlocked && (triggerNow || SystemClock.elapsedRealtime() >= nextUsageCheck ||
            session.screenState != ScreenState.ON_AND_UNLOCKED)
        ) {
            if (!checkForeground()) return
            checked = true
        }
        session.update(
            SystemClock.elapsedRealtime(), screenState,
            idleAppActive = foreground.idleAppActive,
        )
        if (BuildConfig.DEBUG && triggerNow && overlay == null) session.bringNextReminderForward()
        // A due timer, warning threshold or unlock may arrive between polls.
        // Check idle apps again before presenting a window or a new warning.
        val warningPending = session.advanceWarningLevel != null &&
            session.advanceWarningLevel != notifiedLevel
        if (unlocked && !checked &&
            ((overlay == null && (session.isDue || session.showing)) || warningPending)
        ) {
            if (!checkForeground()) return
            session.update(
                SystemClock.elapsedRealtime(), screenState,
                idleAppActive = foreground.idleAppActive,
            )
        }
        var delay = session.nextUpdateDelayMillis()
        if (session.activeLevel == null) message = null

        if (session.screenState != ScreenState.ON_AND_UNLOCKED ||
            session.idleAppActive
        ) {
            // Never cover the keyguard or an active idle app.
            // Keep the reminder and message while hiding the window.
            removeOverlay()
        } else {
            try {
                if (session.isDue) {
                    val nextMessage = message ?: ReminderMessages(this).next()
                    addOverlay(nextMessage)
                    session.show(SystemClock.elapsedRealtime())
                    message = nextMessage
                    delay = ReminderConfig.COUNTDOWN_CHECK_MILLIS
                } else if (session.showing && overlay == null) {
                    addOverlay(checkNotNull(message))
                }
                renderCountdown()
                error = null
            } catch (_: RuntimeException) {
                removeOverlay()
                // A failed window must not consume the countdown.
                // Display failure is not time away from the phone.
                session.update(
                    SystemClock.elapsedRealtime(), screenState,
                    countdownPaused = true,
                )
                error = getString(R.string.overlay_failed)
                delay = ReminderConfig.OVERLAY_RETRY_MILLIS
            }
        }

        updateAdvanceNotification()
        publishStatus()
        // Keep checking a lit lock screen even if USER_PRESENT is
        // missed. Screen-off cancels checks until the next broadcast.
        // Handler timers do not wake the phone. No usage queries while locked
        // or off, and countdown rendering does not trigger extra usage polls.
        if (unlocked) {
            val pollDelay = (nextUsageCheck - SystemClock.elapsedRealtime()).coerceAtLeast(1)
            delay = delay?.let { minOf(it, pollDelay) } ?: pollDelay
        }
        if (delay != null) handler.postDelayed(update, delay)
    }

    private fun renderCountdown() {
        overlay?.renderActions(
            postponeSeconds = session.postponeCountdownSeconds.takeIf { session.postponeVisible },
            canPostpone = session.canPostpone,
            dismissSeconds = session.countdownSeconds,
            canDismiss = session.canDismiss,
        )
    }

    private fun updateAdvanceNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        val allowed = manager.areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
        if (!allowed || notifiedLevel != session.advanceWarningLevel) {
            clearAdvanceNotification()
        }
        val level = session.takeAdvanceWarning() ?: return
        if (!allowed) return
        try {
            val channel = "advance_reminders"
            manager.createNotificationChannel(NotificationChannel(
                channel, getString(R.string.advance_notification_channel), NotificationManager.IMPORTANCE_DEFAULT,
            ))
            val open = PendingIntent.getActivity(
                this, 0, Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            manager.notify(2, Notification.Builder(this, channel)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(advanceNotificationTitle(this, level))
                .setContentText(advanceNotificationText(this, session.remainingSeconds))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build())
            notifiedLevel = level
        } catch (_: SecurityException) {
            // Permission can change between checking and posting. Reminders
            // must continue even when the optional warning cannot be shown.
        }
    }

    private fun clearAdvanceNotification() {
        getSystemService(NotificationManager::class.java).cancel(2)
        notifiedLevel = null
    }

    private fun addOverlay(text: String) {
        if (overlay != null) return
        val root = ReminderOverlay(this, text)
        root.dismissButton.setOnClickListener { handleReminderAction(root, postpone = false) }
        root.postponeButton.setOnClickListener { handleReminderAction(root, postpone = true) }
        // The barrier fills the screen; inset only its content so
        // cutouts and system navigation do not obscure the controls.
        root.setOnApplyWindowInsetsListener { _, insets ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bars = insets.getInsets(
                    WindowInsets.Type.systemBars() or
                        WindowInsets.Type.displayCutout(),
                )
                root.setPadding(
                    bars.left, bars.top, bars.right, bars.bottom,
                )
            } else {
                @Suppress("DEPRECATION")
                root.setPadding(
                    insets.systemWindowInsetLeft,
                    insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight,
                    insets.systemWindowInsetBottom,
                )
            }
            insets
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.OPAQUE,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                setFitInsetsTypes(0)
            }
        }
        windows.addView(root, params)
        overlay = root
        root.requestApplyInsets()
    }

    private fun handleReminderAction(origin: ReminderOverlay, postpone: Boolean) {
        if (overlay !== origin) return
        // Recheck real screen/app state and monotonic time, not just styling.
        if (currentScreenState() == ScreenState.ON_AND_UNLOCKED && !checkForeground()) return
        session.update(
            SystemClock.elapsedRealtime(), currentScreenState(),
            idleAppActive = foreground.idleAppActive,
        )
        val accepted = if (postpone) session.postpone(SystemClock.elapsedRealtime())
            else session.dismiss(SystemClock.elapsedRealtime())
        if (accepted) {
            removeOverlay()
            if (!postpone) message = null
        }
        updateReminder()
    }

    private fun removeOverlay() {
        overlay?.let { view ->
            try {
                windows.removeViewImmediate(view)
            } catch (_: IllegalArgumentException) {
                // Revoking access may already detach the window.
            }
        }
        overlay = null
    }

    private fun publishStatus() {
        status = ReminderStatus(
            connected = connected,
            screenState = session.screenState,
            idleAppActive = session.idleAppActive,
            activeLevel = session.activeLevel.takeIf { session.showing },
            nextLevel = session.nextLevel,
            remainingSeconds = session.remainingSeconds,
            countdownSeconds = session.countdownSeconds,
            error = error,
            canTriggerNow = session.canTriggerNow,
        )
    }

    private fun cleanup() {
        connected = false
        handler.removeCallbacksAndMessages(null)
        if (receiverRegistered) {
            unregisterReceiver(screenReceiver)
            receiverRegistered = false
        }
        removeOverlay()
        clearAdvanceNotification()
        message = null
        appOps.stopWatchingMode(accessChanged)
        status = ReminderStatus(error = error)
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    private fun newSession() = ReminderSession(ReminderConfig.SCHEDULE)
}
