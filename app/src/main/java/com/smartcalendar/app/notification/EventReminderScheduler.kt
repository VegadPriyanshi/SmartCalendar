
package com.smartcalendar.app.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.smartcalendar.app.data.local.database.DatabaseProvider
import com.smartcalendar.app.data.local.entity.EventEntity
import com.smartcalendar.app.data.local.entity.EventOccurrenceEntity
import com.smartcalendar.app.utils.RecurringEventHelper
import com.smartcalendar.app.utils.SettingsPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

object EventReminderScheduler {

    private const val ACTION_EVENT_REMINDER =
        "com.smartcalendar.app.ACTION_EVENT_REMINDER"

    private const val SEARCH_YEARS_AHEAD = 5L

    /**
     * Schedules the next upcoming reminder for this event.
     */
    fun schedule(context: Context, event: EventEntity) {

        val applicationContext = context.applicationContext

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                scheduleNextOccurrence(
                    context = applicationContext,
                    event = event
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    /**
     * Finds and schedules only the next upcoming occurrence.
     * One alarm is maintained per event series.
     */
    suspend fun scheduleNextOccurrence(
        context: Context,
        event: EventEntity,
        afterDate: LocalDate = LocalDate.now()
    ) {

        val applicationContext = context.applicationContext

        // Do not schedule reminders when reminders are disabled.
        if (!SettingsPreferences.isReminderEnabled(applicationContext)) {
            cancel(applicationContext, event.id)
            return
        }

        val database = DatabaseProvider.getDatabase(applicationContext)

        val occurrenceRecords =
            database.eventOccurrenceDao()
                .getOccurrencesByEvent(event.id)
                .first()

        val eventStartDate = LocalDate.parse(event.date)

        val searchStartDate = maxOf(
            eventStartDate,
            afterDate
        )

        val searchEndDate = searchStartDate.plusYears(
            SEARCH_YEARS_AHEAD
        )

        val occurrenceDates = RecurringEventHelper.getOccurrences(
            event = event,
            startDate = searchStartDate,
            endDate = searchEndDate
        )

        val now = System.currentTimeMillis()

        for (occurrenceDate in occurrenceDates) {

            val dateString = occurrenceDate.toString()

            val occurrence = occurrenceRecords.firstOrNull {
                it.occurrenceDate == dateString
            }

            // Skip deleted occurrences.
            if (occurrence?.isDeleted == true) {
                continue
            }

            val reminderEvent = applyOccurrenceOverrides(
                event = event,
                occurrenceDate = occurrenceDate,
                occurrence = occurrence
            )

            // No reminder for this occurrence.
            if (reminderEvent.reminderMinutes < 0) {
                continue
            }

            val triggerTime = calculateTriggerTime(reminderEvent)

            // Skip reminders whose trigger time has already passed.
            if (triggerTime <= now) {
                continue
            }

            scheduleAlarm(
                context = applicationContext,
                event = reminderEvent,
                occurrenceDate = occurrenceDate,
                triggerTime = triggerTime
            )

            // Only one upcoming alarm per event series.
            return
        }

        // No upcoming reminder found.
        cancel(applicationContext, event.id)
    }

    /**
     * Applies occurrence-specific values over the original event.
     */
    private fun applyOccurrenceOverrides(
        event: EventEntity,
        occurrenceDate: LocalDate,
        occurrence: EventOccurrenceEntity?
    ): EventEntity {

        return event.copy(
            date = occurrenceDate.toString(),
            title = occurrence?.title ?: event.title,
            startTime = occurrence?.startTime ?: event.startTime,
            endTime = occurrence?.endTime ?: event.endTime,
            description = occurrence?.description ?: event.description,
            reminderMinutes =
                occurrence?.reminderMinutes ?: event.reminderMinutes
        )
    }

    private fun calculateTriggerTime(event: EventEntity): Long {

        val eventDateTime = LocalDate.parse(event.date)
            .atTime(LocalTime.parse(event.startTime))

        return eventDateTime
            .minusMinutes(event.reminderMinutes.toLong())
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }

    private fun scheduleAlarm(
        context: Context,
        event: EventEntity,
        occurrenceDate: LocalDate,
        triggerTime: Long
    ) {

        val alarmManager =
            context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val pendingIntent = createPendingIntent(
            context = context,
            event = event,
            occurrenceDate = occurrenceDate,
            flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        ) ?: return

        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !alarmManager.canScheduleExactAlarms()
        ) {
            // Fallback when exact alarm access is not granted.
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerTime,
                pendingIntent
            )
        } else {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerTime,
                pendingIntent
            )
        }
    }

    /**
     * Cancels the currently scheduled alarm for an event series.
     */
    fun cancel(context: Context, eventId: Int) {

        val intent = Intent(
            context,
            EventReminderReceiver::class.java
        ).apply {
            action = ACTION_EVENT_REMINDER
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            eventId,
            intent,
            PendingIntent.FLAG_NO_CREATE or
                    PendingIntent.FLAG_IMMUTABLE
        )

        if (pendingIntent != null) {

            val alarmManager =
                context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun createPendingIntent(
        context: Context,
        event: EventEntity,
        occurrenceDate: LocalDate,
        flags: Int
    ): PendingIntent? {

        val intent = Intent(
            context,
            EventReminderReceiver::class.java
        ).apply {
            action = ACTION_EVENT_REMINDER

            putExtra("event_id", event.id)
            putExtra("event_title", event.title)
            putExtra("occurrence_date", occurrenceDate.toString())
        }

        return PendingIntent.getBroadcast(
            context,
            event.id,
            intent,
            flags
        )
    }
}
