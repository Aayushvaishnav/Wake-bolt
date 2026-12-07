package com.wakebolt.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.wakebolt.app.domain.model.CustomSound

@Entity(tableName = "custom_sounds")
data class CustomSoundEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val filePath: String,
    val durationMs: Long,
    val addedAtEpochMillis: Long
) {
    fun toDomain(): CustomSound = CustomSound(
        id = id,
        title = title,
        filePath = filePath,
        durationMs = durationMs,
        addedAtEpochMillis = addedAtEpochMillis
    )

    companion object {
        fun fromDomain(sound: CustomSound): CustomSoundEntity = CustomSoundEntity(
            id = sound.id,
            title = sound.title,
            filePath = sound.filePath,
            durationMs = sound.durationMs,
            addedAtEpochMillis = sound.addedAtEpochMillis
        )
    }
}
