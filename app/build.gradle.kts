
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)

    id("com.google.gms.google-services")
}

android {
    namespace = "com.smartcalendar.app"

    compileSdk {
        version = release(36)
    }

    defaultConfig {
        applicationId = "com.smartcalendar.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {

        debug {
            resValue(
                "string",
                "admob_banner_id",
                "ca-app-pub-3940256099942544/9214589741"
            )

            resValue(
                "string",
                "admob_interstitial_id",
                "ca-app-pub-3940256099942544/1033173712"
            )

            resValue(
                "string",
                "admob_onboarding_1_native_id",
                "ca-app-pub-3940256099942544/2247696110"
            )

            resValue(
                "string",
                "admob_onboarding_2_native_id",
                "ca-app-pub-3940256099942544/2247696110"
            )

            resValue(
                "string",
                "admob_home_banner_id",
                "ca-app-pub-3940256099942544/9214589741"
            )

            resValue(
                "string",
                "admob_calendar_banner_id",
                "ca-app-pub-3940256099942544/9214589741"
            )

            resValue(
                "string",
                "admob_special_banner_id",
                "ca-app-pub-3940256099942544/9214589741"
            )

            resValue(
                "string",
                "admob_settings_banner_id",
                "ca-app-pub-3940256099942544/9214589741"
            )

            resValue(
                "string",
                "admob_calendar_interstitial_id",
                "ca-app-pub-3940256099942544/1033173712"
            )
        }

        release {
            isMinifyEnabled = false

            resValue(
                "string",
                "admob_banner_id",
                "ca-app-pub-3940256099942544/9214589741"
            )

            resValue(
                "string",
                "admob_interstitial_id",
                "ca-app-pub-3940256099942544/1033173712"
            )

            resValue(
                "string",
                "admob_onboarding_1_native_id",
                "ca-app-pub-3940256099942544/2247696110"
            )

            resValue(
                "string",
                "admob_onboarding_2_native_id",
                "ca-app-pub-3940256099942544/2247696110"
            )

            resValue(
                "string",
                "admob_home_banner_id",
                "ca-app-pub-3940256099942544/9214589741"
            )

            resValue(
                "string",
                "admob_calendar_banner_id",
                "ca-app-pub-3940256099942544/9214589741"
            )

            resValue(
                "string",
                "admob_special_banner_id",
                "ca-app-pub-3940256099942544/9214589741"
            )

            resValue(
                "string",
                "admob_settings_banner_id",
                "ca-app-pub-3940256099942544/9214589741"
            )

            resValue(
                "string",
                "admob_calendar_interstitial_id",
                "ca-app-pub-3940256099942544/1033173712"
            )

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
        resValues = true
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    // Room Database
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Lifecycle
    implementation(libs.androidx.lifecycle.viewmodel.ktx)

    // Android Splash Screen
    implementation("androidx.core:core-splashscreen:1.0.1")

    // ViewPager2 - Onboarding Screens
    implementation("androidx.viewpager2:viewpager2:1.1.0")

    // Google AdMob
    implementation("com.google.android.gms:play-services-ads:25.5.0")

    // Facebook Shimmer
    implementation("com.facebook.shimmer:shimmer:0.5.0")

    // Firebase BoM
    implementation(platform("com.google.firebase:firebase-bom:35.2.0"))

    // Firebase Remote Config
    implementation("com.google.firebase:firebase-config")

    // Firebase Analytics
    //implementation("com.google.firebase:firebase-analytics")
}
