package com.vimutti

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

internal class PermissionSetup(private val activity: Activity, private val onChanged: () -> Unit) {
    private enum class Step(
        val title: Int, val instructions: Int, val primary: Int, val link: Int = 0, val recovery: Int = 0,
    ) {
        USAGE(R.string.setup_usage_title, R.string.setup_usage_instructions, R.string.setup_open_usage,
            R.string.setup_restricted_help, R.string.setup_usage_unavailable),
        USAGE_HELP(R.string.setup_restricted_title, R.string.setup_restricted_usage, R.string.setup_open_app_info,
            R.string.setup_continue_usage, R.string.setup_app_info_unavailable),
        USAGE_RETRY(R.string.setup_usage_retry_title, R.string.setup_usage_retry_instructions, R.string.setup_open_usage,
            R.string.setup_retry_help, R.string.setup_usage_unavailable),
        OVERLAY(R.string.setup_overlay_title, R.string.setup_overlay_instructions, R.string.setup_open_settings,
            recovery = R.string.setup_overlay_unavailable),
        NOTIFICATIONS(R.string.setup_notifications_title, R.string.setup_notifications_instructions,
            R.string.setup_allow_notifications, R.string.setup_not_now),
    }

    private val preferences = activity.getPreferences(Activity.MODE_PRIVATE)
    private val card = activity.findViewById<View>(R.id.setup_card)
    private val title = activity.findViewById<TextView>(R.id.setup_title)
    private val instructions = activity.findViewById<LinearLayout>(R.id.setup_instructions)
    private val recovery = activity.findViewById<TextView>(R.id.setup_recovery)
    private val primary = activity.findViewById<Button>(R.id.setup_primary)
    private val link = activity.findViewById<TextView>(R.id.setup_link)
    // The platform version only tells us whether restrictions may apply, not whether they do.
    private val supportsRestrictedSettings = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    // Ignore the prototype's saved context, which could advance without user input.
    private val usageStepKey = "permission_setup_manual_usage_step"
    private val usageRecoveryKey = "permission_setup_manual_usage_recovery"
    private var usageStep = when (preferences.getString(usageStepKey, null)) {
        Step.USAGE_HELP.name -> Step.USAGE_HELP
        Step.USAGE_RETRY.name -> Step.USAGE_RETRY
        else -> Step.USAGE
    }
    private var displayed: Step? = null

    /** Returns whether the guided card replaces the manual permission list. */
    fun render(access: ReminderAccess, running: Boolean): Boolean {
        if (access.usage || !supportsRestrictedSettings) {
            selectUsageStep(Step.USAGE)
            if (access.usage && preferences.getBoolean(usageRecoveryKey, false)) {
                preferences.edit().remove(usageRecoveryKey).apply()
            }
        }

        val step = when {
            !access.usage -> usageStep
            !access.overlay -> Step.OVERLAY
            shouldOfferNotifications() && running -> Step.NOTIFICATIONS
            else -> null
        }
        if (step == displayed) return step != null
        val changing = displayed != null
        displayed = step
        card.animate().cancel()
        card.visibility = if (step == null) View.GONE else View.VISIBLE
        if (step == null) return false

        title.setText(step.title)
        val instructionsRes = if (step == Step.USAGE && !supportsRestrictedSettings) {
            R.string.setup_usage_instructions_legacy
        } else step.instructions
        showInstructions(activity.getText(instructionsRes))
        primary.setText(step.primary)
        showRecovery(step, !access.usage && preferences.getBoolean(usageRecoveryKey, false))
        val showLink = step.link != 0 && (step != Step.USAGE || supportsRestrictedSettings)
        link.visibility = if (showLink) View.VISIBLE else View.GONE
        if (showLink) link.setText(step.link)
        primary.setOnClickListener { performPrimary(step) }
        link.setOnClickListener(if (showLink) View.OnClickListener { performSecondary(step) } else null)
        card.alpha = if (changing) 0.75f else 1f
        if (changing) {
            card.animate().alpha(1f).setDuration(160).start()
            title.post {
                if (displayed == step) title.requestRectangleOnScreen(Rect(0, 0, title.width, title.height))
            }
        }
        return true
    }

    private fun selectUsageStep(next: Step) {
        if (usageStep == next) return
        usageStep = next
        preferences.edit().putString(usageStepKey, next.name).remove(usageRecoveryKey).apply()
    }

    private fun performPrimary(step: Step) {
        when (step) {
            Step.USAGE, Step.USAGE_RETRY -> {
                updateUsageRecovery(step, !activity.openUsageAccessSettings())
            }
            Step.USAGE_HELP -> {
                val opened = activity.tryOpenSettings(Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${activity.packageName}"),
                ))
                updateUsageRecovery(step, !opened)
            }
            Step.OVERLAY -> {
                val opened = activity.tryOpenSettings(Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${activity.packageName}"),
                )) || activity.tryOpenSettings(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
                showRecovery(step, !opened)
            }
            Step.NOTIFICATIONS -> {
                val state = ReminderService.status
                if (ReminderAccess.read(activity).ready && state.connected && state.error == null &&
                    ReminderService.enabled(activity) && shouldOfferNotifications()
                ) {
                    rememberNotificationDecision()
                    activity.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
                }
                onChanged()
            }
        }
    }

    private fun performSecondary(step: Step) {
        when (step) {
            Step.USAGE_HELP -> selectUsageStep(Step.USAGE_RETRY)
            Step.USAGE, Step.USAGE_RETRY -> selectUsageStep(Step.USAGE_HELP)
            Step.OVERLAY -> return
            Step.NOTIFICATIONS -> rememberNotificationDecision()
        }
        onChanged()
    }

    private fun shouldOfferNotifications(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            preferences.getBoolean("notifications_asked", false)
        ) return false
        if (activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return true
        }
        // An existing grant represents a prior decision, even if granted outside the app.
        rememberNotificationDecision()
        return false
    }

    private fun rememberNotificationDecision() {
        preferences.edit().putBoolean("notifications_asked", true).apply()
    }

    private fun updateUsageRecovery(step: Step, unavailable: Boolean) {
        preferences.edit().putBoolean(usageRecoveryKey, unavailable).apply()
        showRecovery(step, unavailable)
    }

    private fun showRecovery(step: Step, unavailable: Boolean) {
        if (unavailable) recovery.setText(step.recovery)
        recovery.visibility = if (unavailable) View.VISIBLE else View.GONE
    }

    private fun showInstructions(text: CharSequence) {
        instructions.removeAllViews()
        val gap = (3 * activity.resources.displayMetrics.density).roundToInt()
        var start = 0
        val breaks = numberedStepBreak.findAll(text).map { it.range.last } + text.length
        for (end in breaks) {
            val block = activity.layoutInflater.inflate(R.layout.setup_instruction, instructions, false) as TextView
            block.text = text.subSequence(start, end)
            if (start != 0) {
                // Keep the normal line gap as well as the extra gap between steps.
                (block.layoutParams as LinearLayout.LayoutParams).topMargin = block.lineSpacingExtra.roundToInt() + gap
            }
            instructions.addView(block)
            start = end + 1
        }
    }

    private companion object {
        val numberedStepBreak = Regex("""(?m)^\d+\. [^\n]+\n(?=\d+\. )""")
    }
}

internal fun Activity.openUsageAccessSettings(): Boolean {
    // App-specific Usage Access settings were added in Android 10.
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && tryOpenSettings(Intent(
        Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:$packageName"),
    )) || tryOpenSettings(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
}

internal fun Activity.tryOpenSettings(intent: Intent): Boolean = try {
    startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}
