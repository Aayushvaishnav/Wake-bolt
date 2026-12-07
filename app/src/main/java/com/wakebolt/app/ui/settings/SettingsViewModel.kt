package com.wakebolt.app.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import com.wakebolt.app.data.local.SettingsStore
import com.wakebolt.app.domain.model.AppSettings
import com.wakebolt.app.domain.model.LoudnessBoost
import com.wakebolt.app.domain.model.ThemeMode
import com.wakebolt.app.util.ReliabilityHelper
import com.wakebolt.app.util.ReliabilityStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsStore: SettingsStore
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsStore.settings

    private val _reliabilityStatus = MutableStateFlow(ReliabilityHelper.checkStatus(context))
    val reliabilityStatus: StateFlow<ReliabilityStatus> = _reliabilityStatus.asStateFlow()

    fun refreshPermissions() {
        _reliabilityStatus.value = ReliabilityHelper.checkStatus(context)
    }

    fun setThemeMode(mode: ThemeMode) {
        settingsStore.updateSettings { it.copy(themeMode = mode) }
    }

    fun setDefaultVolumeLock(enabled: Boolean) {
        settingsStore.updateSettings { it.copy(defaultVolumeLock = enabled) }
    }

    fun setDefaultFadeInSeconds(seconds: Int) {
        settingsStore.updateSettings { it.copy(defaultFadeInSeconds = seconds) }
    }

    fun setDefaultLoudnessBoost(boost: LoudnessBoost) {
        settingsStore.updateSettings { it.copy(defaultLoudnessBoost = boost) }
    }

    fun setDefaultMuteWhileSolving(enabled: Boolean) {
        settingsStore.updateSettings { it.copy(defaultMuteWhileSolving = enabled) }
    }

    fun dismissOnboardingBanner() {
        settingsStore.updateSettings { it.copy(onboardingDismissed = true) }
    }
}
