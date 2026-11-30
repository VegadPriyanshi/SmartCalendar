
package com.smartcalendar.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartcalendar.app.data.local.entity.EventEntity
import com.smartcalendar.app.data.local.entity.EventOccurrenceEntity
import com.smartcalendar.app.data.repository.EventRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class EventViewModel(
    private val repository: EventRepository
) : ViewModel() {

    // Save event
    fun insertEvent(
        event: EventEntity,
        onResult: (Long) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val eventId = repository.insertEvent(event)
                onResult(eventId)
            } catch (e: Exception) {
                onResult(-1L)
            }
        }
    }

    // Update event
    fun updateEvent(
        event: EventEntity,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                repository.updateEvent(event)
                onResult(true)
            } catch (e: Exception) {
                onResult(false)
            }
        }
    }

    // Delete event
    fun deleteEvent(
        eventId: Int,
        onResult: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            try {
                repository.deleteEventById(eventId)
                onResult(true)
            } catch (e: Exception) {
                onResult(false)
            }
        }
    }

    // Get events for selected date
    fun getEventsByDate(date: String): Flow<List<EventEntity>> {
        return repository.getEventsByDate(date)
    }

    // Get upcoming events
    fun getUpcomingEvents(today: String): Flow<List<EventEntity>> {
        return repository.getUpcomingEvents(today)
    }

    // Get all events
    fun getAllEvents(): Flow<List<EventEntity>> {
        return repository.getAllEvents()
    }

    // Get event by ID
    fun getEventById(
        eventId: Int,
        onResult: (EventEntity?) -> Unit
    ) {
        viewModelScope.launch {
            val event = repository.getEventById(eventId)
            onResult(event)
        }
    }

    // -----------------------------------------
    // EVENT OCCURRENCE OPERATIONS
    // -----------------------------------------

    // Insert a specific occurrence
    fun insertOccurrence(
        occurrence: EventOccurrenceEntity,
        onResult: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                val occurrenceId = repository.insertOccurrence(occurrence)
                onResult(occurrenceId)
            } catch (e: Exception) {
                onResult(-1L)
            }
        }
    }

    // Update a specific occurrence
    fun updateOccurrence(
        occurrence: EventOccurrenceEntity,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                repository.updateOccurrence(occurrence)
                onResult(true)
            } catch (e: Exception) {
                onResult(false)
            }
        }
    }

    // Get a specific occurrence
    fun getOccurrence(
        eventId: Int,
        date: String,
        onResult: (EventOccurrenceEntity?) -> Unit
    ) {
        viewModelScope.launch {
            val occurrence = repository.getOccurrence(eventId, date)
            onResult(occurrence)
        }
    }

    // Get all occurrences of an event
    fun getOccurrencesByEvent(
        eventId: Int
    ): Flow<List<EventOccurrenceEntity>> {
        return repository.getOccurrencesByEvent(eventId)
    }

    // Get occurrences for a specific date
    fun getOccurrencesByDate(
        date: String,
        onResult: (List<EventOccurrenceEntity>) -> Unit
    ) {
        viewModelScope.launch {
            val occurrences = repository.getOccurrencesByDate(date)
            onResult(occurrences)
        }
    }

    // Delete all occurrence records of an event
    fun deleteOccurrencesByEvent(
        eventId: Int,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                repository.deleteOccurrencesByEvent(eventId)
                onResult(true)
            } catch (e: Exception) {
                onResult(false)
            }
        }
    }

    // Delete a specific occurrence record
    fun deleteOccurrenceById(
        occurrenceId: Int,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                repository.deleteOccurrenceById(occurrenceId)
                onResult(true)
            } catch (e: Exception) {
                onResult(false)
            }
        }
    }

    suspend fun getOccurrenceForDate(
        eventId: Int,
        date: String
    ): EventOccurrenceEntity? {
        return repository.getOccurrence(eventId, date)
    }
}
