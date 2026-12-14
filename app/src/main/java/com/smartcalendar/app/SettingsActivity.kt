
package com.smartcalendar.app

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import com.facebook.shimmer.ShimmerFrameLayout
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.smartcalendar.app.utils.AdManager

class SettingsActivity : BaseActivity() {

    companion object {
        private const val TAG = "SettingsBannerAd"
    }

    private var settingsBannerAdView: AdView? = null
    private var isWaitingForAdMob = false
    private var isBannerRequestStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val settingsRoot = findViewById<View>(R.id.settingsRoot)

        // Keep banner above the phone navigation bar.
        ViewCompat.setOnApplyWindowInsetsListener(settingsRoot) { view, insets ->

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

        ViewCompat.requestApplyInsets(settingsRoot)

        findViewById<ImageView>(R.id.btnBack).setOnClickListener {
            finish()
        }

        setupSettingsCards()
        setupSettingsBannerAd()
    }

    private fun setupSettingsCards() {

        // Notifications
        findViewById<View>(R.id.cardNotifications)
            .setOnClickListener {
                startActivity(
                    Intent(
                        this,
                        NotificationsSettingsActivity::class.java
                    )
                )
            }

        // Calendar Preferences
        findViewById<View>(R.id.cardCalendarPreferences)
            .setOnClickListener {
                startActivity(
                    Intent(
                        this,
                        CalendarPreferencesActivity::class.java
                    )
                )
            }

        // Appearance
        findViewById<View>(R.id.cardAppearance)
            .setOnClickListener {
                startActivity(
                    Intent(
                        this,
                        AppearanceSettingsActivity::class.java
                    )
                )
            }

        // About App
        findViewById<View>(R.id.cardAboutApp)
            .setOnClickListener {
                startActivity(
                    Intent(
                        this,
                        AboutActivity::class.java
                    )
                )
            }

        // Backup & Data
        findViewById<View>(R.id.cardBackupData)
            .setOnClickListener {
                startActivity(
                    Intent(
                        this,
                        BackupDataActivity::class.java
                    )
                )
            }
    }

    // ---------------------------------------------
    // SETTINGS BANNER AD
    // ---------------------------------------------

    private fun setupSettingsBannerAd() {

        // Check Remote Config
        if (!AdManager.isSettingsBannerEnabled()) {
            hideSettingsBanner()
            return
        }

        val app = application as SmartCalendarApp

        if (app.isAdMobInitialized) {

            createAndLoadSettingsBanner()

        } else {

            isWaitingForAdMob = true

            app.onAdMobInitialized = {

                isWaitingForAdMob = false

                if (!isFinishing &&
                    !isDestroyed &&
                    AdManager.isSettingsBannerEnabled()
                ) {
                    createAndLoadSettingsBanner()
                } else {
                    hideSettingsBanner()
                }
            }
        }
    }

    // ---------------------------------------------
    // CREATE AND LOAD BANNER
    // ---------------------------------------------

    private fun createAndLoadSettingsBanner() {

        if (isFinishing || isDestroyed) return

        if (!AdManager.isSettingsBannerEnabled()) {
            hideSettingsBanner()
            return
        }

        if (isBannerRequestStarted) return

        isBannerRequestStarted = true

        val bannerContainer = findViewById<FrameLayout>(
            R.id.settingsBannerAdContainer
        )

        val bannerShimmer = findViewById<ShimmerFrameLayout>(
            R.id.settingsBannerShimmer
        )

        bannerContainer.visibility = View.VISIBLE

        bannerContainer.post {

            if (isFinishing || isDestroyed) return@post

            if (!AdManager.isSettingsBannerEnabled()) {
                hideSettingsBanner()
                return@post
            }

            val density = resources.displayMetrics.density

            val adWidthDp = (
                    bannerContainer.width / density
                    ).toInt()

            if (adWidthDp <= 0) {
                Log.e(TAG, "Invalid banner width: $adWidthDp")
                hideSettingsBanner()
                return@post
            }

            val adSize =
                AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(
                    this,
                    adWidthDp
                )

            val adHeightPx = adSize.getHeightInPixels(this)

            if (adHeightPx <= 0) {
                Log.e(TAG, "Invalid banner height: $adHeightPx")
                hideSettingsBanner()
                return@post
            }

            // Set the same height for banner and shimmer.
            val containerParams = bannerContainer.layoutParams
            containerParams.height = adHeightPx
            bannerContainer.layoutParams = containerParams

            val shimmerParams = bannerShimmer.layoutParams
            shimmerParams.width = FrameLayout.LayoutParams.MATCH_PARENT
            shimmerParams.height = adHeightPx
            bannerShimmer.layoutParams = shimmerParams

            bannerShimmer.visibility = View.VISIBLE
            bannerShimmer.startShimmer()

            val adView = AdView(this)
            settingsBannerAdView = adView

            adView.adUnitId = getString(
                R.string.admob_settings_banner_id
            )

            adView.setAdSize(adSize)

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

                    if (!AdManager.isSettingsBannerEnabled()) {
                        hideSettingsBanner()
                        return
                    }

                    Log.d(TAG, "Settings banner loaded")

                    bannerShimmer.stopShimmer()
                    bannerShimmer.visibility = View.GONE

                    bannerContainer.visibility = View.VISIBLE
                }

                override fun onAdFailedToLoad(error: LoadAdError) {

                    Log.e(
                        TAG,
                        "Settings banner failed: ${error.message}, Code: ${error.code}"
                    )

                    hideSettingsBanner()
                }
            }

            Log.d(
                TAG,
                "Loading adaptive banner: ${adWidthDp}dp x ${adHeightPx}px"
            )

            adView.loadAd(
                AdRequest.Builder().build()
            )
        }
    }

    // ---------------------------------------------
    // HIDE SETTINGS BANNER
    // ---------------------------------------------

    private fun hideSettingsBanner() {

        if (isWaitingForAdMob) {
            (application as? SmartCalendarApp)?.onAdMobInitialized = null
            isWaitingForAdMob = false
        }

        val bannerContainer = findViewById<FrameLayout>(
            R.id.settingsBannerAdContainer
        )

        val bannerShimmer = findViewById<ShimmerFrameLayout>(
            R.id.settingsBannerShimmer
        )

        bannerShimmer.stopShimmer()
        bannerShimmer.visibility = View.GONE

        bannerContainer.visibility = View.GONE

        settingsBannerAdView?.let { adView ->

            (adView.parent as? FrameLayout)?.removeView(adView)

            adView.destroy()
        }

        settingsBannerAdView = null
        isBannerRequestStarted = false
    }

    // ---------------------------------------------
    // ACTIVITY LIFECYCLE
    // ---------------------------------------------

    override fun onResume() {
        super.onResume()

        if (!AdManager.isSettingsBannerEnabled()) {

            hideSettingsBanner()

        } else {

            if (settingsBannerAdView != null) {
                settingsBannerAdView?.resume()
            } else {
                setupSettingsBannerAd()
            }
        }
    }

    override fun onPause() {
        settingsBannerAdView?.pause()
        super.onPause()
    }

    override fun onDestroy() {

        if (isWaitingForAdMob) {
            val app = application as SmartCalendarApp
            app.onAdMobInitialized = null
            isWaitingForAdMob = false
        }

        settingsBannerAdView?.let { adView ->

            (adView.parent as? FrameLayout)?.removeView(adView)

            adView.destroy()
        }

        settingsBannerAdView = null

        super.onDestroy()
    }
}
