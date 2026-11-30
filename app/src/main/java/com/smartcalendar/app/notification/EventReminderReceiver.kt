
package com.smartcalendar.app.notification

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.smartcalendar.app.R
import com.smartcalendar.app.data.local.database.DatabaseProvider
import com.smartcalendar.app.utils.SettingsPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

class EventReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {

        val eventId = intent.getIntExtra("event_id", -1)
        val eventTitle = intent.getStringExtra("event_title")
            ?: "Upcoming Event"

        if (eventId == -1) return

        val applicationContext = context.applicationContext

        // Do not show or reschedule reminders when disabled.
        if (!SettingsPreferences.isReminderEnabled(applicationContext)) {
            return
        }

        // Display notification if permission is available.
        showNotification(
            context = applicationContext,
            eventId = eventId,
            eventTitle = eventTitle
        )

        // Continue scheduling even if notification permission is denied.
        val pendingResult = goAsync()

        val scope = CoroutineScope(
            SupervisorJob() + Dispatchers.IO
        )

        scope.launch {

            try {

                val database = DatabaseProvider.getDatabase(
                    applicationContext
                )

                val event = database.eventDao()
                    .getEventById(eventId)
                    ?: return@launch

                val firedDate = intent.getStringExtra("occurrence_date")
                    ?.let {
                        runCatching { LocalDate.parse(it) }.getOrNull()
                    }
                    ?: LocalDate.parse(event.date)

                // Schedule the next occurrence in this series.
                EventReminderScheduler.scheduleNextOccurrence(
                    context = applicationContext,
                    event = event,
                    afterDate = firedDate.plusDays(1)
                )

            } catch (e: Exception) {

                e.printStackTrace()

            } finally {

                pendingResult.finish()
                scope.cancel()
            }
        }
    }

    private fun showNotification(
        context: Context,
        eventId: Int,
        eventTitle: String
    ) {

        // Check notification permission on Android 13+.
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        // Ensure notification channel exists.
        EventNotificationHelper.createNotificationChannel(context)

        val notification = NotificationCompat.Builder(
            context,
            EventNotificationHelper.CHANNEL_ID
        )
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Event Reminder 🔔")
            .setContentText("$eventTitle is starting soon!")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(
                        "$eventTitle is starting soon. Don't forget your event!"
                    )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context)
            .notify(eventId, notification)
    }
}
