package com.irfan.sokha.assistant

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import com.irfan.sokha.voice.Emotion
import com.irfan.sokha.voice.EmotionPolicy
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/** Android TTS with bn-BD first and English fallback. Created once, used on the main thread. */
class TtsSpeaker(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var initializing = false
    private var onReady: (() -> Unit)? = null
    private var pendingSpeak: (() -> Unit)? = null
    private var currentId: String? = null
    private var currentDone: (() -> Unit)? = null
    private var lastLocaleTag: String = ""
    private val ids = AtomicLong(0)

    private fun initIfNeeded(callback: () -> Unit) {
        if (ready) { callback(); return }
        onReady = callback
        if (initializing) return
        initializing = true
        val engine = TextToSpeech(context.applicationContext) { status ->
            val t = tts
            if (status == TextToSpeech.SUCCESS && t != null) {
                t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) { complete(utteranceId) }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { complete(utteranceId) }
                    override fun onError(utteranceId: String?, errorCode: Int) { complete(utteranceId) }
                })
                ready = true
            }
            initializing = false
            val cb = onReady
            onReady = null
            cb?.invoke()
            val p = pendingSpeak
            pendingSpeak = null
            p?.invoke()
        }
        tts = engine
    }

    private fun complete(utteranceId: String?) {
        if (utteranceId != null && utteranceId == currentId) {
            currentId = null
            val cb = currentDone
            currentDone = null
            cb?.invoke()
        }
    }

    private fun bnLocale(): Locale? {
        val candidates = listOf(Locale("bn", "BD"), Locale("bn", "IN"), Locale("bn"))
        val t = tts ?: return null
        for (loc in candidates) {
            val avail = try { t.isLanguageAvailable(loc) } catch (e: Exception) { TextToSpeech.LANG_NOT_SUPPORTED }
            if (avail >= TextToSpeech.LANG_AVAILABLE) return loc
        }
        return null
    }

    private fun applyLocale(t: TextToSpeech, languageTag: String) {
        if (languageTag == lastLocaleTag) return
        val locale = if (languageTag.startsWith("bn")) {
            val v = bestBnVoice(t)
            if (v != null) { try { t.voice = v } catch (e: Exception) { } ; v.locale }
            else bnLocale() ?: Locale("en", "IN").let { if (isAvailable(t, it)) it else Locale.US }
        } else {
            if (isAvailable(t, Locale.US)) Locale.US else Locale.UK
        }
        try { t.language = locale } catch (e: Exception) { }
        lastLocaleTag = languageTag
    }

    private fun bestBnVoice(t: TextToSpeech): Voice? = try {
        t.voices?.filter { it.locale.language == "bn" }?.maxByOrNull { it.quality }
    } catch (e: Exception) { null }

    private fun isAvailable(t: TextToSpeech, loc: Locale): Boolean = try {
        t.isLanguageAvailable(loc) >= TextToSpeech.LANG_AVAILABLE
    } catch (e: Exception) { false }

    /** Speaks [text]. [onDone] is always called once, even on error or missing TTS engine. */
    fun speak(text: String, languageTag: String, onDone: () -> Unit) = speak(text, languageTag, Emotion.CALM, onDone)

    fun speak(text: String, languageTag: String, emotion: Emotion, onDone: () -> Unit) {
        if (!ready) {
            pendingSpeak = { speak(text, languageTag, emotion, onDone) }
            initIfNeeded { }
            return
        }
        val t = tts
        if (t == null) { onDone(); return }
        applyLocale(t, languageTag)
        val style = EmotionPolicy.style(emotion)
        try { t.setSpeechRate(style.speechRate) } catch (e: Exception) { }
        try { t.setPitch(style.pitch) } catch (e: Exception) { }
        val id = "sokha-" + ids.incrementAndGet()
        currentId = id
        currentDone = onDone
        val params = Bundle()
        val result = try {
            if (style.pauseMs > 0) t.playSilentUtterance(style.pauseMs.toLong(), TextToSpeech.QUEUE_FLUSH, "pause-$id")
            t.speak(text, TextToSpeech.QUEUE_ADD, params, id)
        } catch (e: Exception) {
            TextToSpeech.ERROR
        }
        if (result == TextToSpeech.ERROR) complete(id)
    }

    fun stop() {
        currentId = null
        currentDone = null
        pendingSpeak = null
        try { tts?.stop() } catch (e: Exception) { }
    }

    /**
     * Releases the TTS engine when it is idle (session end, low memory).
     * The next [speak] call creates a fresh engine, so the app does not hold TTS memory between sessions.
     */
    fun shutdown() {
        stop()
        onReady = null
        initializing = false
        ready = false
        lastLocaleTag = ""
        val t = tts
        tts = null
        if (t != null) {
            try { t.shutdown() } catch (e: Exception) { }
        }
    }
}
