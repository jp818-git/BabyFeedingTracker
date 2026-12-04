package com.babyfeedingtracker.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.babyfeedingtracker.FeedingApp
import kotlinx.coroutines.launch

/** Handles the feeding alarm, snooze alarm, day rollover and the notification buttons. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as FeedingApp).container
        val slotId = intent.getLongExtra(AlarmActions.EXTRA_SLOT_ID, -1L)
        val pending = goAsync()

        container.appScope.launch {
            try {
                when (intent.action) {
                    AlarmActions.FEED -> {
                        val slot = container.repo.getSlot(slotId)
                        val settings = container.settingsStore.current()
                        if (slot != null && slot.completedAt == null && settings.alertEnabled) {
                            Notifier.show(context, slot, settings.soundUri)
                        }
                        container.scheduler.scheduleNext()
                    }
                    AlarmActions.DONE -> {
                        container.repo.setDone(slotId, true)
                        Notifier.cancel(context, slotId)
                        container.scheduler.scheduleNext()
                    }
                    AlarmActions.SNOOZE -> {
                        Notifier.cancel(context, slotId)
                        container.scheduler.snooze(slotId)
                    }
                    AlarmActions.REMINDER -> {
                        val settings = container.settingsStore.current()
                        val fired = container.repo.getEntry(slotId)
                        if (fired != null && settings.alertEnabled) {
                            // Ring every reminder set for the same minute of the day.
                            container.repo.remindersAtMinute(fired.minutesOfDay).forEach {
                                Notifier.showReminder(context, it, settings.soundUri)
                            }
                        }
                        container.scheduler.scheduleNext()
                    }
                    AlarmActions.ROLLOVER -> container.scheduler.scheduleNext()
                }
            } finally {
                pending.finish()
            }
        }
    }
}
