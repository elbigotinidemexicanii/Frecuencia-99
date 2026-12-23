package com.example.game.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import com.example.game.model.GameLanguage
import java.util.Locale

class VoiceEngine(context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                ready = status == TextToSpeech.SUCCESS
            }
        } catch (_: Exception) {
            ready = false
        }
    }

    fun speak(text: String, language: GameLanguage, isCaller: Boolean = false, muted: Boolean = false) {
        if (!ready || muted) return
        val engine = tts ?: return
        try {
            val locale = when (language) {
                GameLanguage.ES -> Locale.Builder().setLanguage("es").setRegion("ES").build()
                GameLanguage.EN -> Locale.US
                GameLanguage.PT -> Locale.Builder().setLanguage("pt").setRegion("BR").build()
            }
            engine.language = locale
            if (isCaller) {
                // Frightened higher-tension cadence for radio caller
                engine.setPitch(1.16f)
                engine.setSpeechRate(1.12f)
            } else {
                // Calm deep broadcaster host voice for protagonist
                engine.setPitch(0.86f)
                engine.setSpeechRate(0.95f)
            }
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "f99_${System.nanoTime()}")
        } catch (_: Exception) {
        }
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        ready = false
    }
}
