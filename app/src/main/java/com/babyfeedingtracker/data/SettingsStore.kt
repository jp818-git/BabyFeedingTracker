package com.babyfeedingtracker.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {

    private object Keys {
        val onboarded = booleanPreferencesKey("onboarded")
        val startMinutes = intPreferencesKey("start_minutes")
        val intervalMinutes = intPreferencesKey("interval_minutes")
        val adaptive = booleanPreferencesKey("adaptive")
        val alertEnabled = booleanPreferencesKey("alert_enabled")
        val soundUri = stringPreferencesKey("sound_uri")
        val glassTheme = booleanPreferencesKey("glass_theme")
        val backgroundStamp = longPreferencesKey("background_stamp")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        val d = AppSettings()
        AppSettings(
            onboarded = p[Keys.onboarded] ?: d.onboarded,
            startMinutes = p[Keys.startMinutes] ?: d.startMinutes,
            intervalMinutes = p[Keys.intervalMinutes] ?: d.intervalMinutes,
            adaptive = p[Keys.adaptive] ?: d.adaptive,
            alertEnabled = p[Keys.alertEnabled] ?: d.alertEnabled,
            soundUri = p[Keys.soundUri],
            glassTheme = p[Keys.glassTheme] ?: d.glassTheme,
            backgroundStamp = p[Keys.backgroundStamp] ?: d.backgroundStamp
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setOnboarded() = context.dataStore.edit { it[Keys.onboarded] = true }
    suspend fun setStartMinutes(v: Int) = context.dataStore.edit { it[Keys.startMinutes] = v }
    suspend fun setIntervalMinutes(v: Int) = context.dataStore.edit { it[Keys.intervalMinutes] = v }
    suspend fun setAdaptive(v: Boolean) = context.dataStore.edit { it[Keys.adaptive] = v }
    suspend fun setAlertEnabled(v: Boolean) = context.dataStore.edit { it[Keys.alertEnabled] = v }
    suspend fun setGlassTheme(v: Boolean) = context.dataStore.edit { it[Keys.glassTheme] = v }
    suspend fun setBackgroundStamp(v: Long) = context.dataStore.edit { it[Keys.backgroundStamp] = v }
    suspend fun setSoundUri(v: String?) = context.dataStore.edit {
        if (v == null) it.remove(Keys.soundUri) else it[Keys.soundUri] = v
    }
}
