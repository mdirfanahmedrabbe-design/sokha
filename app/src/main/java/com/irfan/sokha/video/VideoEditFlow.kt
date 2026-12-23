package com.irfan.sokha.video

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.io.File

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
            "compress" -> editor.compress(uri, out, onProgress)
            "fade" -> editor.fade(uri, 500, 500, out, onProgress)
            "crop" -> editor.crop(uri, "9:16", out, onProgress)
            else -> false
        }
        return if (ok) out else null
    }

    /** Run a full hands-off edit plan, saving a NEW file (original untouched). */
    fun runPlan(uri: Uri, plan: VideoEditPlan, onProgress: (VideoEditor.Progress) -> Unit = {}): File? {
        val editor = VideoEditor(context)
        val outDir = File(context.getExternalFilesDir(null), "Movies/Sokha").also { it.mkdirs() }
        var current = uri
        var tmpIn: File? = null
        // If a single input uri is a file, track working file for multi-step.
        for (op in plan.ops) {
            val out = File(outDir, "sokha_${System.currentTimeMillis()}.mp4")
            val ok = when (op) {
                is EditOp.Trim -> editor.trim(current, op.startMs.coerceAtLeast(0), if (op.endMs == Long.MAX_VALUE) Long.MAX_VALUE else op.endMs, out, onProgress)
                is EditOp.Cut -> editor.cutOut(current, op.startMs, op.endMs, out, onProgress)
                is EditOp.Mute -> editor.mute(current, out, onProgress)
                is EditOp.Speed -> editor.changeSpeed(current, op.factor, out, onProgress)
                is EditOp.Rotate -> editor.rotate(current, op.degrees, out, onProgress)
                is EditOp.Crop -> editor.crop(current, op.aspect, out, onProgress)
                is EditOp.Compress -> editor.compress(current, out, onProgress)
                is EditOp.Fade -> editor.fade(current, op.inMs, op.outMs, out, onProgress)
                is EditOp.ExtractAudio -> {
                    val audioOut = File(outDir, "sokha_${System.currentTimeMillis()}.m4a")
                    editor.extractAudio(current, audioOut, onProgress)
                    true
                }
                else -> true
            }
            if (!ok) return null
            if (op !is EditOp.ExtractAudio) {
                // advance working input to the new file
                tmpIn = out
                current = Uri.fromFile(out)
            }
        }
        return tmpIn
    }

    fun playIntent(file: File): Intent {
        val uri = Uri.fromFile(file)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/mp4")
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
    }
}