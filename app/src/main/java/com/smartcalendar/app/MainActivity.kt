package com.smartcalendar.app

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.facebook.shimmer.ShimmerFrameLayout
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.smartcalendar.app.data.local.database.DatabaseProvider
import com.smartcalendar.app.data.repository.EventRepository
import com.smartcalendar.app.notification.EventNotificationHelper
import com.smartcalendar.app.notification.EventReminderScheduler
import com.smartcalendar.app.ui.viewmodel.EventViewModel
import com.smartcalendar.app.ui.viewmodel.EventViewModelFactory
import com.smartcalendar.app.utils.AdManager
import com.smartcalendar.app.utils.RecurringEventHelper
import com.smartcalendar.app.utils.SettingsPreferences
import com.smartcalendar.app.utils.ThemeColorManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.smartcalendar.app.ads.CalendarTabInterstitialAdManager

class MainActivity : BaseActivity() {

    private lateinit var displayedMonth: YearMonth
    private lateinit var selectedDate: LocalDate
    private lateinit var eventViewModel: EventViewModel

    private var isCheckingSelectedDate = false
    private var calendarInitialized = false
    private var appliedThemeColor: String? = null

    private val eventIndicators =
        mutableMapOf<LocalDate, MutableSet<String>>()

    private var eventIndicatorJob: Job? = null

    // HOME BANNER AD

    private var homeBannerAdView: AdView? = null
    private var isWaitingForAdMob = false
    private var isHomeBannerRequestStarted = false
    private var calendarTabClickCount = 0

    // NOTIFICATION PERMISSION LAUNCHER

    private val notificationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted ->

            if (isGranted) {
                Toast.makeText(
                    this,
                    "Notification permission granted",
                    Toast.LENGTH_SHORT
                ).show()

                requestExactAlarmPermissionIfNeeded()
            } else {
                Toast.makeText(
                    this,
                    "Notification permission denied. Enable it from Settings to receive reminders.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    private val greetingHandler = Handler(Looper.getMainLooper())

    private val greetingRunnable = object : Runnable {
        override fun run() {
            updateGreeting()
            greetingHandler.postDelayed(this, 60_000L)
        }
    }

    private val dateFormatter = DateTimeFormatter.ofPattern(
        "EEEE, MMMM d",
        Locale.getDefault()
    )

    // ON CREATE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        appliedThemeColor = ThemeColorManager.getSelectedColor(this)

        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        EventNotificationHelper.createNotificationChannel(this)

        ViewCompat.setOnApplyWindowInsetsListener(
            findViewById(R.id.main)
        ) { view, insets ->

            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )

            insets
        }

        setupHomeBannerAd()
        setupCalendarTabInterstitialAd()
        setupEventViewModel()
        requestNotificationPermissionIfNeeded()
        setupMonthCalendar()
        setupAddEventButton()
        setupAddNotesButton()
        setupBottomNavigation()
        updateGreeting()
    }


    private fun setupCalendarTabInterstitialAd() {

        val app = application as SmartCalendarApp
        val appContext = applicationContext

        val preloadAd = {
            if (
                app.isAdMobInitialized &&
                app.isRemoteConfigInitialized &&
                AdManager.isCalendarTabInterstitialEnabled()
            ) {
                CalendarTabInterstitialAdManager.load(appContext)
            }
        }

        // Wait for AdMob initialization
        app.addOnAdMobInitializedListener {
            preloadAd()
        }

        // Wait for Remote Config initialization
        app.addOnRemoteConfigInitializedListener {
            preloadAd()
        }

        // Handle case where both are already initialized
        preloadAd()
    }

    // THEME COLOR HELPER

    private fun getThemePrimaryColor(): Int {
        return MaterialColors.getColor(
            this,
            androidx.appcompat.R.attr.colorPrimary,
            ContextCompat.getColor(this, R.color.primary)
        )
    }

    // HOME BANNER AD SETUP

