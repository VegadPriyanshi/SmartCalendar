
package com.smartcalendar.app

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.CheckedTextView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.android.material.color.MaterialColors
import com.smartcalendar.app.utils.SettingsPreferences

class NotificationsSettingsActivity : BaseActivity() {

    private lateinit var switchEventReminders: SwitchMaterial
    private lateinit var tvDefaultReminder: TextView
    private lateinit var settingsPrefs: android.content.SharedPreferences

    private val reminderValues = intArrayOf(0, 5, 10, 15, 30, 60, 1440)

    private val reminderLabels = arrayOf(
        "At event time",
        "5 minutes before",
        "10 minutes before",
        "15 minutes before",
        "30 minutes before",
        "1 hour before",
        "1 day before"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_notifications_settings)

        settingsPrefs = SettingsPreferences.getPreferences(this)

        switchEventReminders = findViewById(R.id.switchEventReminders)
        tvDefaultReminder = findViewById(R.id.tvDefaultReminder)

        findViewById<View>(R.id.btnBack).setOnClickListener {
            finish()
        }

        loadSettings()
        setupReminderSwitch()
        setupDefaultReminder()
        applyThemeColor()
    }

    private fun getThemePrimaryColor(): Int {
        return MaterialColors.getColor(
            this,
            androidx.appcompat.R.attr.colorPrimary,
            ContextCompat.getColor(this, R.color.primary)
        )
    }

    private fun applyThemeColor() {
        val primaryColor = getThemePrimaryColor()

        // Switch thumb tint
        val thumbStates = arrayOf(
            intArrayOf(android.R.attr.state_checked),
            intArrayOf()
        )

        val thumbColors = intArrayOf(
            primaryColor,
            Color.rgb(189, 189, 189)
        )

        switchEventReminders.thumbTintList = ColorStateList(
            thumbStates,
            thumbColors
        )

        // Switch track tint
        val trackColors = intArrayOf(
            Color.argb(
                110,
                Color.red(primaryColor),
                Color.green(primaryColor),
                Color.blue(primaryColor)
            ),
            Color.rgb(220, 220, 220)
        )

        switchEventReminders.trackTintList = ColorStateList(
            thumbStates,
            trackColors
        )
    }

    private fun loadSettings() {
        switchEventReminders.isChecked =
            SettingsPreferences.isReminderEnabled(this)

        val savedMinutes = settingsPrefs.getInt(
            SettingsPreferences.KEY_DEFAULT_REMINDER,
            10
        )

        tvDefaultReminder.text = getReminderLabel(savedMinutes)
    }

    private fun setupReminderSwitch() {
        switchEventReminders.setOnCheckedChangeListener { _, isChecked ->

            SettingsPreferences.setReminderEnabled(this, isChecked)

            val message = if (isChecked) {
                "Event reminders enabled"
            } else {
                "Event reminders disabled"
            }

            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupDefaultReminder() {
        findViewById<View>(R.id.cardDefaultReminder).setOnClickListener {

            if (!switchEventReminders.isChecked) {
                Toast.makeText(
                    this,
                    "Please enable Event Reminders first",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            val currentValue = settingsPrefs.getInt(
                SettingsPreferences.KEY_DEFAULT_REMINDER,
                10
            )

            val selectedIndex = reminderValues.indexOf(currentValue)
                .coerceAtLeast(0)

            val dialog = MaterialAlertDialogBuilder(this)
                .setTitle("Default Reminder Time")
                .setSingleChoiceItems(
                    reminderLabels,
                    selectedIndex
                ) { dialogInterface, which ->

                    val selectedMinutes = reminderValues[which]

                    settingsPrefs.edit()
                        .putInt(
                            SettingsPreferences.KEY_DEFAULT_REMINDER,
                            selectedMinutes
                        )
                        .apply()

                    tvDefaultReminder.text = reminderLabels[which]

                    dialogInterface.dismiss()

                    Toast.makeText(
                        this,
                        "Default reminder time updated",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                .setNegativeButton("Cancel", null)
                .create()

            dialog.setOnShowListener {
                val primaryColor = getThemePrimaryColor()
                val listView = dialog.listView

                for (i in 0 until listView.childCount) {
                    val item = listView.getChildAt(i)

                    if (item is CheckedTextView) {
                        item.setTextColor(
                            ContextCompat.getColor(
                                this,
                                R.color.text_primary
                            )
                        )

                        item.checkMarkTintList =
                            ColorStateList.valueOf(primaryColor)
                    }
                }
            }

            dialog.show()
        }
    }

    private fun getReminderLabel(minutes: Int): String {
        val index = reminderValues.indexOf(minutes)

        return if (index >= 0) {
            reminderLabels[index]
        } else {
            "10 minutes before"
        }
    }
}
