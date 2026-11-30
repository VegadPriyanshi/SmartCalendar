
package com.smartcalendar.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "event_occurrences",
    indices = [
        Index(
            value = ["eventId", "occurrenceDate"],
            unique = true
        )
    ]
)
data class EventOccurrenceEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    // Original recurring event ID
    val eventId: Int,

    // Specific occurrence date: yyyy-MM-dd
    val occurrenceDate: String,

    // true means this occurrence is deleted/skipped
    val isDeleted: Boolean = false,

    // Modified values for this occurrence only
    // null means use the original event value
    val title: String? = null,
    val startTime: String? = null,
    val endTime: String? = null,
    val description: String? = null,
    val reminderMinutes: Int? = null
)
