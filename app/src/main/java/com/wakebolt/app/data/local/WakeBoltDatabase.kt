package com.wakebolt.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [AlarmEntity::class, CustomSoundEntity::class],
    version = 1,
    exportSchema = true
)
abstract class WakeBoltDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao
    abstract fun customSoundDao(): CustomSoundDao
}
