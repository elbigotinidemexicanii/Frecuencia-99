package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural stereo horror sound engine using AudioTrack.
 * Supports:
 *  - Cold basement ambient drone + fluorescent hum + wind
 *  - Binaural stereo panning + phase-inverted eerie whisper layer for headphone wearers
 *  - Radio static hiss & tuning tone
 *  - One-shot SFX: knock, glass break, footsteps, hammer nail, click, heartbeat, eat/drink
 */
class SoundEngine(private val scope: CoroutineScope) {

    private var ambientJob: Job? = null
    private var audioTrack: AudioTrack? = null

    @Volatile
    var musicMuted: Boolean = false

    @Volatile
    var inverseHeadphoneAudio: Boolean = true

    @Volatile
    var radioStaticLevel: Float = 0f

    @Volatile
    var tensionLevel: Float = 0f // 0..1 intensifies heartbeat & dark drone

    private val sampleRate = 22050

    fun startAmbient() {
        if (ambientJob?.isActive == true) return
        ambientJob = scope.launch(Dispatchers.Default) {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormatBuilderCompat.build(sampleRate)
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            audioTrack = track
            try {
                track.play()
                val samplesPerChunk = 1024
                val buffer = ShortArray(samplesPerChunk * 2)
                var phase1 = 0.0
                var phase2 = 0.0
                var phaseLfo = 0.0
                var noiseFilter = 0.0
                val rng = Random(99)

                while (isActive) {
                    val muted = musicMuted
                    val inv = inverseHeadphoneAudio
                    val staticAmt = radioStaticLevel.coerceIn(0f, 1f)
                    val tension = tensionLevel.coerceIn(0f, 1f)

                    for (i in 0 until samplesPerChunk) {
                        phase1 += (2.0 * PI * 48.0) / sampleRate
                        phase2 += (2.0 * PI * 72.5) / sampleRate
                        phaseLfo += (2.0 * PI * (0.14 + tension * 0.25)) / sampleRate

                        val white = rng.nextDouble() * 2.0 - 1.0
                        noiseFilter = noiseFilter * 0.92 + white * 0.08

                        val drone = if (muted) 0.0 else (
                            sin(phase1) * (0.09 + tension * 0.07) +
                                sin(phase2) * (0.05 + sin(phaseLfo) * 0.025) +
                                noiseFilter * (0.08 + tension * 0.08)
                            )
                        val hiss = white * staticAmt * 0.16

                        // Inverse binaural stereo phase inversion creates eerie out-of-head headphone feeling!
                        val leftVal = (drone + hiss) * (1.0 + sin(phaseLfo) * 0.15)
                        val rightBase = if (inv) -drone * 0.92 + hiss * 0.7 else drone * 0.95 + hiss * 0.95
                        val rightVal = rightBase * (1.0 - sin(phaseLfo) * 0.15)

                        buffer[i * 2] = (leftVal.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                        buffer[i * 2 + 1] = (rightVal.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                    }
                    track.write(buffer, 0, buffer.size)
                }
            } catch (_: Exception) {
                // Gracefully exit if audio device unavailable in container
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {
                }
                audioTrack = null
            }
        }
    }

    fun stopAmbient() {
        ambientJob?.cancel()
        ambientJob = null
    }

    fun playKnock(panLeftRight: Float = 0f) = playOneShot(0.45f, panLeftRight) { t, _ ->
        val hit1 = if (t < 0.08f) sin(t * 2.0 * PI * 95.0) * exp(-t * 42.0) else 0.0
        val hit2 = if (t in 0.18f..0.28f) sin((t - 0.18f) * 2.0 * PI * 86.0) * exp(-(t - 0.18f) * 38.0) else 0.0
        (hit1 + hit2) * 0.85
    }

    fun playGlassBreak() = playOneShot(0.7f) { t, rng ->
        val env = exp(-t * 5.2)
        val chime = sin(t * 2.0 * PI * 2400.0) * exp(-t * 14.0) * 0.35 +
            sin(t * 2.0 * PI * 3750.0) * exp(-t * 19.0) * 0.25
        ((rng.nextDouble() * 2.0 - 1.0) * 0.75 * env) + chime
    }

    fun playHammerStrike() = playOneShot(0.32f) { t, rng ->
        val metal = sin(t * 2.0 * PI * 520.0) * exp(-t * 28.0) * 0.55
        val wood = sin(t * 2.0 * PI * 140.0) * exp(-t * 22.0) * 0.75
        val crack = (rng.nextDouble() * 2.0 - 1.0) * exp(-t * 35.0) * 0.45
        metal + wood + crack
    }

    fun playClick() = playOneShot(0.08f) { t, rng ->
        (sin(t * 2.0 * PI * 1400.0) + (rng.nextDouble() - 0.5)) * exp(-t * 65.0) * 0.45
    }

    fun playHeartbeat() = playOneShot(0.55f) { t, _ ->
        val lub = if (t < 0.15f) sin(t * 2.0 * PI * 58.0) * exp(-t * 24.0) else 0.0
        val dub = if (t in 0.20f..0.38f) sin((t - 0.20f) * 2.0 * PI * 48.0) * exp(-(t - 0.20f) * 26.0) * 0.7 else 0.0
        (lub + dub) * 0.9
    }

    fun playFootstep(pan: Float = 0f) = playOneShot(0.18f, pan) { t, rng ->
        val thud = sin(t * 2.0 * PI * 76.0) * exp(-t * 30.0) * 0.55
        val scuff = (rng.nextDouble() * 2.0 - 1.0) * exp(-t * 22.0) * 0.25
        thud + scuff
    }

    private fun playOneShot(
        durationSec: Float,
        pan: Float = 0f,
        gen: (t: Float, rng: Random) -> Double
    ) {
        if (musicMuted && tensionLevel < 0.4f) return
        scope.launch(Dispatchers.Default) {
            try {
                val total = (sampleRate * durationSec).toInt().coerceAtLeast(256)
                val buf = ShortArray(total * 2)
                val rng = Random(System.nanoTime())
                val lGain = ((1f - pan) * 0.5f).coerceIn(0.15f, 1.0f)
                val rGain = ((1f + pan) * 0.5f).coerceIn(0.15f, 1.0f)
                for (i in 0 until total) {
                    val t = i.toFloat() / sampleRate
                    val s = gen(t, rng).coerceIn(-0.98, 0.98)
                    val invSign = if (inverseHeadphoneAudio && pan != 0f) -1.0 else 1.0
                    buf[i * 2] = (s * lGain * Short.MAX_VALUE).toInt().toShort()
                    buf[i * 2 + 1] = (s * rGain * invSign * Short.MAX_VALUE).toInt().toShort()
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(AudioFormatBuilderCompat.build(sampleRate))
                    .setBufferSizeInBytes(buf.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(buf, 0, buf.size)
                track.play()
                kotlinx.coroutines.delay((durationSec * 1000).toLong() + 120)
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    private object AudioFormatBuilderCompat {
        fun build(sr: Int): AudioFormat = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sr)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()
    }
}
