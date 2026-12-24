package com.irfan.sokha

import android.app.Application
import android.content.ComponentCallbacks2
import com.irfan.sokha.assistant.SokhaEngine

class SokhaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Build the engine early on the main thread so TTS and speech callbacks stay on main.
        val engine = SokhaEngine.get(this)
        try { engine.scheduleBackgroundWork(engine.prefs.backgroundWorkEnabled) } catch (e: Exception) { }
    }

    /** App-level memory policy: drop caches when Android asks for memory. */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        try {
            SokhaEngine.get(this).onTrimMemory(level)
        } catch (e: Exception) {
            // Never crash the app because of a trim callback.
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        try {
            SokhaEngine.get(this).onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
        } catch (e: Exception) {
        }
    }
}