package com.irfan.sokha.permissions

import android.content.Context
import org.json.JSONArray

class AppPermissionStore(context: Context) {
    private val file = context.filesDir.resolve("app_permissions.json")

    fun allowed(): MutableSet<String> = try {
        if (!file.exists()) mutableSetOf()
        else {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapTo(mutableSetOf()) { arr.optString(it) }
        }
    } catch (e: Exception) {
        mutableSetOf()
    }

    fun setAllowed(pkg: String, allowed: Boolean) {
        val set = allowed()
        if (allowed) set.add(pkg) else set.remove(pkg)
        save(set)
    }

    fun isAllowed(pkg: String): Boolean = allowed().contains(pkg)

    private fun save(set: Set<String>) {
        try {
            val arr = JSONArray()
            for (p in set) arr.put(p)
            file.writeText(arr.toString())
        } catch (e: Exception) { }
    }
}