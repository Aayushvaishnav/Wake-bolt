package com.wakebolt.app.service

import android.content.Context
import android.media.audiofx.LoudnessEnhancer
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.wakebolt.app.data.audio.BuiltInSoundCatalog
import com.wakebolt.app.domain.model.LoudnessBoost
import com.wakebolt.app.domain.model.SoundSourceType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SoundPreviewPlayer @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var player: ExoPlayer? = null
    private var enhancer: LoudnessEnhancer? = null

    private val _playingSoundId = MutableStateFlow<String?>(null)
    val playingSoundId: StateFlow<String?> = _playingSoundId.asStateFlow()

    @OptIn(UnstableApi::class)
    fun togglePreview(
        soundId: String,
        sourceType: SoundSourceType,
        customFilePath: String?,
        boost: LoudnessBoost = LoudnessBoost.OFF
    ) {
        if (_playingSoundId.value == soundId) {
            stop()
            return
        }
        stop()

        val (uri, isCustom) = BuiltInSoundCatalog.resolvePlayableUri(
            context = context,
            sourceType = sourceType,
            soundId = soundId,
            customFilePath = customFilePath
        )

        val attrs = androidx.media3.common.AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exo = ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(attrs, true)
            repeatMode = Player.REPEAT_MODE_ONE
            addListener(object : Player.Listener {
                override fun onAudioSessionIdChanged(audioSessionId: Int) {
                    if (boost.millibels > 0 && audioSessionId > 0) {
                        val safeMb = if (isCustom) boost.millibels else minOf(boost.millibels, 400)
                        runCatching {
                            enhancer?.release()
                            enhancer = LoudnessEnhancer(audioSessionId).apply {
                                setTargetGain(safeMb)
                                enabled = true
                            }
                        }
                    }
                }

                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    stop()
                }
            })
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            play()
        }
        player = exo
        _playingSoundId.value = soundId
    }

    fun stop() {
        runCatching {
            enhancer?.enabled = false
            enhancer?.release()
        }
        enhancer = null
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
        _playingSoundId.value = null
    }
}
