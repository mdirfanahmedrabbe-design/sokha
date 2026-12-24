package com.irfan.sokha.skill

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Skill(
    val name: String,
    val howLearned: String = "",
    val steps: String = "",
    val successCount: Int = 0,
    val failCount: Int = 0,
    val lastUsedMs: Long = 0L,
    val source: String = "",
    val enabled: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis(),
)

class SkillStore(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "sokha_skills.json")

    @Synchronized
    fun list(): List<Skill> = load()

    @Synchronized
    fun find(name: String): Skill? = load().firstOrNull { it.name.equals(name, ignoreCase = true) }

    @Synchronized
    fun save(skill: Skill) {
        val items = load().toMutableList()
        val idx = items.indexOfFirst { it.name.equals(skill.name, ignoreCase = true) }
        if (idx >= 0) items[idx] = skill else items.add(skill)
        persist(items)
    }

    @Synchronized
    fun delete(name: String): Boolean {
        val items = load().toMutableList()
        val removed = items.removeAll { it.name.equals(name, ignoreCase = true) }
        if (removed) persist(items)
        return removed
    }

    @Synchronized
    fun setEnabled(name: String, enabled: Boolean): Boolean {
        val items = load().toMutableList()
        val idx = items.indexOfFirst { it.name.equals(name, ignoreCase = true) }
        if (idx < 0) return false
        items[idx] = items[idx].copy(enabled = enabled)
        persist(items)
        return true
    }

    @Synchronized
    fun record(name: String, success: Boolean) {
        val items = load().toMutableList()
        val idx = items.indexOfFirst { it.name.equals(name, ignoreCase = true) }
        if (idx < 0) return
        val s = items[idx]
        items[idx] = s.copy(
            successCount = s.successCount + if (success) 1 else 0,
            failCount = s.failCount + if (success) 0 else 1,
            lastUsedMs = System.currentTimeMillis(),
        )
        persist(items)
    }

    @Synchronized
    fun exportJson(): String = skillsToJson(load())

    @Synchronized
    fun importJson(raw: String): Boolean {
        return try {
            persist(skillsFromJson(raw))
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun load(): List<Skill> {
        return try {
            if (!file.exists()) emptyList() else skillsFromJson(file.readText())
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun persist(items: List<Skill>) {
        try { file.writeText(skillsToJson(items)) } catch (e: Exception) { }
    }

    companion object {
        fun skillsToJson(items: List<Skill>): String {
            val arr = JSONArray()
            for (s in items) {
                arr.put(JSONObject()
                    .put("name", s.name)
                    .put("howLearned", s.howLearned)
                    .put("steps", s.steps)
                    .put("successCount", s.successCount)
                    .put("failCount", s.failCount)
                    .put("lastUsedMs", s.lastUsedMs)
                    .put("source", s.source)
                    .put("enabled", s.enabled)
                    .put("createdAtMs", s.createdAtMs))
            }
            return arr.toString()
        }

        fun skillsFromJson(raw: String): List<Skill> {
            if (raw.isBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                val out = mutableListOf<Skill>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("name", "").trim()
                    if (name.isEmpty()) continue
                    out.add(Skill(
                        name = name,
                        howLearned = o.optString("howLearned", ""),
                        steps = o.optString("steps", ""),
                        successCount = o.optInt("successCount", 0),
                        failCount = o.optInt("failCount", 0),
                        lastUsedMs = o.optLong("lastUsedMs", 0L),
                        source = o.optString("source", ""),
                        enabled = o.optBoolean("enabled", true),
                        createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                    ))
                }
                out
            } catch (e: Exception) {
                emptyList()
            }
        }
    }
}