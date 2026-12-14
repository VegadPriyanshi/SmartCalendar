
package com.smartcalendar.app

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.smartcalendar.app.data.local.database.DatabaseProvider
import com.smartcalendar.app.data.local.entity.EventEntity
import com.smartcalendar.app.data.local.entity.EventOccurrenceEntity
import com.smartcalendar.app.data.repository.EventRepository
import com.smartcalendar.app.notification.EventReminderScheduler
import com.smartcalendar.app.ui.viewmodel.EventViewModel
import com.smartcalendar.app.ui.viewmodel.EventViewModelFactory
import com.smartcalendar.app.utils.RecurringEventHelper
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import android.util.Log

class AddEventActivity : BaseActivity() {

    private lateinit var selectedDate: LocalDate
    private lateinit var eventViewModel: EventViewModel

    private var startTime: LocalTime? = null
    private var endTime: LocalTime? = null

    private var repeatUntilDate: LocalDate? = null

    private var editingEventId: Int? = null
    private var isEditMode = false

    private var isOccurrenceEdit = false
    private var occurrenceDate: String? = null
    private var existingOccurrence: EventOccurrenceEntity? = null
    private var originalEvent: EventEntity? = null

    private var isSpecialEvent = false
    private var specialEventCategory: String? = null
    private var specialEventName: String? = null

    private val dateFormatter = DateTimeFormatter.ofPattern(
        "EEEE, MMMM d, yyyy",
        Locale.getDefault()
    )

    private val timeFormatter = DateTimeFormatter.ofPattern(
        "hh:mm a",
        Locale.getDefault()
    )

