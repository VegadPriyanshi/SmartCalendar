
package com.smartcalendar.app

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import android.widget.ImageView
import android.widget.FrameLayout
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.card.MaterialCardView
import com.smartcalendar.app.data.local.database.DatabaseProvider
import com.smartcalendar.app.data.local.entity.EventEntity
import com.smartcalendar.app.data.local.entity.EventOccurrenceEntity
import com.smartcalendar.app.data.repository.EventRepository
import com.smartcalendar.app.notification.EventReminderScheduler
import com.smartcalendar.app.ui.viewmodel.EventViewModel
import com.smartcalendar.app.ui.viewmodel.EventViewModelFactory
import com.smartcalendar.app.utils.RecurringEventHelper
import com.smartcalendar.app.utils.SettingsPreferences
import com.smartcalendar.app.utils.AdManager
import com.facebook.shimmer.ShimmerFrameLayout
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

class CalendarActivity : BaseActivity() {

    private lateinit var currentMonth: YearMonth
    private lateinit var selectedDate: LocalDate

    private val today = LocalDate.now()

    private lateinit var eventViewModel: EventViewModel

    private val timeFormatter = DateTimeFormatter.ofPattern(
        "hh:mm a",
        Locale.getDefault()
    )

    private var eventsJob: Job? = null
    private var calendarUpdateJob: Job? = null

    private var allEvents: List<EventEntity> = emptyList()

    // Calendar Banner Ad
    private var calendarBannerAdView: AdView? = null
    private var isWaitingForAdMob = false
    private var isCalendarBannerRequestStarted = false

    // Date -> Event repeat types
    private val eventIndicators =
        mutableMapOf<LocalDate, MutableSet<String>>()

    private data class CalendarEventDisplay(
        val event: EventEntity,
        val occurrence: EventOccurrenceEntity?
    )

    // ------------------------------------------------
    // THEME COLOR
    // ------------------------------------------------

    private fun getThemePrimaryColor(): Int {

        val typedValue = TypedValue()

        theme.resolveAttribute(
            androidx.appcompat.R.attr.colorPrimary,
            typedValue,
            true
        )

        return if (typedValue.resourceId != 0) {
            ContextCompat.getColor(
                this,
                typedValue.resourceId
            )
        } else {
            typedValue.data
        }
    }

    // ------------------------------------------------
    // ON CREATE
    // ------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_calendar)

        // Handle system navigation bar space
        val rootView = findViewById<View>(android.R.id.content)

        ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, insets ->

            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.setPadding(
                0,
                0,
                0,
                systemBars.bottom
            )

