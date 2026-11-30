
package com.smartcalendar.app

import android.content.Intent
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import com.google.android.material.button.MaterialButton

class AboutActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_about)

        setupToolbar()
        setAppVersion()
        setupShareButton()
    }

    private fun setupToolbar() {
        findViewById<ImageView>(R.id.btnBack).setOnClickListener {
            finish()
        }
    }

    private fun setAppVersion() {
        val versionName = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0"
        } catch (e: Exception) {
            "1.0"
        }

        findViewById<TextView>(R.id.tvAppVersion).text =
            "Version $versionName"
    }

    private fun setupShareButton() {
        findViewById<MaterialButton>(R.id.btnShareApp).setOnClickListener {
            val appLink = "https://play.google.com/store/apps/details?id=$packageName"

            val shareText = """
                Check out Smart Calendar!

                Manage your events, reminders and important dates easily.

                Download Smart Calendar:
                $appLink
            """.trimIndent()

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
            }

            startActivity(
                Intent.createChooser(shareIntent, "Share Smart Calendar")
            )
        }
    }
}
