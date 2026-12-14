
package com.smartcalendar.app

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.AppCompatButton
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.viewpager2.widget.ViewPager2
import com.facebook.shimmer.ShimmerFrameLayout
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import com.google.android.material.button.MaterialButton
import com.smartcalendar.app.utils.AdManager

class OnboardingActivity : BaseActivity() {

    private lateinit var viewPager: ViewPager2
    private lateinit var btnNext: MaterialButton
    private lateinit var indicatorsLayout: LinearLayout
    private lateinit var nativeAdContainer: FrameLayout

    private var isInitialPageReady = false

    private var interstitialAd: InterstitialAd? = null
    private var isInterstitialAdLoading = false
    private var isInterstitialAdPending = false
    private var waitingForInterstitialAdMobInitialization = false
    private var isOnboardingFinishing = false

    private val shimmerStartTimes = mutableMapOf<Int, Long>()

    private val pages = listOf(
        OnboardingPage(
            R.drawable.onboarding_plan_days,
            "Plan Your Days Beautifully",
            "Organize all your events, appointments and daily plans in one beautiful calendar."
        ),
        OnboardingPage(
            R.drawable.onboarding_never_miss_events,
            "Never Miss Important Events",
            "Set reminders for your important activities and stay on top of your schedule."
        ),
        OnboardingPage(
            R.drawable.onboarding3,
            "Celebrate Every Special Moment",
            "Keep birthdays, anniversaries and special occasions close to your heart."
        ),
        OnboardingPage(
            R.drawable.onboarding4,
            "Stay Organized Every Day",
            "Make every day productive with a calendar designed to simplify your life."
        )
    )

    private val indicatorViews = mutableListOf<View>()
    private val nativeAds = mutableMapOf<Int, NativeAd>()
    private val loadingPages = mutableSetOf<Int>()

    private var isActivityDestroyed = false
    private var waitingForAdMobInitialization = false

    private lateinit var fullScreenNativeAdContainer: FrameLayout

