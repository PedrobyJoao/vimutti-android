package com.vimutti

import android.content.Context

enum class ReminderMessageMode { NORMAL, MINDFULNESS }

class ReminderMessages(private val context: Context) {
    private val preferences = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)

    var mode: ReminderMessageMode
        get() = if (preferences.getString("message_mode", null) == "mindfulness") {
            ReminderMessageMode.MINDFULNESS
        } else {
            ReminderMessageMode.NORMAL
        }
        set(value) {
            preferences.edit().putString("message_mode", value.name.lowercase()).apply()
        }

    fun pool(): List<String> {
        val breathing = context.resources.getStringArray(R.array.breathing_messages).toList()
        return if (mode == ReminderMessageMode.MINDFULNESS) breathing else {
            breathing + context.resources.getStringArray(R.array.general_messages)
        }
    }

    fun next(): String = pool().random()
}
