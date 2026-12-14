
package com.smartcalendar.app.utils

import android.util.Log
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings

object AdRemoteConfig {

    private const val TAG = "AdRemoteConfig"

    private const val FETCH_INTERVAL_SECONDS = 0L

    private lateinit var remoteConfig: FirebaseRemoteConfig

    @Volatile
    private var isInitialized = false

    fun initialize(onComplete: ((Boolean) -> Unit)? = null) {

        if (isInitialized) {
            onComplete?.invoke(true)
            return
        }

        remoteConfig = FirebaseRemoteConfig.getInstance()

        val configSettings = FirebaseRemoteConfigSettings.Builder()
            .setMinimumFetchIntervalInSeconds(FETCH_INTERVAL_SECONDS)
            .build()

        remoteConfig.setConfigSettingsAsync(configSettings)

        remoteConfig.setDefaultsAsync(DefaultAdConfig.defaultValues)
            .addOnCompleteListener { defaultsTask ->

                if (!defaultsTask.isSuccessful) {
                    Log.e(
                        TAG,
                        "Failed to set default values",
                        defaultsTask.exception
                    )
                }

                remoteConfig.fetchAndActivate()
                    .addOnCompleteListener { fetchTask ->

                        isInitialized = true

                        if (fetchTask.isSuccessful) {
                            Log.d(
                                TAG,
                                "Remote Config fetched and activated successfully"
                            )
                        } else {
                            Log.e(
                                TAG,
                                "Remote Config fetch failed",
                                fetchTask.exception
                            )
                        }

                        onComplete?.invoke(fetchTask.isSuccessful)
                    }
            }
    }



    fun isAdEnabled(key: String): Boolean {

        return if (!isInitialized) {
            DefaultAdConfig.defaultValues[key] ?: true
        } else {
            remoteConfig.getBoolean(key)
        }
    }



    fun fetchAndActivate(
        onComplete: ((Boolean) -> Unit)? = null
    ) {

        if (!isInitialized) {
            onComplete?.invoke(false)
            return
        }

        remoteConfig.fetchAndActivate()
            .addOnCompleteListener { task ->

                if (task.isSuccessful) {
                    Log.d(TAG, "Remote Config updated")
                } else {
                    Log.e(
                        TAG,
                        "Remote Config update failed",
                        task.exception
                    )
                }

                onComplete?.invoke(task.isSuccessful)
            }
    }
}
