
package com.smartcalendar.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

class SplashActivity : BaseActivity() {

    private val splashHandler = Handler(Looper.getMainLooper())

    private val navigateRunnable = Runnable {
        if (!isFinishing && !isDestroyed) {

            startActivity(
                Intent(this, MainActivity::class.java)
            )

            overridePendingTransition(
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )

            finish()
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

        val splashRoot = findViewById<android.view.View>(
            R.id.splashRoot
        )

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

            insets
        }

        ViewCompat.requestApplyInsets(splashRoot)

        splashHandler.postDelayed(
            navigateRunnable,
            2500L
        )
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    override fun onDestroy() {
        splashHandler.removeCallbacks(navigateRunnable)
        super.onDestroy()
    }
}
