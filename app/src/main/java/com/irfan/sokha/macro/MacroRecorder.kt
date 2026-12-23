package com.irfan.sokha.macro

import android.content.Context
import com.irfan.sokha.service.SokhaAccessibilityService
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Records taps and screens for up to 2 minutes while the accessibility service is on.
 * Saves the recorded macro as a named JSON file in the app's private storage.
 */
class MacroRecorder(private val context: Context) {

    data class RecordedStep(val type: String, val value: String, val delayMs: Long)

    private val recorded = mutableListOf<RecordedStep>()
    private var startTime = 0L
    private var recording = false
    private var currentPackage = ""

    fun start(packageName: String) {
        recorded.clear()
        startTime = System.currentTimeMillis()
        recording = true
        currentPackage = packageName
    }

    fun stop() { recording = false }

    fun isRecording(): Boolean = recording

    fun recordTap(text: String, delayMs: Long = 500) {
        if (!recording) return
        if (System.currentTimeMillis() - startTime > MacroPolicy.MAX_RECORD_MS) { stop(); return }
        recorded.add(RecordedStep("tap_text", text, delayMs))
    }

    fun recordWait(ms: Long) {
        if (!recording) return
        recorded.add(RecordedStep("wait", ms.toString(), ms))
    }

    fun save(name: String): File {
        val arr = JSONArray()
        for (s in recorded) {
            arr.put(JSONObject().put("type", s.type).put("value", s.value).put("delayMs", s.delayMs))
        }
        val obj = JSONObject().put("name", name).put("package", currentPackage).put("steps", arr)
        val dir = File(context.filesDir, "macros").also { it.mkdirs() }
        val file = File(dir, "$name.json")
        file.writeText(obj.toString())
        return file
    }

    fun steps(): List<RecordedStep> = recorded.toList()
}
