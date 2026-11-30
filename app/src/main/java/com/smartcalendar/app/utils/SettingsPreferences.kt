
package com.smartcalendar.app.utils

import android.content.Context

object SettingsPreferences {

    private const val PREF_NAME = "smart_calendar_settings"

    const val KEY_EVENT_REMINDERS = "event_reminders_enabled"
    const val KEY_DEFAULT_REMINDER = "default_reminder_minutes"
    const val KEY_WEEK_START = "week_start"
    const val KEY_DEFAULT_VIEW = "default_calendar_view"
    const val KEY_THEME_MODE = "theme_mode"
    const val KEY_THEME_COLOR = "theme_color"

    const val WEEK_START_MONDAY = "Monday"
    const val WEEK_START_SUNDAY = "Sunday"

    const val VIEW_MONTH = "Month"
    const val VIEW_WEEK = "Week"

    private const val DEFAULT_REMINDERS_ENABLED = true

    fun getPreferences(context: Context) =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    // ------------------------------------
    // EVENT REMINDERS
    // ------------------------------------

    fun isReminderEnabled(context: Context): Boolean {
        return getPreferences(context).getBoolean(
            KEY_EVENT_REMINDERS,
            DEFAULT_REMINDERS_ENABLED
        )
    }

    fun setReminderEnabled(context: Context, enabled: Boolean) {
        getPreferences(context).edit()
            .putBoolean(KEY_EVENT_REMINDERS, enabled)
            .apply()
    }

    // ------------------------------------
    // WEEK START
    // ------------------------------------

    fun getWeekStart(context: Context): String {
        return getPreferences(context).getString(
            KEY_WEEK_START,
            WEEK_START_MONDAY
        ) ?: WEEK_START_MONDAY
    }

    fun setWeekStart(context: Context, value: String) {
        getPreferences(context).edit()
            .putString(KEY_WEEK_START, value)
            .apply()
    }

    fun isSundayFirst(context: Context): Boolean {
        return getWeekStart(context) == WEEK_START_SUNDAY
    }

    // ------------------------------------
    // DEFAULT CALENDAR VIEW
    // ------------------------------------

    fun getDefaultCalendarView(context: Context): String {
        return getPreferences(context).getString(
            KEY_DEFAULT_VIEW,
            VIEW_MONTH
        ) ?: VIEW_MONTH
    }

    fun setDefaultCalendarView(context: Context, value: String) {
        getPreferences(context).edit()
            .putString(KEY_DEFAULT_VIEW, value)
            .apply()
    }

    fun isWeekView(context: Context): Boolean {
        return getDefaultCalendarView(context) == VIEW_WEEK
    }
}
