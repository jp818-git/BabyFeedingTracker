package com.babyfeedingtracker

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.babyfeedingtracker.alarm.AlarmScheduler
import com.babyfeedingtracker.data.AppDatabase
import com.babyfeedingtracker.data.FeedingRepository
import com.babyfeedingtracker.data.MIGRATION_1_2
import com.babyfeedingtracker.data.MIGRATION_2_3
import com.babyfeedingtracker.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Hand-rolled dependency container (no DI framework needed for an app this size). */
class AppContainer(context: Context) {
    /** Scope for work that must finish even if a screen is closed (writes, alarm scheduling). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settingsStore = SettingsStore(context)
    private val db = Room.databaseBuilder(context, AppDatabase::class.java, "feeding.db").addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
    val repo = FeedingRepository(db, settingsStore)
    val scheduler = AlarmScheduler(context, repo, settingsStore)
}

class FeedingApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
