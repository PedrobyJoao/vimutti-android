package com.vimutti

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.widget.RadioGroup

class SettingsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        findViewById<View>(R.id.settings_scroll).apply {
            setOnApplyWindowInsetsListener { view, insets ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val bars = insets.getInsets(
                        WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
                    )
                    view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                } else {
                    @Suppress("DEPRECATION")
                    view.setPadding(
                        insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                        insets.systemWindowInsetRight, insets.systemWindowInsetBottom,
                    )
                }
                insets
            }
            requestApplyInsets()
        }
        findViewById<View>(R.id.settings_back).setOnClickListener { finish() }
        val messages = ReminderMessages(this)
        findViewById<RadioGroup>(R.id.message_mode).apply {
            check(if (messages.mode == ReminderMessageMode.MINDFULNESS) {
                R.id.message_mode_mindfulness
            } else {
                R.id.message_mode_normal
            })
            setOnCheckedChangeListener { _, id ->
                messages.mode = if (id == R.id.message_mode_mindfulness) {
                    ReminderMessageMode.MINDFULNESS
                } else {
                    ReminderMessageMode.NORMAL
                }
            }
        }
    }
}
