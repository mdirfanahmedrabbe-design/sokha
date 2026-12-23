package com.irfan.sokha.video

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.io.File

/**
 * Runs a video edit from a chat command.
 * Opens the system video picker, receives the uri, runs the edit, posts a result.
 */
class VideoEditFlow(private val context: Context) {

    fun pickerIntent(): Intent {
        val intent = Intent(Intent.ACTION_GET_CONTENT)
        intent.type = "video/*"
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        return Intent.createChooser(intent, "ভিডিও বাছুন")
    }

    fun handleResult(uri: Uri, action: String, onProgress: (VideoEditor.Progress) -> Unit = {}): File? {
        val editor = VideoEditor(context)
        val outDir = File(context.getExternalFilesDir(null), "Movies/Sokha").also { it.mkdirs() }
        val out = File(outDir, "sokha_${System.currentTimeMillis()}.mp4")
        val ok = when (action) {
            "trim" -> editor.trim(uri, 0, 30000, out, onProgress)
            "mute" -> editor.mute(uri, out, onProgress)
            "extract" -> {
                val audioOut = File(outDir, "sokha_${System.currentTimeMillis()}.m4a")
                editor.extractAudio(uri, audioOut, onProgress)
                true
            }
            "speed2x" -> editor.changeSpeed(uri, 2f, out, onProgress)
            "speed0.5x" -> editor.changeSpeed(uri, 0.5f, out, onProgress)
            "rotate" -> editor.rotate(uri, 90, out, onProgress)
            else -> false
        }
        return if (ok) out else null
    }

    fun playIntent(file: File): Intent {
        val uri = Uri.fromFile(file)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/mp4")
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
    }
}
