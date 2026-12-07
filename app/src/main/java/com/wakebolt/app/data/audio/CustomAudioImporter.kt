package com.wakebolt.app.data.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.wakebolt.app.data.local.CustomSoundDao
import com.wakebolt.app.data.local.CustomSoundEntity
import com.wakebolt.app.domain.model.CustomSound
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CustomAudioImporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val customSoundDao: CustomSoundDao
) {
    private val storageDir: File
        get() = File(context.createDeviceProtectedStorageContext().filesDir, "custom_alarms").apply {
            if (!exists()) mkdirs()
        }

    suspend fun importFromUri(sourceUri: Uri): Result<CustomSound> = withContext(Dispatchers.IO) {
        runCatching {
            val rawName = queryDisplayName(sourceUri) ?: "Custom Alarm"
            val ext = rawName.substringAfterLast('.', "").lowercase()
                .takeIf { it in setOf("mp3", "wav", "ogg", "m4a", "flac", "aac", "opus") }
                ?: "audio"
            val cleanTitle = rawName.substringBeforeLast('.').ifBlank { rawName }

            val id = "custom_${UUID.randomUUID()}"
            val destFile = File(storageDir, "$id.$ext")

            val input = context.contentResolver.openInputStream(sourceUri)
                ?: throw IllegalStateException("Unable to open selected audio file.")
            input.use { inStream ->
                destFile.outputStream().use { outStream ->
                    inStream.copyTo(outStream)
                }
            }

            if (!destFile.exists() || destFile.length() == 0L) {
                destFile.delete()
                throw IllegalStateException("Imported audio file is empty.")
            }

            val durationMs = extractDurationMs(destFile.absolutePath)
            val entity = CustomSoundEntity(
                id = id,
                title = cleanTitle,
                filePath = destFile.absolutePath,
                durationMs = durationMs,
                addedAtEpochMillis = System.currentTimeMillis()
            )
            customSoundDao.insertCustomSound(entity)
            entity.toDomain()
        }
    }

    suspend fun deleteCustomSound(sound: CustomSound) = withContext(Dispatchers.IO) {
        runCatching { File(sound.filePath).delete() }
        customSoundDao.deleteCustomSoundById(sound.id)
    }

    private fun queryDisplayName(uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun extractDurationMs(path: String): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                ?: 15_000L
        } catch (_: Exception) {
            15_000L
        } finally {
            runCatching { retriever.release() }
        }
    }
}
