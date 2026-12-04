package com.babyfeedingtracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.babyfeedingtracker.FeedingApp
import android.net.Uri
import com.babyfeedingtracker.data.AppSettings
import com.babyfeedingtracker.data.BackgroundImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** All writes run on the app scope so they finish even if the screen is closed. */
class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as FeedingApp).container
    private val store = container.settingsStore
    private val repo = container.repo
    private val scheduler = container.scheduler

    val settings: StateFlow<AppSettings?> =
        store.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setStartMinutes(minutes: Int) {
        container.appScope.launch {
            store.setStartMinutes(minutes)
            repo.rebuildSchedule()
            scheduler.scheduleNext()
        }
    }

    fun setIntervalMinutes(minutes: Int) {
        container.appScope.launch {
            store.setIntervalMinutes(minutes)
            repo.rebuildSchedule()
            scheduler.scheduleNext()
        }
    }

    fun setAdaptive(enabled: Boolean) {
        container.appScope.launch {
            store.setAdaptive(enabled)
            scheduler.scheduleNext()
        }
    }

    fun setAlertEnabled(enabled: Boolean) {
        container.appScope.launch {
            store.setAlertEnabled(enabled)
            scheduler.scheduleNext()
        }
    }

    fun setSound(uri: String?) {
        container.appScope.launch { store.setSoundUri(uri) }
    }

    fun setGlassTheme(enabled: Boolean) {
        container.appScope.launch { store.setGlassTheme(enabled) }
    }

    /** Copies the picked photo into app storage (downsized) and makes it the card background. */
    fun setBackgroundImage(uri: Uri) {
        container.appScope.launch(Dispatchers.IO) {
            if (BackgroundImage.save(getApplication(), uri)) {
                store.setBackgroundStamp(System.currentTimeMillis())
            }
        }
    }

    fun clearBackgroundImage() {
        container.appScope.launch(Dispatchers.IO) {
            BackgroundImage.delete(getApplication())
            store.setBackgroundStamp(0L)
        }
    }

    fun finishOnboarding(startMinutes: Int, intervalMinutes: Int) {
        container.appScope.launch {
            store.setStartMinutes(startMinutes)
            store.setIntervalMinutes(intervalMinutes)
            store.setOnboarded()
            repo.rebuildSchedule()
            scheduler.scheduleNext()
        }
    }
}
