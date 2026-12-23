package com.irfan.sokha.assistant

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Wraps Android's built-in SpeechRecognizer (free). Default language is bn-BD.
 * If Bengali is not available on the device, it retries with en-US for the rest of the session.
 * All methods must be called on the main thread.
 */
class SpeechController(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null
    private var fallbackEnglish = false
    private val handler = Handler(Looper.getMainLooper())

    fun resetForSession() {
        fallbackEnglish = false
    }

    fun cancel() {
        val r = recognizer
        recognizer = null
        if (r != null) {
            try { r.cancel() } catch (e: Exception) { }
            try { r.destroy() } catch (e: Exception) { }
        }
    }

    fun start(
        requestedTag: String,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onError: (Int) -> Unit,
        onFallback: () -> Unit,
    ) {
        cancel()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError(SpeechRecognizer.ERROR_CLIENT)
            return
        }
        val tag = if (fallbackEnglish) "en-US" else requestedTag
        val r = try { SpeechRecognizer.createSpeechRecognizer(context) } catch (e: Exception) { null }
        if (r == null) { onError(SpeechRecognizer.ERROR_CLIENT); return }
        recognizer = r
        r.setRecognitionListener(object : android.speech.RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onError(error: Int) {
                if (recognizer !== r) return
                val langMissing = error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                    error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
                if (langMissing && !fallbackEnglish && !tag.startsWith("en")) {
                    fallbackEnglish = true
                    onFallback()
                    handler.post {
                        if (recognizer === r) start(requestedTag, onPartial, onFinal, onError, onFallback)
                    }
                    return
                }
                // Final error: stop recognition now so the microphone is not held while idle.
                handler.post { if (recognizer === r) cancel() }
                onError(error)
            }

            override fun onResults(results: Bundle?) {
                if (recognizer !== r) return
                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                // Stop recognition as soon as the command is parsed: free the microphone and its memory.
                handler.post { if (recognizer === r) cancel() }
                onFinal(list?.firstOrNull().orEmpty())
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (recognizer !== r) return
                val t = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!t.isNullOrBlank()) onPartial(t)
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, tag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
        try {
            r.startListening(intent)
        } catch (e: Exception) {
            onError(SpeechRecognizer.ERROR_CLIENT)
        }
    }
}
