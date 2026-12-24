package com.irfan.sokha.assistant

import android.content.Context
import com.irfan.sokha.apps.AppTriggerPolicy
import com.irfan.sokha.apps.PlannedStep

class AppController(private val context: Context) {

    private val device = DeviceController(context)

    fun openApp(query: String, packageName: String? = null): Boolean {
        return try { device.launchApp(query, packageName) } catch (e: Exception) { false }
    }

    fun tapText(text: String): Boolean {
        return try { UiAutomation.tapText(text) } catch (e: Exception) { false }
    }

    fun typeInto(text: String): Boolean {
        return try { UiAutomation.typeIntoFocused(text) } catch (e: Exception) { false }
    }

    fun scroll(direction: String): Boolean {
        return try { UiAutomation.scroll(direction) } catch (e: Exception) { false }
    }

    fun back(): Boolean {
        return try { UiAutomation.global(AccessibilityGlobal.BACK) } catch (e: Exception) { false }
    }

    fun home(): Boolean {
        return try { UiAutomation.global(AccessibilityGlobal.HOME) } catch (e: Exception) { false }
    }

    fun waitForText(text: String, timeoutMs: Long = 5000): Boolean {
        return try {
            val end = System.currentTimeMillis() + timeoutMs
            while (System.currentTimeMillis() < end) {
                val snap = UiAutomation.snapshot()
                val found = snap?.nodes?.any { it.text.contains(text, true) || it.desc.contains(text, true) } == true
                if (found) return true
                Thread.sleep(300)
            }
            false
        } catch (e: Exception) {
            false
        }
    }

    /** Captures one on-demand screenshot as base64 JPEG when MediaProjection is active. */
    suspend fun screenshot(): String? {
        return try {
            if (!ScreenCaptureManager.isActive) return null
            ScreenCaptureManager.captureJpegBase64(VisionPolicy.MAX_WIDTH, VisionPolicy.JPEG_QUALITY)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun screenshotBase64(): String? = screenshot()

    fun hasScreenCapture(): Boolean = ScreenCaptureManager.isActive

    fun screenCapturePermissionMessage(lang: String = "bn"): String =
        VisionPolicy.permissionMessage(lang)

    /** Runs a small list of step strings in the given app. */
    fun runInApp(packageName: String?, steps: List<String>): String {
        return try {
            if (packageName != null) {
                val ok = device.launchApp(packageName, packageName)
                if (!ok) return "অ্যাপ খোলা যায়নি।"
            }
            Thread.sleep(1200)
            for (raw in steps) {
                val step = AppTriggerPolicy.parseStep(raw) ?: continue
                when (step) {
                    is PlannedStep.Tap -> UiAutomation.tapText(step.text)
                    is PlannedStep.Type -> UiAutomation.typeIntoFocused(step.text)
                    is PlannedStep.Wait -> Thread.sleep(step.ms)
                    is PlannedStep.Scroll -> UiAutomation.scroll(step.direction)
                    PlannedStep.Back -> UiAutomation.global(AccessibilityGlobal.BACK)
                    PlannedStep.Home -> UiAutomation.global(AccessibilityGlobal.HOME)
                }
                Thread.sleep(400)
            }
            "কাজ শেষ।"
        } catch (e: Exception) {
            "কাজ করা যায়নি।"
        }
    }

    fun runSteps(steps: List<String>): String = runInApp(null, steps)

    fun doInApp(app: String, task: String): String {
        return try {
            val pkg = com.irfan.sokha.assistant.AppCatalog.packageFor(app)
            // try to interpret task as steps if contains newlines/colons; else just open
            val steps = task.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            if (steps.size > 1) runInApp(pkg, steps)
            else {
                if (pkg != null) device.launchApp(app, pkg)
                "‘$app’ খুলেছি।"
            }
        } catch (e: Exception) {
            "কাজ করা যায়নি।"
        }
    }
}


// aliases
typealias GenericAppController = AppController
typealias AppControlHelper = AppController
