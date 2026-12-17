package com.example.ninjaduel

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.media.ToneGenerator

class SoundManager(@Suppress("UNUSED_PARAMETER") context: Context) {
    private val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 70)
    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    var enabled = true

    fun swing() { if (enabled) tone.startTone(ToneGenerator.TONE_PROP_BEEP, 60) }
    fun hit() { if (enabled) tone.startTone(ToneGenerator.TONE_PROP_NACK, 70) }
    fun jump() { if (enabled) tone.startTone(ToneGenerator.TONE_PROP_ACK, 50) }
    fun jutsu() { if (enabled) tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 130) }
    fun summon() { if (enabled) tone.startTone(ToneGenerator.TONE_CDMA_ABBR_ALERT, 180) }
    fun win() { if (enabled) tone.startTone(ToneGenerator.TONE_SUP_RINGTONE, 200) }
    fun lose() { if (enabled) tone.startTone(ToneGenerator.TONE_CDMA_SOFT_ERROR_LITE, 200) }

    fun release() {
        try { tone.release() } catch (_: Exception) {}
        try { pool.release() } catch (_: Exception) {}
    }
}
