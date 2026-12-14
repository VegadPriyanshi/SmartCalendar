
package com.smartcalendar.app

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.facebook.shimmer.ShimmerFrameLayout
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.smartcalendar.app.utils.AdManager

class SpecialEventsActivity : BaseActivity() {

    private lateinit var categoryContainer: LinearLayout
    private lateinit var subEventContainer: LinearLayout
    private lateinit var tvSelectedCategory: TextView

    private var selectedCategoryIndex = 0

    // Special Events Banner Ad
    private var specialBannerAdView: AdView? = null
    private var isWaitingForAdMob = false
    private var isSpecialBannerRequestStarted = false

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

    // ------------------------------------------------
    // ON CREATE
    // ------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_special_events)

        // Handle phone system navigation bar inset
        val rootView = findViewById<View>(R.id.specialRoot)

        ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, insets ->

            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.setPadding(
                0,
                0,
                0,
                systemBars.bottom
            )

            insets
        }

        categoryContainer = findViewById(R.id.categoryContainer)
        subEventContainer = findViewById(R.id.subEventContainer)
        tvSelectedCategory = findViewById(R.id.tvSelectedCategory)

        findViewById<View>(R.id.btnBack).setOnClickListener {
            finish()
        }

        setupCategories()
        showSubEvents(selectedCategoryIndex)

        // Load Special Events Banner
        setupSpecialBannerAd()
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

        category.events.forEach { event ->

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
    // SPECIAL EVENTS BANNER AD
    // ------------------------------------------------

    private fun setupSpecialBannerAd() {

        // Check Remote Config
        if (!AdManager.isSpecialBannerEnabled()) {
            hideSpecialBannerAd()
            return
        }

        val app = application as SmartCalendarApp

        if (app.isAdMobInitialized) {

            createAndLoadSpecialBanner()

        } else {

            isWaitingForAdMob = true

            app.onAdMobInitialized = {

                isWaitingForAdMob = false

                if (!isFinishing &&
                    !isDestroyed &&
                    AdManager.isSpecialBannerEnabled()
                ) {
                    createAndLoadSpecialBanner()
                } else {
                    hideSpecialBannerAd()
                }
            }
        }
    }

    // ------------------------------------------------
    // HIDE SPECIAL BANNER
    // ------------------------------------------------

    private fun hideSpecialBannerAd() {

        if (isWaitingForAdMob) {
            (application as? SmartCalendarApp)?.onAdMobInitialized = null
            isWaitingForAdMob = false
        }

        val container = findViewById<FrameLayout>(
            R.id.specialBannerAdContainer
        )

        val shimmer = findViewById<ShimmerFrameLayout>(
            R.id.specialBannerShimmer
        )

        shimmer.stopShimmer()
        shimmer.visibility = View.GONE

        container.visibility = View.GONE

        specialBannerAdView?.let { adView ->

            (adView.parent as? FrameLayout)?.removeView(adView)

            adView.destroy()
        }

        specialBannerAdView = null
        isSpecialBannerRequestStarted = false
    }

    // ------------------------------------------------
    // CREATE AND LOAD BANNER
    // ------------------------------------------------

    private fun createAndLoadSpecialBanner() {

        if (isFinishing || isDestroyed) return

        if (!AdManager.isSpecialBannerEnabled()) {
            hideSpecialBannerAd()
            return
        }

        if (isSpecialBannerRequestStarted) return

        isSpecialBannerRequestStarted = true

        val container = findViewById<FrameLayout>(
            R.id.specialBannerAdContainer
        )

        val shimmer = findViewById<ShimmerFrameLayout>(
            R.id.specialBannerShimmer
        )

        container.visibility = View.VISIBLE

        container.post {

            if (isFinishing || isDestroyed) return@post

            if (!AdManager.isSpecialBannerEnabled()) {
                hideSpecialBannerAd()
                return@post
            }

            val containerWidth = container.width

            if (containerWidth <= 0) {

                container.visibility = View.GONE
                isSpecialBannerRequestStarted = false

                return@post
            }

            val density = resources.displayMetrics.density

            val adWidthDp = (containerWidth / density).toInt()

            val adSize =
                AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(
                    this,
                    adWidthDp
                )

            val adHeightPx = adSize.getHeightInPixels(this)

            container.layoutParams =
                container.layoutParams.apply {
                    height = adHeightPx
                }

            shimmer.layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                adHeightPx
            )

            shimmer.visibility = View.VISIBLE
            shimmer.startShimmer()

            val adView = AdView(this)

            specialBannerAdView = adView

            adView.adUnitId = getString(
                R.string.admob_special_banner_id
            )

            adView.setAdSize(adSize)

            val adLayoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                adHeightPx,
                Gravity.CENTER
            )

            // Add AdView behind shimmer
            container.addView(
                adView,
                0,
                adLayoutParams
            )

            adView.adListener = object : AdListener() {

                override fun onAdLoaded() {

                    if (isFinishing || isDestroyed) return

                    if (!AdManager.isSpecialBannerEnabled()) {
                        hideSpecialBannerAd()
                        return
                    }

                    shimmer.stopShimmer()
                    shimmer.visibility = View.GONE

                    container.visibility = View.VISIBLE
                }

                override fun onAdFailedToLoad(error: LoadAdError) {

                    android.util.Log.e(
                        "SpecialBannerAd",
                        "Banner failed: ${error.message}"
                    )

                    shimmer.stopShimmer()
                    shimmer.visibility = View.GONE

                    container.visibility = View.GONE

                    specialBannerAdView?.let {
                        (it.parent as? FrameLayout)?.removeView(it)
                        it.destroy()
                    }

                    specialBannerAdView = null
                    isSpecialBannerRequestStarted = false
                }
            }

            adView.loadAd(
                AdRequest.Builder().build()
            )
        }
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

    // ------------------------------------------------
    // ACTIVITY LIFECYCLE
    // ------------------------------------------------

    override fun onResume() {
        super.onResume()

        if (!AdManager.isSpecialBannerEnabled()) {

            hideSpecialBannerAd()

        } else {

            if (specialBannerAdView != null) {
                specialBannerAdView?.resume()
            } else {
                setupSpecialBannerAd()
            }
        }
    }

    override fun onPause() {
        specialBannerAdView?.pause()
        super.onPause()
    }

    override fun onDestroy() {

        if (isWaitingForAdMob) {

            val app = application as SmartCalendarApp

            app.onAdMobInitialized = null

            isWaitingForAdMob = false
        }

        specialBannerAdView?.let {
            (it.parent as? FrameLayout)?.removeView(it)
            it.destroy()
        }

        specialBannerAdView = null

        super.onDestroy()
    }
}
