package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.data.WeaponCategory
import com.example.game.data.WeaponSpec
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Low-latency procedural PCM sound synthesizer so gunshots, explosions,
 * zombie screams, headshots, reloads and weather work with zero external files.
 */
class SoundEngine {
    private val sampleRate = 22050
    private val executor = Executors.newFixedThreadPool(3)
    @Volatile var sfxEnabled: Boolean = true
    @Volatile var ambienceEnabled: Boolean = true

    private fun playSamples(samples: ShortArray, gain: Float = 0.85f) {
        if (!sfxEnabled) return
        executor.execute {
            runCatching {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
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
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.setVolume(gain)
                track.play()
                Thread.sleep((samples.size * 1000L / sampleRate) + 40L)
                track.stop()
                track.release()
            }
        }
    }

    fun playWeaponFire(spec: WeaponSpec) {
        if (!sfxEnabled) return
        val samples = when {
            spec.isMelee -> synthMelee()
            spec.isFlame -> synthNoiseBurst(0.11f, 0.25f, 450f, 0.45f)
            spec.meshStyle == com.example.game.data.WeaponMeshStyle.CROSSBOW ->
                synthToneNoise(0.12f, 240f, 95f, 0.25f)
            spec.category == WeaponCategory.PISTOL ->
                synthGunshot(0.14f, 180f, 55f, 0.85f, 14f)
            spec.id == "shotgun" ->
                synthGunshot(0.28f, 115f, 32f, 1.0f, 7.5f)
            spec.id == "sniper" ->
                synthGunshot(0.32f, 150f, 28f, 1.0f, 6.5f)
            spec.id == "lmg" ->
                synthGunshot(0.13f, 165f, 46f, 0.9f, 12f)
            else ->
                synthGunshot(0.15f, 210f, 62f, 0.85f, 11f)
        }
        playSamples(samples, 0.72f)
    }

    fun playReload() {
        val len = (sampleRate * 0.14f).toInt()
        val buf = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val click1 = exp(-t * 90f) * sin(2.0 * PI * 980 * t).toFloat()
            val click2 = if (t > 0.08f) exp(-(t - 0.08f) * 110f) * sin(2.0 * PI * 1450 * (t - 0.08f)).toFloat() else 0f
            buf[i] = ((click1 + click2) * 0.5f * 32000).toInt().coerceIn(-32767, 32767).toShort()
        }
        playSamples(buf, 0.55f)
    }

    fun playHeadshot() {
        val len = (sampleRate * 0.12f).toInt()
        val buf = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 32f)
            val ping = sin(2.0 * PI * 1950 * t).toFloat() * 0.55f +
                sin(2.0 * PI * 2820 * t).toFloat() * 0.25f +
                (Random.nextFloat() * 2f - 1f) * exp(-t * 55f) * 0.35f
            buf[i] = (ping * env * 28000).toInt().coerceIn(-32767, 32767).toShort()
        }
        playSamples(buf, 0.65f)
    }

    fun playExplosion() {
        val len = (sampleRate * 0.68f).toInt()
        val buf = ShortArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 4.2f)
            val white = Random.nextFloat() * 2f - 1f
            lp += (white - lp) * 0.14f
            val sub = sin(2.0 * PI * (68f - t * 40f).coerceAtLeast(24f) * t).toFloat()
            val v = (lp * 1.4f + sub * 0.7f) * env
            buf[i] = (v * 31000).toInt().coerceIn(-32767, 32767).toShort()
        }
        playSamples(buf, 0.9f)
    }

    fun playThunder() {
        if (!ambienceEnabled) return
        val len = (sampleRate * 1.2f).toInt()
        val buf = ShortArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 2.1f) * (0.7f + 0.3f * sin(2.0 * PI * 4.5 * t).toFloat())
            val white = Random.nextFloat() * 2f - 1f
            lp += (white - lp) * 0.05f
            buf[i] = (lp * 2.3f * env * 26000).toInt().coerceIn(-32767, 32767).toShort()
        }
        playSamples(buf, 0.45f)
    }

    fun playZombieScream() {
        val len = (sampleRate * 0.42f).toInt()
        val buf = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 3.8f)
            val f = 540f + sin(2.0 * PI * 19 * t).toFloat() * 80f - t * 320f
            val s = sin(2.0 * PI * f * t).toFloat() * 0.5f +
                (Random.nextFloat() * 2f - 1f) * 0.28f
            buf[i] = (s * env * 25000).toInt().coerceIn(-32767, 32767).toShort()
        }
        playSamples(buf, 0.55f)
    }

    fun playLootPickup() {
        val len = (sampleRate * 0.16f).toInt()
        val buf = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val freq = if (t < 0.07f) 660f else 990f
            val env = exp(-(t % 0.08f) * 28f)
            buf[i] = (sin(2.0 * PI * freq * t) * env * 19000).toInt().toShort()
        }
        playSamples(buf, 0.48f)
    }

    fun playPlayerHit() {
        playSamples(synthGunshot(0.18f, 95f, 38f, 0.7f, 12f), 0.72f)
    }

    private fun synthGunshot(duration: Float, f0: Float, f1: Float, noiseMix: Float, decay: Float): ShortArray {
        val len = (sampleRate * duration).toInt()
        val buf = ShortArray(len)
        var phase = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * decay)
            val freq = f0 + (f1 - f0) * (t / duration)
            phase += (2.0 * PI * freq / sampleRate).toFloat()
            val punch = sin(phase) * (1f - noiseMix * 0.55f)
            val crack = (Random.nextFloat() * 2f - 1f) * noiseMix * exp(-t * decay * 1.35f)
            val v = (punch + crack).coerceIn(-1f, 1f) * env
            buf[i] = (v * 30000).toInt().toShort()
        }
        return buf
    }

    private fun synthMelee(): ShortArray = synthNoiseBurst(0.16f, 0.55f, 900f, 0.65f)

    private fun synthNoiseBurst(duration: Float, mix: Float, toneHz: Float, vol: Float): ShortArray {
        val len = (sampleRate * duration).toInt()
        val buf = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = sin(PI * (t / duration)).toFloat()
            val v = ((Random.nextFloat() * 2f - 1f) * mix + sin(2.0 * PI * toneHz * t).toFloat() * (1f - mix)) * env * vol
            buf[i] = (v * 26000).toInt().coerceIn(-32767, 32767).toShort()
        }
        return buf
    }

    private fun synthToneNoise(duration: Float, f0: Float, f1: Float, noiseAmt: Float): ShortArray {
        val len = (sampleRate * duration).toInt()
        val buf = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 16f)
            val f = f0 + (f1 - f0) * (t / duration)
            val v = (sin(2.0 * PI * f * t).toFloat() * 0.7f + (Random.nextFloat() * 2f - 1f) * noiseAmt) * env
            buf[i] = (v * 28000).toInt().coerceIn(-32767, 32767).toShort()
        }
        return buf
    }

    fun shutdown() {
        executor.shutdownNow()
    }
}
