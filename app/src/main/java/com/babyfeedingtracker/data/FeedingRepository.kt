package com.babyfeedingtracker.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs

/**
 * Owns the schedule rules:
 *  - a "day" runs from the start time to the next start time
 *  - slots = 24h / interval, at fixed offsets from the day start (fixed mode)
 *  - adaptive mode: slots after the last completed feed = completion time + n * interval
 */
class FeedingRepository(
    private val db: AppDatabase,
    private val settings: SettingsStore
) {
    private val dao = db.dao()
    private val zone: ZoneId get() = ZoneId.systemDefault()

    // ---------- time helpers ----------

    fun dayStartMillis(now: Long, startMinutes: Int): Long {
        val nowZ = Instant.ofEpochMilli(now).atZone(zone)
        val time = LocalTime.of(startMinutes / 60, startMinutes % 60)
        var start = LocalDateTime.of(nowZ.toLocalDate(), time).atZone(zone)
        if (start.isAfter(nowZ)) {
            start = LocalDateTime.of(nowZ.toLocalDate().minusDays(1), time).atZone(zone)
        }
        return start.toInstant().toEpochMilli()
    }

    fun dayEndMillis(dayKey: Long): Long =
        Instant.ofEpochMilli(dayKey).atZone(zone).plusDays(1).toInstant().toEpochMilli()

    fun baseTime(dayKey: Long, index: Int, intervalMinutes: Int): Long =
        dayKey + index.toLong() * intervalMinutes * 60_000L

    private fun buildSlots(dayKey: Long, intervalMinutes: Int): List<FeedingSlot> =
        (0 until 1440 / intervalMinutes).map { i ->
            FeedingSlot(dayKey = dayKey, slotIndex = i, scheduledTime = baseTime(dayKey, i, intervalMinutes))
        }

    // ---------- reads ----------

    fun observeDay(dayKey: Long): Flow<List<FeedingSlot>> = dao.observeDay(dayKey)

    suspend fun getSlot(id: Long): FeedingSlot? = dao.getById(id)

    // ---------- custom entries (independent of the schedule) ----------

    /**
     * Entries shown for the day [start, end): one-off entries added on that day, plus every
     * daily reminder placed at its time of day. Sorted by time.
     */
    fun observeEntries(start: Long, end: Long): Flow<List<CustomEntry>> =
        combine(dao.observeOneOffEntries(start, end), dao.observeReminders()) { oneOff, reminders ->
            (oneOff + reminders.map { it.copy(time = timeInDay(start, it.minutesOfDay)) }).sortedBy { it.time }
        }

    suspend fun getEntry(id: Long): CustomEntry? = dao.getEntry(id)

    suspend fun remindersAtMinute(minutesOfDay: Int): List<CustomEntry> =
        dao.getReminders().filter { it.minutesOfDay == minutesOfDay }

    /** The reminder that rings next (its [CustomEntry.time] is that next moment), or null. */
    suspend fun nextReminder(now: Long): CustomEntry? =
        dao.getReminders()
            .map { it.copy(time = nextOccurrence(now, it.minutesOfDay)) }
            .minByOrNull { it.time }

    private fun nextOccurrence(now: Long, minutesOfDay: Int): Long {
        val nowZ = Instant.ofEpochMilli(now).atZone(zone)
        val clock = LocalTime.of(minutesOfDay / 60, minutesOfDay % 60)
        var t = LocalDateTime.of(nowZ.toLocalDate(), clock).atZone(zone)
        if (!t.toInstant().isAfter(Instant.ofEpochMilli(now))) {
            t = LocalDateTime.of(nowZ.toLocalDate().plusDays(1), clock).atZone(zone)
        }
        return t.toInstant().toEpochMilli()
    }

    /** Resolves a time of day to the matching moment inside the day that starts at [dayKey]. */
    fun timeInDay(dayKey: Long, minutesOfDay: Int): Long {
        val day = Instant.ofEpochMilli(dayKey).atZone(zone)
        var t = LocalDateTime.of(day.toLocalDate(), LocalTime.of(minutesOfDay / 60, minutesOfDay % 60)).atZone(zone)
        if (t.toInstant().toEpochMilli() < dayKey) t = t.plusDays(1)
        return t.toInstant().toEpochMilli()
    }

    suspend fun addEntry(entry: CustomEntry) = dao.insertEntry(entry.copy(note = entry.note.trim()))
    suspend fun updateEntry(entry: CustomEntry) = dao.updateEntry(entry.copy(note = entry.note.trim()))
    suspend fun deleteEntry(id: Long) = dao.deleteEntry(id)

    /** Next unfinished slot strictly after [now] and before the day ends (used for alarms). */
    suspend fun nextPending(dayKey: Long, now: Long): FeedingSlot? {
        val end = dayEndMillis(dayKey)
        return project(dayKey, dao.getDay(dayKey), settings.current())
            .filter { it.completedAt == null && it.scheduledTime > now && it.scheduledTime < end }
            .minByOrNull { it.scheduledTime }
    }

    // ---------- writes ----------

    /** Makes sure today's slots exist (a new day is created automatically at the start time). */
    suspend fun ensureToday(now: Long = System.currentTimeMillis()): Long {
        val s = settings.current()
        val key = dayStartMillis(now, s.startMinutes)
        db.withTransaction {
            if (dao.getDay(key).isEmpty()) dao.insertAll(buildSlots(key, s.intervalMinutes))
        }
        return key
    }

    /** Marks a slot done / not done, then recomputes the pending slot times. */
    suspend fun setDone(slotId: Long, done: Boolean, now: Long = System.currentTimeMillis()) {
        db.withTransaction {
            val slot = dao.getById(slotId) ?: return@withTransaction
            dao.update(slot.copy(completedAt = if (done) now else null))
        }
    }

    /**
     * Effective time of every unfinished slot (nothing is stored, so it is always in sync with settings).
     * Fixed mode: base times from the day start.
     * Adaptive mode: slots after the last completed feed = completion time + n * interval,
     * e.g. 10:00 done at 10:30 gives 12:30, 14:30, ...
     */
    fun project(dayKey: Long, slots: List<FeedingSlot>, s: AppSettings): List<FeedingSlot> {
        val anchor = if (s.adaptive) {
            slots.filter { it.completedAt != null }.maxByOrNull { it.slotIndex }
        } else null

        return slots.map { slot ->
            if (slot.completedAt != null) {
                slot
            } else {
                val time = if (anchor != null && slot.slotIndex > anchor.slotIndex) {
                    anchor.completedAt!! + (slot.slotIndex - anchor.slotIndex).toLong() * s.intervalMinutes * 60_000L
                } else {
                    baseTime(dayKey, slot.slotIndex, s.intervalMinutes)
                }
                slot.copy(scheduledTime = time)
            }
        }
    }

    /**
     * Called after the start time or interval changes. Rebuilds today's schedule, keeps
     * completed feeds (matched to the nearest new slot) and moves unmatched ones to history.
     */
    suspend fun rebuildSchedule(now: Long = System.currentTimeMillis()) {
        val s = settings.current()
        db.withTransaction {
            val oldKey = dao.latestDayKey()
            val newKey = dayStartMillis(now, s.startMinutes)

            val oldDone = if (oldKey != null && oldKey > 0) {
                dao.getDay(oldKey).filter { it.completedAt != null }
            } else emptyList()
            if (oldKey != null && oldKey > 0) dao.deleteDay(oldKey)
            dao.deleteDay(newKey)

            val fresh = buildSlots(newKey, s.intervalMinutes).toMutableList()
            val history = mutableListOf<FeedingSlot>()
            val tolerance = s.intervalMinutes * 30_000L // half an interval, in ms

            for (old in oldDone.sortedBy { it.completedAt }) {
                val doneAt = old.completedAt!!
                val idx = fresh.indices
                    .filter { fresh[it].completedAt == null }
                    .minByOrNull { abs(fresh[it].scheduledTime - doneAt) }
                if (idx != null && abs(fresh[idx].scheduledTime - doneAt) <= tolerance) {
                    fresh[idx] = fresh[idx].copy(completedAt = doneAt)
                } else {
                    history += old.copy(id = 0, dayKey = 0)
                }
            }
            dao.insertAll(fresh + history)
        }
    }
}
