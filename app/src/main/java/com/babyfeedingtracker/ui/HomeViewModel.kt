package com.babyfeedingtracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.babyfeedingtracker.FeedingApp
import com.babyfeedingtracker.alarm.Notifier
import com.babyfeedingtracker.data.AppSettings
import com.babyfeedingtracker.data.CustomEntry
import com.babyfeedingtracker.data.FeedingSlot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SlotStatus { DONE, DUE, UPCOMING, MISSED }

data class SlotUi(val slot: FeedingSlot, val status: SlotStatus, val adjusted: Boolean)

/** One line in the day's list: either a scheduled feed or a custom entry, ordered by time. */
sealed class ScheduleRow(val time: Long, val key: String) {
    class Slot(val ui: SlotUi) : ScheduleRow(ui.slot.scheduledTime, "s${ui.slot.id}")
    class Entry(val entry: CustomEntry) : ScheduleRow(entry.time, "e${entry.id}")
}

data class HomeUiState(
    val now: Long,
    val dayKey: Long,
    val slots: List<SlotUi>,
    val rows: List<ScheduleRow>,   // slots + custom entries, sorted by time
    val next: SlotUi?,             // the due slot, else the next upcoming slot
    val allDone: Boolean,
    val nextDayStart: Long,
    val alertEnabled: Boolean,
    val backgroundStamp: Long
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as FeedingApp).container
    private val repo = container.repo
    private val settingsStore = container.settingsStore

    private val ticker = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(10_000)
        }
    }

    private val dayKey = combine(ticker, settingsStore.settings) { now, s ->
        repo.dayStartMillis(now, s.startMinutes)
    }.distinctUntilChanged()

    private val entries = dayKey.flatMapLatest { key ->
        repo.observeEntries(key, repo.dayEndMillis(key))
    }

    val state: StateFlow<HomeUiState?> = combine(
        ticker,
        settingsStore.settings,
        dayKey.flatMapLatest { repo.observeDay(it) },
        entries
    ) { now, settings, slots, entries -> build(now, settings, slots, entries) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        // Create the day's slots and (re)register alarms whenever a new day begins.
        viewModelScope.launch {
            dayKey.collect { container.scheduler.scheduleNext() }
        }
    }

    fun setDone(slot: FeedingSlot, done: Boolean) {
        container.appScope.launch {
            repo.setDone(slot.id, done)
            if (done) Notifier.cancel(getApplication(), slot.id)
            container.scheduler.scheduleNext()
        }
    }

    // Custom entries never touch the schedule, so no alarm rescheduling is needed.
    fun addEntry(minutesOfDay: Int, note: String, reminder: Boolean) {
        container.appScope.launch {
            val s = settingsStore.current()
            val key = repo.dayStartMillis(System.currentTimeMillis(), s.startMinutes)
            repo.addEntry(
                CustomEntry(
                    time = repo.timeInDay(key, minutesOfDay),
                    note = note,
                    reminder = reminder,
                    minutesOfDay = minutesOfDay
                )
            )
            container.scheduler.scheduleNext() // registers the reminder alarm if needed
        }
    }

    fun updateEntry(entry: CustomEntry, minutesOfDay: Int, note: String, reminder: Boolean) {
        container.appScope.launch {
            val s = settingsStore.current()
            val key = repo.dayStartMillis(entry.time, s.startMinutes)
            repo.updateEntry(
                entry.copy(
                    time = repo.timeInDay(key, minutesOfDay),
                    note = note,
                    reminder = reminder,
                    minutesOfDay = minutesOfDay
                )
            )
            container.scheduler.scheduleNext()
        }
    }

    fun deleteEntry(entry: CustomEntry) {
        container.appScope.launch {
            repo.deleteEntry(entry.id)
            container.scheduler.scheduleNext()
        }
    }

    private fun build(
        now: Long,
        s: AppSettings,
        stored: List<FeedingSlot>,
        customEntries: List<CustomEntry>
    ): HomeUiState {
        val key = repo.dayStartMillis(now, s.startMinutes)
        val end = repo.dayEndMillis(key)
        // Adaptive projections that run past the end of the day are not shown.
        val slots = repo.project(key, stored, s).filter { it.scheduledTime < end }

        // Only one slot can be "due": the latest past slot that is still unfinished AND
        // comes after every completed feed. Older unfinished slots are "missed".
        val lastDoneIndex = slots.filter { it.completedAt != null }.maxOfOrNull { it.slotIndex } ?: -1
        val due = slots
            .filter { it.completedAt == null && it.scheduledTime <= now && it.slotIndex > lastDoneIndex }
            .maxByOrNull { it.scheduledTime }

        val ui = slots.map { slot ->
            val status = when {
                slot.completedAt != null -> SlotStatus.DONE
                slot.scheduledTime > now -> SlotStatus.UPCOMING
                slot.id == due?.id -> SlotStatus.DUE
                else -> SlotStatus.MISSED
            }
            val adjusted = s.adaptive && slot.completedAt == null &&
                slot.scheduledTime != repo.baseTime(key, slot.slotIndex, s.intervalMinutes)
            SlotUi(slot, status, adjusted)
        }

        val next = ui.firstOrNull { it.status == SlotStatus.DUE }
            ?: ui.filter { it.status == SlotStatus.UPCOMING }.minByOrNull { it.slot.scheduledTime }

        // Stable sort: at equal times the scheduled feed is listed before the custom entry.
        val rows = (ui.map { ScheduleRow.Slot(it) } + customEntries.map { ScheduleRow.Entry(it) })
            .sortedBy { it.time }

        return HomeUiState(
            now = now,
            dayKey = key,
            slots = ui,
            rows = rows,
            next = next,
            allDone = ui.isNotEmpty() && ui.all { it.status == SlotStatus.DONE },
            nextDayStart = end,
            alertEnabled = s.alertEnabled,
            backgroundStamp = s.backgroundStamp
        )
    }
}
