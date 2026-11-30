
package com.smartcalendar.app

import android.net.Uri
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.smartcalendar.app.data.local.database.DatabaseProvider
import com.smartcalendar.app.data.local.entity.EventEntity
import com.smartcalendar.app.data.local.entity.EventOccurrenceEntity
import com.smartcalendar.app.notification.EventReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BackupDataActivity : BaseActivity() {

    private lateinit var tvBackupInfo: TextView

    private var pendingFileContent: String = ""
    private var pendingMimeType: String = ""

    private val backupLauncher =
        registerForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            uri?.let {
                saveFile(it, pendingFileContent, "Backup")
            }
        }

    private val exportLauncher =
        registerForActivityResult(
            ActivityResultContracts.CreateDocument("text/csv")
        ) { uri ->
            uri?.let {
                saveFile(it, pendingFileContent, "Export")
            }
        }

    private val restoreLauncher =
        registerForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            uri?.let {
                restoreBackup(it)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_backup_data)

        tvBackupInfo = findViewById(R.id.tvBackupInfo)

        findViewById<ImageView>(R.id.btnBack).setOnClickListener {
            finish()
        }

        findViewById<MaterialButton>(R.id.btnBackup).setOnClickListener {
            createBackup()
        }

        findViewById<MaterialButton>(R.id.btnRestore).setOnClickListener {
            restoreLauncher.launch(
                arrayOf("application/json", "application/*")
            )
        }

        findViewById<MaterialButton>(R.id.btnExport).setOnClickListener {
            exportEvents()
        }

        updateEventCount()
    }

    private fun updateEventCount() {
        lifecycleScope.launch {
            try {
                val count = withContext(Dispatchers.IO) {
                    DatabaseProvider.getDatabase(this@BackupDataActivity)
                        .eventDao()
                        .getAllEvents()
                        .first()
                        .size
                }

                tvBackupInfo.text = "$count events stored on this device"
            } catch (e: Exception) {
                tvBackupInfo.text = "Your calendar data is stored on this device"
            }
        }
    }

    // ---------------------------------------------------------
    // BACKUP
    // ---------------------------------------------------------

    private fun createBackup() {
        lifecycleScope.launch {
            try {
                tvBackupInfo.text = "Preparing backup..."

                pendingFileContent = withContext(Dispatchers.IO) {
                    buildBackupJson()
                }

                val fileName = "SmartCalendar_Backup_${
                    SimpleDateFormat(
                        "yyyyMMdd_HHmmss",
                        Locale.getDefault()
                    ).format(Date())
                }.json"

                backupLauncher.launch(fileName)

            } catch (e: Exception) {
                showMessage("Backup failed: ${e.message}")
                updateEventCount()
            }
        }
    }

    private suspend fun buildBackupJson(): String {
        val db = DatabaseProvider.getDatabase(this)

        val events = db.eventDao().getAllEvents().first()
        val occurrences = db.eventOccurrenceDao().getAllOccurrences()

        val eventArray = JSONArray()

        events.forEach { event ->
            eventArray.put(
                JSONObject().apply {
                    put("id", event.id)
                    put("title", event.title)
                    put("date", event.date)
                    put("startTime", event.startTime)
                    put("endTime", event.endTime)
                    put("description", event.description)
                    put("reminderMinutes", event.reminderMinutes)
                    put("repeatType", event.repeatType)
                    put("repeatUntil", event.repeatUntil ?: JSONObject.NULL)
                    put("createdAt", event.createdAt)
                }
            )
        }

        val occurrenceArray = JSONArray()

        occurrences.forEach { occurrence ->
            occurrenceArray.put(
                JSONObject().apply {
                    put("id", occurrence.id)
                    put("eventId", occurrence.eventId)
                    put("occurrenceDate", occurrence.occurrenceDate)
                    put("isDeleted", occurrence.isDeleted)
                    put("title", occurrence.title ?: JSONObject.NULL)
                    put("startTime", occurrence.startTime ?: JSONObject.NULL)
                    put("endTime", occurrence.endTime ?: JSONObject.NULL)
                    put("description", occurrence.description ?: JSONObject.NULL)
                    put(
                        "reminderMinutes",
                        occurrence.reminderMinutes ?: JSONObject.NULL
                    )
                }
            )
        }

        return JSONObject().apply {
            put("app", "Smart Calendar")
            put("backupVersion", 1)
            put("createdAt", System.currentTimeMillis())
            put("events", eventArray)
            put("occurrences", occurrenceArray)
        }.toString(2)
    }

    // ---------------------------------------------------------
    // SAVE BACKUP / EXPORT FILE
    // ---------------------------------------------------------

    private fun saveFile(
        uri: Uri,
        content: String,
        type: String
    ) {
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { output ->
                        output.write(content.toByteArray(Charsets.UTF_8))
                    } ?: throw Exception("Unable to open selected file")
                }

                showMessage("$type saved successfully")
                updateEventCount()

            } catch (e: Exception) {
                showMessage("$type failed: ${e.message}")
            }
        }
    }

    // ---------------------------------------------------------
    // RESTORE - MERGE ONLY
    // Existing events are NEVER deleted or overwritten.
    // ---------------------------------------------------------

    private fun restoreBackup(uri: Uri) {
        lifecycleScope.launch {
            try {
                tvBackupInfo.text = "Restoring backup..."

                val result = withContext(Dispatchers.IO) {
                    val jsonText = contentResolver
                        .openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: throw Exception("Unable to read backup file")

                    mergeBackup(jsonText)
                }

                // Schedule reminders for all current events.
                val events = withContext(Dispatchers.IO) {
                    DatabaseProvider.getDatabase(this@BackupDataActivity)
                        .eventDao()
                        .getAllEvents()
                        .first()
                }

                events.forEach { event ->
                    EventReminderScheduler.schedule(this@BackupDataActivity, event)
                }

                showMessage(
                    "Restore completed. ${result.first} new events and " +
                            "${result.second} occurrence changes added."
                )

                updateEventCount()

            } catch (e: Exception) {
                showMessage("Restore failed: ${e.message}")
                updateEventCount()
            }
        }
    }

    private suspend fun mergeBackup(
        jsonText: String
    ): Pair<Int, Int> {

        val root = JSONObject(jsonText)

        if (root.optString("app") != "Smart Calendar") {
            throw Exception("This is not a Smart Calendar backup")
        }

        if (root.optInt("backupVersion", -1) != 1) {
            throw Exception("Unsupported backup file version")
        }

        val eventArray = root.optJSONArray("events")
            ?: throw Exception("Events data not found")

        val occurrenceArray = root.optJSONArray("occurrences")
            ?: JSONArray()

        val db = DatabaseProvider.getDatabase(this)

        val eventDao = db.eventDao()
        val occurrenceDao = db.eventOccurrenceDao()

        val existingEvents = eventDao.getAllEvents().first()

        // Match backup events with existing events using their content.
        val existingBySignature = existingEvents.associateBy {
            eventSignature(it)
        }.toMutableMap()

        // Backup event ID -> actual local event ID.
        val eventIdMap = mutableMapOf<Int, Int>()

        var addedEvents = 0
        var addedOccurrences = 0

        // Insert or match parent events first.
        for (i in 0 until eventArray.length()) {

            val item = eventArray.getJSONObject(i)

            val backupId = item.optInt("id", 0)

            val backupEvent = EventEntity(
                id = 0,
                title = item.getString("title"),
                date = item.getString("date"),
                startTime = item.getString("startTime"),
                endTime = item.getString("endTime"),
                description = item.optString("description", ""),
                reminderMinutes = item.optInt("reminderMinutes", -1),
                repeatType = item.optString("repeatType", "NONE"),
                repeatUntil = item.optNullableString("repeatUntil"),
                createdAt = item.optLong(
                    "createdAt",
                    System.currentTimeMillis()
                )
            )

            val signature = eventSignature(backupEvent)

            val matchingEvent = existingBySignature[signature]

            val actualEventId: Int

            if (matchingEvent != null) {
                // Existing event stays unchanged.
                actualEventId = matchingEvent.id
            } else {
                val insertedId = eventDao.insertEvent(backupEvent)
                actualEventId = insertedId.toInt()
                addedEvents++

                existingBySignature[signature] = backupEvent.copy(
                    id = actualEventId )
            }

            eventIdMap[backupId] = actualEventId
        }

        // Merge occurrence changes without replacing existing ones.
        val occurrenceDatesByEvent = mutableMapOf<Int, MutableSet<String>>()

        for (i in 0 until occurrenceArray.length()) {

            val item = occurrenceArray.getJSONObject(i)

            val backupEventId = item.optInt("eventId", 0)
            val actualEventId = eventIdMap[backupEventId] ?: continue

            val date = item.getString("occurrenceDate")

            var existingDates = occurrenceDatesByEvent[actualEventId]

            if (existingDates == null) {
                existingDates = occurrenceDao
                    .getOccurrencesByEvent(actualEventId)
                    .first()
                    .map { it.occurrenceDate }
                    .toMutableSet()

                occurrenceDatesByEvent[actualEventId] = existingDates
            }

            // Never overwrite an occurrence already on this device.
            if (date in existingDates) continue

            val occurrence = EventOccurrenceEntity(
                id = 0,
                eventId = actualEventId,
                occurrenceDate = date,
                isDeleted = item.optBoolean("isDeleted", false),
                title = item.optNullableString("title"),
                startTime = item.optNullableString("startTime"),
                endTime = item.optNullableString("endTime"),
                description = item.optNullableString("description"),
                reminderMinutes = item.optNullableInt("reminderMinutes")
            )

            occurrenceDao.insertOccurrence(occurrence)
            existingDates.add(date)
            addedOccurrences++
        }

        return Pair(addedEvents, addedOccurrences)
    }

    private fun eventSignature(event: EventEntity): String {
        return listOf(
            event.title.trim(),
            event.date,
            event.startTime,
            event.endTime,
            event.description.trim(),
            event.reminderMinutes.toString(),
            event.repeatType,
            event.repeatUntil ?: ""
        ).joinToString("|")
    }

    private fun JSONObject.optNullableString(key: String): String? {
        return if (!has(key) || isNull(key)) null else getString(key)
    }

    private fun JSONObject.optNullableInt(key: String): Int? {
        return if (!has(key) || isNull(key)) null else getInt(key)
    }

    // ---------------------------------------------------------
    // CSV EXPORT
    // ---------------------------------------------------------

    private fun exportEvents() {
        lifecycleScope.launch {
            try {
                tvBackupInfo.text = "Preparing event export..."

                pendingFileContent = withContext(Dispatchers.IO) {
                    buildCsv()
                }

                val fileName = "SmartCalendar_Events_${
                    SimpleDateFormat(
                        "yyyyMMdd_HHmmss",
                        Locale.getDefault()
                    ).format(Date())
                }.csv"

                exportLauncher.launch(fileName)

            } catch (e: Exception) {
                showMessage("Export failed: ${e.message}")
                updateEventCount()
            }
        }
    }

    private suspend fun buildCsv(): String {
        val events = DatabaseProvider.getDatabase(this)
            .eventDao()
            .getAllEvents()
            .first()

        val builder = StringBuilder()

        builder.append(
            "Title,Date,Start Time,End Time,Description," +
                    "Reminder Minutes,Repeat Type,Repeat Until\n"
        )

        events.forEach { event ->
            val values = listOf(
                event.title,
                event.date,
                event.startTime,
                event.endTime,
                event.description,
                event.reminderMinutes.toString(),
                event.repeatType,
                event.repeatUntil ?: ""
            )

            builder.append(
                values.joinToString(",") { csvEscape(it) }
            )
            builder.append("\n")
        }

        // UTF-8 BOM helps spreadsheet apps identify UTF-8.
        return "\uFEFF$builder"
    }

    private fun csvEscape(value: String): String {
        return "\"" + value.replace("\"", "\"\"") + "\""
    }

    private fun showMessage(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
