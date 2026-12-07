package com.wakebolt.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomSoundDao {

    @Query("SELECT * FROM custom_sounds ORDER BY addedAtEpochMillis DESC")
    fun observeAllCustomSounds(): Flow<List<CustomSoundEntity>>

    @Query("SELECT * FROM custom_sounds WHERE id = :id")
    suspend fun getCustomSoundById(id: String): CustomSoundEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomSound(sound: CustomSoundEntity)

    @Query("DELETE FROM custom_sounds WHERE id = :id")
    suspend fun deleteCustomSoundById(id: String)
}
