package com.wakebolt.app.data.local

import android.content.Context
import android.content.SharedPreferences
import com.wakebolt.app.domain.model.AppSettings
import com.wakebolt.app.domain.model.LoudnessBoost
import com.wakebolt.app.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences = context
        .createDeviceProtectedStorageContext()
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun loadSettings(): AppSettings {
        val themeName = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        val boostMb = prefs.getInt(KEY_DEFAULT_LOUDNESS_BOOST, LoudnessBoost.MEDIUM_4DB.millibels)
        return AppSettings(
            themeMode = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.SYSTEM),
            defaultVolumeLock = prefs.getBoolean(KEY_DEFAULT_VOLUME_LOCK, true),
            defaultFadeInSeconds = prefs.getInt(KEY_DEFAULT_FADE_IN_SECONDS, 0),
            defaultLoudnessBoost = LoudnessBoost.entries.firstOrNull { it.millibels == boostMb }
                ?: LoudnessBoost.MEDIUM_4DB,
            defaultMuteWhileSolving = prefs.getBoolean(KEY_DEFAULT_MUTE_WHILE_SOLVING, true),
            onboardingDismissed = prefs.getBoolean(KEY_ONBOARDING_DISMISSED, false)
        )
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        prefs.edit()
            .putString(KEY_THEME_MODE, updated.themeMode.name)
            .putBoolean(KEY_DEFAULT_VOLUME_LOCK, updated.defaultVolumeLock)
            .putInt(KEY_DEFAULT_FADE_IN_SECONDS, updated.defaultFadeInSeconds)
            .putInt(KEY_DEFAULT_LOUDNESS_BOOST, updated.defaultLoudnessBoost.millibels)
            .putBoolean(KEY_DEFAULT_MUTE_WHILE_SOLVING, updated.defaultMuteWhileSolving)
            .putBoolean(KEY_ONBOARDING_DISMISSED, updated.onboardingDismissed)
            .apply()
        _settings.value = updated
    }

    companion object {
        private const val PREFS_NAME = "wakebolt_settings_de"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DEFAULT_VOLUME_LOCK = "default_volume_lock"
        private const val KEY_DEFAULT_FADE_IN_SECONDS = "default_fade_in_seconds"
        private const val KEY_DEFAULT_LOUDNESS_BOOST = "default_loudness_boost"
        private const val KEY_DEFAULT_MUTE_WHILE_SOLVING = "default_mute_while_solving"
        private const val KEY_ONBOARDING_DISMISSED = "onboarding_dismissed"
    }
}