    private val databaseTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_event)

        val database = DatabaseProvider.getDatabase(applicationContext)

        val repository = EventRepository(
            database.eventDao(),
            database.eventOccurrenceDao()
        )

        val factory = EventViewModelFactory(repository)

        eventViewModel = ViewModelProvider(
            this,
            factory
        )[EventViewModel::class.java]

        isSpecialEvent = intent.getBooleanExtra(
            "is_special_event",
            false
        )

        specialEventCategory = intent.getStringExtra(
            "special_event_category"
        )

        specialEventName = intent.getStringExtra(
            "special_event_name"
        )

        val eventId = intent.getIntExtra("event_id", -1)

        if (eventId > 0) {
            editingEventId = eventId
            isEditMode = true
        }

        isOccurrenceEdit =
            intent.getStringExtra("edit_scope") == "OCCURRENCE"

        selectedDate = intent.getStringExtra("selected_date")
            ?.let {
                runCatching { LocalDate.parse(it) }.getOrNull()
            } ?: LocalDate.now()

        if (isOccurrenceEdit) {
            occurrenceDate = selectedDate.toString()
        }

        updateDateText()

        if (isSpecialEvent && !isEditMode) {
            setupSpecialEventMode()
        }

        findViewById<MaterialCardView>(
            R.id.cardRepeatUntil
        ).setOnClickListener {
            if (!isOccurrenceEdit && !isSpecialEvent) {
                showRepeatUntilDatePicker()
            }
        }

        findViewById<Spinner>(
            R.id.spinnerRepeat
        ).setOnItemSelectedListener(
            object : android.widget.AdapterView.OnItemSelectedListener {

                override fun onItemSelected(
                    parent: android.widget.AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    updateRepeatUntilVisibility()
                }

                override fun onNothingSelected(
                    parent: android.widget.AdapterView<*>?
                ) {
                    updateRepeatUntilVisibility()
                }
            }
        )

        updateRepeatUntilVisibility()

        // Back button - same icon style as other screens
        findViewById<View>(R.id.btnBack).setOnClickListener {
            finish()
        }

        findViewById<MaterialCardView>(
            R.id.cardEventDate
        ).setOnClickListener {
            if (isOccurrenceEdit) {
                Toast.makeText(
                    this,
                    "Occurrence date cannot be changed",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                showDatePicker()
            }
        }

        // Normal Event Start Time
        findViewById<MaterialCardView>(
            R.id.cardStartTime
        ).setOnClickListener {
            showStartTimePicker()
        }

        // Normal Event End Time
        findViewById<MaterialCardView>(
            R.id.cardEndTime
        ).setOnClickListener {
            showEndTimePicker()
        }

        // Special Event single time
        findViewById<MaterialCardView>(
            R.id.cardSpecialEventTime
        ).setOnClickListener {
            showSpecialEventTimePicker()
        }

        findViewById<MaterialButton>(
            R.id.btnSaveEvent
        ).setOnClickListener {
            validateEvent()
        }

        if (isEditMode) {
            loadEventForEditing()
        }
    }

    // ------------------------------------------------
    // SPECIAL EVENT MODE
    // ------------------------------------------------

    private fun setupSpecialEventMode() {

        findViewById<TextInputEditText>(
            R.id.etEventTitle
        ).setText(specialEventName.orEmpty())

        // Hide normal Start Time / End Time
        findViewById<View>(
            R.id.layoutTimeContainer
        ).visibility = View.GONE

        // Show Date + single Time in one row
        val dateTimeContainer = findViewById<LinearLayout>(
            R.id.layoutDateTimeContainer
        )

        dateTimeContainer.orientation = LinearLayout.HORIZONTAL

        val dateCard = findViewById<MaterialCardView>(
            R.id.cardEventDate
        )

        dateCard.layoutParams =
            (dateCard.layoutParams as LinearLayout.LayoutParams).apply {
                width = 0
                weight = 1f
                height = resources.getDimensionPixelSize(
                    R.dimen.special_event_date_time_height
                )
                marginEnd = resources.getDimensionPixelSize(
                    R.dimen.special_event_card_spacing
                )
            }

        findViewById<MaterialCardView>(
            R.id.cardSpecialEventTime
        ).visibility = View.VISIBLE

        // Hide Description
        findViewById<View>(
            R.id.layoutDescription
        ).visibility = View.GONE

        findViewById<TextView>(
            R.id.tvDateTimeHeading
        ).text = "Event Date & Time"

        findViewById<TextView>(
            R.id.tvReminderHeading
        ).text = "Reminder"

        // Hide Repeat card
        findViewById<View>(
            R.id.cardRepeat
        ).visibility = View.GONE

        // Make Reminder card full width
        val reminderCard = findViewById<MaterialCardView>(
            R.id.cardReminder
        )

        reminderCard.layoutParams =
            (reminderCard.layoutParams as LinearLayout.LayoutParams).apply {
                width = LinearLayout.LayoutParams.MATCH_PARENT
                weight = 0f
                marginEnd = 0
                marginStart = 0
            }

        findViewById<MaterialCardView>(
            R.id.cardRepeatUntil
        ).visibility = View.GONE

        findViewById<TextView>(
            R.id.tvToolbarTitle
        ).text = "Create Special Event"

        findViewById<MaterialButton>(
            R.id.btnSaveEvent
        ).text = "Save Special Event   →"

        // Default display only. User can select any time.
        // Default Special Event time: 09:00 AM
// User can change this time using the time picker.
        if (startTime == null) {
            startTime = LocalTime.of(9, 0)
        }

        if (endTime == null) {
            endTime = startTime!!.plusMinutes(30)
        }

// Show the actual selected/default time in UI.
        updateSpecialEventTimeText()
    }

    // ------------------------------------------------
    // SPECIAL EVENT TIME PICKER
    // ------------------------------------------------

    private fun showSpecialEventTimePicker() {

        val initialTime = startTime ?: LocalTime.of(9, 0)

        TimePickerDialog(
            this,
            { _, hour, minute ->

                startTime = LocalTime.of(hour, minute)


                endTime = startTime!!.plusMinutes(30)

                updateSpecialEventTimeText()
            },
            initialTime.hour,
            initialTime.minute,
            false
        ).show()
    }

    private fun updateSpecialEventTimeText() {

        findViewById<TextView>(
            R.id.tvSpecialEventTime
        ).text = (startTime ?: LocalTime.of(9, 0))
            .format(timeFormatter)
    }

    // ------------------------------------------------
    // REPEAT UNTIL VISIBILITY
    // ------------------------------------------------

    private fun updateRepeatUntilVisibility() {

        val repeatPosition = findViewById<Spinner>(
            R.id.spinnerRepeat
        ).selectedItemPosition

        val repeatUntilCard = findViewById<MaterialCardView>(
            R.id.cardRepeatUntil
        )

        repeatUntilCard.visibility =
            if (repeatPosition == 0 || isSpecialEvent) {
                View.GONE
            } else {
                View.VISIBLE
            }

        repeatUntilCard.isEnabled = !isOccurrenceEdit
        repeatUntilCard.isClickable = !isOccurrenceEdit

        updateRepeatUntilText()
    }

    private fun updateRepeatUntilText() {

        findViewById<TextView>(
            R.id.tvRepeatUntilDate
        ).text = repeatUntilDate?.format(dateFormatter)
            ?: "No end date"
    }

    // ------------------------------------------------
    // REPEAT UNTIL DATE PICKER
    // ------------------------------------------------

    private fun showRepeatUntilDatePicker() {

        val initialDate = repeatUntilDate ?: selectedDate

        val picker = DatePickerDialog(
            this,
            { _, year, month, day ->

                val chosenDate = LocalDate.of(
                    year,
                    month + 1,
                    day
                )

                if (chosenDate.isBefore(selectedDate)) {
                    Toast.makeText(
                        this,
                        "Repeat Until date cannot be before event date",
                        Toast.LENGTH_SHORT
                    ).show()

                    return@DatePickerDialog
                }

                repeatUntilDate = chosenDate
                updateRepeatUntilText()
            },
            initialDate.year,
            initialDate.monthValue - 1,
            initialDate.dayOfMonth
        )

        picker.datePicker.minDate = selectedDate
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        picker.show()
    }

    // ------------------------------------------------
    // LOAD EXISTING EVENT
    // ------------------------------------------------

    private fun loadEventForEditing() {

        val eventId = editingEventId ?: return

        eventViewModel.getEventById(eventId) { event ->

            if (event == null) {
                Toast.makeText(
                    this,
                    "Event not found",
                    Toast.LENGTH_SHORT
                ).show()

                finish()
                return@getEventById
            }

            originalEvent = event

            if (isOccurrenceEdit) {

                val date = occurrenceDate ?: return@getEventById

                eventViewModel.getOccurrence(
                    eventId,
                    date
                ) { occurrence ->

                    existingOccurrence = occurrence

                    fillEventFields(
                        event = event,
                        occurrence = occurrence
                    )
                }

            } else {

                selectedDate = LocalDate.parse(event.date)
                updateDateText()

                fillEventFields(
                    event = event,
                    occurrence = null
                )
            }
        }
    }

    // ------------------------------------------------
    // FILL EVENT FIELDS
    // ------------------------------------------------

    private fun fillEventFields(
        event: EventEntity,
        occurrence: EventOccurrenceEntity?
    ) {

        findViewById<TextInputEditText>(
            R.id.etEventTitle
        ).setText(
            occurrence?.title ?: event.title
        )

        selectedDate = if (isOccurrenceEdit) {
            LocalDate.parse(occurrenceDate ?: event.date)
        } else {
            LocalDate.parse(event.date)
        }

        updateDateText()

        startTime = LocalTime.parse(
            occurrence?.startTime ?: event.startTime
        )

        endTime = LocalTime.parse(
            occurrence?.endTime ?: event.endTime
        )

        findViewById<TextView>(
            R.id.tvStartTime
        ).text = startTime!!.format(timeFormatter)

        findViewById<TextView>(
            R.id.tvEndTime
        ).text = endTime!!.format(timeFormatter)

        findViewById<TextView>(
            R.id.tvSpecialEventTime
        ).text = startTime!!.format(timeFormatter)

        findViewById<TextInputEditText>(
            R.id.etEventDescription
        ).setText(
            occurrence?.description ?: event.description
        )

        val reminderMinutes =
            occurrence?.reminderMinutes ?: event.reminderMinutes

        findViewById<Spinner>(
            R.id.spinnerReminder
        ).setSelection(
            getReminderPosition(reminderMinutes)
        )

        repeatUntilDate = event.repeatUntil?.let {
            runCatching {
                LocalDate.parse(it)
            }.getOrNull()
        }

        findViewById<Spinner>(
            R.id.spinnerRepeat
        ).setSelection(
            getRepeatPosition(event.repeatType)
        )

        updateRepeatUntilVisibility()
        updateRepeatUntilText()

        if (isOccurrenceEdit) {
            findViewById<Spinner>(
                R.id.spinnerRepeat
            ).isEnabled = false
        }

        findViewById<MaterialButton>(
            R.id.btnSaveEvent
        ).text = if (isOccurrenceEdit) {
            "Update This Event"
        } else {
            "Update Event"
        }
    }

    private fun getReminderPosition(minutes: Int): Int {
        return when (minutes) {
            -1 -> 0
            0 -> 1
            5 -> 2
            10 -> 3
            15 -> 4
            30 -> 5
            60 -> 6
            1440 -> 7
            else -> 0
        }
    }

    private fun getRepeatPosition(repeatType: String): Int {
        return when (repeatType) {
            "DAILY" -> 1
            "WEEKLY" -> 2
            "MONTHLY" -> 3
            "YEARLY" -> 4
            else -> 0
        }
    }

    // ------------------------------------------------
    // EVENT DATE PICKER
    // ------------------------------------------------

    private fun showDatePicker() {

        val picker = DatePickerDialog(
            this,
            { _, year, month, day ->

                selectedDate = LocalDate.of(
                    year,
                    month + 1,
                    day
                )

                updateDateText()
            },
            selectedDate.year,
            selectedDate.monthValue - 1,
            selectedDate.dayOfMonth
        )

        picker.show()
    }

    private fun updateDateText() {

        findViewById<TextView>(
            R.id.tvEventDate
        ).text = selectedDate.format(dateFormatter)
    }

    // ------------------------------------------------
    // NORMAL EVENT START TIME PICKER
    // ------------------------------------------------

    private fun showStartTimePicker() {

        val initialTime = startTime ?: LocalTime.of(9, 0)

        TimePickerDialog(
            this,
            { _, hour, minute ->

                val newTime = LocalTime.of(hour, minute)

                if (endTime != null && !newTime.isBefore(endTime)) {
                    endTime = null

                    findViewById<TextView>(
                        R.id.tvEndTime
                    ).text = "End time"
                }

                startTime = newTime

                findViewById<TextView>(
                    R.id.tvStartTime
                ).text = newTime.format(timeFormatter)
            },
            initialTime.hour,
            initialTime.minute,
            false
        ).show()
    }

    // ------------------------------------------------
    // NORMAL EVENT END TIME PICKER
    // ------------------------------------------------

    private fun showEndTimePicker() {

        val initialTime = endTime
            ?: startTime?.plusHours(1)
            ?: LocalTime.of(10, 0)

        TimePickerDialog(
            this,
            { _, hour, minute ->

                val newTime = LocalTime.of(hour, minute)

                val selectedStartTime = startTime

                if (
                    selectedStartTime != null &&
                    !newTime.isAfter(selectedStartTime)
                ) {
                    Toast.makeText(
                        this,
                        "End time must be after start time",
                        Toast.LENGTH_SHORT
                    ).show()

                    return@TimePickerDialog
                }

                endTime = newTime

                findViewById<TextView>(
                    R.id.tvEndTime
                ).text = newTime.format(timeFormatter)
            },
            initialTime.hour,
            initialTime.minute,
            false
        ).show()
    }

    // ------------------------------------------------
    // VALIDATE EVENT
    // ------------------------------------------------

    private fun validateEvent() {

        val titleInput = findViewById<TextInputEditText>(
            R.id.etEventTitle
        )

        val titleLayout = findViewById<TextInputLayout>(
            R.id.tilEventTitle
        )

        val title = titleInput.text
            ?.toString()
            ?.trim()
            .orEmpty()

        if (title.isEmpty()) {
            titleLayout.error = "Please enter event title"
            titleInput.requestFocus()
            return
        } else {
            titleLayout.error = null
        }

        // Special Event: user-selected single time
        if (isSpecialEvent && !isEditMode) {

            val selectedSpecialTime = startTime

            if (selectedSpecialTime == null) {
                Toast.makeText(
                    this,
                    "Please select event time",
                    Toast.LENGTH_SHORT
                ).show()
                return
            }

            startTime = selectedSpecialTime
            endTime = selectedSpecialTime.plusMinutes(30)

            saveEvent(
                title = title,
                selectedStartTime = selectedSpecialTime,
                selectedEndTime = endTime!!
            )

            return
        }

        val selectedStartTime = startTime

        if (selectedStartTime == null) {
            Toast.makeText(
                this,
                "Please select start time",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val selectedEndTime = endTime

        if (selectedEndTime == null) {
            Toast.makeText(
                this,
                "Please select end time",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (!selectedEndTime.isAfter(selectedStartTime)) {
            Toast.makeText(
                this,
                "End time must be after start time",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val repeatPosition = findViewById<Spinner>(
            R.id.spinnerRepeat
        ).selectedItemPosition

        if (
            !isOccurrenceEdit &&
            repeatPosition != 0 &&
            repeatUntilDate != null &&
            repeatUntilDate!!.isBefore(selectedDate)
        ) {
            Toast.makeText(
                this,
                "Repeat Until date cannot be before event date",
                Toast.LENGTH_SHORT
            ).show()

            return
        }

        checkConflictAndSave(
            title = title,
            selectedStartTime = selectedStartTime,
            selectedEndTime = selectedEndTime
        )
    }

    // ------------------------------------------------
    // CHECK EVENT TIME CONFLICT
    // ------------------------------------------------

    private fun checkConflictAndSave(
        title: String,
        selectedStartTime: LocalTime,
        selectedEndTime: LocalTime
    ) {
        lifecycleScope.launch {
            try {
                val events = eventViewModel.getAllEvents().first()

                var conflictingEvent: EventEntity? = null
                var conflictingStartTime: LocalTime? = null
                var conflictingEndTime: LocalTime? = null
                var conflictingTitle: String? = null

                for (event in events) {

                    if (event.id == editingEventId) {
                        continue
                    }

                    val occurrences = RecurringEventHelper.getOccurrences(
                        event = event,
                        startDate = selectedDate,
                        endDate = selectedDate
                    )

                    if (occurrences.isEmpty()) {
                        continue
                    }

                    val occurrence = eventViewModel.getOccurrenceForDate(
                        eventId = event.id,
                        date = selectedDate.toString()
                    )

                    if (occurrence?.isDeleted == true) {
                        continue
                    }

                    val existingStart = LocalTime.parse(
                        occurrence?.startTime ?: event.startTime
                    )

                    val existingEnd = LocalTime.parse(
                        occurrence?.endTime ?: event.endTime
                    )

                    val hasConflict =
                        selectedStartTime.isBefore(existingEnd) &&
                                selectedEndTime.isAfter(existingStart)

                    if (hasConflict) {
                        conflictingEvent = event
                        conflictingStartTime = existingStart
                        conflictingEndTime = existingEnd
                        conflictingTitle = occurrence?.title ?: event.title
                        break
                    }
                }

                if (conflictingEvent != null) {

                    AlertDialog.Builder(this@AddEventActivity)
                        .setTitle("Event Time Conflict")
                        .setMessage(
                            "This event overlaps with \"$conflictingTitle\" " +
                                    "(${conflictingStartTime!!.format(timeFormatter)} - " +
                                    "${conflictingEndTime!!.format(timeFormatter)}).\n\n" +
                                    "Do you still want to save this event?"
                        )
                        .setNegativeButton("Go Back", null)
                        .setPositiveButton("Save Anyway") { _, _ ->
                            saveEvent(
                                title,
                                selectedStartTime,
                                selectedEndTime
                            )
                        }
                        .show()

                } else {

                    saveEvent(
                        title,
                        selectedStartTime,
                        selectedEndTime
                    )
                }

            } catch (e: Exception) {

                Log.e(
                    "EventConflictCheck",
                    "Conflict checking failed",
                    e
                )

                Toast.makeText(
                    this@AddEventActivity,
                    "Unable to check event conflicts",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    // ------------------------------------------------
    // SAVE / UPDATE EVENT
    // ------------------------------------------------

    private fun saveEvent(
        title: String,
        selectedStartTime: LocalTime,
        selectedEndTime: LocalTime
    ) {

        val description = if (isSpecialEvent && !isEditMode) {
            ""
        } else {
            findViewById<TextInputEditText>(
                R.id.etEventDescription
            ).text?.toString()?.trim().orEmpty()
        }

        val reminderPosition = findViewById<Spinner>(
            R.id.spinnerReminder
        ).selectedItemPosition

        val repeatPosition = findViewById<Spinner>(
            R.id.spinnerRepeat
        ).selectedItemPosition

        val reminderMinutes = when (reminderPosition) {
            1 -> 0
            2 -> 5
            3 -> 10
            4 -> 15
            5 -> 30
            6 -> 60
            7 -> 1440
            else -> -1
        }

        val repeatType = if (isSpecialEvent && !isEditMode) {

            val normalizedName = specialEventName
                ?.trim()
                ?.lowercase(Locale.ROOT)

            if (
                normalizedName == "birthday" ||
                normalizedName == "anniversary"
            ) {
                "YEARLY"
            } else {
                "NONE"
            }

        } else {
            when (repeatPosition) {
                1 -> "DAILY"
                2 -> "WEEKLY"
                3 -> "MONTHLY"
                4 -> "YEARLY"
                else -> "NONE"
            }
        }

        if (isOccurrenceEdit) {

            saveOccurrenceOnly(
                title = title,
                selectedStartTime = selectedStartTime,
                selectedEndTime = selectedEndTime,
                description = description,
                reminderMinutes = reminderMinutes
            )

            return
        }

        val existingEvent = originalEvent

        val savedRepeatUntil = if (
            repeatType == "NONE" ||
            (isSpecialEvent && !isEditMode)
        ) {
            null
        } else {
            repeatUntilDate?.toString()
        }


        val event = EventEntity(
            id = editingEventId ?: 0,
            title = title,
            date = selectedDate.toString(),
            startTime = selectedStartTime.format(databaseTimeFormatter),
            endTime = selectedEndTime.format(databaseTimeFormatter),
            description = description,
            reminderMinutes = reminderMinutes,
            repeatType = repeatType,
            repeatUntil = savedRepeatUntil,
            createdAt = existingEvent?.createdAt
                ?: System.currentTimeMillis(),

            // Preserve Special Event status when editing
            isSpecialEvent = isSpecialEvent ||
                    (existingEvent?.isSpecialEvent == true),


            specialEventCategory = if (isSpecialEvent && !isEditMode) {
                specialEventName
            } else {
                existingEvent?.specialEventCategory
            }
        )

        if (isEditMode) {

            eventViewModel.updateEvent(event) { isSuccess ->

                if (isSuccess) {

                    EventReminderScheduler.schedule(
                        this,
                        event
                    )

                    Toast.makeText(
                        this,
                        "Event updated successfully!",
                        Toast.LENGTH_SHORT
                    ).show()

                    finish()

                } else {

                    Toast.makeText(
                        this,
                        "Unable to update event",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

        } else {

            eventViewModel.insertEvent(event) { eventId ->

                if (eventId > 0) {

                    val savedEvent = event.copy(
                        id = eventId.toInt()
                    )

                    EventReminderScheduler.schedule(
                        this,
                        savedEvent
                    )

                    Toast.makeText(
                        this,
                        if (isSpecialEvent) {
                            "Special Event saved successfully!"
                        } else {
                            "Event saved successfully!"
                        },
                        Toast.LENGTH_SHORT
                    ).show()

                    finish()

                } else {

                    Toast.makeText(
                        this,
                        "Unable to save event",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    // ------------------------------------------------
    // SAVE ONLY ONE OCCURRENCE
    // ------------------------------------------------

    private fun saveOccurrenceOnly(
        title: String,
        selectedStartTime: LocalTime,
        selectedEndTime: LocalTime,
        description: String,
        reminderMinutes: Int
    ) {

        val eventId = editingEventId ?: return
        val date = occurrenceDate ?: return

        val occurrence = EventOccurrenceEntity(
            id = existingOccurrence?.id ?: 0,
            eventId = eventId,
            occurrenceDate = date,
            isDeleted = false,
            title = title,
            startTime = selectedStartTime.format(databaseTimeFormatter),
            endTime = selectedEndTime.format(databaseTimeFormatter),
            description = description,
            reminderMinutes = reminderMinutes
        )

        val saveOperation: ((Boolean) -> Unit) = { success ->

            if (success) {

                originalEvent?.let { event ->
                    EventReminderScheduler.schedule(
                        this@AddEventActivity,
                        event
                    )
                }

                Toast.makeText(
                    this,
                    "This event updated successfully!",
                    Toast.LENGTH_SHORT
                ).show()

                finish()

            } else {

                Toast.makeText(
                    this,
                    "Unable to update this event",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        if (existingOccurrence == null) {

            eventViewModel.insertOccurrence(occurrence) { occurrenceId ->
                saveOperation(occurrenceId > 0)
            }

        } else {

            eventViewModel.updateOccurrence(occurrence) { success ->
                saveOperation(success)
            }
        }
    }
}
