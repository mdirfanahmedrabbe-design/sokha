package com.irfan.sokha.link

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class LinkResult(
    val url: String,
    val title: String,
    val summary: String,
    val source: String,
    val kind: String, // article | form | file | video
    val fields: List<String> = emptyList(),
    val downloadUrl: String? = null,
    val offline: Boolean = false,
)

class LinkReader(private val context: Context) {

    fun isOnline(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (e: Exception) { false }
    }

    suspend fun read(url: String): LinkResult = withContext(Dispatchers.IO) {
        if (!isOnline()) {
            queue(url)
            return@withContext LinkResult(url, "", "ইন্টারনেট নেই, লিংকটি পরে পড়া হবে।", url, "article", offline = true)
        }
        try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 20000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Sokha/1.0")
            }
            conn.connect()
            val code = conn.responseCode
            val contentType = conn.contentType.orEmpty().lowercase()
            if (code !in 200..299) {
                return@withContext LinkResult(url, "", "পাওয়া যায়নি (HTTP $code)।", url, "article")
            }
            // File or video link.
            if (contentType.startsWith("video/") || contentType.startsWith("application/octet-stream") ||
                url.lowercase().endsWith(".mp4") || url.lowercase().endsWith(".mkv") ||
                url.lowercase().endsWith(".pdf") || url.lowercase().endsWith(".zip")) {
                val kind = if (contentType.startsWith("video/") || url.lowercase().endsWith(".mp4") || url.lowercase().endsWith(".mkv")) "video" else "file"
                return@withContext LinkResult(url, url.substringAfterLast('/'), "এটি একটি $kind ফাইল। ডাউনলোড করতে বলুন।", url, kind, downloadUrl = url)
            }
            val html = conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
            val t = LinkTextExtractor.title(html)
            val text = LinkTextExtractor.extractReadableText(html)
            val fields = LinkTextExtractor.formFields(html)
            val kind = if (fields.isNotEmpty()) "form" else "article"
            val summary = text.take(1200)
            LinkResult(url, t.ifBlank { url }, summary, url, kind, fields)
        } catch (e: Exception) {
            LinkResult(url, "", "পড়া যায়নি: ${e.message}", url, "article")
        }
    }

    fun queue(url: String) {
        try {
            val f = File(context.filesDir, "sokha_link_queue.txt")
            f.appendText(url + "\n")
        } catch (e: Exception) { }
    }

    fun queued(): List<String> = try {
        File(context.filesDir, "sokha_link_queue.txt").readLines().filter { it.isNotBlank() }
    } catch (e: Exception) { emptyList() }
}
