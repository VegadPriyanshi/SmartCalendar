
package com.smartcalendar.app

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.smartcalendar.app.utils.SettingsPreferences

class SmartCalendarApp : Application() {

    override fun onCreate() {
        super.onCreate()

        applySavedThemeMode()
    }

    private fun applySavedThemeMode() {
        val preferences = SettingsPreferences.getPreferences(this)

        val themeMode = preferences.getString(
            SettingsPreferences.KEY_THEME_MODE,
            "System"
        ) ?: "System"

        val nightMode = when (themeMode) {
            "Light" -> AppCompatDelegate.MODE_NIGHT_NO
            "Dark" -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }

        AppCompatDelegate.setDefaultNightMode(nightMode)
    }
}
