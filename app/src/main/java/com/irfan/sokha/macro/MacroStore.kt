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

    /** Load CapCut, InShot, VN and Gallery templates on first run (when no macros exist yet). */
    fun ensureTemplates() {
        val existing = dir.listFiles()?.filter { it.name.endsWith(".json") } ?: emptyList()
        if (existing.isNotEmpty()) return
        val templates = listOf(
            MacroPolicy.Macro("CapCut", "com.lemon.lvoverseas", listOf(MacroPolicy.Step("wait", "", 500))),
            MacroPolicy.Macro("InShot", "com.camerasideas.instashot", listOf(MacroPolicy.Step("wait", "", 500))),
            MacroPolicy.Macro("VN", "com.vlognow.vn", listOf(MacroPolicy.Step("wait", "", 500))),
            MacroPolicy.Macro("Gallery", "com.android.gallery3d", listOf(MacroPolicy.Step("wait", "", 500))),
        )
        for (t in templates) save(t)
    }
}
