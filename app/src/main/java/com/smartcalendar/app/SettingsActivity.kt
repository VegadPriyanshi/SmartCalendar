
package com.smartcalendar.app

import android.content.Intent
import android.os.Bundle
import android.view.View
import com.smartcalendar.app.BaseActivity
class SettingsActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        findViewById<android.widget.ImageView>(R.id.btnBack).setOnClickListener {
            finish()
        }

        setupSettingsCards()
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

        findViewById<android.widget.ImageView>(R.id.btnBack).setOnClickListener {
            finish()
        }

        findViewById<View>(R.id.cardAboutApp).setOnClickListener {
            startActivity(Intent(this, AboutActivity::class.java))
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
}
