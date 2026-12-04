package com.babyfeedingtracker.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FeedingDao {
    @Query("SELECT * FROM feeding_slots WHERE dayKey = :dayKey ORDER BY slotIndex")
    fun observeDay(dayKey: Long): Flow<List<FeedingSlot>>

    @Query("SELECT * FROM feeding_slots WHERE dayKey = :dayKey ORDER BY slotIndex")
    suspend fun getDay(dayKey: Long): List<FeedingSlot>

    @Query("SELECT * FROM feeding_slots WHERE id = :id")
    suspend fun getById(id: Long): FeedingSlot?

    @Query("SELECT MAX(dayKey) FROM feeding_slots")
    suspend fun latestDayKey(): Long?

    @Insert
    suspend fun insertAll(slots: List<FeedingSlot>)

    @Update
    suspend fun update(slot: FeedingSlot)

    @Update
    suspend fun updateAll(slots: List<FeedingSlot>)

    @Query("DELETE FROM feeding_slots WHERE dayKey = :dayKey")
    suspend fun deleteDay(dayKey: Long)

    @Query("SELECT * FROM custom_entries WHERE reminder = 0 AND time >= :start AND time < :end ORDER BY time")
    fun observeOneOffEntries(start: Long, end: Long): Flow<List<CustomEntry>>

    @Query("SELECT * FROM custom_entries WHERE reminder = 1")
    fun observeReminders(): Flow<List<CustomEntry>>

    @Query("SELECT * FROM custom_entries WHERE reminder = 1")
    suspend fun getReminders(): List<CustomEntry>

    @Query("SELECT * FROM custom_entries WHERE id = :id")
    suspend fun getEntry(id: Long): CustomEntry?

    @Insert
    suspend fun insertEntry(entry: CustomEntry)

    @Update
    suspend fun updateEntry(entry: CustomEntry)

    @Query("DELETE FROM custom_entries WHERE id = :id")
    suspend fun deleteEntry(id: Long)
}

/** v1 -> v2: adds the custom_entries table (existing feeding data is untouched). */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS custom_entries (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "time INTEGER NOT NULL, " +
                "note TEXT NOT NULL)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_custom_entries_time ON custom_entries (time)")
    }
}

/** v2 -> v3: custom entries can repeat daily with a reminder. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE custom_entries ADD COLUMN reminder INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE custom_entries ADD COLUMN minutesOfDay INTEGER NOT NULL DEFAULT 0")
    }
}

@Database(entities = [FeedingSlot::class, CustomEntry::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): FeedingDao
}
