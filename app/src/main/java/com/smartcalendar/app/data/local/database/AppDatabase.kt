
package com.smartcalendar.app.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.smartcalendar.app.data.local.dao.EventDao
import com.smartcalendar.app.data.local.entity.EventEntity
import com.smartcalendar.app.data.local.entity.EventOccurrenceEntity
import com.smartcalendar.app.data.local.dao.EventOccurrenceDao

@Database(
    entities = [
        EventEntity::class,
        EventOccurrenceEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun eventDao(): EventDao
    abstract fun eventOccurrenceDao(): EventOccurrenceDao

    companion object {

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE events ADD COLUMN repeatUntil TEXT DEFAULT NULL"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {

                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS event_occurrences (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        eventId INTEGER NOT NULL,
                        occurrenceDate TEXT NOT NULL,
                        isDeleted INTEGER NOT NULL,
                        title TEXT,
                        startTime TEXT,
                        endTime TEXT,
                        description TEXT,
                        reminderMinutes INTEGER
                    )
                """.trimIndent())

                database.execSQL("""
                    CREATE UNIQUE INDEX IF NOT EXISTS
                    index_event_occurrences_eventId_occurrenceDate
                    ON event_occurrences (eventId, occurrenceDate)
                """.trimIndent())
            }
        }
    }
}
