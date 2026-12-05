package com.example.ui.theme

import android.content.Context

class ThemePreferenceStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "ovaai_theme_prefs",
        Context.MODE_PRIVATE
    )

    fun isDarkTheme(defaultDark: Boolean = true): Boolean {
        return prefs.getBoolean(KEY_IS_DARK_THEME, defaultDark)
    }

    fun setDarkTheme(isDark: Boolean) {
        prefs.edit().putBoolean(KEY_IS_DARK_THEME, isDark).apply()
    }

    private companion object {
        const val KEY_IS_DARK_THEME = "is_dark_theme"
    }
}
