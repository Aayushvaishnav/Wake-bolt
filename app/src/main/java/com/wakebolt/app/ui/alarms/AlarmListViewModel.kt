package com.wakebolt.app.ui.alarms

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wakebolt.app.data.audio.BuiltInSoundCatalog
import com.wakebolt.app.data.audio.CustomAudioImporter
import com.wakebolt.app.data.local.SettingsStore
import com.wakebolt.app.data.repository.AlarmRepository
import com.wakebolt.app.domain.alarm.AlarmScheduleCalculator
import com.wakebolt.app.domain.model.Alarm
import com.wakebolt.app.domain.model.AppSettings
import com.wakebolt.app.domain.model.CustomSound
import com.wakebolt.app.domain.model.LoudnessBoost
import com.wakebolt.app.domain.model.SoundSourceType
import com.wakebolt.app.service.AlarmRingService
import com.wakebolt.app.service.SoundPreviewPlayer
import com.wakebolt.app.util.ReliabilityHelper
import com.wakebolt.app.util.ReliabilityStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AlarmListUiState(
    val alarms: List<Alarm> = emptyList(),
    val customSounds: List<CustomSound> = emptyList(),
    val nextTriggerMillis: Long? = null,
    val sortByNextRing: Boolean = false
)

@HiltViewModel
class AlarmListViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val alarmRepository: AlarmRepository,
    private val customAudioImporter: CustomAudioImporter,
    private val soundPreviewPlayer: SoundPreviewPlayer,
    private val settingsStore: SettingsStore
) : ViewModel() {

    private val _sortByNextRing = MutableStateFlow(false)
    private val _nowTickMillis = MutableStateFlow(System.currentTimeMillis())

    val settings: StateFlow<AppSettings> = settingsStore.settings
    val playingSoundId: StateFlow<String?> = soundPreviewPlayer.playingSoundId

    private val _reliabilityStatus = MutableStateFlow(ReliabilityHelper.checkStatus(context))
    val reliabilityStatus: StateFlow<ReliabilityStatus> = _reliabilityStatus.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val uiState: StateFlow<AlarmListUiState> = combine(
        alarmRepository.alarmsFlow,
        alarmRepository.customSoundsFlow,
        _sortByNextRing,
        _nowTickMillis
    ) { alarms, customSounds, sortByNext, nowMs ->
        val nextTrigger = alarms.mapNotNull { AlarmScheduleCalculator.nextTriggerMillis(it, nowMs) }.minOrNull()
        val sorted = if (sortByNext) {
            alarms.sortedWith(
                compareBy<Alarm> {
                    AlarmScheduleCalculator.nextTriggerMillis(it, nowMs) ?: Long.MAX_VALUE
                }.thenBy { it.hour24 }.thenBy { it.minute }
            )
        } else {
            alarms
        }
        AlarmListUiState(
            alarms = sorted,
            customSounds = customSounds,
            nextTriggerMillis = nextTrigger,
            sortByNextRing = sortByNext
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AlarmListUiState()
    )

    init {
        viewModelScope.launch {
            while (isActive) {
                _nowTickMillis.value = System.currentTimeMillis()
                delay(15_000L)
            }
        }
    }

    fun refreshPermissions() {
        _reliabilityStatus.value = ReliabilityHelper.checkStatus(context)
    }

    fun dismissOnboardingBanner() {
        settingsStore.updateSettings { it.copy(onboardingDismissed = true) }
    }

    fun newAlarmTemplate(): Alarm {
        val s = settingsStore.settings.value
        val defaultTrack = BuiltInSoundCatalog.defaultTrack
        return Alarm(
            hour24 = 7,
            minute = 0,
            isEnabled = true,
            soundSourceType = SoundSourceType.BUILTIN,
            soundId = defaultTrack.id,
            soundTitle = defaultTrack.title,
            loudnessBoost = s.defaultLoudnessBoost,
            fadeInSeconds = s.defaultFadeInSeconds,
            volumeLockEnabled = s.defaultVolumeLock,
            muteWhileSolving = s.defaultMuteWhileSolving
        )
    }

    fun toggleAlarm(alarmId: Long, enabled: Boolean) {
        viewModelScope.launch {
            alarmRepository.setAlarmEnabled(alarmId, enabled)
            _nowTickMillis.value = System.currentTimeMillis()
        }
    }

    fun saveAlarm(alarm: Alarm) {
        viewModelScope.launch {
            alarmRepository.saveAlarm(alarm)
            _nowTickMillis.value = System.currentTimeMillis()
        }
    }

    fun duplicateAlarm(alarm: Alarm) {
        viewModelScope.launch {
            alarmRepository.duplicateAlarm(alarm)
            _nowTickMillis.value = System.currentTimeMillis()
        }
    }

    fun deleteAlarm(alarmId: Long) {
        viewModelScope.launch {
            alarmRepository.deleteAlarm(alarmId)
            _nowTickMillis.value = System.currentTimeMillis()
        }
    }

    fun toggleSortMode() {
        _sortByNextRing.value = !_sortByNextRing.value
    }

    fun toggleAlarmPreview(alarm: Alarm) {
        soundPreviewPlayer.togglePreview(
            soundId = alarm.soundId,
            sourceType = alarm.soundSourceType,
            customFilePath = alarm.soundFilePath,
            boost = alarm.loudnessBoost
        )
    }

    fun toggleSoundPreview(
        soundId: String,
        sourceType: SoundSourceType,
        customFilePath: String?,
        boost: LoudnessBoost
    ) {
        soundPreviewPlayer.togglePreview(soundId, sourceType, customFilePath, boost)
    }

    fun stopPreview() {
        soundPreviewPlayer.stop()
    }

    fun importCustomAudio(uri: Uri, onImported: (CustomSound) -> Unit) {
        viewModelScope.launch {
            val result = customAudioImporter.importFromUri(uri)
            result.onSuccess { sound ->
                _statusMessage.value = "Imported \"${sound.title}\""
                onImported(sound)
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Failed to import audio file"
            }
        }
    }

    fun deleteCustomSound(sound: CustomSound) {
        viewModelScope.launch {
            if (playingSoundId.value == sound.id) {
                soundPreviewPlayer.stop()
            }
            customAudioImporter.deleteCustomSound(sound)
        }
    }

    fun triggerTestAlarm(alarm: Alarm) {
        soundPreviewPlayer.stop()
        if (alarm.id > 0L) {
            AlarmRingService.startTestAlarm(context, alarm.id)
        } else {
            viewModelScope.launch {
                val id = alarmRepository.saveAlarm(alarm)
                AlarmRingService.startTestAlarm(context, id)
            }
        }
    }

    fun triggerQuickTestAlarm() {
        val target = uiState.value.alarms.firstOrNull { it.isEnabled }
            ?: uiState.value.alarms.firstOrNull()
        if (target != null) {
            triggerTestAlarm(target)
        } else {
            viewModelScope.launch {
                val id = alarmRepository.saveAlarm(newAlarmTemplate().copy(label = "Test Alarm"))
                AlarmRingService.startTestAlarm(context, id)
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    override fun onCleared() {
        soundPreviewPlayer.stop()
        super.onCleared()
    }
}
