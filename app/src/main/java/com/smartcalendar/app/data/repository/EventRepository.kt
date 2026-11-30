
package com.smartcalendar.app.data.repository

import com.smartcalendar.app.data.local.dao.EventDao
import com.smartcalendar.app.data.local.dao.EventOccurrenceDao
import com.smartcalendar.app.data.local.entity.EventEntity
import com.smartcalendar.app.data.local.entity.EventOccurrenceEntity
import kotlinx.coroutines.flow.Flow

class EventRepository(
    private val eventDao: EventDao,
    private val occurrenceDao: EventOccurrenceDao
) {

    // ------------------------------------------------
    // EVENT OPERATIONS
    // ------------------------------------------------

    // Save a new event
    suspend fun insertEvent(event: EventEntity): Long {
        return eventDao.insertEvent(event)
    }

    // Update an existing event
    suspend fun updateEvent(event: EventEntity) {
        eventDao.updateEvent(event)
    }

    // Delete an event
    suspend fun deleteEvent(event: EventEntity) {
        eventDao.deleteEvent(event)
    }

    // Get all events
    fun getAllEvents(): Flow<List<EventEntity>> {
        return eventDao.getAllEvents()
    }

    // Get events for a selected date
    fun getEventsByDate(date: String): Flow<List<EventEntity>> {
        return eventDao.getEventsByDate(date)
    }

    // Get upcoming events
    fun getUpcomingEvents(today: String): Flow<List<EventEntity>> {
        return eventDao.getUpcomingEvents(today)
    }

    // Get a single event using ID
    suspend fun getEventById(eventId: Int): EventEntity? {
        return eventDao.getEventById(eventId)
    }

    // Delete event using ID
    suspend fun deleteEventById(eventId: Int) {
        eventDao.deleteEventById(eventId)
    }

    // ------------------------------------------------
    // EVENT OCCURRENCE OPERATIONS
    // ------------------------------------------------

    // Save occurrence
    suspend fun insertOccurrence(
        occurrence: EventOccurrenceEntity
    ): Long {
        return occurrenceDao.insertOccurrence(occurrence)
    }

    // Update occurrence
    suspend fun updateOccurrence(
        occurrence: EventOccurrenceEntity
    ) {
        occurrenceDao.updateOccurrence(occurrence)
    }

    // Get one occurrence
    suspend fun getOccurrence(
        eventId: Int,
        date: String
    ): EventOccurrenceEntity? {
        return occurrenceDao.getOccurrence(eventId, date)
    }

    // Get all occurrences of an event
    fun getOccurrencesByEvent(
        eventId: Int
    ): Flow<List<EventOccurrenceEntity>> {
        return occurrenceDao.getOccurrencesByEvent(eventId)
    }

    // Get occurrences for a date
    suspend fun getOccurrencesByDate(
        date: String
    ): List<EventOccurrenceEntity> {
        return occurrenceDao.getOccurrencesByDate(date)
    }

    // Delete all occurrences of a series
    suspend fun deleteOccurrencesByEvent(
        eventId: Int
    ) {
        occurrenceDao.deleteOccurrencesByEvent(eventId)
    }

    // Delete one occurrence
    suspend fun deleteOccurrenceById(
        occurrenceId: Int
    ) {
        occurrenceDao.deleteOccurrenceById(occurrenceId)
    }
}
