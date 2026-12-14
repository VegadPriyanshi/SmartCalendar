
package com.smartcalendar.app

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.smartcalendar.app.BaseActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.google.android.material.card.MaterialCardView
import com.smartcalendar.app.data.local.database.DatabaseProvider
import com.smartcalendar.app.data.local.entity.EventEntity
import com.smartcalendar.app.data.local.entity.EventOccurrenceEntity
import com.smartcalendar.app.data.repository.EventRepository
import com.smartcalendar.app.notification.EventReminderScheduler
import com.smartcalendar.app.ui.viewmodel.EventViewModel
import com.smartcalendar.app.ui.viewmodel.EventViewModelFactory
import com.smartcalendar.app.utils.RecurringEventHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.core.content.ContextCompat
import com.google.android.material.color.MaterialColors
import com.smartcalendar.app.R

class AllEventsActivity : BaseActivity() {

    private lateinit var eventViewModel: EventViewModel

    private lateinit var selectedDate: LocalDate

    private var eventsJob: Job? = null

    private val timeFormatter = DateTimeFormatter.ofPattern(
        "hh:mm a",
        Locale.getDefault()
    )

    // ------------------------------------------------
    // ON CREATE
    // ------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_all_events)

        selectedDate = intent.getStringExtra("selected_date")
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: LocalDate.now()

        setupViewModel()
        setupToolbar()

    }

    override fun onResume() {
        super.onResume()

        // Refresh events whenever this screen becomes visible again.
        // This also reloads occurrence-specific updates.
        loadEvents()
    }

    // ------------------------------------------------
    // VIEWMODEL SETUP
    // ------------------------------------------------

    private fun setupViewModel() {

        val database = DatabaseProvider.getDatabase(
            applicationContext
        )

        val repository = EventRepository(
            database.eventDao(),
            database.eventOccurrenceDao()
        )

        val factory = EventViewModelFactory(repository)

        eventViewModel = ViewModelProvider(
            this,
            factory
        )[EventViewModel::class.java]
    }

    private fun getThemePrimaryColor(): Int {
        return MaterialColors.getColor(
            this,
            androidx.appcompat.R.attr.colorPrimary,
            ContextCompat.getColor(this, R.color.primary)
        )
    }

    // ------------------------------------------------
    // TOOLBAR
    // ------------------------------------------------

    private fun setupToolbar() {

        findViewById<android.widget.ImageView>(R.id.btnBack)
            .setOnClickListener {
                finish()
            }

        val dateFormatter = DateTimeFormatter.ofPattern(
            "EEEE, MMMM d, yyyy",
            Locale.getDefault()
        )

        findViewById<TextView>(R.id.tvSelectedDate).text =
            selectedDate.format(dateFormatter)
    }

    // ------------------------------------------------
    // LOAD ORIGINAL + RECURRING EVENTS
    // ------------------------------------------------

    private fun loadEvents() {

        val container =
            findViewById<LinearLayout>(R.id.allEventsContainer)

        val emptyView =
            findViewById<LinearLayout>(R.id.tvEmptyEvents)

        eventsJob?.cancel()

        eventsJob = lifecycleScope.launch {

            eventViewModel.getAllEvents().collect { allEvents ->

                val selectedEvents = mutableListOf<EventEntity>()

                allEvents.forEach { event ->

                    val occurrences = RecurringEventHelper.getOccurrences(
                        event = event,
                        startDate = selectedDate,
                        endDate = selectedDate
                    )

                    occurrences.forEach occurrenceLoop@{ occurrenceDate ->

                        val occurrence = try {
                            eventViewModel.getOccurrenceForDate(
                                eventId = event.id,
                                date = occurrenceDate.toString()
                            )
                        } catch (e: Exception) {
                            null
                        }

                        // Skip deleted occurrence
                        if (occurrence?.isDeleted == true) {
                            return@occurrenceLoop
                        }

                        // Apply occurrence-specific changes
                        val displayedEvent = event.copy(
                            date = occurrenceDate.toString(),
                            title = occurrence?.title ?: event.title,
                            startTime = occurrence?.startTime ?: event.startTime,
                            endTime = occurrence?.endTime ?: event.endTime,
                            description = occurrence?.description
                                ?: event.description,
                            reminderMinutes = occurrence?.reminderMinutes
                                ?: event.reminderMinutes
                        )

                        selectedEvents.add(displayedEvent)
                    }
                }

                val sortedEvents = selectedEvents.sortedBy {
                    it.startTime
                }

                container.removeAllViews()

                if (sortedEvents.isEmpty()) {

                    container.visibility = View.GONE
                    emptyView.visibility = View.VISIBLE

                    return@collect
                }

                container.visibility = View.VISIBLE
                emptyView.visibility = View.GONE

                sortedEvents.forEach { event ->

                    val originalEvent = allEvents.firstOrNull {
                        it.id == event.id
                    }

                    val isRecurringOccurrence =
                        event.repeatType != "NONE" &&
                                event.date != originalEvent?.date

                    container.addView(
                        createEventCard(
                            event,
                            isRecurringOccurrence
                        )
                    )
                }
            }
        }
    }

    // ------------------------------------------------
    // EVENT CARD
    // ------------------------------------------------

    private fun createEventCard(
        event: EventEntity,
        isRecurringOccurrence: Boolean
    ): MaterialCardView {

        val startTime = LocalTime.parse(event.startTime)
            .format(timeFormatter)

        val endTime = LocalTime.parse(event.endTime)
            .format(timeFormatter)

        val card = MaterialCardView(this).apply {

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14)
            }

            radius = dp(18).toFloat()
            cardElevation = dp(2).toFloat()

            setCardBackgroundColor(
                getColor(R.color.surface)
            )
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL

            setPadding(
                dp(20),
                dp(18),
                dp(12),
                dp(18)
            )
        }

        val details = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
        }
        // Show ✨ only for events created from Special Events screen

