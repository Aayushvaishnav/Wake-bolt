package com.wakebolt.app.data.audio

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.wakebolt.app.R
import com.wakebolt.app.domain.model.BuiltInSound
import com.wakebolt.app.domain.model.SoundCategory
import com.wakebolt.app.domain.model.SoundSourceType
import java.io.File

object BuiltInSoundCatalog {

    val tracks: List<BuiltInSound> = listOf(
        BuiltInSound(
            id = "loud_11_shockwave_wakeup_drop",
            resId = R.raw.loud_11_shockwave_wakeup_drop,
            title = "Shockwave Wake-Up Drop",
            durationSeconds = 14,
            category = SoundCategory.LOUD_MUSIC
        ),
        BuiltInSound(
            id = "loud_05_hardstyle_wakeup_anthem",
            resId = R.raw.loud_05_hardstyle_wakeup_anthem,
            title = "Hardstyle Wake-Up Anthem",
            durationSeconds = 13,
            category = SoundCategory.LOUD_MUSIC
        ),
        BuiltInSound(
            id = "loud_09_cyber_railgun_pulse",
            resId = R.raw.loud_09_cyber_railgun_pulse,
            title = "Cyber Railgun Pulse",
            durationSeconds = 8,
            category = SoundCategory.LOUD_MUSIC
        ),
        BuiltInSound(
            id = "loud_08_military_bugle_reveille",
            resId = R.raw.loud_08_military_bugle_reveille,
            title = "Turbo Brass Reveille",
            durationSeconds = 10,
            category = SoundCategory.UPBEAT
        ),
        BuiltInSound(
            id = "loud_10_rooster_pan_chaos",
            resId = R.raw.loud_10_rooster_pan_chaos,
            title = "Rooster & Pan Chaos",
            durationSeconds = 8,
            category = SoundCategory.UPBEAT
        ),
        BuiltInSound(
            id = "loud_03_airhorn_stadium_blast",
            resId = R.raw.loud_03_airhorn_stadium_blast,
            title = "Airhorn Stadium Blast",
            durationSeconds = 8,
            category = SoundCategory.UPBEAT
        ),
        BuiltInSound(
            id = "loud_01_nuclear_klaxon",
            resId = R.raw.loud_01_nuclear_klaxon,
            title = "Nuclear Klaxon",
            durationSeconds = 10,
            category = SoundCategory.ALARM_TONES
        ),
        BuiltInSound(
            id = "loud_02_hyper_digital_beep",
            resId = R.raw.loud_02_hyper_digital_beep,
            title = "Hyper Digital Beep",
            durationSeconds = 8,
            category = SoundCategory.ALARM_TONES
        ),
        BuiltInSound(
            id = "loud_04_fire_bell_metal",
            resId = R.raw.loud_04_fire_bell_metal,
            title = "Metallic Fire Bell",
            durationSeconds = 8,
            category = SoundCategory.ALARM_TONES
        ),
        BuiltInSound(
            id = "loud_06_emergency_siren_sweep",
            resId = R.raw.loud_06_emergency_siren_sweep,
            title = "Emergency Siren Sweep",
            durationSeconds = 8,
            category = SoundCategory.ALARM_TONES
        ),
        BuiltInSound(
            id = "loud_07_submarine_dive_klaxon",
            resId = R.raw.loud_07_submarine_dive_klaxon,
            title = "Submarine Dive Klaxon",
            durationSeconds = 10,
            category = SoundCategory.ALARM_TONES
        )
    )

    val defaultTrack: BuiltInSound = tracks.first()

    fun findById(id: String): BuiltInSound? = tracks.firstOrNull { it.id == id }

    fun rawResourceUri(context: Context, resId: Int): Uri {
        return Uri.Builder()
            .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
            .authority(context.packageName)
            .appendPath(resId.toString())
            .build()
    }

    /**
     * Resolves a playable URI, automatically falling back to a bundled loud alarm track
     * if a custom imported file is missing or unreadable.
     */
    fun resolvePlayableUri(
        context: Context,
        sourceType: SoundSourceType,
        soundId: String,
        customFilePath: String?
    ): Pair<Uri, Boolean> {
        if (sourceType == SoundSourceType.CUSTOM && !customFilePath.isNullOrBlank()) {
            val file = File(customFilePath)
            if (file.exists() && file.canRead() && file.length() > 0L) {
                return Uri.fromFile(file) to true
            }
        }
        val builtIn = findById(soundId) ?: defaultTrack
        return rawResourceUri(context, builtIn.resId) to false
    }
}
