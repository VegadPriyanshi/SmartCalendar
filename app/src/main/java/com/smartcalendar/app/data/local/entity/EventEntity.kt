
package com.smartcalendar.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "events")
data class EventEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val title: String,

    // Event date: yyyy-MM-dd
    val date: String,

    // Event start and end time: HH:mm
    val startTime: String,

    val endTime: String,

    val description: String = "",

    // -1 means no reminder
    // Otherwise value is reminder time in minutes
    val reminderMinutes: Int = -1,

    // NONE, DAILY, WEEKLY, MONTHLY, YEARLY
    val repeatType: String = "NONE",

    // Last recurrence date: yyyy-MM-dd
    // null means repeat indefinitely
    val repeatUntil: String? = null,

    val createdAt: Long = System.currentTimeMillis(),

    // true = Special Event, false = Normal Event
    // true = Special Event, false = Normal Event
    val isSpecialEvent: Boolean = false,

// Birthday, Anniversary, Festival, etc.
    val specialEventCategory: String? = null
)