// Show Special Event tag beside the event title
        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }


        // Event title
        val title = createText(
            event.title,
            18,
            getColor(R.color.text_primary),
            true
        )

        // Tags row below event title
        val tagsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        if (event.isSpecialEvent) {

            // First Tag: Special Event
            val specialTag = TextView(this).apply {
                text = "SPECIAL EVENT"
                textSize = 10f
                setTextColor(Color.parseColor("#BE185D"))
                setPadding(dp(9), dp(5), dp(9), dp(5))

                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#FCE7F3"))
                    cornerRadius = dp(20).toFloat()
                }
            }

            tagsRow.addView(specialTag)

            // Second Tag: Specific Event Category
            val category = event.specialEventCategory
                ?.trim()
                ?.takeIf { it.isNotBlank() }

            if (category != null) {

                val categoryTag = TextView(this).apply {
                    text = category.uppercase(Locale.getDefault())
                    textSize = 10f
                    setTextColor(Color.parseColor("#6D28D9"))
                    setPadding(dp(9), dp(5), dp(9), dp(5))

                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#EDE9FE"))
                        cornerRadius = dp(20).toFloat()
                    }

                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginStart = dp(6)
                    }
                }

                tagsRow.addView(categoryTag)
            }
        }

        val time = createText(
            "$startTime  -  $endTime",
            13,
            getThemePrimaryColor()
        ).apply {
            setPadding(0, dp(8), 0, 0)
        }

        details.addView(title)

        // Show both tags in one row below title
        if (tagsRow.childCount > 0) {
            tagsRow.setPadding(0, dp(7), 0, 0)
            details.addView(tagsRow)
        }

        details.addView(time)


