
package com.smartcalendar.app.utils

object DefaultAdConfig {

    // Master Ads Control
    const val ADS_MASTER_ENABLED = "ads_master_enabled"

    // Splash Screen Ads
    const val SPLASH_BANNER_ENABLED = "splash_banner_enabled"
    const val SPLASH_INTERSTITIAL_ENABLED = "splash_interstitial_enabled"

    // Onboarding Ads
    const val ONBOARDING_NATIVE_1_ENABLED = "onboarding_native_1_enabled"
    const val ONBOARDING_NATIVE_2_ENABLED = "onboarding_native_2_enabled"

    const val ONBOARDING_INTERSTITIAL_ENABLED =
        "onboarding_interstitial_enabled"
    const val ONBOARDING_FULLSCREEN_NATIVE_ENABLED =
        "onboarding_fullscreen_native_enabled"

    // Home Ads
    const val HOME_BANNER_ENABLED = "home_banner_enabled"

    // Calendar Ads
    const val CALENDAR_BANNER_ENABLED = "calendar_banner_enabled"

    // Special Events Ads
    const val SPECIAL_BANNER_ENABLED = "special_banner_enabled"

    // Settings Ads
    const val SETTINGS_BANNER_ENABLED = "settings_banner_enabled"

    // Calendar Tab Interstitial
    const val CALENDAR_TAB_INTERSTITIAL_ENABLED =
        "calendar_tab_interstitial_enabled"


    // Local Default Values
    val defaultValues = mapOf(

        // Master
        ADS_MASTER_ENABLED to true,

        // Splash
        SPLASH_BANNER_ENABLED to true,
        SPLASH_INTERSTITIAL_ENABLED to true,

        // Onboarding
        ONBOARDING_NATIVE_1_ENABLED to true,
        ONBOARDING_NATIVE_2_ENABLED to true,
        ONBOARDING_FULLSCREEN_NATIVE_ENABLED to true,

        // Other Screens
        HOME_BANNER_ENABLED to true,
        CALENDAR_BANNER_ENABLED to true,
        SPECIAL_BANNER_ENABLED to true,
        SETTINGS_BANNER_ENABLED to true,
        ONBOARDING_INTERSTITIAL_ENABLED to true,
        CALENDAR_TAB_INTERSTITIAL_ENABLED to true,
    )
}
