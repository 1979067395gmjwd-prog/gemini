package com.adskipper.app.data

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PrefsManager {
    private const val PREFS_NAME = "adskipper_prefs"
    private const val KEY_KEEP_ALIVE_ENABLED = "keep_alive_enabled"
    private const val KEY_EXCLUDE_RECENTS = "exclude_recents"
    private const val KEY_GENERIC_MATCH = "generic_match"
    private const val KEY_SHOW_TOAST = "show_toast"
    private const val KEY_SKIP_COUNT = "skip_count"
    private const val KEY_RECENT_LOGS = "recent_logs"
    private const val KEY_RULES_JSON = "rules_json"

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    var isKeepAliveEnabled: Boolean
        get() = prefs.getBoolean(KEY_KEEP_ALIVE_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_KEEP_ALIVE_ENABLED, value).apply()

    var isExcludeRecents: Boolean
        get() = prefs.getBoolean(KEY_EXCLUDE_RECENTS, false)
        set(value) = prefs.edit().putBoolean(KEY_EXCLUDE_RECENTS, value).apply()

    var isGenericMatchEnabled: Boolean
        get() = prefs.getBoolean(KEY_GENERIC_MATCH, true)
        set(value) = prefs.edit().putBoolean(KEY_GENERIC_MATCH, value).apply()

    var isShowToastEnabled: Boolean
        get() = prefs.getBoolean(KEY_SHOW_TOAST, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_TOAST, value).apply()

    var skipCount: Int
        get() = prefs.getInt(KEY_SKIP_COUNT, 0)
        private set(value) = prefs.edit().putInt(KEY_SKIP_COUNT, value).apply()

    var customRulesJson: String?
        get() = prefs.getString(KEY_RULES_JSON, null)
        set(value) = prefs.edit().putString(KEY_RULES_JSON, value).apply()

    fun recordSkip(packageName: String, label: String) {
        skipCount += 1
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val entry = "[$time] $packageName ($label)"
        val existing = getRecentLogs().toMutableList()
        existing.add(0, entry)
        if (existing.size > 15) {
            existing.subList(15, existing.size).clear()
        }
        prefs.edit().putString(KEY_RECENT_LOGS, existing.joinToString("\n")).apply()
    }

    fun getRecentLogs(): List<String> {
        val raw = prefs.getString(KEY_RECENT_LOGS, "") ?: ""
        return if (raw.isBlank()) emptyList() else raw.split("\n")
    }
}
