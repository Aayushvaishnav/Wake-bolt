package com.wakebolt.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.wakebolt.app.domain.model.Alarm
import com.wakebolt.app.domain.model.LoudnessBoost
import com.wakebolt.app.domain.model.MathDifficulty
import com.wakebolt.app.domain.model.MissionType
import com.wakebolt.app.domain.model.SoundSourceType

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val hour24: Int,
    val minute: Int,
    val repeatDaysMask: Int,
    val label: String,
    val isEnabled: Boolean,
    val missionType: String,
    val mathDifficulty: String,
    val mathProblemCount: Int,
    val muteWhileSolving: Boolean,
    val soundSourceType: String,
    val soundId: String,
    val soundTitle: String,
    val soundFilePath: String?,
    val volumePercent: Int,
    val loudnessBoostMillibels: Int,
    val fadeInSeconds: Int,
    val vibrateEnabled: Boolean,
    val snoozeDurationMinutes: Int,
    val maxSnoozeCount: Int,
    val currentSnoozeCount: Int,
    val snoozeUntilEpochMillis: Long?,
    val volumeLockEnabled: Boolean,
    val createdAtEpochMillis: Long
) {
    fun toDomain(): Alarm = Alarm(
        id = id,
        hour24 = hour24,
        minute = minute,
        repeatDaysMask = repeatDaysMask,
        label = label,
        isEnabled = isEnabled,
        missionType = runCatching { MissionType.valueOf(missionType) }.getOrDefault(MissionType.NONE),
        mathDifficulty = runCatching { MathDifficulty.valueOf(mathDifficulty) }.getOrDefault(MathDifficulty.NORMAL),
        mathProblemCount = mathProblemCount.coerceIn(1, 10),
        muteWhileSolving = muteWhileSolving,
        soundSourceType = runCatching { SoundSourceType.valueOf(soundSourceType) }.getOrDefault(SoundSourceType.BUILTIN),
        soundId = soundId,
        soundTitle = soundTitle,
        soundFilePath = soundFilePath,
        volumePercent = volumePercent.coerceIn(10, 100),
        loudnessBoost = LoudnessBoost.entries.firstOrNull { it.millibels == loudnessBoostMillibels }
            ?: LoudnessBoost.MEDIUM_4DB,
        fadeInSeconds = fadeInSeconds,
        vibrateEnabled = vibrateEnabled,
        snoozeDurationMinutes = snoozeDurationMinutes,
        maxSnoozeCount = maxSnoozeCount,
        currentSnoozeCount = currentSnoozeCount,
        snoozeUntilEpochMillis = snoozeUntilEpochMillis,
        volumeLockEnabled = volumeLockEnabled,
        createdAtEpochMillis = createdAtEpochMillis
    )

    companion object {
        fun fromDomain(alarm: Alarm): AlarmEntity = AlarmEntity(
            id = alarm.id,
            hour24 = alarm.hour24,
            minute = alarm.minute,
            repeatDaysMask = alarm.repeatDaysMask,
            label = alarm.label,
            isEnabled = alarm.isEnabled,
            missionType = alarm.missionType.name,
            mathDifficulty = alarm.mathDifficulty.name,
            mathProblemCount = alarm.mathProblemCount,
            muteWhileSolving = alarm.muteWhileSolving,
            soundSourceType = alarm.soundSourceType.name,
            soundId = alarm.soundId,
            soundTitle = alarm.soundTitle,
            soundFilePath = alarm.soundFilePath,
            volumePercent = alarm.volumePercent,
            loudnessBoostMillibels = alarm.loudnessBoost.millibels,
            fadeInSeconds = alarm.fadeInSeconds,
            vibrateEnabled = alarm.vibrateEnabled,
            snoozeDurationMinutes = alarm.snoozeDurationMinutes,
            maxSnoozeCount = alarm.maxSnoozeCount,
            currentSnoozeCount = alarm.currentSnoozeCount,
            snoozeUntilEpochMillis = alarm.snoozeUntilEpochMillis,
            volumeLockEnabled = alarm.volumeLockEnabled,
            createdAtEpochMillis = alarm.createdAtEpochMillis
        )
    }
}
