package com.irfan.sokha

import android.app.Application
import android.content.ComponentCallbacks2
import com.irfan.sokha.assistant.SokhaEngine

class SokhaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val engine = SokhaEngine.get(this)
        try { engine.scheduleBackgroundWork(engine.prefs.backgroundWorkEnabled) } catch (e: Exception) { }
        try { com.irfan.sokha.worker.WorkScheduler.scheduleStorageClean(this, true) } catch (e: Exception) { }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        try {
            SokhaEngine.get(this).onTrimMemory(level)
        } catch (e: Exception) {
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