
package com.smartcalendar.app.utils

import com.smartcalendar.app.data.local.entity.EventEntity
import java.time.LocalDate

object RecurringEventHelper {

    /**
     * Returns all occurrences of an event
     * between startDate and endDate.
     */
    fun getOccurrences(
        event: EventEntity,
        startDate: LocalDate,
        endDate: LocalDate
    ): List<LocalDate> {

        val eventDate = LocalDate.parse(event.date)

        val repeatUntilDate = event.repeatUntil?.let {
            LocalDate.parse(it)
        }

        val effectiveEndDate = if (repeatUntilDate != null) {
            minOf(endDate, repeatUntilDate)
        } else {
            endDate
        }

        if (effectiveEndDate.isBefore(startDate)) {
            return emptyList()
        }

        val firstDate = maxOf(eventDate, startDate)

        if (eventDate.isAfter(effectiveEndDate)) {
            return emptyList()
        }

        val occurrences = mutableListOf<LocalDate>()
        var currentDate = firstDate

        while (!currentDate.isAfter(effectiveEndDate)) {

            val shouldInclude = when (event.repeatType) {

                "NONE" -> currentDate == eventDate

                "DAILY" -> true

                "WEEKLY" ->
                    currentDate.dayOfWeek == eventDate.dayOfWeek &&
                            !currentDate.isBefore(eventDate)

                "MONTHLY" ->
                    currentDate.dayOfMonth == eventDate.dayOfMonth &&
                            !currentDate.isBefore(eventDate)

                "YEARLY" ->
                    currentDate.month == eventDate.month &&
                            currentDate.dayOfMonth == eventDate.dayOfMonth &&
                            !currentDate.isBefore(eventDate)

                else -> false
            }

            if (shouldInclude) {
                occurrences.add(currentDate)
            }

            currentDate = currentDate.plusDays(1)
        }

        return occurrences
    }
}
