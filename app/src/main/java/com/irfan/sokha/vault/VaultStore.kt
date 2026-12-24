package com.irfan.sokha.vault

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject

data class VaultProfile(
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val dob: String = "",
    val extra: Map<String, String> = emptyMap(),
)

data class VaultLogin(
    val site: String,
    val username: String,
    val password: String,
    val totpSecret: String = "",
)

class VaultStore(context: Context) {
    private val appContext = context.applicationContext
    private val masterKey = MasterKey.Builder(appContext)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()
    private val prefs = EncryptedSharedPreferences.create(
        appContext,
        "sokha_vault",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    fun loadProfile(): VaultProfile {
        val raw = prefs.getString(KEY_PROFILE, null) ?: return VaultProfile()
        return try {
            val o = JSONObject(raw)
            val extra = mutableMapOf<String, String>()
            val ex = o.optJSONObject("extra")
            ex?.keys()?.forEach { k -> extra[k] = ex.optString(k) }
            VaultProfile(
                name = o.optString("name", ""),
                phone = o.optString("phone", ""),
                email = o.optString("email", ""),
                address = o.optString("address", ""),
                dob = o.optString("dob", ""),
                extra = extra,
            )
        } catch (e: Exception) {
            VaultProfile()
        }
    }

    fun saveProfile(profile: VaultProfile) {
        val o = JSONObject()
        o.put("name", profile.name)
        o.put("phone", profile.phone)
        o.put("email", profile.email)
        o.put("address", profile.address)
        o.put("dob", profile.dob)
        val ex = JSONObject()
        profile.extra.forEach { (k, v) -> ex.put(k, v) }
        o.put("extra", ex)
        prefs.edit().putString(KEY_PROFILE, o.toString()).apply()
    }

    fun logins(): List<VaultLogin> {
        val raw = prefs.getString(KEY_LOGINS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                VaultLogin(
                    site = o.optString("site", ""),
                    username = o.optString("username", ""),
                    password = o.optString("password", ""),
                    totpSecret = o.optString("totp", ""),
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun findLogin(site: String): VaultLogin? =
        logins().firstOrNull { it.site.equals(site, true) || site.contains(it.site, true) }

    fun saveLogin(login: VaultLogin) {
        val list = logins().filterNot { it.site.equals(login.site, true) } + login
        val arr = JSONArray()
        for (l in list) {
            arr.put(JSONObject().apply {
                put("site", l.site)
                put("username", l.username)
                put("password", l.password)
                put("totp", l.totpSecret)
            })
        }
        prefs.edit().putString(KEY_LOGINS, arr.toString()).apply()
    }

    fun deleteLogin(site: String) {
        val list = logins().filterNot { it.site.equals(site, true) }
        val arr = JSONArray()
        for (l in list) {
            arr.put(JSONObject().apply {
                put("site", l.site); put("username", l.username); put("password", l.password); put("totp", l.totpSecret)
            })
        }
        prefs.edit().putString(KEY_LOGINS, arr.toString()).apply()
    }

    fun saveToolKey(toolName: String, key: String) {
        val profile = loadProfile()
        val extra = profile.extra.toMutableMap()
        extra["tool:$toolName"] = key
        saveProfile(profile.copy(extra = extra))
        saveLogin(VaultLogin(site = "tool:$toolName", username = toolName, password = key))
    }

    fun saveCustomToolKey(toolName: String, key: String) = saveToolKey(toolName, key)
    fun setToolKey(toolName: String, key: String) = saveToolKey(toolName, key)
    fun putToolKey(toolName: String, key: String) = saveToolKey(toolName, key)

    fun toolKey(toolName: String): String? {
        val profile = loadProfile()
        return profile.extra["tool:$toolName"]
            ?: logins().firstOrNull { it.site.equals("tool:$toolName", true) }?.password
    }

    fun getToolKey(toolName: String): String? = toolKey(toolName)
    fun customToolKey(toolName: String): String? = toolKey(toolName)
    fun readToolKey(toolName: String): String? = toolKey(toolName)

    fun deleteToolKey(toolName: String) {
        val profile = loadProfile()
        val extra = profile.extra.toMutableMap()
        extra.remove("tool:$toolName")
        saveProfile(profile.copy(extra = extra))
        deleteLogin("tool:$toolName")
    }

    fun removeToolKey(toolName: String) = deleteToolKey(toolName)
    fun clearToolKey(toolName: String) = deleteToolKey(toolName)

    companion object {
        private const val KEY_PROFILE = "profile"
        private const val KEY_LOGINS = "logins"
    }
}