package com.irfan.sokha.service

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.irfan.sokha.assistant.SokhaEngine
import com.irfan.sokha.job.JobControl

/**
 * Listens for voice commands while a job is running. Only one recognizer is used
 * at a time: WakeWordService must be paused while this is active.
 */
object JobVoiceListener {
    @Volatile var active: Boolean = false
        private set

    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var listening = false
    private var appContext: Context? = null

    fun start(context: Context) {
        if (active) return
        active = true
        listening = true
        appContext = context.applicationContext
        // Pause wake word listener by stopping its service loop flag
        WakeWordService.jobMode = true
        handler.post { listenOnce() }
    }

    fun stop() {
        active = false
        listening = false
        try { recognizer?.stopListening() } catch (e: Exception) { }
        try { recognizer?.destroy() } catch (e: Exception) { }
        recognizer = null
        WakeWordService.jobMode = false
    }

    private fun listenOnce() {
        if (!listening || !active) return
        val ctx = appContext ?: return
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) { stop(); return }
        try { recognizer?.destroy() } catch (e: Exception) { }
        recognizer = SpeechRecognizer.createSpeechRecognizer(ctx)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: android.os.Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                handler.postDelayed({ listenOnce() }, 1200)
            }
            override fun onResults(results: android.os.Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                handleCommand(text)
                handler.postDelayed({ listenOnce() }, 800)
            }
            override fun onPartialResults(p: android.os.Bundle?) {}
            override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
        })
        try { recognizer?.startListening(intent) } catch (e: Exception) {
            handler.postDelayed({ listenOnce() }, 1500)
        }
    }

    private fun handleCommand(text: String) {
        val n = text.lowercase()
        val jc = JobControl
        when {
            n.contains("থামো") || n.contains("থামাও") || n.contains("pause") -> {
                jc.pause()
                speak("থামানো হয়েছে")
            }
            n.contains("চালিয়ে যাও") || n.contains("resume") || n.contains("চালাও") -> {
                jc.resume()
                speak("চালিয়ে যাচ্ছি")
            }
            n.contains("ওটা বাদ দাও") || n.contains("বাদ দাও") || n.contains("skip") -> {
                jc.dropCurrentStep()
                speak("এই ধাপ বাদ দিলাম")
            }
            n.contains("দ্রুত করো") || n.contains("fast") -> {
                jc.setFastMode(true)
                speak("দ্রুত মোড চালু")
            }
            n.contains("পরেরটা") || n.contains("next") -> {
                jc.dropCurrentStep()
            }
            n.contains("হ্যাঁ") || n.contains("yes") -> {
                // confirm pending
            }
            n.contains("না") || n.contains("no") -> {
                // cancel pending
            }
            n.contains("বন্ধ করো") || n.contains("stop") -> {
                jc.stop()
                speak("থামিয়ে দিলাম")
            }
            else -> {
                // Free-form: route to SokhaEngine command handler
                try {
                    val ctx = appContext ?: return
                    SokhaEngine.get(ctx).handleTextFromPopup(text)
                } catch (e: Exception) { }
            }
        }
    }

    private fun speak(text: String) {
        try {
            val ctx = appContext ?: return
            val tts = android.speech.tts.TextToSpeech(ctx) { }
            tts.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "job_voice")
        } catch (e: Exception) { }
    }
}
