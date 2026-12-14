
package com.smartcalendar.app.ads

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

object InterstitialAdManager {

    private var interstitialAd: InterstitialAd? = null
    private var isLoading = false

    fun load(context: Context) {

        if (interstitialAd != null || isLoading) return

        isLoading = true

        val adRequest = AdRequest.Builder().build()

        InterstitialAd.load(
            context,
            context.getString(
                com.smartcalendar.app.R.string.admob_interstitial_id
            ),
            adRequest,
            object : InterstitialAdLoadCallback() {

                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    isLoading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialAd = null
                    isLoading = false
                }
            }
        )
    }

    fun show(
        activity: Activity,
        onComplete: () -> Unit
    ) {

        val ad = interstitialAd

        if (ad == null) {
            onComplete()
            return
        }

        interstitialAd = null

        ad.fullScreenContentCallback =
            object : FullScreenContentCallback() {

                override fun onAdDismissedFullScreenContent() {
                    onComplete()
                }

                override fun onAdFailedToShowFullScreenContent(
                    adError: com.google.android.gms.ads.AdError
                ) {
                    onComplete()
                }
            }

        ad.show(activity)
    }
}
