package com.gozcu.alarm

import android.content.Context

class PrefsManager(context: Context) {
    private val prefs = context.getSharedPreferences("gozcu_prefs", Context.MODE_PRIVATE)

    var cameraFacing: String
        get() = prefs.getString("camera_facing", "back") ?: "back"
        set(v) = prefs.edit().putString("camera_facing", v).apply()

    var exitDelaySec: Int
        get() = prefs.getInt("exit_delay", 45)
        set(v) = prefs.edit().putInt("exit_delay", v.coerceIn(0, 600)).apply()

    var entryDelaySec: Int
        get() = prefs.getInt("entry_delay", 30)
        set(v) = prefs.edit().putInt("entry_delay", v.coerceIn(5, 300)).apply()

    var pin: String
        get() = prefs.getString("pin", "1234") ?: "1234"
        set(v) = prefs.edit().putString("pin", if (v.length == 4) v else "1234").apply()

    var sensitivity: Int
        get() = prefs.getInt("sensitivity", 65)
        set(v) = prefs.edit().putInt("sensitivity", v.coerceIn(1, 100)).apply()

    var soundOption: Int
        get() = prefs.getInt("sound_option", 0)
        set(v) = prefs.edit().putInt("sound_option", v).apply()

    var displayMode: String
        get() = prefs.getString("display_mode", "camera") ?: "camera"
        set(v) = prefs.edit().putString("display_mode", v).apply()

    var telegramEnabled: Boolean
        get() = prefs.getBoolean("telegram_enabled", false)
        set(v) = prefs.edit().putBoolean("telegram_enabled", v).apply()

    var telegramToken: String
        get() = prefs.getString("telegram_token", "") ?: ""
        set(v) = prefs.edit().putString("telegram_token", v.trim()).apply()

    var telegramChatId: String
        get() = prefs.getString("telegram_chat_id", "") ?: ""
        set(v) = prefs.edit().putString("telegram_chat_id", v.trim()).apply()
}
