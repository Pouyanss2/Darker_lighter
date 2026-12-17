package com.ss2.cyrus.audio
import android.content.Context
import android.media.*
import com.ss2.cyrus.R

class Player(context: Context) {
    private val manager = context.getSystemService(AudioManager::class.java)
    private val media = MediaPlayer.create(context, R.raw.theme).apply { isLooping = true }
    var onStop: () -> Unit = {}
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setOnAudioFocusChangeListener { if (it < 0) pause() }.build()
    fun play(): Boolean {
        if (manager.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
        media.start(); return true
    }
    fun pause() { if (media.isPlaying) media.pause(); manager.abandonAudioFocusRequest(focus); onStop() }
    fun volume(v: Float) = media.setVolume(v, v)
    fun release() = media.release()
}
