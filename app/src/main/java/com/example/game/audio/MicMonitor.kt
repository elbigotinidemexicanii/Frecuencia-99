package com.example.game.audio

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * Monitors real device microphone amplitude using AudioRecord during hiding sequences.
 * Falls back cleanly if permission isn't granted or hardware mic is unavailable.
 */
class MicMonitor(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onLevelChanged: (Float) -> Unit
) {
    private var monitorJob: Job? = null

    fun hasPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (!hasPermission()) return
        if (monitorJob?.isActive == true) return

        monitorJob = scope.launch(Dispatchers.IO) {
            val sr = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sr,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) return@launch

            var recorder: AudioRecord? = null
            try {
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sr,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    return@launch
                }
                recorder.startRecording()
                val buf = ShortArray(512)
                var smoothed = 0f

                while (isActive) {
                    val read = recorder.read(buf, 0, buf.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val norm = buf[i] / 32768.0
                            sumSq += norm * norm
                        }
                        val rms = sqrt(sumSq / read).toFloat()
                        // Scale sensitively so speaking/clapping spikes clearly while quiet room sits low
                        val scaled = ((rms - 0.015f) * 9.5f).coerceIn(0f, 1f)
                        smoothed = smoothed * 0.65f + scaled * 0.35f
                        onLevelChanged(smoothed)
                    }
                }
            } catch (_: Exception) {
                onLevelChanged(0f)
            } finally {
                try {
                    recorder?.stop()
                    recorder?.release()
                } catch (_: Exception) {
                }
                onLevelChanged(0f)
            }
        }
    }

    fun stop() {
        monitorJob?.cancel()
        monitorJob = null
        onLevelChanged(0f)
    }
}