    private fun setupHomeBannerAd() {

        // Remote Config OFF hoy to ad setup j nahi thay.
        if (!AdManager.isHomeBannerEnabled()) {
            hideHomeBannerAd()
            return
        }

        val app = application as SmartCalendarApp

        if (app.isAdMobInitialized) {
            createAndLoadHomeBanner()
        } else {
            isWaitingForAdMob = true

            app.onAdMobInitialized = {
                isWaitingForAdMob = false

                if (!isFinishing && !isDestroyed &&
                    AdManager.isHomeBannerEnabled()
                ) {
                    createAndLoadHomeBanner()
                } else {
                    hideHomeBannerAd()
                }
            }
        }
    }

    // HIDE HOME BANNER

    private fun hideHomeBannerAd() {

        val container = findViewById<FrameLayout>(
            R.id.homeBannerAdContainer
        )

        val shimmer = findViewById<ShimmerFrameLayout>(
            R.id.homeBannerShimmer
        )

        shimmer.stopShimmer()
        shimmer.visibility = View.GONE
        container.visibility = View.GONE

        homeBannerAdView?.destroy()
        homeBannerAdView = null

        isHomeBannerRequestStarted = false
    }

    // CREATE AND LOAD HOME BANNER

    private fun createAndLoadHomeBanner() {

        if (isFinishing || isDestroyed) return

        // Ad load karta pehla Remote Config fari check karo.
        if (!AdManager.isHomeBannerEnabled()) {
            hideHomeBannerAd()
            return
        }

        if (isHomeBannerRequestStarted) return

        isHomeBannerRequestStarted = true

        val container = findViewById<FrameLayout>(
            R.id.homeBannerAdContainer
        )

        val shimmer = findViewById<ShimmerFrameLayout>(
            R.id.homeBannerShimmer
        )

        container.visibility = View.VISIBLE

        container.post {

            if (isFinishing || isDestroyed) {
                return@post
            }

            // Layout wait darmiyan flag OFF thay to ad load nahi thay.
            if (!AdManager.isHomeBannerEnabled()) {
                hideHomeBannerAd()
                return@post
            }

            val containerWidth = container.width

            if (containerWidth <= 0) {
                container.visibility = View.GONE
                isHomeBannerRequestStarted = false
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

            container.layoutParams =
                container.layoutParams.apply {
                    height = adHeightPx
                }

            shimmer.layoutParams =
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    adHeightPx
                )

            shimmer.visibility = View.VISIBLE
            shimmer.startShimmer()

            val adView = AdView(this)
            homeBannerAdView = adView

            adView.adUnitId = getString(
                R.string.admob_home_banner_id
            )

            adView.setAdSize(adSize)

            val adLayoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                adHeightPx,
                Gravity.CENTER
            )

            container.addView(
                adView,
                0,
                adLayoutParams
            )

            adView.adListener = object : AdListener() {

                override fun onAdLoaded() {

                    if (isFinishing || isDestroyed) return

                    // Ad load callback ma pan flag check.
                    if (!AdManager.isHomeBannerEnabled()) {
                        hideHomeBannerAd()
                        return
                    }

                    shimmer.stopShimmer()
                    shimmer.visibility = View.GONE
                    container.visibility = View.VISIBLE
                }

                override fun onAdFailedToLoad(error: LoadAdError) {

                    android.util.Log.e(
                        "HomeBannerAd",
                        "Banner failed: ${error.message}"
                    )

                    shimmer.stopShimmer()
                    shimmer.visibility = View.GONE
                    container.visibility = View.GONE

                    homeBannerAdView?.destroy()
                    homeBannerAdView = null
                    isHomeBannerRequestStarted = false
                }
            }

            adView.loadAd(
                AdRequest.Builder().build()
            )
        }
    }

    // CALENDAR BACKGROUND

    private fun updateCalendarBackground(month: Int) {

        val imgCalendarBackground =
            findViewById<ImageView>(R.id.imgCalendarBackground)

        val backgroundRes = when (month) {
            1, 7 -> R.drawable.calendar_bg_lavender
            2, 8 -> R.drawable.calendar_bg_pink
            3, 9 -> R.drawable.calendar_bg_sky
            4, 10 -> R.drawable.calendar_bg_mint
            5, 11 -> R.drawable.calendar_bg_peach
            6, 12 -> R.drawable.calendar_bg_dreamy
            else -> R.drawable.calendar_bg_lavender
        }

        imgCalendarBackground.setImageResource(backgroundRes)
    }

    // NOTIFICATION PERMISSION

    private fun requestNotificationPermissionIfNeeded() {

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            requestExactAlarmPermissionIfNeeded()
            return
        }

        if (
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            requestExactAlarmPermissionIfNeeded()
            return
        }

        val preferences = getSharedPreferences(
            "notification_preferences",
            MODE_PRIVATE
        )

        val alreadyRequested = preferences.getBoolean(
            "permission_requested",
            false
        )

        if (!alreadyRequested) {
            preferences.edit()
                .putBoolean("permission_requested", true)
                .apply()

            notificationPermissionLauncher.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
        }
    }

    // BOTTOM NAVIGATION

    private fun setupBottomNavigation() {

        findViewById<LinearLayout>(R.id.navHome)
            .setOnClickListener {
                // Already on Home screen
            }

        findViewById<LinearLayout>(R.id.navCalendar)
            .setOnClickListener {

                calendarTabClickCount++

                if (calendarTabClickCount >= 3) {

                    // Reset counter after every third click
                    calendarTabClickCount = 0

                    val app = application as SmartCalendarApp

                    // Check independent Remote Config setting
                    if (
                        app.isAdMobInitialized &&
                        app.isRemoteConfigInitialized &&
                        AdManager.isCalendarTabInterstitialEnabled()
                    ) {

                        CalendarTabInterstitialAdManager.show(this) {

                            // Open Calendar after ad is dismissed or fails
                            if (!isFinishing && !isDestroyed) {

                                startActivity(
                                    Intent(
                                        this,
                                        CalendarActivity::class.java
                                    )
                                )

                                // Preload next Calendar interstitial
                                if (
                                    app.isAdMobInitialized &&
                                    app.isRemoteConfigInitialized &&
                                    AdManager.isCalendarTabInterstitialEnabled()
                                ) {
                                    CalendarTabInterstitialAdManager.load(
                                        applicationContext
                                    )
                                }
                            }
                        }

                    } else {

                        // Ad disabled or initialization incomplete
                        startActivity(
                            Intent(
                                this,
                                CalendarActivity::class.java
                            )
                        )
                    }

                } else {

                    // First and second clicks open Calendar directly
                    startActivity(
                        Intent(
                            this,
                            CalendarActivity::class.java
                        )
                    )
                }
            }

        findViewById<LinearLayout>(R.id.navSpecial)
            .setOnClickListener {
                startActivity(
                    Intent(this, SpecialEventsActivity::class.java)
                )
            }

        findViewById<LinearLayout>(R.id.navSettings)
            .setOnClickListener {
                startActivity(
                    Intent(this, SettingsActivity::class.java)
                )
            }
    }

    // EXACT ALARM PERMISSION

    private fun requestExactAlarmPermissionIfNeeded() {

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return

        val alarmManager =
            getSystemService(ALARM_SERVICE) as AlarmManager

        if (alarmManager.canScheduleExactAlarms()) return

        val preferences = getSharedPreferences(
            "notification_preferences",
            MODE_PRIVATE
        )

        val alreadyRequested = preferences.getBoolean(
            "exact_alarm_permission_requested",
            false
        )

        if (alreadyRequested) return

        AlertDialog.Builder(this)
            .setTitle("Allow Exact Alarms")
            .setMessage(
                "Smart Calendar needs permission to deliver your event reminders at the selected time."
            )
            .setNegativeButton("Not Now") { _, _ ->

                preferences.edit()
                    .putBoolean(
                        "exact_alarm_permission_requested",
                        true
                    )
                    .apply()
            }
            .setPositiveButton("Allow") { _, _ ->

                preferences.edit()
                    .putBoolean(
                        "exact_alarm_permission_requested",
                        true
                    )
                    .apply()

                try {
                    val intent = Intent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:$packageName")
                    )

                    startActivity(intent)

                } catch (e: Exception) {
                    Toast.makeText(
                        this,
                        "Unable to open alarm permission settings",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .setOnCancelListener {
                preferences.edit()
                    .putBoolean(
                        "exact_alarm_permission_requested",
                        true
                    )
                    .apply()
            }
            .show()
    }

    // RESCHEDULE ALL EVENT REMINDERS

    private fun rescheduleAllEventReminders() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {

            val alarmManager =
                getSystemService(ALARM_SERVICE) as AlarmManager

            if (!alarmManager.canScheduleExactAlarms()) return
        }

        if (!::eventViewModel.isInitialized) return

        lifecycleScope.launch {
            try {
                val events = eventViewModel.getAllEvents().first()

                events.forEach { event ->
                    EventReminderScheduler.schedule(
                        this@MainActivity,
                        event
                    )
                }

            } catch (e: Exception) {
                Toast.makeText(
                    this@MainActivity,
                    "Unable to restore event reminders",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    // VIEWMODEL SETUP

    private fun setupEventViewModel() {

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

    // ACTIVITY LIFECYCLE

    override fun onResume() {
        super.onResume()

        val latestThemeColor =
            ThemeColorManager.getSelectedColor(this)

        if (appliedThemeColor != latestThemeColor) {
            appliedThemeColor = latestThemeColor
            recreate()
            return
        }

        greetingHandler.removeCallbacks(greetingRunnable)
        greetingHandler.post(greetingRunnable)

        rescheduleAllEventReminders()

        if (calendarInitialized) {
            selectedDate = LocalDate.now()
            displayedMonth = YearMonth.from(selectedDate)
            updateMonthCalendar()
        }
    }

    override fun onPause() {
        super.onPause()
        greetingHandler.removeCallbacks(greetingRunnable)
    }

    override fun onDestroy() {

        greetingHandler.removeCallbacks(greetingRunnable)
        eventIndicatorJob?.cancel()

        if (isWaitingForAdMob) {
            val app = application as SmartCalendarApp
            app.onAdMobInitialized = null
            isWaitingForAdMob = false
        }

        homeBannerAdView?.destroy()
        homeBannerAdView = null

        super.onDestroy()
    }

    // DYNAMIC GREETING

    private fun updateGreeting() {

        val currentTime = LocalTime.now()

        val greeting = when (currentTime.hour) {
            in 5..11 -> "Good Morning 🌅"
            in 12..16 -> "Good Afternoon ☀️"
            in 17..20 -> "Good Evening 🌆"
            else -> "Good Night 🌙"
        }

        findViewById<TextView>(R.id.tvGreeting).text = greeting
    }

    // MONTH / WEEK CALENDAR SETUP

    private fun setupMonthCalendar() {

        selectedDate = LocalDate.now()
        displayedMonth = YearMonth.from(selectedDate)

        findViewById<TextView>(
            R.id.btnPreviousMonth
        ).setOnClickListener {
            changeDisplayedPeriod(-1)
        }

        findViewById<TextView>(
            R.id.btnNextMonth
        ).setOnClickListener {
            changeDisplayedPeriod(1)
        }

        calendarInitialized = true
        updateMonthCalendar()
    }

    // CHANGE DISPLAYED MONTH / WEEK

    private fun changeDisplayedPeriod(direction: Int) {

        if (SettingsPreferences.isWeekView(this)) {
            selectedDate = selectedDate.plusWeeks(direction.toLong())
        } else {
            val newMonth = displayedMonth.plusMonths(direction.toLong())

            val newDay = minOf(
                selectedDate.dayOfMonth,
                newMonth.lengthOfMonth()
            )

            selectedDate = newMonth.atDay(newDay)
        }

        displayedMonth = YearMonth.from(selectedDate)
        updateMonthCalendar()
    }

    // GET WEEK START DATE

    private fun getWeekStartDate(date: LocalDate): LocalDate {

        val isSundayFirst = SettingsPreferences.isSundayFirst(this)

        val daysToSubtract = if (isSundayFirst) {
            date.dayOfWeek.value % 7
        } else {
            date.dayOfWeek.value - 1
        }

        return date.minusDays(daysToSubtract.toLong())
    }

    // GET CALENDAR FIRST DATE

    private fun getCalendarFirstDate(
        month: YearMonth,
        date: LocalDate,
        isWeekView: Boolean,
        isSundayFirst: Boolean
    ): LocalDate {

        if (isWeekView) return getWeekStartDate(date)

        val firstDay = month.atDay(1)

        val startOffset = if (isSundayFirst) {
            firstDay.dayOfWeek.value % 7
        } else {
            firstDay.dayOfWeek.value - 1
        }

        return firstDay.minusDays(startOffset.toLong())
    }

    // LOAD EVENT INDICATORS

    private fun loadHomeEventIndicators() {

        eventIndicatorJob?.cancel()

        val isWeekView = SettingsPreferences.isWeekView(this)
        val isSundayFirst = SettingsPreferences.isSundayFirst(this)

        val monthSnapshot = displayedMonth
        val selectedDateSnapshot = selectedDate

        val firstDate = getCalendarFirstDate(
            monthSnapshot,
            selectedDateSnapshot,
            isWeekView,
            isSundayFirst
        )

        val totalDays = if (isWeekView) 7 else 42

        eventIndicatorJob = lifecycleScope.launch {
            try {
                val allEvents = eventViewModel.getAllEvents().first()

                val newIndicators =
                    mutableMapOf<LocalDate, MutableSet<String>>()

                for (dayIndex in 0 until totalDays) {

                    val date = firstDate.plusDays(dayIndex.toLong())

                    for (event in allEvents) {

                        val occurrences =
                            RecurringEventHelper.getOccurrences(
                                event = event,
                                startDate = date,
                                endDate = date
                            )

                        if (occurrences.isEmpty()) continue

                        val occurrence =
                            eventViewModel.getOccurrenceForDate(
                                eventId = event.id,
                                date = date.toString()
                            )

                        if (occurrence?.isDeleted == true) continue

                        newIndicators
                            .getOrPut(date) { mutableSetOf() }
                            .add(event.repeatType)
                    }
                }

                if (
                    monthSnapshot != displayedMonth ||
                    selectedDateSnapshot != selectedDate
                ) {
                    return@launch
                }

                eventIndicators.clear()
                eventIndicators.putAll(newIndicators)

                updateMonthCalendar(loadIndicators = false)

            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // EVENT INDICATOR COLORS

    private fun getEventIndicatorColor(repeatType: String): Int {

        return when (repeatType) {
            "DAILY" -> Color.rgb(139, 85, 217)
            "WEEKLY" -> Color.rgb(66, 133, 212)
            "MONTHLY" -> Color.rgb(38, 155, 114)
            "YEARLY" -> Color.rgb(232, 121, 168)
            else -> Color.rgb(245, 161, 93)
        }
    }

    // CREATE EVENT INDICATOR DOTS

    private fun createEventIndicatorView(
        date: LocalDate
    ): LinearLayout {

        val indicatorContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(8)
            )
        }

        val repeatTypes = eventIndicators[date]
            ?.sortedWith(
                compareBy {
                    when (it) {
                        "NONE" -> 0
                        "DAILY" -> 1
                        "WEEKLY" -> 2
                        "MONTHLY" -> 3
                        "YEARLY" -> 4
                        else -> 5
                    }
                }
            )
            ?: emptyList()

        repeatTypes.forEach { repeatType ->

            val dot = View(this).apply {

                layoutParams = LinearLayout.LayoutParams(
                    dp(6),
                    dp(6)
                ).apply {
                    marginStart = dp(2)
                    marginEnd = dp(2)
                }

                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(getEventIndicatorColor(repeatType))
                }
            }

            indicatorContainer.addView(dot)
        }

        return indicatorContainer
    }

    // UPDATE MONTH / WEEK CALENDAR

    private fun updateMonthCalendar(
        loadIndicators: Boolean = true
    ) {

        val isWeekView = SettingsPreferences.isWeekView(this)
        val isSundayFirst = SettingsPreferences.isSundayFirst(this)

        val calendarGrid =
            findViewById<LinearLayout>(R.id.monthCalendarGrid)

        val weekHeader =
            findViewById<LinearLayout>(R.id.homeWeekHeader)

        val tvMonthYear =
            findViewById<TextView>(R.id.tvMonthYear)

        val primaryColor = getThemePrimaryColor()

        val secondaryTextColor =
            ContextCompat.getColor(this, R.color.text_secondary)

        val normalTextColor =
            ContextCompat.getColor(this, R.color.text_primary)

        val sundayColor = Color.parseColor("#E45475")

        calendarGrid.removeAllViews()
        weekHeader.removeAllViews()

        // WEEK DAY HEADER

        val weekDays = if (isSundayFirst) {
            listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT")
        } else {
            listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
        }

        weekDays.forEach { day ->

            val dayText = TextView(this).apply {

                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    1f
                )

                gravity = Gravity.CENTER
                text = day
                textSize = 10f
                typeface = Typeface.DEFAULT_BOLD

                val dayColor = when (day) {
                    "SUN" -> sundayColor
                    "SAT" -> primaryColor
                    else -> secondaryTextColor
                }

                setTextColor(dayColor)
            }

            weekHeader.addView(dayText)
        }

        // CALENDAR TITLE

        val monthFormatter = DateTimeFormatter.ofPattern(
            "MMMM yyyy",
            Locale.getDefault()
        )

        if (isWeekView) {

            val weekStart = getWeekStartDate(selectedDate)
            val weekEnd = weekStart.plusDays(6)

            val weekDateFormatter = DateTimeFormatter.ofPattern(
                "d MMM",
                Locale.getDefault()
            )

            tvMonthYear.text = if (weekStart.year == weekEnd.year) {
                "${weekStart.format(weekDateFormatter)} - ${weekEnd.format(weekDateFormatter)}, ${weekEnd.year}"
            } else {
                "${weekStart.format(weekDateFormatter)}, ${weekStart.year} - ${weekEnd.format(weekDateFormatter)}, ${weekEnd.year}"
            }

        } else {
            tvMonthYear.text = displayedMonth.format(monthFormatter)
        }

        // SELECTED DATE

        findViewById<TextView>(R.id.tvTodayDate).text =
            selectedDate.format(dateFormatter)

        // CALENDAR BACKGROUND IMAGE

        val backgroundMonth = if (isWeekView) {
            selectedDate.monthValue
        } else {
            displayedMonth.monthValue
        }

        updateCalendarBackground(backgroundMonth)

        // CALENDAR DATES

        val today = LocalDate.now()

        val firstDate = getCalendarFirstDate(
            displayedMonth,
            selectedDate,
            isWeekView,
            isSundayFirst
        )

        val totalRows = if (isWeekView) 1 else 6

        for (rowIndex in 0 until totalRows) {

            val weekRow = LinearLayout(this).apply {

                orientation = LinearLayout.HORIZONTAL
                weightSum = 7f

                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(48)
                )
            }

            for (columnIndex in 0 until 7) {

                val cellIndex = rowIndex * 7 + columnIndex
                val date = firstDate.plusDays(cellIndex.toLong())

                val isCurrentMonth =
                    YearMonth.from(date) == displayedMonth

                // DAY CELL

                val dayCell = LinearLayout(this).apply {

                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        1f
                    )

                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                }

                // DATE TEXT

                val dayView = TextView(this).apply {

                    layoutParams = LinearLayout.LayoutParams(
                        dp(28),
                        dp(28)
                    )

                    gravity = Gravity.CENTER
                    textSize = 14f
                    setTextColor(normalTextColor)
                }

                if (isWeekView || isCurrentMonth) {

                    dayView.text = date.dayOfMonth.toString()

                    when {

                        date == selectedDate -> {

                            dayView.background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(primaryColor)
                            }

                            dayView.setTextColor(Color.WHITE)
                            dayView.setTypeface(null, Typeface.BOLD)
                        }

                        date == today -> {

                            dayView.background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(Color.TRANSPARENT)
                                setStroke(dp(2), primaryColor)
                            }

                            dayView.setTextColor(primaryColor)
                            dayView.setTypeface(null, Typeface.BOLD)
                        }

                        date.dayOfWeek == DayOfWeek.SUNDAY -> {
                            dayView.setTextColor(sundayColor)
                        }

                        date.dayOfWeek == DayOfWeek.SATURDAY -> {
                            dayView.setTextColor(primaryColor)
                        }
                    }

                    // EVENT INDICATORS

                    val indicatorView =
                        createEventIndicatorView(date)

                    dayCell.addView(dayView)
                    dayCell.addView(indicatorView)

                    // DATE CLICK

                    dayCell.setOnClickListener {

                        selectedDate = date
                        displayedMonth = YearMonth.from(date)

                        updateMonthCalendar()
                        checkSelectedDateEvents(date)
                    }
                }

                weekRow.addView(dayCell)
            }

            calendarGrid.addView(weekRow)
        }

        // LOAD EVENT INDICATORS

        if (loadIndicators) {
            loadHomeEventIndicators()
        }
    }

    // ADD NOTES

    private fun setupAddNotesButton() {

        findViewById<MaterialButton>(
            R.id.fabAddNotes
        ).setOnClickListener {

            startActivity(
                Intent(this, NotesActivity::class.java)
            )
        }
    }

    // CHECK EVENTS FOR SELECTED DATE

    private fun checkSelectedDateEvents(date: LocalDate) {

        if (isCheckingSelectedDate) return

        isCheckingSelectedDate = true

        lifecycleScope.launch {

            try {

                val allEvents = eventViewModel.getAllEvents().first()
                var hasEvent = false

                for (event in allEvents) {

                    val occurrences =
                        RecurringEventHelper.getOccurrences(
                            event = event,
                            startDate = date,
                            endDate = date
                        )

                    for (occurrenceDate in occurrences) {

                        val occurrence =
                            eventViewModel.getOccurrenceForDate(
                                eventId = event.id,
                                date = occurrenceDate.toString()
                            )

                        if (occurrence?.isDeleted == true) continue

                        hasEvent = true
                        break
                    }

                    if (hasEvent) break
                }

                if (hasEvent) {
                    openAllEventsForSelectedDate(date)
                } else {
                    Toast.makeText(
                        this@MainActivity,
                        "No events found for this date",
                        Toast.LENGTH_SHORT
                    ).show()
                }

            } catch (e: Exception) {

                e.printStackTrace()

                Toast.makeText(
                    this@MainActivity,
                    "Unable to check events. Please try again.",
                    Toast.LENGTH_SHORT
                ).show()

            } finally {
                isCheckingSelectedDate = false
            }
        }
    }

    // OPEN ALL EVENTS FOR SELECTED DATE

    private fun openAllEventsForSelectedDate(date: LocalDate) {

        val intent = Intent().apply {

            setClassName(
                this@MainActivity,
                "$packageName.AllEventsActivity"
            )

            putExtra(
                "selected_date",
                date.toString()
            )
        }

        try {
            startActivity(intent)
        } catch (e: android.content.ActivityNotFoundException) {
            Toast.makeText(
                this,
                "All Events screen could not be opened",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // ADD EVENT

    private fun setupAddEventButton() {

        findViewById<MaterialButton>(
            R.id.fabAddEvent
        ).setOnClickListener {

            val intent = Intent(
                this,
                AddEventActivity::class.java
            )

            intent.putExtra(
                "selected_date",
                selectedDate.toString()
            )

            startActivity(intent)
        }
    }

    // COMMON UI HELPER

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}