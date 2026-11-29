package com.sandi.news.ui

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Reads text aloud with the phone's own speech engine (Samsung or Google TTS). */
object Speaker {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: String? = null

    fun speak(ctx: Context, text: String) {
        val t = tts
        if (t != null && ready) {
            t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "news")
            return
        }
        pending = text
        if (t == null) {
            tts = TextToSpeech(ctx.applicationContext) { status ->
                ready = status == TextToSpeech.SUCCESS
                if (ready) {
                    tts?.language = Locale.SIMPLIFIED_CHINESE
                    tts?.setSpeechRate(1.05f)
                    pending?.let { tts?.speak(it, TextToSpeech.QUEUE_FLUSH, null, "news") }
                    pending = null
                }
            }
        }
    }

    fun isSpeaking() = tts?.isSpeaking == true
    fun stop() { tts?.stop() }
}
