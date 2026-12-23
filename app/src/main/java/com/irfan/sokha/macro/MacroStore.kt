package com.irfan.sokha.macro

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class MacroStore(private val context: Context) {
    private val dir = File(context.filesDir, "macros").also { it.mkdirs() }

    init { ensureTemplates() }

    fun list(): List<MacroPolicy.Macro> {
        val result = mutableListOf<MacroPolicy.Macro>()
        for (f in dir.listFiles() ?: emptyArray()) {
            if (!f.name.endsWith(".json")) continue
            try {
                val obj = JSONObject(f.readText())
                val name = obj.optString("name")
                val pkg = obj.optString("package")
                val arr = obj.optJSONArray("steps") ?: JSONArray()
                val steps = mutableListOf<MacroPolicy.Step>()
                for (i in 0 until arr.length()) {
                    val s = arr.optJSONObject(i) ?: continue
                    steps.add(MacroPolicy.Step(s.optString("type"), s.optString("value"), s.optLong("delayMs", 500)))
                }
                result.add(MacroPolicy.Macro(name, pkg, steps))
            } catch (e: Exception) { }
        }
        return result
    }

    fun find(name: String): MacroPolicy.Macro? = list().firstOrNull { it.name.equals(name, ignoreCase = true) }

    fun delete(name: String): Boolean {
        val f = File(dir, "$name.json")
        return f.exists() && f.delete()
    }

    fun save(macro: MacroPolicy.Macro) {
        val arr = JSONArray()
        for (s in macro.steps) {
            arr.put(JSONObject().put("type", s.type).put("value", s.value).put("delayMs", s.delayMs))
        }
        val obj = JSONObject().put("name", macro.name).put("package", macro.appPackage).put("steps", arr)
        File(dir, "${macro.name}.json").writeText(obj.toString())
    }

    /** Stage 6: no CapCut/InShot/VN/Gallery video-editing macro templates. Macro "শেখাও" stays for other apps. */
    fun ensureTemplates() {
        // Intentionally empty: Sokha edits video itself; no editor macros seeded.
    }
}
