package com.example.data

import android.content.Context
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.media.RingtoneManager
import android.net.Uri
import android.provider.OpenableColumns
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AlarmSoundOption(
    val uriString: String,
    val title: String,
    val source: SoundSource,
    val subtitle: String = "",
    val customSoundId: Long? = null,
    val durationMs: Long = 0L
)

object SoundCatalog {

    fun getBuiltInSounds(context: Context): List<AlarmSoundOption> {
        val base = "android.resource://${context.packageName}/"
        return listOf(
            AlarmSoundOption(
                uriString = "$base${R.raw.tone_dawn_horizon}",
                title = "Dawn Horizon",
                source = SoundSource.BUILTIN,
                subtitle = "Warm rising chime pad"
            ),
            AlarmSoundOption(
                uriString = "$base${R.raw.tone_warm_marimba}",
                title = "Warm Marimba",
                source = SoundSource.BUILTIN,
                subtitle = "Soft acoustic arpeggio"
            ),
            AlarmSoundOption(
                uriString = "$base${R.raw.tone_soft_chimes}",
                title = "Soft Chimes",
                source = SoundSource.BUILTIN,
                subtitle = "Airy harmonic bells"
            ),
            AlarmSoundOption(
                uriString = "$base${R.raw.tone_crisp_bell}",
                title = "Crisp Bell",
                source = SoundSource.BUILTIN,
                subtitle = "Clear double-ping alert"
            )
        )
    }

    fun defaultSound(context: Context): AlarmSoundOption = getBuiltInSounds(context).first()

    suspend fun loadSystemAlarmSounds(context: Context): List<AlarmSoundOption> =
        withContext(Dispatchers.IO) {
            val results = mutableListOf<AlarmSoundOption>()
            val manager = RingtoneManager(context).apply {
                setType(RingtoneManager.TYPE_ALARM)
            }
            var cursor: Cursor? = null
            try {
                cursor = manager.cursor
                if (cursor != null && cursor.moveToFirst()) {
                    do {
                        val pos = cursor.position
                        val uri = runCatching { manager.getRingtoneUri(pos) }.getOrNull() ?: continue
                        val uriStr = uri.toString()
                        if (uriStr.isBlank()) continue
                        val title = runCatching {
                            cursor.getString(RingtoneManager.TITLE_COLUMN_INDEX)
                        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "System Alarm ${pos + 1}"
                        results.add(
                            AlarmSoundOption(
                                uriString = uriStr,
                                title = title,
                                source = SoundSource.SYSTEM,
                                subtitle = "Device alarm ringtone"
                            )
                        )
                    } while (cursor.moveToNext())
                }
            } catch (_: Exception) {
                // Gracefully fallback if device exposes no system alarm cursor
            } finally {
                runCatching { cursor?.close() }
            }
            results
        }

    suspend fun extractAudioMetadata(context: Context, uri: Uri): Pair<String, Long> =
        withContext(Dispatchers.IO) {
            var displayName = "Custom Sound"
            runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val raw = c.getString(idx)
                            if (!raw.isNullOrBlank()) {
                                displayName = raw.substringBeforeLast('.')
                            }
                        }
                    }
                }
            }
            var durationMs = 0L
            val retriever = MediaMetadataRetriever()
            runCatching {
                retriever.setDataSource(context, uri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
            }
            runCatching { retriever.release() }
            displayName to durationMs
        }

    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "Audio file"
        val totalSec = (durationMs / 1000L).toInt()
        val mins = totalSec / 60
        val secs = totalSec % 60
        return if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
    }
}
