
package com.smartcalendar.app.utils

import android.content.Context
import com.smartcalendar.app.R

object ThemeColorManager {

    private const val DEFAULT_COLOR = "Purple"

    fun getSelectedColor(context: Context): String {
        return SettingsPreferences.getPreferences(context)
            .getString(SettingsPreferences.KEY_THEME_COLOR, DEFAULT_COLOR)
            ?: DEFAULT_COLOR
    }

    fun getThemeRes(context: Context): Int {
        return when (getSelectedColor(context)) {
            "Pink" -> R.style.Theme_SmartCalendar_Pink
            "Blue" -> R.style.Theme_SmartCalendar_Blue
            "Green" -> R.style.Theme_SmartCalendar_Green
            "Orange" -> R.style.Theme_SmartCalendar_Orange
            else -> R.style.Theme_SmartCalendar_Purple
        }
    }

    fun saveThemeColor(context: Context, color: String) {
        val validColors = listOf(
            "Purple",
            "Pink",
            "Blue",
            "Green",
            "Orange"
        )

        if (color !in validColors) return

        SettingsPreferences.getPreferences(context)
            .edit()
            .putString(SettingsPreferences.KEY_THEME_COLOR, color)
            .apply()
    }
}
