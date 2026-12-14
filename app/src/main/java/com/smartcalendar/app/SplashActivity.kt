
package com.smartcalendar.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.facebook.shimmer.ShimmerFrameLayout
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.smartcalendar.app.ads.InterstitialAdManager
import com.smartcalendar.app.utils.AdManager

class SplashActivity : BaseActivity() {

    companion object {
        private const val TAG = "SplashBannerAd"
        private const val MIN_SPLASH_TIME = 7000L
        private const val MAX_SPLASH_TIME = 8500L
    }

    private val splashHandler = Handler(Looper.getMainLooper())

    private var bannerAdView: AdView? = null

    private var minimumTimeCompleted = false
    private var bannerRequestCompleted = false
    private var navigationStarted = false
    private var bannerLoaded = false

    private var adsInitializationStarted = false

    private val minimumSplashRunnable = Runnable {
        minimumTimeCompleted = true
        navigateIfReady()
    }

    private val maximumSplashRunnable = Runnable {

        if (!bannerRequestCompleted) {

            Log.d(TAG, "Banner loading timeout")

            bannerRequestCompleted = true

            if (!bannerLoaded) {
                hideBanner()
            }

            navigateIfReady()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {

        installSplashScreen()
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)

        window.statusBarColor = Color.rgb(73, 49, 141)
        window.navigationBarColor = Color.rgb(23, 16, 82)

        WindowCompat.getInsetsController(
            window,
            window.decorView
        ).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        setContentView(R.layout.activity_splash)

        val splashRoot = findViewById<LinearLayout>(
            R.id.splashRoot
        )

        val bannerContainer = findViewById<FrameLayout>(
            R.id.bannerAdContainer
        )

        // Allow banner to extend beyond root padding.
        splashRoot.clipToPadding = false
        splashRoot.clipChildren = false

        bannerContainer.clipToPadding = false
        bannerContainer.clipChildren = false

        val initialLeft = splashRoot.paddingLeft
        val initialTop = splashRoot.paddingTop
        val initialRight = splashRoot.paddingRight
        val initialBottom = splashRoot.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(
            splashRoot
        ) { view, insets ->

            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.updatePadding(
                left = initialLeft + systemBars.left,
                top = initialTop + systemBars.top,
                right = initialRight + systemBars.right,
                bottom = initialBottom + systemBars.bottom + dp(12)
            )

            // Make banner container exactly screen-width.
            val bannerParams =
                bannerContainer.layoutParams as LinearLayout.LayoutParams

            bannerParams.width = resources.displayMetrics.widthPixels

            // Move banner to actual screen edges.
            bannerParams.leftMargin =
                -(initialLeft + systemBars.left)

            bannerParams.rightMargin =
                -(initialRight + systemBars.right)

            bannerContainer.layoutParams = bannerParams

            insets
        }

        ViewCompat.requestApplyInsets(splashRoot)

        // Wait until both AdMob and Remote Config are ready.
        waitForAdInitialization()

        splashHandler.postDelayed(
            minimumSplashRunnable,
            MIN_SPLASH_TIME
        )

        splashHandler.postDelayed(
            maximumSplashRunnable,
            MAX_SPLASH_TIME
        )
    }

    // Wait for AdMob and Firebase Remote Config.
    private fun waitForAdInitialization() {

        if (isFinishing || isDestroyed) return

        val app = application as SmartCalendarApp

        if (!app.isAdMobInitialized) {

            app.onAdMobInitialized = {
                waitForAdInitialization()
            }

            return
        }

        if (!app.isRemoteConfigInitialized) {

            app.onRemoteConfigInitialized = {
                waitForAdInitialization()
            }

            return
        }

        startAdsAccordingToRemoteConfig()
    }

    // Start only the enabled ad placements.
    private fun startAdsAccordingToRemoteConfig() {

        if (
            adsInitializationStarted ||
            isFinishing ||
            isDestroyed
        ) {
            return
        }

        adsInitializationStarted = true

        Log.d(TAG, "AdMob and Remote Config are ready")

        // Load Splash Interstitial only when enabled.
        if (AdManager.isSplashInterstitialEnabled()) {

            Log.d(TAG, "Splash Interstitial enabled")

            InterstitialAdManager.load(this)

        } else {

            Log.d(TAG, "Splash Interstitial disabled")
        }

        // Load Splash Banner only when enabled.
        if (AdManager.isSplashBannerEnabled()) {

            Log.d(TAG, "Splash Banner enabled")

            createAndLoadBanner()

        } else {

            Log.d(TAG, "Splash Banner disabled")

            bannerRequestCompleted = true
            hideBanner()
            navigateIfReady()
        }
    }

    private fun createAndLoadBanner() {

        if (isFinishing || isDestroyed || bannerAdView != null) {
            return
        }

        val bannerContainer = findViewById<FrameLayout>(
            R.id.bannerAdContainer
        )

        val bannerShimmer = findViewById<ShimmerFrameLayout>(
            R.id.bannerShimmer
        )

        bannerContainer.visibility = View.VISIBLE

        bannerContainer.post {

            if (isFinishing || isDestroyed) return@post

            val density = resources.displayMetrics.density

            // Calculate adaptive banner width.
            val adWidthDp = (
                    bannerContainer.width / density
                    ).toInt()

            if (adWidthDp <= 0) {

                Log.e(TAG, "Invalid banner width: $adWidthDp")

                onBannerFailed()
                return@post
            }

            // Calculate adaptive banner size.
            val adSize =
                AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(
                    this,
                    adWidthDp
                )

            val adHeightPx = adSize.getHeightInPixels(this)

            if (adHeightPx <= 0) {

                Log.e(TAG, "Invalid banner height: $adHeightPx")

                onBannerFailed()
                return@post
            }

            // Set exact same height for container and shimmer.
            val containerParams = bannerContainer.layoutParams

            containerParams.height = adHeightPx

            bannerContainer.layoutParams = containerParams

            val shimmerParams = bannerShimmer.layoutParams

            shimmerParams.width = FrameLayout.LayoutParams.MATCH_PARENT
            shimmerParams.height = adHeightPx

            bannerShimmer.layoutParams = shimmerParams

            // Show shimmer while ad loads.
            bannerShimmer.visibility = View.VISIBLE
            bannerShimmer.startShimmer()

            // Create AdView.
            val adView = AdView(this)

            bannerAdView = adView

            adView.adUnitId = getString(
                R.string.admob_banner_id
            )

            adView.setAdSize(adSize)

            // Use exact adaptive banner dimensions.
            val adWidthPx = adSize.getWidthInPixels(this)

            val adLayoutParams = FrameLayout.LayoutParams(
                adWidthPx,
                adHeightPx,
                Gravity.CENTER_HORIZONTAL
            )

            bannerContainer.addView(
                adView,
                0,
                adLayoutParams
            )

            adView.adListener = object : AdListener() {

                override fun onAdLoaded() {

                    if (isFinishing || isDestroyed) return

                    Log.d(TAG, "Banner Ad Loaded Successfully")

                    bannerLoaded = true
                    bannerRequestCompleted = true

                    bannerShimmer.stopShimmer()
                    bannerShimmer.visibility = View.GONE

                    navigateIfReady()
                }

                override fun onAdFailedToLoad(error: LoadAdError) {

                    Log.e(
                        TAG,
                        "Banner Ad Failed: ${error.message}, Code: ${error.code}"
                    )

                    onBannerFailed()
                }
            }

            Log.d(
                TAG,
                "Loading Adaptive Banner: ${adWidthDp}dp x ${adHeightPx}px"
            )

            adView.loadAd(
                AdRequest.Builder().build()
            )
        }
    }

    private fun onBannerFailed() {

        if (bannerRequestCompleted) return

        bannerRequestCompleted = true

        hideBanner()

        navigateIfReady()
    }

    private fun hideBanner() {

        val bannerContainer = findViewById<FrameLayout>(
            R.id.bannerAdContainer
        )

        val bannerShimmer = findViewById<ShimmerFrameLayout>(
            R.id.bannerShimmer
        )

        bannerShimmer.stopShimmer()
        bannerShimmer.visibility = View.GONE

        bannerContainer.visibility = View.GONE
    }

    private fun navigateIfReady() {

        if (
            !minimumTimeCompleted ||
            !bannerRequestCompleted ||
            navigationStarted ||
            isFinishing ||
            isDestroyed
        ) {
            return
        }

        navigationStarted = true

        splashHandler.removeCallbacks(maximumSplashRunnable)

        Log.d(TAG, "Splash completed")

        // Recheck the Interstitial switch before showing.
        if (AdManager.isSplashInterstitialEnabled()) {

            Log.d(TAG, "Showing Interstitial if available")

            InterstitialAdManager.show(this) {

                navigateToOnboarding()
            }

        } else {

            Log.d(TAG, "Interstitial disabled. Opening Onboarding")

            navigateToOnboarding()
        }
    }

    private fun navigateToOnboarding() {

        if (isFinishing || isDestroyed) return

        Log.d(TAG, "Navigating to Onboarding")

        startActivity(
            Intent(this, OnboardingActivity::class.java)
        )

        overridePendingTransition(
            android.R.anim.fade_in,
            android.R.anim.fade_out
        )

        finish()
    }

    private fun dp(value: Int): Int {
        return (
                value * resources.displayMetrics.density
                ).toInt()
    }

    override fun onDestroy() {

        splashHandler.removeCallbacksAndMessages(null)

        bannerAdView?.destroy()
        bannerAdView = null

        super.onDestroy()
    }
}
