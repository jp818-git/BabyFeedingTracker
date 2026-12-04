package com.babyfeedingtracker.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

const val SOUND_SILENT = "silent"

/** User settings (stored in DataStore). */
data class AppSettings(
    val onboarded: Boolean = false,
    val startMinutes: Int = 6 * 60,      // start of the baby's day, minutes after midnight
    val intervalMinutes: Int = 120,      // gap between feeds
    val adaptive: Boolean = false,       // "Schedule from last feed" toggle (default Off)
    val alertEnabled: Boolean = true,
    val soundUri: String? = null,        // null = system default, SOUND_SILENT = no sound
    val glassTheme: Boolean = true,      // glassmorphism look
    val backgroundStamp: Long = 0L       // 0 = no background image; otherwise time it was set (cache key)
)

/**
 * One feeding slot. dayKey = epoch millis of the day's start (0 = history, i.e. completed
 * feeds that no longer match a slot after the schedule was rebuilt).
 */
@Entity(tableName = "feeding_slots", indices = [Index("dayKey")])
data class FeedingSlot(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayKey: Long,
    val slotIndex: Int,
    val scheduledTime: Long,
    val completedAt: Long? = null
)

val FeedingSlot.isDone: Boolean get() = completedAt != null

/**
 * A free-form entry (time + note). Independent of the schedule: it never changes slot
 * times and is shown in the day's list purely by its time. One-off entries belong to the
 * day they were added; entries with [CustomEntry.reminder] repeat every day and ring.
 */
@Entity(tableName = "custom_entries", indices = [Index("time")])
data class CustomEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long,
    val note: String,
    /** true = repeats every day at [minutesOfDay] and rings an alarm until deleted. */
    @ColumnInfo(defaultValue = "0") val reminder: Boolean = false,
    @ColumnInfo(defaultValue = "0") val minutesOfDay: Int = 0
)
