
package com.smartcalendar.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.smartcalendar.app.data.local.database.DatabaseProvider
import com.smartcalendar.app.utils.SettingsPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

class EventBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {

        // Run only after device boot.
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) {
            return
        }

        val applicationContext = context.applicationContext

        // Do not restore alarms if reminders are disabled.
        if (!SettingsPreferences.isReminderEnabled(applicationContext)) {
            return
        }

        val pendingResult = goAsync()

        val scope = CoroutineScope(
            SupervisorJob() + Dispatchers.IO
        )

        scope.launch {

            try {

                val database = DatabaseProvider.getDatabase(
                    applicationContext
                )

                // Get all saved events from Room.
                val events = database.eventDao()
                    .getAllEvents()
                    .first()

                val today = LocalDate.now()

                // Restore the next upcoming reminder for every event series.
                events.forEach { event ->

                    try {

                        EventReminderScheduler.scheduleNextOccurrence(
                            context = applicationContext,
                            event = event,
                            afterDate = today
                        )

                    } catch (e: Exception) {

                        e.printStackTrace()
                    }
                }

            } catch (e: Exception) {

                e.printStackTrace()

            } finally {

                pendingResult.finish()
                scope.cancel()
            }
        }
    }
}
