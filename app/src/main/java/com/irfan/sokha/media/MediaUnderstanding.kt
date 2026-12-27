package com.irfan.sokha.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import com.irfan.sokha.ai.GeminiClient
import com.irfan.sokha.data.SokhaPrefs
import java.io.ByteArrayOutputStream

class MediaUnderstanding(private val context: Context, private val prefs: SokhaPrefs) {

    fun offlineCapabilities(): String =
        "অফলাইনে করা যায়: ছবি থেকে লেখা পড়া (OCR নেই), অডিও ট্রান্সক্রিপশন নেই। জেমিনি কী থাকলে ছবি/ভিডিও বর্ণনা ও কথার লেখা পাওয়া যায়।"

    fun hasKey(): Boolean = prefs.hasUsableKey()

    /** Samples up to [maxFrames] frames (one every [stepSeconds]) and returns base64 JPEG list. */
    fun sampleFrames(uri: Uri, stepSeconds: Int = 2, maxFrames: Int = 8): List<String> {
        val out = mutableListOf<String>()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val total = (durationMs / 1000).toInt().coerceAtLeast(1)
            val count = (total / stepSeconds).coerceAtMost(maxFrames).coerceAtLeast(1)
            for (i in 0 until count) {
                val timeUs = (i * stepSeconds * 1_000_000).toLong()
                val bmp = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
                val scaled = Bitmap.createScaledBitmap(bmp, 512, (512 * bmp.height / bmp.width.coerceAtLeast(1)), true)
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 70, baos)
                out.add(Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP))
                if (scaled !== bmp) scaled.recycle()
                bmp.recycle()
            }
        } catch (e: Exception) {
        } finally {
            try { retriever.release() } catch (e: Exception) { }
        }
        return out
    }

    suspend fun describeVideo(uri: Uri): String {
        val key = com.irfan.sokha.ai.KeyRotation.pick(prefs.keys, prefs.currentKeyId, System.currentTimeMillis()) ?: return "জেমিনি কী সেট করা নেই, তাই অফলাইনে শুধু এটি একটি ভিডিও ফাইল বলা যায়।"
        val frames = sampleFrames(uri)
        if (frames.isEmpty()) return "ভিডিও পড়া যায়নি।"
        val out = StringBuilder()
        frames.take(4).forEachIndexed { i, frame ->
            val turns = listOf(GeminiClient.Turn("user", "এই ভিডিওর ${i + 1} নম্বর ফ্রেম দেখে বাংলায় সংক্ষেপে বলো: কী দেখা যাচ্ছে, মানুষ ও বস্তু, এবং কথা থাকলে তা।"))
            val res = GeminiClient.generate(key.key, prefs.model, "You are a helpful assistant. Answer in Bengali.", turns, frame, 45_000)
            val ans = GeminiClient.extractText(res.body)?.trim()
            if (!ans.isNullOrBlank()) {
                if (out.isNotEmpty()) out.append("\n")
                out.append(ans)
            }
        }
        return if (out.isBlank()) "বর্ণনা পাওয়া যায়নি।" else out.toString()
    }
}