            insets
        }

        selectedDate = today
        currentMonth = YearMonth.from(today)

        setupViewModel()
        setupToolbar()
        setupMonthNavigation()
        setupWeekHeader()

        observeEvents()

        setupCalendarBannerAd()
    }

    // ------------------------------------------------
    // CALENDAR BANNER AD - REMOTE CONFIG
    // ------------------------------------------------

    private fun setupCalendarBannerAd() {

        // Check Remote Config before loading the banner
        if (!AdManager.isCalendarBannerEnabled()) {
            hideCalendarBannerAd()
            return
        }

        val app = application as SmartCalendarApp

        if (app.isAdMobInitialized) {

            createAndLoadCalendarBanner()

        } else {

            isWaitingForAdMob = true

            app.onAdMobInitialized = {

                isWaitingForAdMob = false

                if (
                    !isFinishing &&
                    !isDestroyed &&
                    AdManager.isCalendarBannerEnabled()
                ) {
                    createAndLoadCalendarBanner()
                } else {
                    hideCalendarBannerAd()
                }
            }
        }
    }

    // ------------------------------------------------
    // HIDE CALENDAR BANNER AD
    // ------------------------------------------------

    private fun hideCalendarBannerAd() {

        val container = findViewById<FrameLayout>(
            R.id.calendarBannerAdContainer
        )

        val shimmer = findViewById<ShimmerFrameLayout>(
            R.id.calendarBannerShimmer
        )

        shimmer.stopShimmer()
        shimmer.visibility = View.GONE

        container.visibility = View.GONE

        calendarBannerAdView?.let { adView ->

            (adView.parent as? FrameLayout)?.removeView(adView)

            adView.destroy()
        }

        calendarBannerAdView = null

        isCalendarBannerRequestStarted = false
    }

    // ------------------------------------------------
    // CREATE AND LOAD BANNER
    // ------------------------------------------------

    private fun createAndLoadCalendarBanner() {

        if (isFinishing || isDestroyed) return

        // Check Remote Config before creating the AdView
        if (!AdManager.isCalendarBannerEnabled()) {
            hideCalendarBannerAd()
            return
        }

        if (isCalendarBannerRequestStarted) return

        isCalendarBannerRequestStarted = true

        val container = findViewById<FrameLayout>(
            R.id.calendarBannerAdContainer
        )

        val shimmer = findViewById<ShimmerFrameLayout>(
            R.id.calendarBannerShimmer
        )

        container.visibility = View.VISIBLE

        container.post {

            if (isFinishing || isDestroyed) return@post

            // Check Remote Config again before loading
            if (!AdManager.isCalendarBannerEnabled()) {
                hideCalendarBannerAd()
                return@post
            }

            val containerWidth = container.width

            if (containerWidth <= 0) {

                container.visibility = View.GONE
                isCalendarBannerRequestStarted = false

                return@post
            }

            val density = resources.displayMetrics.density

            val adWidthDp = (containerWidth / density).toInt()

            val adSize =
                AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(
                    this,
                    adWidthDp
                )

            val adHeightPx = adSize.getHeightInPixels(this)

            container.layoutParams = container.layoutParams.apply {
                height = adHeightPx
            }

            shimmer.layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                adHeightPx
            )

            shimmer.visibility = View.VISIBLE
            shimmer.startShimmer()

            val adView = AdView(this)

            calendarBannerAdView = adView

            adView.adUnitId = getString(
                R.string.admob_calendar_banner_id
            )

            adView.setAdSize(adSize)

            val adLayoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                adHeightPx,
                Gravity.CENTER
            )

            // Add AdView behind shimmer
            container.addView(
                adView,
                0,
                adLayoutParams
            )

            adView.adListener = object : AdListener() {

                override fun onAdLoaded() {

                    if (isFinishing || isDestroyed) return

                    // Do not display an ad if Remote Config is OFF
                    if (!AdManager.isCalendarBannerEnabled()) {
                        hideCalendarBannerAd()
                        return
                    }

                    shimmer.stopShimmer()
                    shimmer.visibility = View.GONE

                    container.visibility = View.VISIBLE
                }

                override fun onAdFailedToLoad(error: LoadAdError) {

                    android.util.Log.e(
                        "CalendarBannerAd",
                        "Banner failed: ${error.message}"
                    )

                    shimmer.stopShimmer()
                    shimmer.visibility = View.GONE

                    container.visibility = View.GONE

                    calendarBannerAdView?.destroy()
                    calendarBannerAdView = null

                    isCalendarBannerRequestStarted = false
                }
            }

            adView.loadAd(
                AdRequest.Builder().build()
            )
        }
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

    // ------------------------------------------------
    // ON RESUME
    // ------------------------------------------------

    override fun onResume() {
        super.onResume()

        // Recheck Remote Config whenever Calendar resumes
        if (!AdManager.isCalendarBannerEnabled()) {

            hideCalendarBannerAd()

        } else {

            if (calendarBannerAdView != null) {

                calendarBannerAdView?.resume()

            } else {

                setupCalendarBannerAd()
            }
        }

        if (::selectedDate.isInitialized) {
            updateCalendar()
        }
    }

    // ------------------------------------------------
    // TOOLBAR
    // ------------------------------------------------

    private fun setupToolbar() {

        findViewById<ImageView>(R.id.btnBack).setOnClickListener {
            finish()
        }

        findViewById<TextView>(R.id.btnToday).setOnClickListener {

            selectedDate = today
            currentMonth = YearMonth.from(today)

            updateCalendar()
        }
    }

    // ------------------------------------------------
    // MONTH / WEEK NAVIGATION
    // ------------------------------------------------

    private fun setupMonthNavigation() {

        findViewById<TextView>(R.id.btnPreviousMonth)
            .setOnClickListener {

                changeCalendarPeriod(-1)
            }

        findViewById<TextView>(R.id.btnNextMonth)
            .setOnClickListener {

                changeCalendarPeriod(1)
            }
    }

    private fun changeCalendarPeriod(direction: Int) {

        if (SettingsPreferences.isWeekView(this)) {

            selectedDate = selectedDate.plusWeeks(
                direction.toLong()
            )

        } else {

            val newMonth = currentMonth.plusMonths(
                direction.toLong()
            )

            val newDay = minOf(
                selectedDate.dayOfMonth,
                newMonth.lengthOfMonth()
            )

            selectedDate = newMonth.atDay(newDay)
        }

        currentMonth = YearMonth.from(selectedDate)

        updateCalendar()
    }

    // ------------------------------------------------
    // DYNAMIC WEEK HEADER
    // ------------------------------------------------

    private fun setupWeekHeader() {

        val container =
            findViewById<LinearLayout>(R.id.weekHeader)

        container.removeAllViews()

        val weekDays = if (
            SettingsPreferences.isSundayFirst(this)
        ) {

            listOf(
                "SUN", "MON", "TUE", "WED",
                "THU", "FRI", "SAT"
            )

        } else {

            listOf(
                "MON", "TUE", "WED", "THU",
                "FRI", "SAT", "SUN"
            )
        }

        weekDays.forEach { day ->

            val dayColor = when (day) {
                "SUN" -> ContextCompat.getColor(this, R.color.error)
                "SAT" -> getThemePrimaryColor()
                else -> ContextCompat.getColor(this, R.color.text_secondary)
            }

            val textView = TextView(this).apply {

                text = day
                textSize = 10f

                setTextColor(dayColor)

                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER

                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    1f
                )
            }

            container.addView(textView)
        }
    }

    // ------------------------------------------------
    // GET WEEK START DATE
    // ------------------------------------------------

    private fun getWeekStartDate(date: LocalDate): LocalDate {

        val daysToSubtract = if (
            SettingsPreferences.isSundayFirst(this)
        ) {

            date.dayOfWeek.value % 7

        } else {

            date.dayOfWeek.value - 1
        }

        return date.minusDays(daysToSubtract.toLong())
    }

    // ------------------------------------------------
    // OBSERVE EVENTS
    // ------------------------------------------------

    private fun observeEvents() {

        val database = DatabaseProvider.getDatabase(
            applicationContext
        )

        eventsJob?.cancel()

        eventsJob = lifecycleScope.launch {

            database.eventDao().getAllEvents().collect { events ->

                allEvents = events

                updateCalendar()
            }
        }
    }

    // ------------------------------------------------
    // UPDATE CALENDAR
    // ------------------------------------------------

    private fun updateCalendar() {

        setupWeekHeader()

        val isWeekView = SettingsPreferences.isWeekView(this)

        val title = if (isWeekView) {

            val weekStart = getWeekStartDate(selectedDate)
            val weekEnd = weekStart.plusDays(6)

            val formatter = DateTimeFormatter.ofPattern(
                "d MMM",
                Locale.getDefault()
            )

            if (weekStart.year == weekEnd.year) {

                "${weekStart.format(formatter)} - ${weekEnd.format(formatter)}, ${weekEnd.year}"

            } else {

                "${weekStart.format(formatter)}, ${weekStart.year} - ${weekEnd.format(formatter)}, ${weekEnd.year}"
            }

        } else {

            currentMonth.format(
                DateTimeFormatter.ofPattern(
                    "MMMM yyyy",
                    Locale.getDefault()
                )
            )
        }

        findViewById<TextView>(R.id.tvMonthYear).text = title

        findViewById<TextView>(R.id.tvSelectedDate).text =
            selectedDate.format(
                DateTimeFormatter.ofPattern(
                    "EEEE, MMMM d",
                    Locale.getDefault()
                )
            )

        calendarUpdateJob?.cancel()

        calendarUpdateJob = lifecycleScope.launch {

            loadEventDates()

            renderCalendarDays()

            loadSelectedDateEvents()
        }
    }

    // ------------------------------------------------
    // LOAD EVENT DATES FOR MONTH / WEEK
    // ------------------------------------------------

    private suspend fun loadEventDates() {

        val database = DatabaseProvider.getDatabase(
            applicationContext
        )

        val occurrenceDao = database.eventOccurrenceDao()

        eventIndicators.clear()

        val isWeekView = SettingsPreferences.isWeekView(this)

        val startDate: LocalDate
        val endDate: LocalDate

        if (isWeekView) {

            startDate = getWeekStartDate(selectedDate)
            endDate = startDate.plusDays(6)

        } else {

            val firstDay = currentMonth.atDay(1)
            val lastDay = currentMonth.atEndOfMonth()

            val startOffset = if (
                SettingsPreferences.isSundayFirst(this)
            ) {

                firstDay.dayOfWeek.value % 7

            } else {

                firstDay.dayOfWeek.value - 1
            }

            startDate = firstDay.minusDays(
                startOffset.toLong()
            )

            val lastDayOffset = if (
                SettingsPreferences.isSundayFirst(this)
            ) {

                lastDay.dayOfWeek.value % 7

            } else {

                lastDay.dayOfWeek.value - 1
            }

            endDate = lastDay.plusDays(
                (6 - lastDayOffset).toLong()
            )
        }

        var date = startDate

        while (!date.isAfter(endDate)) {

            val occurrences =
                occurrenceDao.getOccurrencesByDate(
                    date.toString()
                )

            allEvents.forEach { event ->

                val isValidOccurrence =
                    RecurringEventHelper.getOccurrences(
                        event = event,
                        startDate = date,
                        endDate = date
                    ).isNotEmpty()

                if (!isValidOccurrence) {
                    return@forEach
                }

                val occurrence = occurrences.firstOrNull {
                    it.eventId == event.id
                }

                if (occurrence?.isDeleted == true) {
                    return@forEach
                }

                eventIndicators
                    .getOrPut(date) { mutableSetOf() }
                    .add(event.repeatType)
            }

            date = date.plusDays(1)
        }
    }

    // ------------------------------------------------
    // EVENT TYPE COLOR
    // ------------------------------------------------

    private fun getEventIndicatorColor(
        repeatType: String
    ): Int {

        return when (repeatType) {

            "DAILY" -> Color.rgb(139, 85, 217)

            "WEEKLY" -> Color.rgb(66, 133, 212)

            "MONTHLY" -> Color.rgb(38, 155, 114)

            "YEARLY" -> Color.rgb(232, 121, 168)

            else -> Color.rgb(245, 161, 93)
        }
    }

    // ------------------------------------------------
    // RENDER MONTH / WEEK CALENDAR
    // ------------------------------------------------

    private fun renderCalendarDays() {

        val calendarGrid =
            findViewById<LinearLayout>(R.id.calendarGrid)

        calendarGrid.removeAllViews()

        val isWeekView = SettingsPreferences.isWeekView(this)

        val isSundayFirst =
            SettingsPreferences.isSundayFirst(this)

        val firstDate: LocalDate
        val totalRows: Int

        if (isWeekView) {

            firstDate = getWeekStartDate(selectedDate)

            totalRows = 1

        } else {

            val firstDay = currentMonth.atDay(1)

            val startOffset = if (isSundayFirst) {

                firstDay.dayOfWeek.value % 7

            } else {

                firstDay.dayOfWeek.value - 1
            }

            firstDate = firstDay.minusDays(
                startOffset.toLong()
            )

            val totalDays = currentMonth.lengthOfMonth()

            val totalCells = (
                    (startOffset + totalDays + 6) / 7
                    ) * 7

            totalRows = totalCells / 7
        }

        for (rowIndex in 0 until totalRows) {

            val row = LinearLayout(this).apply {

                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL

                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    48.dp()
                )
            }

            for (columnIndex in 0 until 7) {

                val cellIndex = rowIndex * 7 + columnIndex

                val date = firstDate.plusDays(
                    cellIndex.toLong()
                )

                val isVisible = isWeekView ||
                        YearMonth.from(date) == currentMonth

                val visibleDate = if (isVisible) {
                    date
                } else {
                    null
                }

                row.addView(createDayView(visibleDate))
            }

            calendarGrid.addView(row)
        }
    }

    // ------------------------------------------------
    // CREATE DAY VIEW
    // ------------------------------------------------

    private fun createDayView(
        date: LocalDate?
    ): LinearLayout {

        val cell = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER

            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.MATCH_PARENT,
                1f
            )
        }

        if (date == null) {
            return cell
        }

        val isSelected = date == selectedDate
        val isToday = date == today

        val isSunday = date.dayOfWeek == DayOfWeek.SUNDAY
        val isSaturday = date.dayOfWeek == DayOfWeek.SATURDAY

        val primaryColor = getThemePrimaryColor()

        val dayView = TextView(this).apply {

            text = date.dayOfMonth.toString()

            textSize = 14f
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD

            layoutParams = LinearLayout.LayoutParams(
                40.dp(),
                40.dp()
            )

            when {

                isSelected -> {

                    setTextColor(Color.WHITE)

                    background = createCircle(primaryColor)
                }

                isToday -> {

                    setTextColor(primaryColor)

                    background = createCircle(
                        Color.argb(
                            30,
                            Color.red(primaryColor),
                            Color.green(primaryColor),
                            Color.blue(primaryColor)
                        )
                    )
                }

                else -> {

                    val dayColor = when {

                        isSunday -> ContextCompat.getColor(
                            this@CalendarActivity,
                            R.color.error
                        )

                        isSaturday -> primaryColor

                        else -> ContextCompat.getColor(
                            this@CalendarActivity,
                            R.color.text_primary
                        )
                    }

                    setTextColor(dayColor)
                }
            }
        }

        cell.addView(dayView)

        // --------------------------------------------
        // DIFFERENT EVENT TYPE INDICATORS
        // --------------------------------------------

        val eventTypes = eventIndicators[date].orEmpty()

        if (eventTypes.isNotEmpty()) {

            val indicatorRow = LinearLayout(this).apply {

                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER

                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    6.dp()
                ).apply {

                    topMargin = 1.dp()
                }
            }

            val sortedTypes = listOf(
                "NONE",
                "DAILY",
                "WEEKLY",
                "MONTHLY",
                "YEARLY"
            ).filter {
                it in eventTypes
            }

            sortedTypes.forEach { repeatType ->

                val dot = View(this).apply {

                    layoutParams = LinearLayout.LayoutParams(
                        6.dp(),
                        6.dp()
                    ).apply {

                        marginStart = 2.dp()
                        marginEnd = 2.dp()
                    }

                    background = createCircle(
                        getEventIndicatorColor(repeatType)
                    )
                }

                indicatorRow.addView(dot)
            }

            cell.addView(indicatorRow)
        }

        cell.setOnClickListener {

            selectedDate = date

            currentMonth = YearMonth.from(date)

            updateCalendar()
        }

        return cell
    }

    // ------------------------------------------------
    // LOAD SELECTED DATE EVENTS
    // ------------------------------------------------

    private suspend fun loadSelectedDateEvents() {

        val database = DatabaseProvider.getDatabase(
            applicationContext
        )

        val occurrenceDao = database.eventOccurrenceDao()

        val selectedEvents =
            mutableListOf<CalendarEventDisplay>()

        val dateString = selectedDate.toString()

        val occurrences =
            occurrenceDao.getOccurrencesByDate(dateString)

        allEvents.forEach { event ->

            val isValidOccurrence =
                RecurringEventHelper.getOccurrences(
                    event = event,
                    startDate = selectedDate,
                    endDate = selectedDate
                ).isNotEmpty()

            if (!isValidOccurrence) {
                return@forEach
            }

            val occurrence = occurrences.firstOrNull {
                it.eventId == event.id
            }

            if (occurrence?.isDeleted == true) {
                return@forEach
            }

            selectedEvents.add(
                CalendarEventDisplay(
                    event = event,
                    occurrence = occurrence
                )
            )
        }

        selectedEvents.sortBy {
            it.occurrence?.startTime ?: it.event.startTime
        }

        renderSelectedDateEvents(selectedEvents)
    }

    // ------------------------------------------------
    // RENDER SELECTED DATE EVENTS
    // ------------------------------------------------

    private fun renderSelectedDateEvents(
        events: List<CalendarEventDisplay>
    ) {

        val container =
            findViewById<LinearLayout>(
                R.id.calendarEventsContainer
            )

        val viewAllButton =
            findViewById<TextView>(
                R.id.btnCalendarViewAll
            )

        container.removeAllViews()

        // No Events
        if (events.isEmpty()) {

            viewAllButton.visibility = View.GONE

            val emptyCard = MaterialCardView(this).apply {

                radius = 16.dp().toFloat()
                cardElevation = 1.dp().toFloat()

                setCardBackgroundColor(
                    ContextCompat.getColor(
                        this@CalendarActivity,
                        R.color.surface
                    )
                )

                strokeWidth = 0
            }

            val emptyContent = LinearLayout(this).apply {

                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER

                setPadding(
                    20.dp(),
                    24.dp(),
                    20.dp(),
                    24.dp()
                )
            }

            val title = TextView(this).apply {

                text = "No Events Yet"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD

                setTextColor(
                    ContextCompat.getColor(
                        this@CalendarActivity,
                        R.color.text_primary
                    )
                )
            }

            val message = TextView(this).apply {

                text = "Your schedule is clear for this day."
                textSize = 12f

                setTextColor(
                    ContextCompat.getColor(
                        this@CalendarActivity,
                        R.color.text_secondary
                    )
                )

                gravity = Gravity.CENTER

                setPadding(0, 6.dp(), 0, 0)
            }

            emptyContent.addView(title)
            emptyContent.addView(message)

            emptyCard.addView(emptyContent)

            container.addView(emptyCard)

            return
        }

        // Show only first event
        container.addView(
            createEventCard(events.first())
        )

        // View All only when there are multiple events
        if (events.size > 1) {

            viewAllButton.visibility = View.VISIBLE

            viewAllButton.text =
                "View All (${events.size})"

            viewAllButton.setOnClickListener {

                val intent = Intent(
                    this,
                    AllEventsActivity::class.java
                ).apply {

                    putExtra(
                        "selected_date",
                        selectedDate.toString()
                    )
                }

                startActivity(intent)
            }

        } else {

            viewAllButton.visibility = View.GONE
        }
    }

    // ------------------------------------------------
    // EVENT CARD
    // ------------------------------------------------

    private fun createEventCard(
        display: CalendarEventDisplay
    ): MaterialCardView {

        val event = display.event
        val occurrence = display.occurrence

        val eventTitle = occurrence?.title ?: event.title

        val startTime = occurrence?.startTime ?: event.startTime
        val endTime = occurrence?.endTime ?: event.endTime
        val description = occurrence?.description ?: event.description

        val formattedStart = runCatching {
            LocalTime.parse(startTime).format(timeFormatter)
        }.getOrDefault(startTime)

        val formattedEnd = runCatching {
            LocalTime.parse(endTime).format(timeFormatter)
        }.getOrDefault(endTime)

        val card = MaterialCardView(this).apply {

            radius = 16.dp().toFloat()
            cardElevation = 2.dp().toFloat()

            setCardBackgroundColor(
                ContextCompat.getColor(
                    this@CalendarActivity,
                    R.color.surface
                )
            )

            strokeWidth = 0

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 10.dp()
            }
        }

        val content = LinearLayout(this).apply {

            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL

            setPadding(
                14.dp(),
                14.dp(),
                14.dp(),
                14.dp()
            )
        }

        // Left Accent
        val accent = View(this).apply {

            layoutParams = LinearLayout.LayoutParams(
                4.dp(),
                LinearLayout.LayoutParams.MATCH_PARENT
            )

            background = createRoundedBackground(
                getThemePrimaryColor()
            )
        }

        content.addView(accent)

        // Event Details
        val details = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            ).apply {
                marginStart = 12.dp()
            }
        }

        // Event Title
        val titleView = TextView(this).apply {

            text = eventTitle
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD

            setTextColor(
                ContextCompat.getColor(
                    this@CalendarActivity,
                    R.color.text_primary
                )
            )
        }

        details.addView(titleView)

        // Special Event Tags
        if (event.isSpecialEvent) {

            val tagsRow = LinearLayout(this).apply {

                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL

                setPadding(
                    0,
                    7.dp(),
                    0,
                    0
                )
            }

            // SPECIAL EVENT Tag
            val specialTag = TextView(this).apply {

                text = "SPECIAL EVENT"
                textSize = 10f

                setTextColor(
                    Color.parseColor("#BE185D")
                )

                setPadding(
                    9.dp(),
                    5.dp(),
                    9.dp(),
                    5.dp()
                )

                background = GradientDrawable().apply {

                    setColor(
                        Color.parseColor("#FCE7F3")
                    )

                    cornerRadius = 20.dp().toFloat()
                }
            }

            tagsRow.addView(specialTag)

            // Special Event Category Tag
            val category = event.specialEventCategory
                ?.trim()
                ?.takeIf { it.isNotBlank() }

            if (category != null) {

                val categoryTag = TextView(this).apply {

                    text = category.uppercase(Locale.getDefault())
                    textSize = 10f

                    setTextColor(
                        Color.parseColor("#6D28D9")
                    )

                    setPadding(
                        9.dp(),
                        5.dp(),
                        9.dp(),
                        5.dp()
                    )

                    background = GradientDrawable().apply {

                        setColor(
                            Color.parseColor("#EDE9FE")
                        )

                        cornerRadius = 20.dp().toFloat()
                    }

                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginStart = 6.dp()
                    }
                }

                tagsRow.addView(categoryTag)
            }

            details.addView(tagsRow)
        }

        // Event Time
        val timeView = TextView(this).apply {

            text = "$formattedStart - $formattedEnd"
            textSize = 12f

            setTextColor(
                getThemePrimaryColor()
            )

            setPadding(
                0,
                8.dp(),
                0,
                0
            )
        }

        details.addView(timeView)

        // Event Description
        if (description.isNotBlank()) {

            val descriptionView = TextView(this).apply {

                text = description
                textSize = 12f

                setTextColor(
                    ContextCompat.getColor(
                        this@CalendarActivity,
                        R.color.text_secondary
                    )
                )

                setPadding(
                    0,
                    5.dp(),
                    0,
                    0
                )
            }

            details.addView(descriptionView)
        }

        content.addView(details)

        // Three Dot Menu
        val menuButton = TextView(this).apply {

            layoutParams = LinearLayout.LayoutParams(
                40.dp(),
                40.dp()
            )

            text = "⋮"
            textSize = 26f
            gravity = Gravity.CENTER

            setTextColor(
                ContextCompat.getColor(
                    this@CalendarActivity,
                    R.color.text_secondary
                )
            )

            isClickable = true
            isFocusable = true
        }

        content.addView(menuButton)

        menuButton.setOnClickListener {

            showEventMenu(
                menuButton,
                display
            )
        }

        card.addView(content)

        return card
    }

    // ------------------------------------------------
    // EVENT MENU
    // ------------------------------------------------

    private fun showEventMenu(
        anchor: View,
        display: CalendarEventDisplay
    ) {

        val event = display.event

        val menu = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            background = GradientDrawable().apply {

                setColor(
                    ContextCompat.getColor(
                        this@CalendarActivity,
                        R.color.surface
                    )
                )

                cornerRadius = 12.dp().toFloat()
            }

            elevation = 8.dp().toFloat()
        }

        val editOption = createMenuOption("✎   Edit")
        val deleteOption = createMenuOption("🗑   Delete")

        menu.addView(editOption)
        menu.addView(deleteOption)

        val popupWindow = PopupWindow(
            menu,
            150.dp(),
            LinearLayout.LayoutParams.WRAP_CONTENT,
            true
        )

        popupWindow.elevation = 8.dp().toFloat()
        popupWindow.isOutsideTouchable = true

        editOption.setOnClickListener {

            popupWindow.dismiss()

            if (event.repeatType != "NONE") {

                showRecurringEditScopeDialog(display)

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

                showRecurringDeleteScopeDialog(display)

            } else {

                confirmDeleteEvent(event)
            }
        }

        popupWindow.showAsDropDown(
            anchor,
            0,
            4.dp(),
            Gravity.END
        )
    }

    // ------------------------------------------------
    // MENU OPTION
    // ------------------------------------------------

    private fun createMenuOption(label: String): TextView {

        return TextView(this).apply {

            text = label
            textSize = 14f

            setTextColor(
                ContextCompat.getColor(
                    this@CalendarActivity,
                    R.color.text_primary
                )
            )

            gravity = Gravity.CENTER_VERTICAL

            setPadding(
                14.dp(),
                12.dp(),
                14.dp(),
                12.dp()
            )

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )

            isClickable = true
            isFocusable = true
        }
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

            putExtra(
                "selected_date",
                selectedDate.toString()
            )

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

    private fun showRecurringEditScopeDialog(
        display: CalendarEventDisplay
    ) {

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
                            display.event,
                            occurrenceOnly = true
                        )
                    }

                    // Edit complete recurring series
                    1 -> {

                        openEventEditor(
                            display.event,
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

    private fun showRecurringDeleteScopeDialog(
        display: CalendarEventDisplay
    ) {

        val options = arrayOf(
            "Delete This Event Only",
            "Delete All Events in Series"
        )

        AlertDialog.Builder(this)
            .setTitle("Delete Recurring Event")
            .setItems(options) { _, which ->

                when (which) {

                    // Delete selected occurrence only
                    0 -> confirmDeleteOccurrence(display)

                    // Delete complete recurring series
                    1 -> confirmDeleteEventSeries(display.event)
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
                            this@CalendarActivity,
                            event.id
                        )

                        Toast.makeText(
                            this@CalendarActivity,
                            "Event deleted successfully",
                            Toast.LENGTH_SHORT
                        ).show()

                        updateCalendar()

                    } else {

                        Toast.makeText(
                            this@CalendarActivity,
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

    private fun confirmDeleteOccurrence(
        display: CalendarEventDisplay
    ) {

        val event = display.event

        AlertDialog.Builder(this)
            .setTitle("Delete This Event?")
            .setMessage(
                "Delete only this occurrence of \"${event.title}\"? Other events in the series will remain."
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->

                lifecycleScope.launch {

                    try {

                        val existingOccurrence =
                            eventViewModel.getOccurrenceForDate(
                                eventId = event.id,
                                date = selectedDate.toString()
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
                                    occurrenceDate = selectedDate.toString(),
                                    isDeleted = true
                                )
                            ) { result ->

                                showOccurrenceDeleteResult(result > 0L)
                            }
                        }

                    } catch (e: Exception) {

                        Toast.makeText(
                            this@CalendarActivity,
                            "Unable to delete this event",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
            .show()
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
            updateCalendar()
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
                                    this@CalendarActivity,
                                    event.id
                                )

                                Toast.makeText(
                                    this@CalendarActivity,
                                    "Event series deleted successfully",
                                    Toast.LENGTH_SHORT
                                ).show()

                                updateCalendar()

                            } else {

                                Toast.makeText(
                                    this@CalendarActivity,
                                    "Unable to delete event series",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }

                    } else {

                        Toast.makeText(
                            this@CalendarActivity,
                            "Unable to delete event occurrences",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
            .show()
    }

    // ------------------------------------------------
    // DRAWABLE HELPERS
    // ------------------------------------------------

    private fun createCircle(color: Int): GradientDrawable {

        return GradientDrawable().apply {

            shape = GradientDrawable.OVAL

            setColor(color)
        }
    }

    private fun createRoundedBackground(
        color: Int
    ): GradientDrawable {

        return GradientDrawable().apply {

            setColor(color)

            cornerRadius = 10.dp().toFloat()
        }
    }

    // ------------------------------------------------
    // DP CONVERSION
    // ------------------------------------------------

    private fun Int.dp(): Int {

        return (
                this * resources.displayMetrics.density
                ).toInt()
    }

    // ------------------------------------------------
    // ON PAUSE
    // ------------------------------------------------

    override fun onPause() {

        calendarBannerAdView?.pause()

        super.onPause()
    }

    // ------------------------------------------------
    // ON DESTROY
    // ------------------------------------------------

    override fun onDestroy() {

        eventsJob?.cancel()
        calendarUpdateJob?.cancel()

        if (isWaitingForAdMob) {

            val app = application as SmartCalendarApp

            app.onAdMobInitialized = null

            isWaitingForAdMob = false
        }

        calendarBannerAdView?.destroy()
        calendarBannerAdView = null

        super.onDestroy()
    }
}
