package com.irfan.sokha.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * The "Sokha Controls" accessibility service.
 * It does no work in onAccessibilityEvent: the screen tree is read on demand only,
 * when the assistant needs it. That keeps it light on 2 GB RAM phones.
 */
class SokhaAccessibilityService : AccessibilityService() {
    companion object {
        @Volatile
        var instance: SokhaAccessibilityService? = null
            private set
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally empty: on-demand reading only.
    }

    override fun onInterrupt() {
        // Nothing to interrupt.
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (instance === this) instance = null
        com.irfan.sokha.assistant.UiAutomation.release()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        com.irfan.sokha.assistant.UiAutomation.release()
        super.onDestroy()
    }
}
