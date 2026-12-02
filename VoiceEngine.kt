package com.arvix.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale

class VoiceEngine(private val ctx: Context, private val onReady: () -> Unit = {}) {
    private var tts: TextToSpeech? = null
    private var stt: SpeechRecognizer? = null
    var ttsReady = false; private set

    init { tts = TextToSpeech(ctx) { ttsReady = it == TextToSpeech.SUCCESS; onReady() } }

    /** True only if the device really has a usable voice for this language. */
    fun hasVoice(l: Lang): Boolean {
        val r = tts?.isLanguageAvailable(Locale.forLanguageTag(l.tag)) ?: return false
        return r == TextToSpeech.LANG_AVAILABLE || r == TextToSpeech.LANG_COUNTRY_AVAILABLE || r == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE
    }
    fun sttAvailable() = SpeechRecognizer.isRecognitionAvailable(ctx)

    /** Speaks in the language of the text. Returns false (speaks nothing) if that voice is missing. */
    fun speak(text: String, speed: Float = 1f, lang: Lang = detectLang(text)): Boolean {
        if (!ttsReady || !hasVoice(lang)) return false
        tts?.language = Locale.forLanguageTag(lang.tag)
        tts?.setSpeechRate(speed)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "arvix")
        return true
    }
    fun stopSpeaking() { tts?.stop() }

    fun listen(lang: Lang, onResult: (String) -> Unit, onError: (String) -> Unit, onPartial: (String) -> Unit = {}) {
        stt?.destroy()
        val sr = SpeechRecognizer.createSpeechRecognizer(ctx)
        stt = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onResults(b: Bundle?) { onResult(b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: "") }
            override fun onPartialResults(b: Bundle?) { b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(onPartial) }
            override fun onError(e: Int) { onError("Speech error $e (7 = nothing heard; 12/13 = language not installed for speech recognition)") }
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(t: Int, b: Bundle?) {}
        })
        sr.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.tag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        })
    }
    fun release() { tts?.shutdown(); stt?.destroy() }
}
