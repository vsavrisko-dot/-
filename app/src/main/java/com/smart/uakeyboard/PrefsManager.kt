package com.smart.uakeyboard

import android.content.Context

class PrefsManager(context: Context) {
    private val prefs = context.getSharedPreferences("smart_kb_prefs", Context.MODE_PRIVATE)

    var keyboardHeightPercent: Int
        get() = prefs.getInt("kb_height", 36)
        set(value) = prefs.edit().putInt("kb_height", value).apply()

    var keyTextSizeSp: Float
        get() = prefs.getFloat("key_text_size", 20f)
        set(value) = prefs.edit().putFloat("key_text_size", value).apply()

    var showNumberRow: Boolean
        get() = prefs.getBoolean("show_numbers", true)
        set(value) = prefs.edit().putBoolean("show_numbers", value).apply()

    var vibrationEnabled: Boolean
        get() = prefs.getBoolean("vibration", true)
        set(value) = prefs.edit().putBoolean("vibration", value).apply()

    var soundEnabled: Boolean
        get() = prefs.getBoolean("sound", true)
        set(value) = prefs.edit().putBoolean("sound", value).apply()

    var geminiApiKey: String
        get() = prefs.getString("gemini_api_key", "") ?: ""
        set(value) = prefs.edit().putString("gemini_api_key", value.trim()).apply()
}
