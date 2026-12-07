package com.wakebolt.app.domain.model

import androidx.annotation.RawRes

enum class MissionType {
    NONE,
    MATH
}

enum class MathDifficulty(val label: String, val description: String, val sampleExpression: String) {
    EASY("Easy", "Single-digit + / −", "7 + 5 = ?"),
    NORMAL("Normal", "Two-digit + / −", "47 + 86 = ?"),
    HARD("Hard", "Mixed × and + / −", "14 × 6 + 19 = ?"),
    EXTREME("Extreme", "Multi-step × / ÷ +", "23 × 7 + 48 = ?")
}

enum class LoudnessBoost(val millibels: Int, val label: String) {
    OFF(0, "Off"),
    MEDIUM_4DB(400, "+4 dB"),
    MAX_8DB(800, "+8 dB")
}

enum class FadeInDuration(val seconds: Int, val label: String) {
    INSTANT(0, "Instant Loud"),
    FIVE_SEC(5, "5s"),
    FIFTEEN_SEC(15, "15s"),
    THIRTY_SEC(30, "30s")
}

enum class SoundSourceType {
    BUILTIN,
    CUSTOM
}

enum class SoundCategory(val label: String) {
    ALL("All"),
    LOUD_MUSIC("Loud Music"),
    UPBEAT("Upbeat"),
    ALARM_TONES("Alarm Tones")
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("AMOLED Dark")
}

data class BuiltInSound(
    val id: String,
    @RawRes val resId: Int,
    val title: String,
    val durationSeconds: Int,
    val category: SoundCategory
) {
    val durationLabel: String
        get() {
            val mins = durationSeconds / 60
            val secs = durationSeconds % 60
            return if (mins > 0) "%d:%02d".format(mins, secs) else "0:%02d".format(secs)
        }
}

data class CustomSound(
    val id: String,
    val title: String,
    val filePath: String,
    val durationMs: Long,
    val addedAtEpochMillis: Long
) {
    val durationLabel: String
        get() {
            val totalSeconds = (durationMs / 1000L).toInt().coerceAtLeast(1)
            val mins = totalSeconds / 60
            val secs = totalSeconds % 60
            return "%d:%02d".format(mins, secs)
        }
}

data class Alarm(
    val id: Long = 0L,
    val hour24: Int = 7,
    val minute: Int = 0,
    val repeatDaysMask: Int = 0,
    val label: String = "",
    val isEnabled: Boolean = true,
    val missionType: MissionType = MissionType.NONE,
    val mathDifficulty: MathDifficulty = MathDifficulty.NORMAL,
    val mathProblemCount: Int = 3,
    val muteWhileSolving: Boolean = true,
    val soundSourceType: SoundSourceType = SoundSourceType.BUILTIN,
    val soundId: String = "loud_11_shockwave_wakeup_drop",
    val soundTitle: String = "Shockwave Wake-Up Drop",
    val soundFilePath: String? = null,
    val volumePercent: Int = 100,
    val loudnessBoost: LoudnessBoost = LoudnessBoost.MEDIUM_4DB,
    val fadeInSeconds: Int = 0,
    val vibrateEnabled: Boolean = true,
    val snoozeDurationMinutes: Int = 10,
    val maxSnoozeCount: Int = 3, // 0 = Off, -1 = Unlimited
    val currentSnoozeCount: Int = 0,
    val snoozeUntilEpochMillis: Long? = null,
    val volumeLockEnabled: Boolean = true,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
) {
    val isOneTime: Boolean get() = repeatDaysMask == 0
    val isSnoozed: Boolean get() = snoozeUntilEpochMillis != null && snoozeUntilEpochMillis > System.currentTimeMillis()

    fun isDaySelected(dayIndexSunToSat: Int): Boolean {
        return (repeatDaysMask and (1 shl dayIndexSunToSat)) != 0
    }

    companion object {
        const val WEEKDAYS_MASK = (1 shl 1) or (1 shl 2) or (1 shl 3) or (1 shl 4) or (1 shl 5)
        const val WEEKENDS_MASK = (1 shl 0) or (1 shl 6)
        const val EVERYDAY_MASK = 0b1111111
    }
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultVolumeLock: Boolean = true,
    val defaultFadeInSeconds: Int = 0,
    val defaultLoudnessBoost: LoudnessBoost = LoudnessBoost.MEDIUM_4DB,
    val defaultMuteWhileSolving: Boolean = true,
    val onboardingDismissed: Boolean = false
)