    private var fullScreenNativeAd: NativeAd? = null
    private var isFullScreenAdLoading = false
    private var isFullScreenAdPending = false
    private var isFullScreenAdShowing = false
    private var waitingForFullAdMobInitialization = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)

        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        WindowCompat.getInsetsController(
            window,
            window.decorView
        ).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }

        setContentView(R.layout.activity_onboarding)

        val root = findViewById<View>(R.id.onboardingRoot)

        val initialLeft = root.paddingLeft
        val initialTop = root.paddingTop
        val initialRight = root.paddingRight
        val initialBottom = root.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->

            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.updatePadding(
                left = initialLeft + systemBars.left,
                top = initialTop + systemBars.top,
                right = initialRight + systemBars.right,
                bottom = initialBottom + systemBars.bottom
            )

            insets
        }

        ViewCompat.requestApplyInsets(root)

        viewPager = findViewById(R.id.onboardingViewPager)
        btnNext = findViewById(R.id.btnNext)
        indicatorsLayout = findViewById(R.id.layoutIndicators)
        nativeAdContainer = findViewById(R.id.nativeAdContainer)
        fullScreenNativeAdContainer =
            findViewById(R.id.fullScreenNativeAdContainer)

        setupViewPager()
        setupIndicators()
        setupNextButton()

        updateOnboardingUI(0)

        isInitialPageReady = true

        nativeAdContainer.post {
            if (!isActivityDestroyed && !isFinishing) {
                handleNativeAd(viewPager.currentItem)
            }
        }
    }

    // -----------------------------------------
    // VIEWPAGER SETUP
    // -----------------------------------------

    private fun setupViewPager() {

        viewPager.adapter = OnboardingPagerAdapter(pages)

        viewPager.registerOnPageChangeCallback(
            object : ViewPager2.OnPageChangeCallback() {

                override fun onPageSelected(position: Int) {

                    updateOnboardingUI(position)

                    if (isInitialPageReady) {
                        handleNativeAd(position)

                        // Page 2 selected: Preload Full Screen Native Ad
                        if (position == 1 &&
                            AdManager.isOnboardingFullscreenNativeEnabled()
                        ) {
                            loadFullScreenNativeAd()
                        }

                        // Page 4 selected: Preload Interstitial Ad
                        if (position == pages.lastIndex) {
                            loadInterstitialAd()
                        }
                    }
                }
            }
        )
    }

    // -----------------------------------------
    // LOAD INTERSTITIAL AD
    // -----------------------------------------

    private fun loadInterstitialAd() {

        if (!AdManager.isOnboardingInterstitialEnabled()) return

        if (isActivityDestroyed || isFinishing) return
        if (interstitialAd != null || isInterstitialAdLoading) return

        val app = application as SmartCalendarApp

        if (!app.isAdMobInitialized) {

            if (waitingForInterstitialAdMobInitialization) return

            waitingForInterstitialAdMobInitialization = true

            val previousCallback = app.onAdMobInitialized

            app.onAdMobInitialized = {

                previousCallback?.invoke()

                waitingForInterstitialAdMobInitialization = false

                if (!isActivityDestroyed && !isFinishing) {
                    loadInterstitialAd()
                }
            }

            return
        }

        isInterstitialAdLoading = true

        InterstitialAd.load(
            this,
            getString(R.string.admob_interstitial_id),
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {

                override fun onAdLoaded(ad: InterstitialAd) {

                    isInterstitialAdLoading = false

                    if (isActivityDestroyed || isFinishing) {
                        ad.fullScreenContentCallback = null
                        return
                    }

                    interstitialAd = ad

                    // User tapped Get Started while ad was loading.
                    if (isInterstitialAdPending) {
                        showInterstitialAd()
                    }
                }

                override fun onAdFailedToLoad(error: LoadAdError) {

                    isInterstitialAdLoading = false
                    interstitialAd = null

                    if (isActivityDestroyed || isFinishing) return

                    // Continue if user is waiting for the ad.
                    if (isInterstitialAdPending) {
                        isInterstitialAdPending = false
                        finishOnboarding()
                    }
                }
            }
        )
    }

    // -----------------------------------------
    // SHOW INTERSTITIAL AD
    // -----------------------------------------

    private fun showInterstitialAd() {

        if (!AdManager.isOnboardingInterstitialEnabled()) {
            finishOnboarding()
            return
        }

        val ad = interstitialAd

        if (ad == null) {

            if (isInterstitialAdLoading ||
                waitingForInterstitialAdMobInitialization
            ) {
                isInterstitialAdPending = true
            } else {
                finishOnboarding()
            }

            return
        }

        isInterstitialAdPending = false
        interstitialAd = null

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {

            override fun onAdDismissedFullScreenContent() {
                finishOnboarding()
            }

            override fun onAdFailedToShowFullScreenContent(
                adError: com.google.android.gms.ads.AdError
            ) {
                finishOnboarding()
            }
        }

        ad.show(this)
    }

    // -----------------------------------------
    // NATIVE AD PAGE CHECK
    // -----------------------------------------

    private fun isNativeAdPage(position: Int): Boolean {
        return position == 0 || position == pages.lastIndex
    }

    private fun isNativeAdEnabled(position: Int): Boolean {
        return when (position) {
            0 -> AdManager.isOnboardingNative1Enabled()
            pages.lastIndex -> AdManager.isOnboardingNative2Enabled()
            else -> false
        }
    }

    // -----------------------------------------
    // HANDLE NATIVE AD
    // -----------------------------------------

    private fun handleNativeAd(position: Int) {

        if (!isNativeAdPage(position) || !isNativeAdEnabled(position)) {
            nativeAdContainer.removeAllViews()
            nativeAdContainer.visibility = View.GONE
            shimmerStartTimes.remove(position)
            return
        }

        nativeAdContainer.visibility = View.VISIBLE

        // Always show shimmer first
        shimmerStartTimes[position] = SystemClock.elapsedRealtime()
        showNativeAdShimmer()

        // Check already loaded ad
        val existingAd = nativeAds[position]

        if (existingAd != null) {
            showNativeAdAfterShimmer(position, existingAd)
            return
        }

        nativeAdContainer.postDelayed({

            if (isActivityDestroyed || isFinishing) return@postDelayed
            if (viewPager.currentItem != position) return@postDelayed

            if (!isNativeAdEnabled(position)) {
                nativeAdContainer.removeAllViews()
                nativeAdContainer.visibility = View.GONE
                return@postDelayed
            }

            val app = application as SmartCalendarApp

            if (app.isAdMobInitialized) {
                loadNativeAd(position)
            } else {
                waitForAdMobInitialization(position)
            }

        }, 500L)
    }

    private fun showNativeAdAfterShimmer(
        position: Int,
        nativeAd: NativeAd
    ) {

        val startTime = shimmerStartTimes[position] ?: return

        val elapsedTime = SystemClock.elapsedRealtime() - startTime
        val remainingTime = (800L - elapsedTime).coerceAtLeast(0L)

        nativeAdContainer.postDelayed({

            if (isActivityDestroyed || isFinishing) return@postDelayed
            if (viewPager.currentItem != position) return@postDelayed
            if (!isNativeAdEnabled(position)) return@postDelayed

            showNativeAd(nativeAd)

            shimmerStartTimes.remove(position)

        }, remainingTime)
    }

    // -----------------------------------------
    // WAIT FOR ADMOB INITIALIZATION
    // -----------------------------------------

    private fun waitForAdMobInitialization(position: Int) {

        if (waitingForAdMobInitialization) return

        waitingForAdMobInitialization = true

        val app = application as SmartCalendarApp

        app.onAdMobInitialized = {

            waitingForAdMobInitialization = false

            if (!isActivityDestroyed && !isFinishing) {
                loadNativeAd(position)
            }
        }
    }

    // -----------------------------------------
    // SHOW SHIMMER
    // -----------------------------------------

    private fun showNativeAdShimmer() {

        nativeAdContainer.removeAllViews()
        nativeAdContainer.visibility = View.VISIBLE

        val shimmerView = layoutInflater.inflate(
            R.layout.layout_shimmer_native_medium,
            nativeAdContainer,
            false
        ) as ShimmerFrameLayout

        nativeAdContainer.addView(
            shimmerView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )

        shimmerView.visibility = View.VISIBLE
        shimmerView.startShimmer()
    }

    // -----------------------------------------
    // LOAD NATIVE AD
    // -----------------------------------------

    private fun loadNativeAd(position: Int) {

        if (isActivityDestroyed || isFinishing) return
        if (!isNativeAdEnabled(position)) return
        if (loadingPages.contains(position)) return
        if (nativeAds.containsKey(position)) return

        // Select separate Ad Unit ID for each onboarding page.
        val nativeAdUnitId = when (position) {

            0 -> getString(R.string.admob_onboarding_1_native_id)

            pages.lastIndex -> getString(R.string.admob_onboarding_2_native_id)

            else -> return
        }

        loadingPages.add(position)

        val adLoader = AdLoader.Builder(
            this,
            nativeAdUnitId
        )
            .forNativeAd { nativeAd ->

                loadingPages.remove(position)

                if (isActivityDestroyed || isFinishing ||
                    !isNativeAdEnabled(position)
                ) {
                    nativeAd.destroy()
                    return@forNativeAd
                }

                nativeAds[position] = nativeAd

                if (viewPager.currentItem == position) {
                    showNativeAdAfterShimmer(position, nativeAd)
                }
            }
            .withAdListener(object : AdListener() {

                override fun onAdFailedToLoad(error: LoadAdError) {

                    loadingPages.remove(position)

                    if (isActivityDestroyed || isFinishing) return

                    if (viewPager.currentItem == position) {
                        nativeAdContainer.removeAllViews()
                        nativeAdContainer.visibility = View.GONE
                    }
                }
            })
            .build()

        adLoader.loadAd(
            AdRequest.Builder().build()
        )
    }

    // -----------------------------------------
    // DISPLAY NATIVE AD
    // -----------------------------------------

    private fun showNativeAd(nativeAd: NativeAd) {

        nativeAdContainer.removeAllViews()
        nativeAdContainer.visibility = View.VISIBLE

        val adView = layoutInflater.inflate(
            R.layout.custome_native_admob_medium,
            nativeAdContainer,
            false
        ) as NativeAdView

        // Headline
        val headlineView = adView.findViewById<TextView>(
            R.id.ad_headline
        )

        adView.headlineView = headlineView
        headlineView.text = nativeAd.headline

        // Advertiser
        val advertiserView = adView.findViewById<TextView>(
            R.id.ad_advertiser
        )

        adView.advertiserView = advertiserView

        if (nativeAd.advertiser != null) {
            advertiserView.text = nativeAd.advertiser
            advertiserView.visibility = View.VISIBLE
        } else {
            advertiserView.visibility = View.GONE
        }

        // App Icon
        val iconView = adView.findViewById<ImageView>(
            R.id.ad_app_icon
        )

        adView.iconView = iconView

        if (nativeAd.icon != null) {
            iconView.setImageDrawable(nativeAd.icon?.drawable)
            iconView.visibility = View.VISIBLE
        } else {
            iconView.visibility = View.GONE
        }

        // Body
        val bodyView = adView.findViewById<TextView>(
            R.id.ad_body
        )

        adView.bodyView = bodyView

        if (nativeAd.body != null) {
            bodyView.text = nativeAd.body
            bodyView.visibility = View.VISIBLE
        } else {
            bodyView.visibility = View.GONE
        }

        // Call To Action
        val callToActionView = adView.findViewById<AppCompatButton>(
            R.id.ad_call_to_action
        )

        adView.callToActionView = callToActionView

        if (nativeAd.callToAction != null) {
            callToActionView.text = nativeAd.callToAction
            callToActionView.visibility = View.VISIBLE
        } else {
            callToActionView.visibility = View.GONE
        }

        // Media
        val mediaView = adView.findViewById<MediaView>(
            R.id.ad_media
        )

        adView.mediaView = mediaView

        // Register Native Ad
        adView.setNativeAd(nativeAd)

        nativeAdContainer.addView(
            adView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
    }

    // -----------------------------------------
    // INDICATORS SETUP
    // -----------------------------------------

    private fun setupIndicators() {

        indicatorsLayout.removeAllViews()
        indicatorViews.clear()

        pages.forEachIndexed { index, _ ->

            val indicator = View(this).apply {

                layoutParams = LinearLayout.LayoutParams(
                    if (index == 0) dp(25) else dp(9),
                    dp(9)
                ).apply {
                    marginEnd = dp(7)
                }

                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(20).toFloat()

                    setColor(
                        if (index == 0) {
                            Color.parseColor("#7047D7")
                        } else {
                            Color.parseColor("#DDD6EA")
                        }
                    )
                }
            }

            indicatorViews.add(indicator)
            indicatorsLayout.addView(indicator)
        }
    }

    // -----------------------------------------
    // UPDATE INDICATORS AND BUTTON
    // -----------------------------------------

    private fun updateOnboardingUI(position: Int) {

        indicatorViews.forEachIndexed { index, indicator ->

            val isSelected = index == position

            val params =
                indicator.layoutParams as LinearLayout.LayoutParams

            params.width = dp(if (isSelected) 25 else 9)
            indicator.layoutParams = params

            indicator.background = GradientDrawable().apply {

                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(20).toFloat()

                setColor(
                    if (isSelected) {
                        Color.parseColor("#7047D7")
                    } else {
                        Color.parseColor("#DDD6EA")
                    }
                )
            }
        }

        btnNext.text = if (position == pages.lastIndex) {
            "Get Started"
        } else {
            "Next"
        }
    }

    // -----------------------------------------
    // NEXT BUTTON
    // -----------------------------------------

    private fun setupNextButton() {

        btnNext.setOnClickListener {

            val currentPosition = viewPager.currentItem

            if (currentPosition == 1) {

                // Show Full Screen Ad between Page 2 and Page 3
                showFullScreenAdBeforeNextPage()

            } else if (currentPosition < pages.lastIndex) {

                viewPager.currentItem = currentPosition + 1

            } else {

                // Page 4: Show Interstitial before opening MainActivity
                showInterstitialAd()
            }
        }
    }

    // -----------------------------------------
    // LOAD FULL SCREEN NATIVE AD
    // -----------------------------------------

    private fun loadFullScreenNativeAd() {

        if (isActivityDestroyed || isFinishing) return
        if (!AdManager.isOnboardingFullscreenNativeEnabled()) return
        if (fullScreenNativeAd != null) return
        if (isFullScreenAdLoading) return

        val app = application as SmartCalendarApp

        if (!app.isAdMobInitialized) {

            if (waitingForFullAdMobInitialization) return

            waitingForFullAdMobInitialization = true

            // Preserve any existing AdMob initialization callback.
            val previousCallback = app.onAdMobInitialized

            app.onAdMobInitialized = {

                previousCallback?.invoke()

                waitingForFullAdMobInitialization = false

                if (!isActivityDestroyed && !isFinishing) {
                    loadFullScreenNativeAd()
                }
            }

            return
        }

        isFullScreenAdLoading = true

        val adLoader = AdLoader.Builder(
            this,
            getString(R.string.admob_onboarding_1_native_id)
        )
            .forNativeAd { nativeAd ->

                isFullScreenAdLoading = false

                if (isActivityDestroyed || isFinishing ||
                    !AdManager.isOnboardingFullscreenNativeEnabled()
                ) {
                    nativeAd.destroy()
                    return@forNativeAd
                }

                fullScreenNativeAd = nativeAd

                // User already pressed Next while ad was loading.
                if (isFullScreenAdPending) {
                    showFullScreenNativeAd()
                }
            }
            .withAdListener(object : AdListener() {

                override fun onAdFailedToLoad(error: LoadAdError) {

                    isFullScreenAdLoading = false

                    if (isActivityDestroyed || isFinishing) return

                    // If user is waiting for the ad, continue to Page 3.
                    if (isFullScreenAdPending) {

                        isFullScreenAdPending = false
                        btnNext.isEnabled = true
                        btnNext.text = "Next"

                        viewPager.currentItem = 2
                    }
                }
            })
            .build()

        adLoader.loadAd(
            AdRequest.Builder().build()
        )
    }

    // -----------------------------------------
    // SHOW FULL SCREEN AD BEFORE PAGE 3
    // -----------------------------------------

    private fun showFullScreenAdBeforeNextPage() {

        if (isFullScreenAdShowing) return

        if (!AdManager.isOnboardingFullscreenNativeEnabled()) {
            isFullScreenAdPending = false
            fullScreenNativeAd?.destroy()
            fullScreenNativeAd = null
            btnNext.isEnabled = true
            btnNext.text = "Next"
            viewPager.currentItem = 2
            return
        }

        isFullScreenAdPending = true

        val loadedAd = fullScreenNativeAd

        if (loadedAd != null) {

            showFullScreenNativeAd()

        } else {

            btnNext.isEnabled = false
            btnNext.text = "Loading..."

            loadFullScreenNativeAd()
        }
    }

    // -----------------------------------------
    // DISPLAY FULL SCREEN NATIVE AD
    // -----------------------------------------

    private fun showFullScreenNativeAd() {

        val nativeAd = fullScreenNativeAd ?: return

        if (isActivityDestroyed || isFinishing) return

        isFullScreenAdPending = false
        isFullScreenAdShowing = true

        btnNext.isEnabled = true
        btnNext.text = "Next"

        fullScreenNativeAdContainer.removeAllViews()

        val adView = layoutInflater.inflate(
            R.layout.custom_native_admob_full,
            fullScreenNativeAdContainer,
            false
        ) as NativeAdView

        // Headline
        val headlineView = adView.findViewById<TextView>(
            R.id.ad_headline
        )

        adView.headlineView = headlineView
        headlineView.text = nativeAd.headline

        // Advertiser
        val advertiserView = adView.findViewById<TextView>(
            R.id.ad_advertiser
        )

        adView.advertiserView = advertiserView

        if (nativeAd.advertiser != null) {
            advertiserView.text = nativeAd.advertiser
            advertiserView.visibility = View.VISIBLE
        } else {
            advertiserView.visibility = View.GONE
        }

        // App Icon
        val iconView = adView.findViewById<ImageView>(
            R.id.ad_app_icon
        )

        adView.iconView = iconView

        if (nativeAd.icon != null) {
            iconView.setImageDrawable(nativeAd.icon?.drawable)
            iconView.visibility = View.VISIBLE
        } else {
            iconView.visibility = View.GONE
        }

        // Body
        val bodyView = adView.findViewById<TextView>(
            R.id.ad_body
        )

        adView.bodyView = bodyView

        if (nativeAd.body != null) {
            bodyView.text = nativeAd.body
            bodyView.visibility = View.VISIBLE
        } else {
            bodyView.visibility = View.GONE
        }

        // Call To Action
        val callToActionView = adView.findViewById<AppCompatButton>(
            R.id.ad_call_to_action
        )

        adView.callToActionView = callToActionView

        if (nativeAd.callToAction != null) {
            callToActionView.text = nativeAd.callToAction
            callToActionView.visibility = View.VISIBLE
        } else {
            callToActionView.visibility = View.GONE
        }

        // Media
        val mediaView = adView.findViewById<MediaView>(
            R.id.ad_media
        )

        adView.mediaView = mediaView

        // Close Button
        val closeButton = adView.findViewById<ImageView>(
            R.id.ad_close_btn
        )

        closeButton.setOnClickListener {
            closeFullScreenNativeAd()
        }

        // Register Native Ad
        adView.setNativeAd(nativeAd)

        fullScreenNativeAdContainer.addView(
            adView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        fullScreenNativeAdContainer.visibility = View.VISIBLE
    }

    // -----------------------------------------
    // CLOSE FULL SCREEN NATIVE AD
    // -----------------------------------------

    private fun closeFullScreenNativeAd() {

        fullScreenNativeAdContainer.removeAllViews()
        fullScreenNativeAdContainer.visibility = View.GONE

        isFullScreenAdShowing = false

        fullScreenNativeAd?.destroy()
        fullScreenNativeAd = null

        // Continue to Page 3
        if (!isActivityDestroyed && !isFinishing) {
            viewPager.currentItem = 2
        }
    }

    // -----------------------------------------
    // FINISH ONBOARDING
    // -----------------------------------------

    private fun finishOnboarding() {

        if (isOnboardingFinishing) return
        isOnboardingFinishing = true

        getSharedPreferences(
            "smart_calendar_preferences",
            MODE_PRIVATE
        ).edit()
            .putBoolean("onboarding_completed", true)
            .apply()

        startActivity(
            Intent(this, MainActivity::class.java)
        )

        finish()
    }

    // -----------------------------------------
    // ACTIVITY DESTROY
    // -----------------------------------------

    override fun onDestroy() {

        isActivityDestroyed = true

        val app = application as SmartCalendarApp

        if (waitingForAdMobInitialization ||
            waitingForFullAdMobInitialization ||
            waitingForInterstitialAdMobInitialization
        ) {
            app.onAdMobInitialized = null
            waitingForAdMobInitialization = false
            waitingForFullAdMobInitialization = false
            waitingForInterstitialAdMobInitialization = false
        }

        interstitialAd = null

        // Destroy Medium Native Ads
        nativeAds.values.forEach { nativeAd ->
            nativeAd.destroy()
        }

        nativeAds.clear()
        loadingPages.clear()

        // Destroy Full Screen Native Ad
        fullScreenNativeAd?.destroy()
        fullScreenNativeAd = null

        fullScreenNativeAdContainer.removeAllViews()

        super.onDestroy()
    }

    private fun dp(value: Int): Int {
        return (
                value * resources.displayMetrics.density
                ).toInt()
    }
}
