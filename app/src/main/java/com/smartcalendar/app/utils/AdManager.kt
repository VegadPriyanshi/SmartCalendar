
package com.smartcalendar.app.utils

object AdManager {

    // Generic Ad Check
    fun isAdEnabled(key: String): Boolean {
        return AdRemoteConfig.isAdEnabled(key)
    }

    // Common Ad Loading Check
    fun shouldLoadAd(key: String): Boolean {
        return isAdEnabled(key)
    }


    // Splash Screen Ads
    fun isSplashBannerEnabled(): Boolean {
        return isAdEnabled(
            DefaultAdConfig.SPLASH_BANNER_ENABLED
        )
    }

    fun isSplashInterstitialEnabled(): Boolean {
        return isAdEnabled(
            DefaultAdConfig.SPLASH_INTERSTITIAL_ENABLED
        )
    }


    // Onboarding Ads
    fun isOnboardingNative1Enabled(): Boolean {
        return isAdEnabled(
            DefaultAdConfig.ONBOARDING_NATIVE_1_ENABLED
        )
    }

    fun isOnboardingNative2Enabled(): Boolean {
        return isAdEnabled(
            DefaultAdConfig.ONBOARDING_NATIVE_2_ENABLED
        )
    }

    fun isOnboardingFullscreenNativeEnabled(): Boolean {
        return isAdEnabled(
            DefaultAdConfig.ONBOARDING_FULLSCREEN_NATIVE_ENABLED
        )
    }


    // Home Banner
    fun isHomeBannerEnabled(): Boolean {
        return isAdEnabled(
            DefaultAdConfig.HOME_BANNER_ENABLED
        )
    }


    // Calendar Banner
    fun isCalendarBannerEnabled(): Boolean {
        return isAdEnabled(
            DefaultAdConfig.CALENDAR_BANNER_ENABLED
        )
    }


    // Special Events Banner
    fun isSpecialBannerEnabled(): Boolean {
        return isAdEnabled(
            DefaultAdConfig.SPECIAL_BANNER_ENABLED
        )
    }


    // Settings Banner
    fun isSettingsBannerEnabled(): Boolean {
        return isAdEnabled(
            DefaultAdConfig.SETTINGS_BANNER_ENABLED
        )
    }

    fun isOnboardingInterstitialEnabled(): Boolean =
        isAdEnabled(DefaultAdConfig.ONBOARDING_INTERSTITIAL_ENABLED)

    // Calendar Tab Interstitial
    fun isCalendarTabInterstitialEnabled(): Boolean {
        return isAdEnabled(
            DefaultAdConfig.CALENDAR_TAB_INTERSTITIAL_ENABLED
        )
    }
}
