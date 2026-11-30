
package com.smartcalendar.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.OnConflictStrategy
import com.smartcalendar.app.data.local.entity.EventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {

    // Insert a new event
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: EventEntity): Long

    // Update an existing event
    @Update
    suspend fun updateEvent(event: EventEntity)

    // Delete an event
    @Delete
    suspend fun deleteEvent(event: EventEntity)

    // Get all events
    @Query("SELECT * FROM events ORDER BY date ASC, startTime ASC")
    fun getAllEvents(): Flow<List<EventEntity>>

    // Get events for a specific date
    @Query("""
        SELECT * FROM events
        WHERE date = :selectedDate
        ORDER BY startTime ASC
    """)
    fun getEventsByDate(selectedDate: String): Flow<List<EventEntity>>


    // Get a single event using ID
    @Query("SELECT * FROM events WHERE id = :eventId LIMIT 1")
    suspend fun getEventById(eventId: Int): EventEntity?

    // Get upcoming events
    @Query("""
        SELECT * FROM events
        WHERE date >= :today
        ORDER BY date ASC, startTime ASC
    """)
    fun getUpcomingEvents(today: String): Flow<List<EventEntity>>

    // Delete event using ID
    @Query("DELETE FROM events WHERE id = :eventId")
    suspend fun deleteEventById(eventId: Int)

}
