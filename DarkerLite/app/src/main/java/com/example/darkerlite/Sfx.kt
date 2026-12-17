package com.example.darkerlite

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** Soft chimes generated in code, so no sound files are needed. */
object Sfx {
    const val ON = 1
    const val OFF = 2
    const val DONE = 3
    const val CAR = 4

    private const val RATE = 22050
    private val cache = HashMap<Int, ShortArray>()

    private class Note(val f: Float, val startMs: Int, val durMs: Int, val amp: Float)

    private fun notesFor(kind: Int): List<Note> = when (kind) {
        ON -> listOf(Note(523.25f, 0, 700, 0.5f), Note(659.25f, 90, 700, 0.45f), Note(783.99f, 180, 900, 0.4f))
        OFF -> listOf(Note(659.25f, 0, 600, 0.45f), Note(493.88f, 120, 800, 0.45f))
        DONE -> listOf(Note(880f, 0, 450, 0.5f), Note(1318.5f, 110, 700, 0.4f))
        else -> listOf(Note(392f, 0, 800, 0.4f), Note(587.33f, 160, 900, 0.4f), Note(783.99f, 320, 1100, 0.35f))
    }

    private fun synth(notes: List<Note>): ShortArray {
        var endMs = 0
        for (n in notes) endMs = maxOf(endMs, n.startMs + n.durMs)
        val total = endMs * RATE / 1000 + RATE / 10
        val buf = FloatArray(total)
        for (n in notes) {
            val s0 = n.startMs * RATE / 1000
            val len = n.durMs * RATE / 1000
            val durSec = n.durMs / 1000f
            for (i in 0 until len) {
                val t = i / RATE.toFloat()
                val attack = min(1f, i / (0.012f * RATE))
                val decay = exp(-t * 6f / durSec)
                val v = (sin(2.0 * PI * n.f * t) + 0.22 * sin(2.0 * PI * n.f * 2.0 * t)).toFloat()
                val idx = s0 + i
                if (idx < total) buf[idx] += v * attack * decay * n.amp
            }
        }
        return ShortArray(total) { (buf[it].coerceIn(-1f, 1f) * 18000f).toInt().toShort() }
    }

    fun play(ctx: Context, kind: Int) {
        if (!Prefs.getBool(ctx, Prefs.SOUND, true)) return
        Thread {
            try {
                val data = synchronized(cache) { cache.getOrPut(kind) { synth(notesFor(kind)) } }
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val fmt = AudioFormat.Builder()
                    .setSampleRate(RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(fmt)
                    .setBufferSizeInBytes(data.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(data, 0, data.size)
                track.play()
                Thread.sleep(data.size * 1000L / RATE + 200)
                track.release()
            } catch (_: Throwable) {
            }
        }.start()
    }
}
