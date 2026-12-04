package com.example.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SoundPreviewPlayer(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null

    private val _playingUri = MutableStateFlow<String?>(null)
    val playingUri: StateFlow<String?> = _playingUri.asStateFlow()

    fun togglePreview(uriString: String) {
        if (_playingUri.value == uriString) {
            stop()
            return
        }
        stop()
        val player = MediaPlayer()
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        player.setAudioAttributes(attrs)

        val started = runCatching {
            player.setDataSource(context, Uri.parse(uriString))
            player.setOnCompletionListener {
                stop()
            }
            player.prepare()
            player.start()
            true
        }.getOrDefault(false)

        if (started) {
            mediaPlayer = player
            _playingUri.value = uriString
        } else {
            runCatching { player.release() }
            _playingUri.value = null
        }
    }

    fun stop() {
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        mediaPlayer = null
        _playingUri.value = null
    }
}
