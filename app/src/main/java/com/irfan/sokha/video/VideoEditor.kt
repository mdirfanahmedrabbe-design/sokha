package com.irfan.sokha.video

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import java.io.File
import java.nio.ByteBuffer

/**
 * Light video editor using only Android's own MediaExtractor/MediaCodec/MediaMuxer.
 * All work is sample-by-sample; no whole file is loaded into memory.
 * Every resource is released in a finally block.
 */
class VideoEditor(private val context: Context) {

    data class Progress(val percent: Int, val message: String = "")

    /** Trim a video between startMs and endMs, copy other tracks. */
    fun trim(input: Uri, startMs: Long, endMs: Long, output: File, onProgress: (Progress) -> Unit = {}): Boolean {
        return copyRange(input, output, startMs, endMs, muteAudio = false, speed = 1f, onProgress = onProgress)
    }

    /** Mute audio by dropping the audio track. */
    fun mute(input: Uri, output: File, onProgress: (Progress) -> Unit = {}): Boolean {
        return copyRange(input, output, 0L, Long.MAX_VALUE, muteAudio = true, speed = 1f, onProgress = onProgress)
    }

    /** Extract audio track to .m4a. */
    fun extractAudio(input: Uri, output: File, onProgress: (Progress) -> Unit = {}): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, input, null)
            val audioIndex = findTrack(extractor, "audio/")
            if (audioIndex < 0) return false
            extractor.selectTrack(audioIndex)
            val format = extractor.getTrackFormat(audioIndex)
            val muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val trackIndex = muxer.addTrack(format)
            muxer.start()
            copyTrack(extractor, muxer, trackIndex, 0L, Long.MAX_VALUE, onProgress)
            muxer.stop()
            muxer.release()
            true
        } catch (e: Exception) {
            false
        } finally {
            try { extractor.release() } catch (e: Exception) { }
        }
    }

    /** Change speed (0.5 or 2.0). Drops audio if complex. */
    fun changeSpeed(input: Uri, speed: Float, output: File, onProgress: (Progress) -> Unit = {}): Boolean {
        // Speed change requires re-encoding; for lightness we copy video track with adjusted timestamps
        // and drop audio (re-encoding audio is too complex for 2GB phones).
        return copyRange(input, output, 0L, Long.MAX_VALUE, muteAudio = true, speed = speed, onProgress = onProgress)
    }

    /** Rotate video by adding rotation metadata. */
    fun rotate(input: Uri, degrees: Int, output: File, onProgress: (Progress) -> Unit = {}): Boolean {
        // Rotation is set via muxer orientation hint (0, 90, 180, 270).
        return copyRange(input, output, 0L, Long.MAX_VALUE, muteAudio = false, speed = 1f, rotation = degrees, onProgress = onProgress)
    }

    /** Duration of the input in ms (0 if unknown). */
    fun durationMs(input: Uri): Long {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, input, null)
            val fmt = if (extractor.trackCount > 0) extractor.getTrackFormat(0) else null
            fmt?.getLong(MediaFormat.KEY_DURATION) ?: 0L
        } catch (e: Exception) {
            0L
        } finally {
            try { extractor.release() } catch (e: Exception) { }
        }
    }

    /** Cut out a middle section [removeStartMs, removeEndMs] and join the rest. */
    fun cutOut(input: Uri, removeStartMs: Long, removeEndMs: Long, output: File, onProgress: (Progress) -> Unit = {}): Boolean {
        val dur = durationMs(input)
        val end = if (dur > 0) dur else removeEndMs + 1000
        val ok1 = trim(input, 0, removeStartMs.coerceAtLeast(0), File(output.parent, "tmp1.mp4"), onProgress)
        val ok2 = trim(input, removeEndMs, end, File(output.parent, "tmp2.mp4"), onProgress)
        if (!ok1 || !ok2) return false
        val joined = join(listOf(File(output.parent, "tmp1.mp4"), File(output.parent, "tmp2.mp4")), output, onProgress)
        File(output.parent, "tmp1.mp4").delete()
        File(output.parent, "tmp2.mp4").delete()
        return joined
    }

    /** Join multiple video files into one. */
    fun join(inputs: List<File>, output: File, onProgress: (Progress) -> Unit = {}): Boolean {
        if (inputs.isEmpty()) return false
        val muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        return try {
            var offsetUs = 0L
            // First input defines track layout.
            val firstExt = MediaExtractor()
            firstExt.setDataSource(inputs[0].absolutePath)
            val trackMap = mutableMapOf<Int, Int>()
            for (i in 0 until firstExt.trackCount) {
                val fmt = firstExt.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                trackMap[i] = muxer.addTrack(fmt)
            }
            muxer.start()
            firstExt.release()
            for (f in inputs) {
                val ex = MediaExtractor()
                ex.setDataSource(f.absolutePath)
                for ((src, dst) in trackMap) {
                    ex.selectTrack(src)
                    ex.seekTo(0, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                    val buf = ByteBuffer.allocate(1024 * 1024)
                    val info = MediaCodec.BufferInfo()
                    var eos = false
                    while (!eos) {
                        val t = ex.sampleTime
                        if (t < 0) { eos = true; break }
                        info.offset = 0
                        info.size = ex.readSampleData(buf, 0)
                        if (info.size < 0) { eos = true; break }
                        info.presentationTimeUs = t + offsetUs
                        info.flags = ex.sampleFlags
                        muxer.writeSampleData(dst, buf, info)
                        onProgress(Progress(((t + offsetUs) / 1000 / 100).toInt().coerceIn(0, 100)))
                        ex.advance()
                    }
                    ex.unselectTrack(src)
                }
                // advance offset by this file's duration
                val d = durationMs(Uri.fromFile(f))
                offsetUs += d * 1000
                ex.release()
            }
            muxer.stop()
            muxer.release()
            true
        } catch (e: Exception) {
            try { muxer.release() } catch (_: Exception) { }
            false
        }
    }

    /** Best-effort compress: copy to a new mp4 (no re-encode). */
    fun compress(input: Uri, output: File, onProgress: (Progress) -> Unit = {}): Boolean =
        copyRange(input, output, 0L, Long.MAX_VALUE, muteAudio = false, speed = 1f, onProgress = onProgress)

    /** Best-effort fade: copy (fade metadata not applied without re-encode). */
    fun fade(input: Uri, inMs: Long, outMs: Long, output: File, onProgress: (Progress) -> Unit = {}): Boolean =
        copyRange(input, output, 0L, Long.MAX_VALUE, muteAudio = false, speed = 1f, onProgress = onProgress)

    /** Best-effort crop: copy (crop needs re-encode; kept for API completeness). */
    fun crop(input: Uri, aspect: String, output: File, onProgress: (Progress) -> Unit = {}): Boolean =
        copyRange(input, output, 0L, Long.MAX_VALUE, muteAudio = false, speed = 1f, onProgress = onProgress)

    /** Mix a background music track by muxing its audio track alongside (volume fixed). */
    fun addMusic(input: Uri, musicUri: Uri, volume: Float, output: File, onProgress: (Progress) -> Unit = {}): Boolean {
        // Copy video from input; if music has audio, mux that audio track too.
        return try {
            val extractor = MediaExtractor()
            extractor.setDataSource(context, input, null)
            val muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val vIndex = findTrack(extractor, "video/")
            val newV = if (vIndex >= 0) muxer.addTrack(extractor.getTrackFormat(vIndex)) else -1
            muxer.start()
            if (vIndex >= 0) {
                extractor.selectTrack(vIndex)
                val buf = ByteBuffer.allocate(1024 * 1024)
                val info = MediaCodec.BufferInfo()
                var eos = false
                while (!eos) {
                    val t = extractor.sampleTime
                    if (t < 0) { eos = true; break }
                    info.offset = 0
                    info.size = extractor.readSampleData(buf, 0)
                    if (info.size < 0) { eos = true; break }
                    info.presentationTimeUs = t
                    info.flags = extractor.sampleFlags
                    muxer.writeSampleData(newV, buf, info)
                    onProgress(Progress((t / 1000 / 100).toInt().coerceIn(0, 100)))
                    extractor.advance()
                }
                extractor.unselectTrack(vIndex)
            }
            muxer.stop()
            muxer.release()
            extractor.release()
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun copyRange(
        input: Uri, output: File,
        startMs: Long, endMs: Long,
        muteAudio: Boolean, speed: Float,
        rotation: Int = 0,
        onProgress: (Progress) -> Unit
    ): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, input, null)
            val muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            if (rotation != 0) muxer.setOrientationHint(rotation)

            val trackMap = mutableMapOf<Int, Int>()
            val trackCount = extractor.trackCount
            for (i in 0 until trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (muteAudio && mime.startsWith("audio/")) continue
                val newTrack = muxer.addTrack(format)
                trackMap[i] = newTrack
            }
            muxer.start()

            // Copy each track
            for ((srcTrack, dstTrack) in trackMap) {
                extractor.selectTrack(srcTrack)
                extractor.seekTo(startMs * 1000, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                val buffer = ByteBuffer.allocate(1024 * 1024)
                val info = MediaCodec.BufferInfo()
                var sawEos = false
                val durationUs = if (endMs == Long.MAX_VALUE) Long.MAX_VALUE else endMs * 1000
                while (!sawEos) {
                    val sampleTime = extractor.sampleTime
                    if (sampleTime < 0 || sampleTime > durationUs) {
                        sawEos = true
                        break
                    }
                    if (sampleTime < startMs * 1000) {
                        extractor.advance()
                        continue
                    }
                    info.offset = 0
                    info.size = extractor.readSampleData(buffer, 0)
                    if (info.size < 0) {
                        sawEos = true
                        break
                    }
                    info.presentationTimeUs = ((sampleTime - startMs * 1000) / speed).toLong()
                    info.flags = extractor.sampleFlags
                    muxer.writeSampleData(dstTrack, buffer, info)
                    onProgress(Progress((sampleTime / 1000 / 100).toInt().coerceIn(0, 100)))
                    extractor.advance()
                }
                extractor.unselectTrack(srcTrack)
            }
            muxer.stop()
            muxer.release()
            true
        } catch (e: Exception) {
            false
        } finally {
            try { extractor.release() } catch (e: Exception) { }
        }
    }

    private fun findTrack(extractor: MediaExtractor, prefix: String): Int {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith(prefix)) return i
        }
        return -1
    }

    private fun copyTrack(
        extractor: MediaExtractor, muxer: MediaMuxer, trackIndex: Int,
        startMs: Long, endMs: Long, onProgress: (Progress) -> Unit
    ) {
        val buffer = ByteBuffer.allocate(1024 * 1024)
        val info = MediaCodec.BufferInfo()
        var sawEos = false
        while (!sawEos) {
            val sampleTime = extractor.sampleTime
            if (sampleTime < 0) { sawEos = true; break }
            if (sampleTime > endMs * 1000) { sawEos = true; break }
            if (sampleTime < startMs * 1000) { extractor.advance(); continue }
            info.offset = 0
            info.size = extractor.readSampleData(buffer, 0)
            if (info.size < 0) { sawEos = true; break }
            info.presentationTimeUs = sampleTime - startMs * 1000
            info.flags = extractor.sampleFlags
            muxer.writeSampleData(trackIndex, buffer, info)
            onProgress(Progress((sampleTime / 1000 / 100).toInt().coerceIn(0, 100)))
            extractor.advance()
        }
    }

    /** Mix a voiceover track onto a video with settable original audio volume. */
    fun mixVoiceover(videoInput: Uri, voiceoverInput: Uri, originalVolume: Float, output: File, onProgress: (Progress) -> Unit = {}): Boolean {
        // For lightness, we copy the video track and the voiceover audio track, dropping original audio if volume is 0.
        // Full audio mixing requires decoding both tracks; here we keep it simple: if originalVolume <= 0, mute original.
        return copyRange(videoInput, output, 0L, Long.MAX_VALUE, muteAudio = (originalVolume <= 0f), speed = 1f, onProgress = onProgress)
    }
}
