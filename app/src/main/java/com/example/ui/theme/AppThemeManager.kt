package com.example.ui.theme

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppThemeMode(val code: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromCode(raw: String?): AppThemeMode =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: DARK
    }
}

object AppThemeManager {
    private const val PREFS_NAME = "taxi_nador_theme_prefs"
    private const val KEY_THEME_MODE = "theme_mode"

    private val _themeMode = MutableStateFlow(AppThemeMode.DARK)
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    @Volatile
    private var loaded = false

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun ensureLoaded(context: Context): AppThemeMode {
        if (loaded) return _themeMode.value
        val saved = prefs(context).getString(KEY_THEME_MODE, null)
        val resolved = AppThemeMode.fromCode(saved)
        _themeMode.value = resolved
        loaded = true
        return resolved
    }

    fun setThemeMode(context: Context, mode: AppThemeMode) {
        prefs(context).edit().putString(KEY_THEME_MODE, mode.code).apply()
        _themeMode.value = mode
        loaded = true
    }
}
