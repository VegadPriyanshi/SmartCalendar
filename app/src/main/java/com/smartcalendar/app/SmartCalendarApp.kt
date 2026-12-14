
package com.smartcalendar.app

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.gms.ads.MobileAds
import com.smartcalendar.app.utils.AdRemoteConfig
import com.smartcalendar.app.utils.SettingsPreferences

class SmartCalendarApp : Application() {

    @Volatile
    var isRemoteConfigInitialized = false
        private set

    @Volatile
    var onRemoteConfigInitialized: (() -> Unit)? = null

    @Volatile
    var isAdMobInitialized = false
        private set

    @Volatile
    var onAdMobInitialized: (() -> Unit)? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    private val remoteConfigListeners =
        mutableListOf<() -> Unit>()

    private val adMobListeners =
        mutableListOf<() -> Unit>()

    private val listenerLock = Any()

    override fun onCreate() {
        super.onCreate()

        applySavedThemeMode()

        // Initialize Firebase Remote Config
        initializeAdRemoteConfig()

        // Initialize Google AdMob
        initializeAdMob()
    }

    /**
     * Register an additional Remote Config initialization listener.
     * If Remote Config is already initialized, invoke immediately.
     */
    fun addOnRemoteConfigInitializedListener(
        listener: () -> Unit
    ) {
        val alreadyInitialized: Boolean

        synchronized(listenerLock) {
            alreadyInitialized = isRemoteConfigInitialized

            if (!alreadyInitialized) {
                remoteConfigListeners.add(listener)
            }
        }

        if (alreadyInitialized) {
            mainHandler.post {
                listener()
            }
        }
    }

    /**
     * Register an additional AdMob initialization listener.
     * If AdMob is already initialized, invoke immediately.
     */
    fun addOnAdMobInitializedListener(
        listener: () -> Unit
    ) {
        val alreadyInitialized: Boolean

        synchronized(listenerLock) {
            alreadyInitialized = isAdMobInitialized

            if (!alreadyInitialized) {
                adMobListeners.add(listener)
            }
        }

        if (alreadyInitialized) {
            mainHandler.post {
                listener()
            }
        }
    }

    private fun initializeAdRemoteConfig() {

        AdRemoteConfig.initialize { success ->

            synchronized(listenerLock) {
                isRemoteConfigInitialized = true
            }

            if (success) {
                Log.d(
                    "SmartCalendarApp",
                    "Firebase Remote Config initialized successfully"
                )
            } else {
                Log.e(
                    "SmartCalendarApp",
                    "Remote Config fetch failed. Using local defaults."
                )
            }

            onRemoteConfigInitialized?.invoke()
            onRemoteConfigInitialized = null

            val listeners = synchronized(listenerLock) {
                val snapshot = remoteConfigListeners.toList()
                remoteConfigListeners.clear()
                snapshot
            }

            listeners.forEach { listener ->
                listener()
            }
        }
    }

    private fun initializeAdMob() {

        Thread {
            MobileAds.initialize(this) {

                mainHandler.post {

                    synchronized(listenerLock) {
                        isAdMobInitialized = true
                    }

                    onAdMobInitialized?.invoke()
                    onAdMobInitialized = null

                    val listeners = synchronized(listenerLock) {
                        val snapshot = adMobListeners.toList()
                        adMobListeners.clear()
                        snapshot
                    }

                    listeners.forEach { listener ->
                        listener()
                    }
                }
            }
        }.start()
    }

    private fun applySavedThemeMode() {

        val preferences =
            SettingsPreferences.getPreferences(this)

        val themeMode = preferences.getString(
            SettingsPreferences.KEY_THEME_MODE,
            "System"
        ) ?: "System"

        val nightMode = when (themeMode) {
            "Light" -> AppCompatDelegate.MODE_NIGHT_NO
            "Dark" -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }

        AppCompatDelegate.setDefaultNightMode(nightMode)
    }
}
