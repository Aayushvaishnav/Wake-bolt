package com.wakebolt.app.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.wakebolt.app.data.audio.BuiltInSoundCatalog
import com.wakebolt.app.domain.model.Alarm
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class AlarmAudioEngine(
    private val context: Context,
    private val audioManager: AudioManager,
    private val scope: CoroutineScope,
    private val onDuckChanged: (Boolean) -> Unit
) {
    private var exoPlayer: ExoPlayer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    private var fadeJob: Job? = null
    private var duckJob: Job? = null

    private var previousAlarmVolume: Int? = null
    private var targetStreamVolume: Int = 0
    private var currentFadeVolume: Float = 1.0f
    private var isDucked: Boolean = false
    private var usedFallback: Boolean = false

    @OptIn(UnstableApi::class)
    fun start(alarm: Alarm) {
        stop()
        usedFallback = false

        // 1. Configure STREAM_ALARM volume & request transient audio focus
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        previousAlarmVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
        targetStreamVolume = ((alarm.volumePercent.coerceIn(10, 100) / 100f) * maxVol)
            .roundToInt()
            .coerceIn(1, maxVol)
        enforceTargetStreamVolume()

        val platformAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        val focusReq = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(platformAttrs)
            .setWillPauseWhenDucked(false)
            .build()
        audioFocusRequest = focusReq
        audioManager.requestAudioFocus(focusReq)

        // 2. Resolve audio URI (with built-in fallback if custom file is missing)
        val (resolvedUri, isCustomFile) = BuiltInSoundCatalog.resolvePlayableUri(
            context = context,
            sourceType = alarm.soundSourceType,
            soundId = alarm.soundId,
            customFilePath = alarm.soundFilePath
        )

        val media3Attrs = androidx.media3.common.AudioAttributes.Builder()
            .setUsage(C.USAGE_ALARM)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(media3Attrs, false)
            repeatMode = Player.REPEAT_MODE_ONE
            addListener(object : Player.Listener {
                override fun onAudioSessionIdChanged(audioSessionId: Int) {
                    if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId > 0) {
                        attachAudioEffects(
                            audioSessionId = audioSessionId,
                            requestedBoostMb = alarm.loudnessBoost.millibels,
                            isCustomTrack = isCustomFile
                        )
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (usedFallback) return
                    usedFallback = true
                    // Immediate fallback to bundled emergency alarm if custom audio fails mid-stream
                    val fallbackUri = BuiltInSoundCatalog.rawResourceUri(
                        context,
                        BuiltInSoundCatalog.defaultTrack.resId
                    )
                    setMediaItem(MediaItem.fromUri(fallbackUri))
                    prepare()
                    play()
                }
            })
        }
        exoPlayer = player

        val fadeSeconds = alarm.fadeInSeconds.coerceAtLeast(0)
        currentFadeVolume = if (fadeSeconds > 0) 0.08f else 1.0f
        isDucked = false
        applyEffectivePlayerVolume()

        player.setMediaItem(MediaItem.fromUri(resolvedUri))
        player.prepare()
        player.play()

        if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET && player.audioSessionId > 0) {
            attachAudioEffects(
                audioSessionId = player.audioSessionId,
                requestedBoostMb = alarm.loudnessBoost.millibels,
                isCustomTrack = isCustomFile
            )
        }

        if (fadeSeconds > 0) {
            startFadeIn(fadeSeconds)
        }
    }

    fun enforceTargetStreamVolume() {
        if (targetStreamVolume <= 0) return
        val current = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
        if (current != targetStreamVolume) {
            runCatching {
                audioManager.setStreamVolume(AudioManager.STREAM_ALARM, targetStreamVolume, 0)
            }
        }
    }

    fun duckTemporarily(durationMs: Long = 8_000L) {
        duckJob?.cancel()
        isDucked = true
        onDuckChanged(true)
        applyEffectivePlayerVolume()
        duckJob = scope.launch(Dispatchers.Main) {
            delay(durationMs)
            isDucked = false
            onDuckChanged(false)
            applyEffectivePlayerVolume()
        }
    }

    fun stop() {
        fadeJob?.cancel()
        fadeJob = null
        duckJob?.cancel()
        duckJob = null
        isDucked = false

        runCatching {
            loudnessEnhancer?.enabled = false
            loudnessEnhancer?.release()
        }
        loudnessEnhancer = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                dynamicsProcessing?.enabled = false
                dynamicsProcessing?.release()
            }
        }
        dynamicsProcessing = null

        runCatching {
            exoPlayer?.stop()
            exoPlayer?.release()
        }
        exoPlayer = null

        audioFocusRequest?.let { req ->
            runCatching { audioManager.abandonAudioFocusRequest(req) }
        }
        audioFocusRequest = null

        previousAlarmVolume?.let { prev ->
            runCatching {
                audioManager.setStreamVolume(AudioManager.STREAM_ALARM, prev, 0)
            }
        }
        previousAlarmVolume = null
        targetStreamVolume = 0
    }

    private fun startFadeIn(fadeSeconds: Int) {
        fadeJob?.cancel()
        fadeJob = scope.launch(Dispatchers.Main) {
            val steps = (fadeSeconds * 10).coerceAtLeast(1)
            val stepDelay = (fadeSeconds * 1000L) / steps
            for (step in 1..steps) {
                val progress = step.toFloat() / steps.toFloat()
                // Smooth perceptual curve from 0.08 -> 1.0
                currentFadeVolume = 0.08f + 0.92f * (progress * progress)
                applyEffectivePlayerVolume()
                delay(stepDelay)
            }
            currentFadeVolume = 1.0f
            applyEffectivePlayerVolume()
        }
    }

    private fun applyEffectivePlayerVolume() {
        val duckFactor = if (isDucked) 0.14f else 1.0f
        exoPlayer?.volume = (currentFadeVolume * duckFactor).coerceIn(0.02f, 1.0f)
    }

    private fun attachAudioEffects(
        audioSessionId: Int,
        requestedBoostMb: Int,
        isCustomTrack: Boolean
    ) {
        // Release previous effects before attaching to a new session
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { dynamicsProcessing?.release() }
            dynamicsProcessing = null
        }

        if (requestedBoostMb <= 0) return

        // Cap pre-mastered built-in tracks at +4 dB (400 mB) to prevent clipping/crackling
        val safeBoostMb = if (isCustomTrack) {
            requestedBoostMb.coerceIn(0, 800)
        } else {
            requestedBoostMb.coerceIn(0, 400)
        }

        runCatching {
            loudnessEnhancer = LoudnessEnhancer(audioSessionId).apply {
                setTargetGain(safeBoostMb)
                enabled = true
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2,
                    false, 0,
                    false, 0,
                    false, 0,
                    true
                ).setLimiterAllChannelsTo(
                    DynamicsProcessing.Limiter(
                        true,
                        true,
                        0,
                        1.0f,
                        30.0f,
                        6.0f,
                        -1.0f,
                        0.0f
                    )
                ).build()
                dynamicsProcessing = DynamicsProcessing(0, audioSessionId, config).apply {
                    enabled = true
                }
            }
        }
    }
}
