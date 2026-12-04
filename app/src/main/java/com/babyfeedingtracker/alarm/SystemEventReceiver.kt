package com.babyfeedingtracker.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.babyfeedingtracker.FeedingApp
import kotlinx.coroutines.launch

/** Re-registers alarms after reboot, app update, clock/time-zone change or exact-alarm grant. */
class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as FeedingApp).container
        val pending = goAsync()
        container.appScope.launch {
            try {
                container.scheduler.scheduleNext()
            } finally {
                pending.finish()
            }
        }
    }
}
