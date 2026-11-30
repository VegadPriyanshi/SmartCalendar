
package com.smartcalendar.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.smartcalendar.app.data.local.entity.EventOccurrenceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EventOccurrenceDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOccurrence(
        occurrence: EventOccurrenceEntity
    ): Long

    @Update
    suspend fun updateOccurrence(
        occurrence: EventOccurrenceEntity
    )

    @Query("""
        SELECT * FROM event_occurrences
        WHERE eventId = :eventId
        ORDER BY occurrenceDate ASC
    """)
    fun getOccurrencesByEvent(
        eventId: Int
    ): Flow<List<EventOccurrenceEntity>>

    @Query("""
        SELECT * FROM event_occurrences
        WHERE eventId = :eventId
        AND occurrenceDate = :date
        LIMIT 1
    """)
    suspend fun getOccurrence(
        eventId: Int,
        date: String
    ): EventOccurrenceEntity?

    @Query("""
        SELECT * FROM event_occurrences
        WHERE occurrenceDate = :date
    """)
    suspend fun getOccurrencesByDate(
        date: String
    ): List<EventOccurrenceEntity>

    @Query("""
        DELETE FROM event_occurrences
        WHERE eventId = :eventId
    """)
    suspend fun deleteOccurrencesByEvent(
        eventId: Int
    )

    @Query("""
        DELETE FROM event_occurrences
        WHERE id = :occurrenceId
    """)
    suspend fun deleteOccurrenceById(
        occurrenceId: Int
    )

    @Query("SELECT * FROM event_occurrences ORDER BY eventId ASC, occurrenceDate ASC")
    suspend fun getAllOccurrences(): List<EventOccurrenceEntity>
}
