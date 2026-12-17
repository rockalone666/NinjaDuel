package com.example.ninjaduel

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.media.ToneGenerator
import android.media.AudioManager
import kotlin.random.Random

/**
 * Efek suara sederhana tanpa file audio eksternal.
 * - ToneGenerator untuk beep/efek dasar (pasti jalan di sebagian besar device)
 * - SoundPool disiapkan untuk pengembangan jika nanti mau menambah file wav/mp3
 */
class SoundManager(context: Context) {
    private val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 80)
    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    var enabled: Boolean = true

    fun playAttack() {
        if (!enabled) return
        tone.startTone(ToneGenerator.TONE_PROP_BEEP, 90)
    }

    fun playJutsu() {
        if (!enabled) return
        tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 140)
    }

    fun playSummon() {
        if (!enabled) return
        tone.startTone(ToneGenerator.TONE_CDMA_ABBR_ALERT, 180)
    }

    fun playHeal() {
        if (!enabled) return
        tone.startTone(ToneGenerator.TONE_PROP_ACK, 120)
    }

    fun playHit() {
        if (!enabled) return
        tone.startTone(ToneGenerator.TONE_PROP_NACK, 80)
    }

    fun playWin() {
        if (!enabled) return
        tone.startTone(ToneGenerator.TONE_SUP_RINGTONE, 180)
    }

    fun playLose() {
        if (!enabled) return
        tone.startTone(ToneGenerator.TONE_CDMA_SOFT_ERROR_LITE, 220)
    }

    fun playTick() {
        if (!enabled) return
        // variasi kecil agar tidak membosankan
        if (Random.nextBoolean()) tone.startTone(ToneGenerator.TONE_PROP_BEEP, 50)
    }

    fun release() {
        try { tone.release() } catch (_: Exception) {}
        try { soundPool.release() } catch (_: Exception) {}
    }
}
