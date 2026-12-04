package com.babyfeedingtracker.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.babyfeedingtracker.data.FeedingRepository
import com.babyfeedingtracker.data.SettingsStore

object AlarmActions {
    const val FEED = "com.babyfeedingtracker.action.FEED"
    const val DONE = "com.babyfeedingtracker.action.DONE"
    const val SNOOZE = "com.babyfeedingtracker.action.SNOOZE"
    const val ROLLOVER = "com.babyfeedingtracker.action.ROLLOVER"
    const val REMINDER = "com.babyfeedingtracker.action.REMINDER"
    const val EXTRA_SLOT_ID = "slot_id"
}

/**
 * Keeps three alarms registered:
 *  1. the next pending feeding slot (only when Alert is on)
 *  2. the next daily reminder from a custom entry (only when Alert is on)
 *  3. a rollover alarm at the end of the day, which creates the next day's schedule
 * Call [scheduleNext] after anything that changes slots or settings.
 */
class AlarmScheduler(
    private val context: Context,
    private val repo: FeedingRepository,
    private val settings: SettingsStore
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    suspend fun scheduleNext(now: Long = System.currentTimeMillis()) {
        val s = settings.current()
        if (!s.onboarded) return

        val dayKey = repo.ensureToday(now)
        alarmManager.cancel(pendingIntent(REQ_FEED, AlarmActions.FEED, -1))

        val next = repo.nextPending(dayKey, now)
        if (s.alertEnabled && next != null) {
            setAlarm(next.scheduledTime, pendingIntent(REQ_FEED, AlarmActions.FEED, next.id))
        }

        alarmManager.cancel(pendingIntent(REQ_REMINDER, AlarmActions.REMINDER, -1))
        val reminder = if (s.alertEnabled) repo.nextReminder(now) else null
        if (reminder != null) {
            setAlarm(reminder.time, pendingIntent(REQ_REMINDER, AlarmActions.REMINDER, reminder.id))
        }

        setAlarm(repo.dayEndMillis(dayKey), pendingIntent(REQ_ROLLOVER, AlarmActions.ROLLOVER, -1))
    }

    fun snooze(slotId: Long, now: Long = System.currentTimeMillis()) {
        setAlarm(now + SNOOZE_MS, pendingIntent(REQ_SNOOZE, AlarmActions.FEED, slotId))
    }

    private fun setAlarm(time: Long, pi: PendingIntent) {
        try {
            if (canScheduleExact()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pi)
            }
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pi)
        }
    }

    private fun pendingIntent(request: Int, action: String, slotId: Long): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java)
            .setAction(action)
            .putExtra(AlarmActions.EXTRA_SLOT_ID, slotId)
        return PendingIntent.getBroadcast(
            context, request, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private companion object {
        const val REQ_FEED = 1
        const val REQ_ROLLOVER = 2
        const val REQ_SNOOZE = 3
        const val REQ_REMINDER = 4
        const val SNOOZE_MS = 10 * 60_000L
    }
}
