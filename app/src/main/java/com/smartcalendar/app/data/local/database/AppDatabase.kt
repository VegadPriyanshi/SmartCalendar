
package com.smartcalendar.app.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.smartcalendar.app.data.local.dao.EventDao
import com.smartcalendar.app.data.local.dao.EventOccurrenceDao
import com.smartcalendar.app.data.local.dao.NoteDao
import com.smartcalendar.app.data.local.entity.EventEntity
import com.smartcalendar.app.data.local.entity.EventOccurrenceEntity
import com.smartcalendar.app.data.local.entity.NoteEntity

@Database(
    entities = [
        EventEntity::class,
        EventOccurrenceEntity::class,
        NoteEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun eventDao(): EventDao

    abstract fun eventOccurrenceDao(): EventOccurrenceDao

    abstract fun noteDao(): NoteDao

    companion object {

        // Version 1 to 2: Add repeatUntil column
        val MIGRATION_1_2 = object : Migration(1, 2) {

            override fun migrate(database: SupportSQLiteDatabase) {

                database.execSQL(
                    "ALTER TABLE events ADD COLUMN repeatUntil TEXT DEFAULT NULL"
                )
            }
        }

        // Version 2 to 3: Add event occurrences table
        val MIGRATION_2_3 = object : Migration(2, 3) {

            override fun migrate(database: SupportSQLiteDatabase) {

                database.execSQL(
                    """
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
                    """.trimIndent()
                )

                database.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS
                    index_event_occurrences_eventId_occurrenceDate
                    ON event_occurrences (eventId, occurrenceDate)
                    """.trimIndent()
                )
            }
        }

        // Version 3 to 4: Add Notes table
        val MIGRATION_3_4 = object : Migration(3, 4) {

            override fun migrate(database: SupportSQLiteDatabase) {

                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS notes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        content TEXT NOT NULL,
                        color TEXT NOT NULL,
                        isPinned INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        // Version 4 to 5: Add Special Event flag
        val MIGRATION_4_5 = object : Migration(4, 5) {

            override fun migrate(database: SupportSQLiteDatabase) {

                database.execSQL(
                    """
                    ALTER TABLE events
                    ADD COLUMN isSpecialEvent INTEGER NOT NULL DEFAULT 0
                    """.trimIndent()
                )
            }
        }


        // Version 5 to 6: Add Special Event Category
        val MIGRATION_5_6 = object : Migration(5, 6) {

            override fun migrate(database: SupportSQLiteDatabase) {

                database.execSQL(
                    """
            ALTER TABLE events
            ADD COLUMN specialEventCategory TEXT
            """.trimIndent()
                )
            }
        }
    }
}
