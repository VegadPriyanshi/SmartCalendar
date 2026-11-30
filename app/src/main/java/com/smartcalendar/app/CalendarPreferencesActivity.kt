
package com.smartcalendar.app

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.CheckedTextView
import android.widget.TextView
import android.widget.Toast
import com.smartcalendar.app.BaseActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.smartcalendar.app.utils.SettingsPreferences
import android.content.res.ColorStateList
import android.graphics.Color

class CalendarPreferencesActivity : BaseActivity() {

    private lateinit var tvWeekStart: TextView
    private lateinit var tvDefaultView: TextView
    private lateinit var settingsPrefs: android.content.SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calendar_preferences)

        settingsPrefs = SettingsPreferences.getPreferences(this)

        tvWeekStart = findViewById(R.id.tvWeekStart)
        tvDefaultView = findViewById(R.id.tvDefaultView)

        findViewById<View>(R.id.btnBack).setOnClickListener {
            finish()
        }

        loadSettings()
        setupWeekStart()
        setupDefaultView()
    }

    private fun loadSettings() {
        tvWeekStart.text = settingsPrefs.getString(
            SettingsPreferences.KEY_WEEK_START,
            "Monday"
        )

        tvDefaultView.text = settingsPrefs.getString(
            SettingsPreferences.KEY_DEFAULT_VIEW,
            "Month"
        )
    }

    private fun setupWeekStart() {
        findViewById<View>(R.id.cardWeekStart).setOnClickListener {

            val options = arrayOf("Monday", "Sunday")

            val currentValue = settingsPrefs.getString(
                SettingsPreferences.KEY_WEEK_START,
                "Monday"
            )

            val selectedIndex = options.indexOf(currentValue)
                .coerceAtLeast(0)

            showSelectionDialog(
                title = "Week Starts On",
                options = options,
                selectedIndex = selectedIndex
            ) { selected ->

                settingsPrefs.edit()
                    .putString(
                        SettingsPreferences.KEY_WEEK_START,
                        selected
                    )
                    .apply()

                tvWeekStart.text = selected
            }
        }
    }

    private fun setupDefaultView() {
        findViewById<View>(R.id.cardDefaultView).setOnClickListener {

            val options = arrayOf("Month", "Week")

            val currentValue = settingsPrefs.getString(
                SettingsPreferences.KEY_DEFAULT_VIEW,
                "Month"
            )

            val selectedIndex = options.indexOf(currentValue)
                .coerceAtLeast(0)

            showSelectionDialog(
                title = "Default Calendar View",
                options = options,
                selectedIndex = selectedIndex
            ) { selected ->

                settingsPrefs.edit()
                    .putString(
                        SettingsPreferences.KEY_DEFAULT_VIEW,
                        selected
                    )
                    .apply()

                tvDefaultView.text = selected
            }
        }
    }


    private fun showSelectionDialog(
        title: String,
        options: Array<String>,
        selectedIndex: Int,
        onSelected: (String) -> Unit
    ) {
        // Same pink tint as Appearance screen
        val pink = Color.parseColor("#F05AA8")
        val unselected = Color.parseColor("#BDB8C5")

        val tintList = ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_checked),
                intArrayOf()
            ),
            intArrayOf(
                pink,
                unselected
            )
        )

        val adapter = object : ArrayAdapter<String>(
            this,
            android.R.layout.simple_list_item_single_choice,
            options
        ) {

            override fun getView(
                position: Int,
                convertView: View?,
                parent: ViewGroup
            ): View {

                val view = super.getView(position, convertView, parent)

                if (view is CheckedTextView) {
                    view.setTextColor(getColor(R.color.text_primary))

                    view.checkMarkTintList = tintList
                }

                return view
            }
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setSingleChoiceItems(
                adapter,
                selectedIndex
            ) { dialog, which ->

                val selected = options[which]
                onSelected(selected)

                dialog.dismiss()

                Toast.makeText(
                    this,
                    "$title updated",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

}
