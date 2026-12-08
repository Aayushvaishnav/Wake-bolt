package com.wakebolt.app.data.local

import com.wakebolt.app.domain.model.Alarm
import com.wakebolt.app.domain.model.BuiltInSound
import com.wakebolt.app.domain.model.CustomSound
import com.wakebolt.app.domain.model.LoudnessBoost
import com.wakebolt.app.domain.model.MathDifficulty
import com.wakebolt.app.domain.model.MissionType
import com.wakebolt.app.domain.model.SoundCategory
import com.wakebolt.app.domain.model.SoundSourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmModelsAndEntityTest {

    @Test
    fun `AlarmEntity round-trips domain fields accurately`() {
        val original = Alarm(
            id = 42L,
            hour24 = 6,
            minute = 45,
            repeatDaysMask = Alarm.WEEKDAYS_MASK,
            label = "Gym",
            isEnabled = true,
            missionType = MissionType.MATH,
            mathDifficulty = MathDifficulty.HARD,
            mathProblemCount = 5,
            muteWhileSolving = false,
            soundSourceType = SoundSourceType.CUSTOM,
            soundId = "custom_123",
            soundTitle = "Heavy Riff",
            soundFilePath = "/data/user_de/0/com.wakebolt.app/files/custom_alarms/custom_123.mp3",
            volumePercent = 85,
            loudnessBoost = LoudnessBoost.MAX_8DB,
            fadeInSeconds = 15,
            vibrateEnabled = false,
            snoozeDurationMinutes = 5,
            maxSnoozeCount = -1,
            currentSnoozeCount = 2,
            snoozeUntilEpochMillis = 1_900_000_000_000L,
            volumeLockEnabled = true,
            createdAtEpochMillis = 1_800_000_000_000L
        )

        val roundTripped = AlarmEntity.fromDomain(original).toDomain()
        assertEquals(original, roundTripped)
    }

    @Test
    fun `AlarmEntity clamps out-of-range persisted values and falls back on unknown enums`() {
        val entity = AlarmEntity(
            id = 1L,
            hour24 = 7,
            minute = 0,
            repeatDaysMask = 0,
            label = "",
            isEnabled = true,
            missionType = "UNKNOWN_MODE",
            mathDifficulty = "UNKNOWN_DIFF",
            mathProblemCount = 99,
            muteWhileSolving = true,
            soundSourceType = "UNKNOWN_SRC",
            soundId = "loud_01",
            soundTitle = "Alarm",
            soundFilePath = null,
            volumePercent = 0,
            loudnessBoostMillibels = 9999,
            fadeInSeconds = 0,
            vibrateEnabled = true,
            snoozeDurationMinutes = 10,
            maxSnoozeCount = 3,
            currentSnoozeCount = 0,
            snoozeUntilEpochMillis = null,
            volumeLockEnabled = true,
            createdAtEpochMillis = 1_000L
        )

        val domain = entity.toDomain()
        assertEquals(MissionType.NONE, domain.missionType)
        assertEquals(MathDifficulty.NORMAL, domain.mathDifficulty)
        assertEquals(SoundSourceType.BUILTIN, domain.soundSourceType)
        assertEquals(10, domain.mathProblemCount)
        assertEquals(10, domain.volumePercent)
        assertEquals(LoudnessBoost.MEDIUM_4DB, domain.loudnessBoost)
    }

    @Test
    fun `CustomSoundEntity round-trips and formats duration labels`() {
        val custom = CustomSound(
            id = "custom_1",
            title = "Morning Drop",
            filePath = "/tmp/drop.ogg",
            durationMs = 125_000L,
            addedAtEpochMillis = 10_000L
        )
        assertEquals(custom, CustomSoundEntity.fromDomain(custom).toDomain())
        assertEquals("2:05", custom.durationLabel)

        val builtIn = BuiltInSound(
            id = "track_1",
            resId = 123,
            title = "Klaxon",
            durationSeconds = 14,
            category = SoundCategory.ALARM_TONES
        )
        assertEquals("0:14", builtIn.durationLabel)
    }

    @Test
    fun `weekday masks select expected days`() {
        val weekdays = Alarm(repeatDaysMask = Alarm.WEEKDAYS_MASK)
        assertFalse(weekdays.isDaySelected(0)) // Sun
        assertTrue(weekdays.isDaySelected(1))  // Mon
        assertTrue(weekdays.isDaySelected(5))  // Fri
        assertFalse(weekdays.isDaySelected(6)) // Sat

        val weekends = Alarm(repeatDaysMask = Alarm.WEEKENDS_MASK)
        assertTrue(weekends.isDaySelected(0))
        assertFalse(weekends.isDaySelected(3))
        assertTrue(weekends.isDaySelected(6))
    }
}
