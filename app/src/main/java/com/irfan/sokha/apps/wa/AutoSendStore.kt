package com.irfan.sokha.apps.wa

import android.content.Context
import org.json.JSONObject

class AutoSendStore(context: Context) {
    private val file = context.filesDir.resolve("wa_autosend.json")
    private var global: Boolean = false
    private val perContact = mutableMapOf<String, Boolean>()

    init {
        try {
            if (file.exists()) {
                val o = JSONObject(file.readText())
                global = o.optBoolean("global", false)
                val arr = o.optJSONObject("contacts")
                arr?.keys()?.forEach { k -> perContact[k] = arr.optBoolean(k) }
            }
        } catch (e: Exception) { }
    }

    fun isGlobalEnabled(): Boolean = global
    fun setGlobal(enabled: Boolean) { global = enabled; save() }
    fun isContactEnabled(contact: String): Boolean? = perContact[contact.trim().lowercase()]
    fun setContact(contact: String, enabled: Boolean) { perContact[contact.trim().lowercase()] = enabled; save() }
    fun isAutoSend(contact: String): Boolean = WhatsAppPolicy.isAutoSendEnabled(global, contact, perContact)

    fun contacts(): List<String> = perContact.keys.sorted()

    private fun save() {
        try {
            val o = JSONObject()
            o.put("global", global)
            val c = JSONObject()
            for ((k, v) in perContact) c.put(k, v)
            o.put("contacts", c)
            file.writeText(o.toString())
        } catch (e: Exception) { }
    }
}
