
package com.smartcalendar.app

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat

class SpecialEventsActivity : BaseActivity() {

    private lateinit var categoryContainer: LinearLayout
    private lateinit var subEventContainer: LinearLayout
    private lateinit var tvSelectedCategory: TextView

    private var selectedCategoryIndex = 0

    private data class SpecialCategory(
        val name: String,
        val emoji: String,
        val events: List<Pair<String, String>>
    )

    private val categories = listOf(

        SpecialCategory(
            name = "Personal & Family",
       emoji = "",
            events = listOf(
                "Birthday" to "🎂",
                "Anniversary" to "💍",
                "Family Function" to "👨‍👩‍👧‍👦",
                "Special Day" to "🌸"
            )
        ),

        SpecialCategory(
            name = "Health & Personal Care",
            emoji = "",
            events = listOf(
                "Doctor Appointment" to "🩺",
                "Medicine Reminder" to "💊",
                "Health Checkup" to "🏥"
            )
        ),

        SpecialCategory(
            name = "Payments & Finance",
            emoji = "",
            events = listOf(
                "Bill Payment" to "⚡",
                "Rent Payment" to "🏠",
                "EMI / Loan Payment" to "💳",
                "Insurance Renewal" to "🛡️"
            )
        ),

        SpecialCategory(
            name = "Vehicle & Home",
            emoji = "",
            events = listOf(
                "Vehicle Service" to "🚗",
                "Vehicle Documents" to "📄",
                "Home Maintenance" to "🏡"
            )
        ),

        SpecialCategory(
            name = "Work, Education & Other",
            emoji = "",
            events = listOf(
                "Exam / Assignment" to "📚",
                "Meeting / Interview" to "💼",
                "Travel / Trip" to "✈️",
                "Important Task" to "⭐"
            )
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_special_events)

        categoryContainer = findViewById(R.id.categoryContainer)
        subEventContainer = findViewById(R.id.subEventContainer)
        tvSelectedCategory = findViewById(R.id.tvSelectedCategory)

        findViewById<View>(R.id.btnBack).setOnClickListener {
            finish()
        }

        setupCategories()
        showSubEvents(selectedCategoryIndex)
    }

    // ------------------------------------------------
    // MAIN CATEGORIES
    // ------------------------------------------------

    private fun setupCategories() {

        categoryContainer.removeAllViews()

        categories.forEachIndexed { index, category ->

            val categoryItem = LinearLayout(this).apply {

                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL

                setPadding(
                    dp(11),
                    dp(10),
                    dp(11),
                    dp(10)
                )

                background = createCategoryBackground(
                    selected = index == selectedCategoryIndex
                )

                isClickable = true
                isFocusable = true

                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(58)
                ).apply {
                    marginEnd = dp(9)
                }
            }

            val numberView = TextView(this).apply {
                text = "${index + 1}."
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setTextColor(
                    if (index == selectedCategoryIndex) {
                        Color.WHITE
                    } else {
                        getColorCompat(R.color.text_secondary)
                    }
                )
            }

            val emojiView = TextView(this).apply {
                text = category.emoji
                textSize = 19f
                setPadding(dp(5), 0, dp(5), 0)
            }

            val nameView = TextView(this).apply {
                text = category.name
                textSize = 11f
                maxWidth = dp(105)
                setTypeface(null, Typeface.BOLD)
                setTextColor(
                    if (index == selectedCategoryIndex) {
                        Color.WHITE
                    } else {
                        getColorCompat(R.color.text_primary)
                    }
                )
            }

          //  categoryItem.addView(numberView)
            categoryItem.addView(emojiView)
            categoryItem.addView(nameView)

            categoryItem.setOnClickListener {

                selectedCategoryIndex = index

                setupCategories()
                showSubEvents(index)
            }

            categoryContainer.addView(categoryItem)
        }
    }

    // ------------------------------------------------
    // SHOW SUB EVENTS
    // ------------------------------------------------

    private fun showSubEvents(index: Int) {

        val category = categories[index]

        tvSelectedCategory.text =
            "${category.emoji}  ${category.name}"

        subEventContainer.removeAllViews()

        category.events.forEachIndexed { eventIndex, event ->

            val eventCard = LinearLayout(this).apply {

                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL

                setPadding(
                    dp(16),
                    dp(14),
                    dp(14),
                    dp(14)
                )

                background = createEventBackground()

                isClickable = true
                isFocusable = true

                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(68)
                ).apply {
                    bottomMargin = dp(11)
                }
            }

            val emojiView = TextView(this).apply {
                text = event.second
                textSize = 25f
            }

            val titleView = TextView(this).apply {
                text = event.first
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(
                    getColorCompat(R.color.text_primary)
                )

                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                ).apply {
                    marginStart = dp(13)
                }
            }

            val arrowView = TextView(this).apply {
                text = "›"
                textSize = 27f
                setTextColor(
                    getThemePrimaryColor()
                )
            }

            eventCard.addView(emojiView)
            eventCard.addView(titleView)
            eventCard.addView(arrowView)

            eventCard.setOnClickListener {
                openAddEventScreen(
                    categoryName = category.name,
                    eventName = event.first
                )
            }

            subEventContainer.addView(eventCard)
        }
    }

    // ------------------------------------------------
    // OPEN EXISTING ADD EVENT SCREEN
    // ------------------------------------------------

    private fun openAddEventScreen(
        categoryName: String,
        eventName: String
    ) {

        val intent = Intent(
            this,
            AddEventActivity::class.java
        ).apply {

            putExtra("is_special_event", true)

            putExtra(
                "special_event_category",
                categoryName
            )

            putExtra(
                "special_event_name",
                eventName
            )
        }

        startActivity(intent)
    }

    // ------------------------------------------------
    // BACKGROUND HELPERS
    // ------------------------------------------------

    private fun createCategoryBackground(
        selected: Boolean
    ): GradientDrawable {

        return GradientDrawable().apply {

            cornerRadius = dp(15).toFloat()

            if (selected) {

                setColor(getThemePrimaryColor())

            } else {

                setColor(
                    getColorCompat(R.color.surface)
                )

                setStroke(
                    dp(1),
                    getColorCompat(R.color.divider)
                )
            }
        }
    }

    private fun createEventBackground(): GradientDrawable {

        return GradientDrawable().apply {

            cornerRadius = dp(17).toFloat()

            setColor(
                getColorCompat(R.color.surface)
            )

            setStroke(
                dp(1),
                getColorCompat(R.color.divider)
            )
        }
    }

    // ------------------------------------------------
    // COLOR HELPERS
    // ------------------------------------------------

    private fun getThemePrimaryColor(): Int {

        return com.google.android.material.color.MaterialColors.getColor(
            this,
            androidx.appcompat.R.attr.colorPrimary,
            ContextCompat.getColor(this, R.color.primary)
        )
    }

    private fun getColorCompat(colorRes: Int): Int {
        return ContextCompat.getColor(this, colorRes)
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
