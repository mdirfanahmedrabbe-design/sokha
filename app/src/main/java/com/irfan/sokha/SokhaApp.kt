package com.irfan.sokha

import android.app.Application
import com.irfan.sokha.assistant.SokhaEngine

class SokhaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Build the engine early on the main thread so TTS and speech callbacks stay on main.
        SokhaEngine.get(this)
    }
}
