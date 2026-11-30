
package com.smartcalendar.app

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.widget.ImageView
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.card.MaterialCardView
import com.google.android.material.radiobutton.MaterialRadioButton
import com.smartcalendar.app.utils.SettingsPreferences
import com.smartcalendar.app.utils.ThemeColorManager

class AppearanceSettingsActivity : BaseActivity() {

    private lateinit var radioThemeMode: RadioGroup

    private lateinit var radioLight: MaterialRadioButton
    private lateinit var radioDark: MaterialRadioButton
    private lateinit var radioSystem: MaterialRadioButton

    private lateinit var cardPurple: MaterialCardView
    private lateinit var cardPink: MaterialCardView
    private lateinit var cardBlue: MaterialCardView
    private lateinit var cardGreen: MaterialCardView
    private lateinit var cardOrange: MaterialCardView

    private lateinit var tvSelectedColor: TextView

    private val themeColors = mapOf(
        "Purple" to "#8756D9",
        "Pink" to "#F05AA8",
        "Blue" to "#4285D4",
        "Green" to "#269B72",
        "Orange" to "#F5A15D"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_appearance_settings)

        initializeViews()
        setupToolbar()
        loadSavedSettings()
        setupRadioButtonTint()
        setupThemeMode()
        setupThemeColors()
    }

    private fun initializeViews() {

        radioThemeMode = findViewById(R.id.radioThemeMode)

        radioLight = findViewById(R.id.radioLight)
        radioDark = findViewById(R.id.radioDark)
        radioSystem = findViewById(R.id.radioSystem)

        cardPurple = findViewById(R.id.cardPurple)
        cardPink = findViewById(R.id.cardPink)
        cardBlue = findViewById(R.id.cardBlue)
        cardGreen = findViewById(R.id.cardGreen)
        cardOrange = findViewById(R.id.cardOrange)

        tvSelectedColor = findViewById(R.id.tvSelectedColor)
    }

    private fun setupToolbar() {
        findViewById<ImageView>(R.id.btnBack).setOnClickListener {
            finish()
        }
    }

    private fun setupRadioButtonTint() {

        val selectedColor = ThemeColorManager.getSelectedColor(this)

        val selectedTint = Color.parseColor(
            themeColors[selectedColor] ?: "#8756D9"
        )

        val unselectedTint = Color.parseColor("#BDB8C5")

        val tintList = ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_checked),
                intArrayOf()
            ),
            intArrayOf(
                selectedTint,
                unselectedTint
            )
        )

        radioLight.buttonTintList = tintList
        radioDark.buttonTintList = tintList
        radioSystem.buttonTintList = tintList
    }

    private fun loadSavedSettings() {

        val preferences = SettingsPreferences.getPreferences(this)

        val savedMode = preferences.getString(
            SettingsPreferences.KEY_THEME_MODE,
            "System"
        ) ?: "System"

        when (savedMode) {
            "Light" -> radioThemeMode.check(R.id.radioLight)
            "Dark" -> radioThemeMode.check(R.id.radioDark)
            else -> radioThemeMode.check(R.id.radioSystem)
        }

        val selectedColor = ThemeColorManager.getSelectedColor(this)

        updateSelectedColor(selectedColor)
    }

    private fun setupThemeMode() {

        radioThemeMode.setOnCheckedChangeListener { _, checkedId ->

            val mode = when (checkedId) {
                R.id.radioLight -> "Light"
                R.id.radioDark -> "Dark"
                R.id.radioSystem -> "System"
                else -> return@setOnCheckedChangeListener
            }

            SettingsPreferences.getPreferences(this)
                .edit()
                .putString(
                    SettingsPreferences.KEY_THEME_MODE,
                    mode
                )
                .apply()

            applyThemeMode(mode)
        }
    }

    private fun applyThemeMode(mode: String) {

        val nightMode = when (mode) {
            "Light" -> AppCompatDelegate.MODE_NIGHT_NO
            "Dark" -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }

        AppCompatDelegate.setDefaultNightMode(nightMode)
    }

    private fun setupThemeColors() {

        cardPurple.setOnClickListener {
            saveThemeColor("Purple")
        }

        cardPink.setOnClickListener {
            saveThemeColor("Pink")
        }

        cardBlue.setOnClickListener {
            saveThemeColor("Blue")
        }

        cardGreen.setOnClickListener {
            saveThemeColor("Green")
        }

        cardOrange.setOnClickListener {
            saveThemeColor("Orange")
        }
    }

    private fun saveThemeColor(colorName: String) {

        val currentColor = ThemeColorManager.getSelectedColor(this)

        if (currentColor == colorName) {
            updateSelectedColor(colorName)
            return
        }

        // Save selected theme color
        ThemeColorManager.saveThemeColor(this, colorName)

        // Refresh current screen using the newly selected theme
        recreate()
    }

    private fun updateSelectedColor(colorName: String) {

        tvSelectedColor.text = "Selected: $colorName"

        val cards = listOf(
            "Purple" to cardPurple,
            "Pink" to cardPink,
            "Blue" to cardBlue,
            "Green" to cardGreen,
            "Orange" to cardOrange
        )

        cards.forEach { (name, card) ->

            val selected = name == colorName

            card.strokeWidth = if (selected) dp(3) else dp(1)

            card.strokeColor = Color.parseColor(
                themeColors[name] ?: "#8756D9"
            )
        }

        // Update radio button tint according to selected theme color
        setupRadioButtonTint()
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
