package com.qx.dmsounds.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Plays one sound at a time on the notification stream (so it follows the notification volume),
 * ducking any music while it plays. Long files are cut off after [MAX_PLAY_MS].
 */
class SoundPlayer(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var focusRequest: AudioFocusRequest? = null
    private val stopRunnable = Runnable { stopNow() }

    private val _playing = MutableStateFlow<String?>(null)

    /** URI of the sound playing right now, or null (drives the UI's equaliser). */
    val playing: StateFlow<String?> = _playing.asStateFlow()

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    fun play(uri: Uri) {
        main.post { playNow(uri) }
    }

    fun stop() {
        main.post { stopNow() }
    }

    private fun playNow(uri: Uri) {
        stopNow()
        val mp = MediaPlayer()
        try {
            mp.setAudioAttributes(attributes)
            mp.setDataSource(appContext, uri)
            mp.setOnPreparedListener {
                requestFocus()
                it.start()
                _playing.value = uri.toString()
                main.postDelayed(stopRunnable, MAX_PLAY_MS)
            }
            mp.setOnCompletionListener { if (player === it) stopNow() }
            mp.setOnErrorListener { p, what, extra ->
                Log.w(TAG, "Playback error $what/$extra for $uri")
                if (player === p) stopNow()
                true
            }
            player = mp
            mp.prepareAsync()
        } catch (e: Exception) {
            // Typically: the file was deleted or its permission was lost.
            Log.w(TAG, "Cannot play $uri", e)
            mp.release()
            if (player === mp) player = null
        }
    }

    private fun stopNow() {
        main.removeCallbacks(stopRunnable)
        player?.let {
            runCatching { if (it.isPlaying) it.stop() }
            it.release()
        }
        player = null
        _playing.value = null
        focusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    private fun requestFocus() {
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attributes)
            .build()
        audioManager?.requestAudioFocus(request)
        focusRequest = request
    }

    private companion object {
        const val TAG = "SoundPlayer"
        const val MAX_PLAY_MS = 10_000L
    }
}
