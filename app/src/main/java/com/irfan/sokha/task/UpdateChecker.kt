package com.irfan.sokha.task

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object UpdateChecker {

    const val RELEASE_URL =
        "https://api.github.com/repos/mdirfanahmedrabbe-design/sokha/releases/tags/android-latest"
    const val APK_NAME = "app-debug.apk"
    const val VERSION_CODE_REGEX = "versionCode=(\\d+)"

    fun parseVersionCode(body: String?): Int? {
        if (body.isNullOrBlank()) return null
        val m = Regex(VERSION_CODE_REGEX).find(body) ?: return null
        return m.groupValues.getOrElse(1) { "" }.toIntOrNull()
    }

    fun isNewer(remote: Int?, local: Int): Boolean = remote != null && remote > local

    suspend fun checkAndInstall(context: Context, localVersionCode: Int): String =
        withContext(Dispatchers.IO) {
            try {
                val conn = URL(RELEASE_URL).openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.connectTimeout = 15000
                conn.readTimeout = 15000
                val code = conn.responseCode
                if (code !in 200..299) {
                    conn.disconnect()
                    return@withContext "আপডেট চেক করা যায়নি (HTTP $code)।"
                }
                val text = conn.inputStream.bufferedReader().readText()
                conn.disconnect()
                val json = JSONObject(text)
                val body = json.optString("body", "")
                val remote = parseVersionCode(body)
                if (!isNewer(remote, localVersionCode)) {
                    return@withContext "আপনার কাছে সর্বশেষ সংস্করণ আছে (build $localVersionCode)।"
                }
                val assets = json.optJSONArray("assets")
                var downloadUrl: String? = null
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.optJSONObject(i) ?: continue
                        if (a.optString("name") == APK_NAME) {
                            downloadUrl = a.optString("browser_download_url")
                            break
                        }
                    }
                }
                if (downloadUrl.isNullOrBlank()) {
                    return@withContext "নতুন সংস্করণ পাওয়া গেছে, কিন্তু APK লিংক নেই।"
                }
                val cacheDir = context.cacheDir
                val outFile = File(cacheDir, APK_NAME)
                if (outFile.exists()) outFile.delete()
                val dconn = URL(downloadUrl).openConnection() as HttpURLConnection
                dconn.connectTimeout = 30000
                dconn.readTimeout = 60000
                dconn.instanceFollowRedirects = true
                val dcode = dconn.responseCode
                if (dcode !in 200..299) {
                    dconn.disconnect()
                    return@withContext "APK ডাউনলোড ব্যর্থ (HTTP $dcode)।"
                }
                dconn.inputStream.use { input ->
                    outFile.outputStream().use { out -> input.copyTo(out) }
                }
                dconn.disconnect()
                if (!outFile.exists() || outFile.length() == 0L) {
                    return@withContext "APK ডাউনলোড হয়নি।"
                }
                val uri: Uri = FileProvider.getUriForFile(
                    context,
                    context.packageName + ".fileprovider",
                    outFile,
                )
                val install = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(install)
                "নতুন সংস্করণ (build $remote) ডাউনলোড হয়েছে। ইনস্টল করুন।"
            } catch (t: Throwable) {
                "আপডেট ব্যর্থ: ${t.message ?: "unknown"}"
            }
        }
}
