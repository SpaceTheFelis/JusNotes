package com.jusdots.jusnotes.utils

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** A tiny offline synthesized meow-like chirp for the version-tap easter egg. */
object MeowSound {
    fun play() {
        val sampleRate = 22050
        val durationSeconds = 0.48
        val sampleCount = (sampleRate * durationSeconds).toInt()
        val samples = ShortArray(sampleCount)
        for (i in samples.indices) {
            val t = i.toDouble() / sampleRate
            val progress = t / durationSeconds
            val frequency = 760.0 - 350.0 * progress + 38.0 * sin(2.0 * PI * 6.0 * t)
            val attack = (t / 0.035).coerceIn(0.0, 1.0)
            val release = ((durationSeconds - t) / 0.12).coerceIn(0.0, 1.0)
            val wobble = 1.0 + 0.08 * sin(2.0 * PI * 5.2 * t)
            val tone = sin(2.0 * PI * frequency * t) +
                0.42 * sin(2.0 * PI * frequency * 2.1 * t) +
                0.12 * sin(2.0 * PI * frequency * 3.2 * t)
            val envelope = attack * release * exp(-0.8 * progress) * wobble
            samples[i] = (tone * envelope * 7000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
        track.write(samples, 0, samples.size)
        track.setNotificationMarkerPosition(samples.size)
        track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
            override fun onMarkerReached(audioTrack: AudioTrack) {
                audioTrack.release()
            }

            override fun onPeriodicNotification(audioTrack: AudioTrack) = Unit
        })
        track.play()
    }
}
