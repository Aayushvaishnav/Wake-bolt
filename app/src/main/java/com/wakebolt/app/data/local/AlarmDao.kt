package com.wakebolt.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AlarmDao {

    @Query("SELECT * FROM alarms ORDER BY hour24 ASC, minute ASC, id ASC")
    fun observeAllAlarms(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms ORDER BY hour24 ASC, minute ASC, id ASC")
    suspend fun getAllAlarmsSync(): List<AlarmEntity>

    @Query("SELECT * FROM alarms WHERE isEnabled = 1 OR snoozeUntilEpochMillis IS NOT NULL")
    suspend fun getActiveOrSnoozedAlarmsSync(): List<AlarmEntity>

    @Query("SELECT * FROM alarms WHERE id = :id")
    suspend fun getAlarmById(id: Long): AlarmEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlarm(alarm: AlarmEntity): Long

    @Query("DELETE FROM alarms WHERE id = :id")
    suspend fun deleteAlarmById(id: Long)

    @Query("UPDATE alarms SET isEnabled = :enabled, currentSnoozeCount = 0, snoozeUntilEpochMillis = NULL WHERE id = :id")
    suspend fun setAlarmEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE alarms SET currentSnoozeCount = :snoozeCount, snoozeUntilEpochMillis = :snoozeUntilEpochMillis WHERE id = :id")
    suspend fun updateSnoozeState(id: Long, snoozeCount: Int, snoozeUntilEpochMillis: Long?)
}
