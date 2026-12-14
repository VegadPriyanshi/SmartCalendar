
package com.smartcalendar.app.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

object CalendarTabInterstitialAdManager {

    private const val TAG = "CalendarTabInterstitial"

    private var interstitialAd: InterstitialAd? = null
    private var isLoading = false

    fun load(context: Context) {

        if (interstitialAd != null) {
            Log.d(TAG, "Ad already loaded.")
            return
        }

        if (isLoading) {
            Log.d(TAG, "Ad loading already in progress.")
            return
        }

        isLoading = true

        val appContext = context.applicationContext

        val adUnitId = appContext.getString(
            com.smartcalendar.app.R.string.admob_calendar_interstitial_id
        )

        Log.d(TAG, "Starting Calendar Interstitial Ad load.")
        Log.d(TAG, "Ad Unit ID: $adUnitId")

        val adRequest = AdRequest.Builder().build()

        InterstitialAd.load(
            appContext,
            adUnitId,
            adRequest,
            object : InterstitialAdLoadCallback() {

                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    isLoading = false

                    Log.d(TAG, "SUCCESS: Calendar Interstitial Ad loaded.")
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialAd = null
                    isLoading = false

                    Log.e(
                        TAG,
                        "FAILED: Calendar Interstitial Ad load failed. " +
                                "Code: ${error.code}, Message: ${error.message}"
                    )
                }
            }
        )
    }

    fun show(activity: Activity, onComplete: () -> Unit) {

        val ad = interstitialAd

        if (ad == null) {
            Log.d(TAG, "Ad not available. Continuing without ad.")
            onComplete()
            return
        }

        interstitialAd = null

        Log.d(TAG, "Showing Calendar Interstitial Ad.")

        ad.fullScreenContentCallback =
            object : FullScreenContentCallback() {

                override fun onAdShowedFullScreenContent() {
                    Log.d(TAG, "Calendar Interstitial Ad displayed.")
                }

                override fun onAdDismissedFullScreenContent() {
                    Log.d(TAG, "Calendar Interstitial Ad dismissed.")
                    onComplete()
                }

                override fun onAdFailedToShowFullScreenContent(
                    adError: com.google.android.gms.ads.AdError
                ) {
                    Log.e(
                        TAG,
                        "FAILED: Ad could not be displayed. " +
                                "Code: ${adError.code}, Message: ${adError.message}"
                    )
                    onComplete()
                }

                override fun onAdImpression() {
                    Log.d(TAG, "Calendar Interstitial Ad impression recorded.")
                }
            }

        ad.show(activity)
    }
}
