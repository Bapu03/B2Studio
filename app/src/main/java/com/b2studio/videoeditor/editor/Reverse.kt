package com.b2studio.videoeditor.editor

import android.content.Context
import android.graphics.Bitmap
import android.media.*
import java.io.File

private const val FPS = 24

/** Clip ke frames ulte order mein nayi MP4 banata hai (bina awaaz). Background thread par chalao. */
fun reverseVideo(context: Context, clip: Clip, onProgress: (Int) -> Unit): File {
    val count = ((clip.end - clip.start) * FPS / 1000).toInt()
    require(count > 1) { "Clip bahut chhoti hai" }
    require(count <= FPS * 30) { "Pehle clip ko 30 second se chhota karo" }
    val source = MediaMetadataRetriever()
    val file = File(context.filesDir, "reverse_${System.currentTimeMillis()}.mp4")
    var codec: MediaCodec? = null
    var muxer: MediaMuxer? = null
    try {
        source.setDataSource(context, clip.uri)
        fun frame(i: Int): Bitmap {
            val us = (clip.end - (i + 1) * 1000L / FPS).coerceAtLeast(clip.start) * 1000
            return source.getFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST) ?: error("Frame nahi mila")
        }
        val first = frame(0)
        val fit = minOf(1f, 1280f / maxOf(first.width, first.height))
        val w = (first.width * fit).toInt() / 16 * 16
        val h = (first.height * fit).toInt() / 16 * 16

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, 6_000_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        codec = encoder
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        encoder.start()
        val out = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        muxer = out
        val info = MediaCodec.BufferInfo()
        var track = -1
        var finished = false

        fun drain() {
            while (!finished) {
                val index = encoder.dequeueOutputBuffer(info, 10_000)
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    track = out.addTrack(encoder.outputFormat)
                    out.start()
                } else if (index >= 0) {
                    if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                        out.writeSampleData(track, encoder.getOutputBuffer(index)!!, info)
                    }
                    encoder.releaseOutputBuffer(index, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) finished = true
                } else break
            }
        }

        fun input(): Int {
            while (true) {
                val index = encoder.dequeueInputBuffer(10_000)
                if (index >= 0) return index
                drain()
            }
        }

        val pixels = IntArray(w * h)
        for (i in 0 until count) {
            val bitmap = Bitmap.createScaledBitmap(if (i == 0) first else frame(i), w, h, true)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            val index = input()
            val image = encoder.getInputImage(index)!!
            val (yp, up, vp) = image.planes
            for (y in 0 until h) for (x in 0 until w) {
                val c = pixels[y * w + x]
                val r = c shr 16 and 255
                val g = c shr 8 and 255
                val b = c and 255
                yp.buffer.put(y * yp.rowStride + x * yp.pixelStride, (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).toByte())
                if (x % 2 == 0 && y % 2 == 0) {
                    up.buffer.put(y / 2 * up.rowStride + x / 2 * up.pixelStride, (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).toByte())
                    vp.buffer.put(y / 2 * vp.rowStride + x / 2 * vp.pixelStride, (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).toByte())
                }
            }
            encoder.queueInputBuffer(index, 0, w * h * 3 / 2, i * 1_000_000L / FPS, 0)
            drain()
            onProgress((i + 1) * 100 / count)
        }
        encoder.queueInputBuffer(input(), 0, 0, count * 1_000_000L / FPS, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
        while (!finished) drain()
        out.stop()
        return file
    } catch (e: Exception) {
        file.delete()
        throw e
    } finally {
        source.release()
        codec?.release()
        muxer?.release()
    }
}