// Category Tag below Event Title


        if (event.description.isNotBlank()) {

            val description = createText(
                event.description,
                13,
                getColor(R.color.text_secondary)
            ).apply {
                setPadding(0, dp(8), 0, 0)
            }

            details.addView(description)
        }

        if (event.repeatType != "NONE") {

            val repeatLabel = createText(
                "↻ ${event.repeatType.lowercase().replaceFirstChar { it.uppercase() }}",
                12,
                getThemePrimaryColor(),
                true
            ).apply {
                setPadding(0, dp(8), 0, 0)
            }

            details.addView(repeatLabel)
        }

        val menuButton = TextView(this).apply {

            layoutParams = LinearLayout.LayoutParams(
                dp(40),
                dp(40)
            )

            gravity = Gravity.CENTER
            text = "⋮"
            textSize = 28f
            setTextColor(getColor(R.color.text_secondary))
            isClickable = true
            isFocusable = true
        }

        content.addView(details)
        content.addView(menuButton)

        menuButton.setOnClickListener {

            showEventMenu(menuButton, event)
        }

        card.addView(content)

        return card
    }

    // ------------------------------------------------
    // EVENT MENU
    // ------------------------------------------------

   /* private fun getSpecialEventEmoji(category: String): String {

        return when (category.trim().lowercase(Locale.ROOT)) {

            "birthday" -> "🎂"
            "anniversary" -> "💍"
            "family function" -> "👨‍👩‍👧‍👦"
            "special day" -> "🌸"

            "doctor appointment" -> "🩺"
            "medicine reminder" -> "💊"
            "health checkup" -> "🏥"

            "bill payment" -> "⚡"
            "rent payment" -> "🏠"
            "emi / loan payment" -> "💳"
            "insurance renewal" -> "🛡️"

            "vehicle service" -> "🚗"
            "vehicle documents" -> "📄"
            "home maintenance" -> "🏡"

            "exam / assignment" -> "📚"
            "meeting / interview" -> "💼"
            "travel / trip" -> "✈️"

            "important task" -> "⭐"

            else -> "✨"
        }
    }*/
    private fun showEventMenu(
        anchor: View,
        event: EventEntity
    ) {

        val menu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            background = GradientDrawable().apply {
                setColor(
                    getColor(R.color.surface)
                )
                cornerRadius = dp(12).toFloat()
            }

            elevation = dp(8).toFloat()
        }

        val editOption = createMenuOption("✎   Edit")
        val deleteOption = createMenuOption("🗑   Delete")

        menu.addView(editOption)
        menu.addView(deleteOption)

        val popupWindow = PopupWindow(
            menu,
            dp(150),
            LinearLayout.LayoutParams.WRAP_CONTENT,
            true
        )

        popupWindow.elevation = dp(8).toFloat()
        popupWindow.isOutsideTouchable = true

        editOption.setOnClickListener {

            popupWindow.dismiss()

            if (event.repeatType != "NONE") {
                showRecurringEditScopeDialog(event)
            } else {
                openEventEditor(
                    event,
                    occurrenceOnly = false
                )
            }
        }

        deleteOption.setOnClickListener {

            popupWindow.dismiss()

            if (event.repeatType != "NONE") {
                showRecurringDeleteScopeDialog(event)
            } else {
                confirmDeleteEvent(event)
            }
        }

        popupWindow.showAsDropDown(
            anchor,
            0,
            dp(4),
            Gravity.END
        )
    }

    // ------------------------------------------------
    // OPEN EVENT EDITOR
    // ------------------------------------------------

    private fun openEventEditor(
        event: EventEntity,
        occurrenceOnly: Boolean
    ) {

        val intent = Intent(
            this,
            AddEventActivity::class.java
        ).apply {

            putExtra("event_id", event.id)
            putExtra("selected_date", event.date)

            if (occurrenceOnly) {
                putExtra("edit_scope", "OCCURRENCE")
            } else {
                putExtra("edit_scope", "SERIES")
            }
        }

        startActivity(intent)
    }

    // ------------------------------------------------
    // RECURRING EVENT EDIT OPTIONS
    // ------------------------------------------------

    private fun showRecurringEditScopeDialog(event: EventEntity) {

        val options = arrayOf(
            "Edit This Event Only",
            "Edit All Events in Series"
        )

        AlertDialog.Builder(this)
            .setTitle("Edit Recurring Event")
            .setItems(options) { _, which ->

                when (which) {

                    // Edit selected occurrence only
                    0 -> {
                        openEventEditor(
                            event,
                            occurrenceOnly = true
                        )
                    }

                    // Edit complete recurring series
                    1 -> {
                        openEventEditor(
                            event,
                            occurrenceOnly = false
                        )
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ------------------------------------------------
    // RECURRING EVENT DELETE OPTIONS
    // ------------------------------------------------

    private fun showRecurringDeleteScopeDialog(event: EventEntity) {

        val options = arrayOf(
            "Delete This Event Only",
            "Delete All Events in Series"
        )

        AlertDialog.Builder(this)
            .setTitle("Delete Recurring Event")
            .setItems(options) { _, which ->

                when (which) {

                    // Delete selected occurrence only
                    0 -> confirmDeleteOccurrence(event)

                    // Delete complete series
                    1 -> confirmDeleteEventSeries(event)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ------------------------------------------------
    // DELETE NORMAL EVENT
    // ------------------------------------------------

    private fun confirmDeleteEvent(event: EventEntity) {

        AlertDialog.Builder(this)
            .setTitle("Delete Event?")
            .setMessage(
                "Are you sure you want to delete \"${event.title}\"?"
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->

                eventViewModel.deleteEvent(event.id) { success ->

                    if (success) {

                        EventReminderScheduler.cancel(
                            this@AllEventsActivity,
                            event.id
                        )

                        Toast.makeText(
                            this@AllEventsActivity,
                            "Event deleted successfully",
                            Toast.LENGTH_SHORT
                        ).show()

                        // Immediately refresh event list
                        loadEvents()

                    } else {
                        Toast.makeText(
                            this@AllEventsActivity,
                            "Unable to delete event",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
            .show()
    }

    // ------------------------------------------------
    // DELETE SINGLE RECURRING OCCURRENCE
    // ------------------------------------------------

    private fun confirmDeleteOccurrence(event: EventEntity) {

        AlertDialog.Builder(this)
            .setTitle("Delete This Event?")
            .setMessage(
                "Delete only this occurrence of \"${event.title}\"? Other events in the series will remain."
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->

                deleteSingleOccurrence(event)
            }
            .show()
    }

    private fun deleteSingleOccurrence(event: EventEntity) {

        lifecycleScope.launch {

            try {

                val existingOccurrence =
                    eventViewModel.getOccurrenceForDate(
                        eventId = event.id,
                        date = event.date
                    )

                if (existingOccurrence != null) {

                    // Preserve existing occurrence modifications
                    eventViewModel.updateOccurrence(
                        existingOccurrence.copy(
                            isDeleted = true
                        )
                    ) { success ->

                        showOccurrenceDeleteResult(success)
                    }

                } else {

                    // Create a deleted occurrence record
                    eventViewModel.insertOccurrence(
                        EventOccurrenceEntity(
                            eventId = event.id,
                            occurrenceDate = event.date,
                            isDeleted = true
                        )
                    ) { result ->

                        showOccurrenceDeleteResult(result > 0L)
                    }
                }

            } catch (e: Exception) {

                Toast.makeText(
                    this@AllEventsActivity,
                    "Unable to delete this event",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun showOccurrenceDeleteResult(success: Boolean) {

        Toast.makeText(
            this,
            if (success) {
                "This event occurrence deleted"
            } else {
                "Unable to delete this event occurrence"
            },
            Toast.LENGTH_SHORT
        ).show()

        if (success) {
            // Immediately refresh after occurrence deletion
            loadEvents()
        }
    }

    // ------------------------------------------------
    // DELETE COMPLETE RECURRING SERIES
    // ------------------------------------------------

    private fun confirmDeleteEventSeries(event: EventEntity) {

        AlertDialog.Builder(this)
            .setTitle("Delete Entire Series?")
            .setMessage(
                "Delete \"${event.title}\" and all its occurrences? This cannot be undone."
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete All") { _, _ ->

                eventViewModel.deleteOccurrencesByEvent(event.id) { occurrencesDeleted ->

                    if (occurrencesDeleted) {

                        eventViewModel.deleteEvent(event.id) { eventDeleted ->

                            if (eventDeleted) {

                                EventReminderScheduler.cancel(
                                    this@AllEventsActivity,
                                    event.id
                                )

                                Toast.makeText(
                                    this@AllEventsActivity,
                                    "Event series deleted successfully",
                                    Toast.LENGTH_SHORT
                                ).show()

                                // Immediately refresh after series deletion
                                loadEvents()

                            } else {

                                Toast.makeText(
                                    this@AllEventsActivity,
                                    "Unable to delete event series",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }

                    } else {

                        Toast.makeText(
                            this@AllEventsActivity,
                            "Unable to delete event occurrences",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
            .show()
    }

    // ------------------------------------------------
    // MENU OPTION
    // ------------------------------------------------

    private fun createMenuOption(label: String): TextView {

        return TextView(this).apply {

            text = label
            textSize = 14f

            setTextColor(
                getColor(R.color.text_primary)
            )

            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )

            isClickable = true
            isFocusable = true
        }
    }

    // ------------------------------------------------
    // COMMON TEXT
    // ------------------------------------------------

    private fun createText(
        value: String,
        size: Int,
        color: Int,
        bold: Boolean = false
    ): TextView {

        return TextView(this).apply {

            text = value
            textSize = size.toFloat()
            setTextColor(color)

            if (bold) {
                setTypeface(
                    typeface,
                    android.graphics.Typeface.BOLD
                )
            }
        }
    }

    // ------------------------------------------------
    // DP CONVERSION
    // ------------------------------------------------

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    // ------------------------------------------------
    // ACTIVITY DESTROY
    // ------------------------------------------------

    override fun onDestroy() {
        super.onDestroy()
        eventsJob?.cancel()
    }
}
