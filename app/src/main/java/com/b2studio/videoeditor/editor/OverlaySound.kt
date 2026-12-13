package com.b2studio.videoeditor.editor

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.common.util.UnstableApi
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

private fun hasSound(context: Context, uri: Uri): Boolean {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
    } catch (e: Exception) {
        false
    } finally {
        retriever.release()
    }
}

// Overlay ko sahi time par bajane ke liye pehle itni der ki khaali WAV file
private fun silence(context: Context, id: Long, ms: Long): File {
    val rate = 44100
    val size = (ms * rate / 1000).toInt() * 4
    val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
    header.put("RIFF".toByteArray()).putInt(36 + size).put("WAVEfmt ".toByteArray())
    header.putInt(16).putShort(1).putShort(2).putInt(rate).putInt(rate * 4).putShort(4).putShort(16)
    header.put("data".toByteArray()).putInt(size)
    val file = File(context.cacheDir, "silence_$id.wav")
    file.outputStream().use { out ->
        out.write(header.array())
        val zeros = ByteArray(8192)
        var left = size
        while (left > 0) {
            val count = minOf(left, zeros.size)
            out.write(zeros, 0, count)
            left -= count
        }
    }
    return file
}

/** Har unmuted video overlay ki alag audio track */
@OptIn(UnstableApi::class)
fun overlaySounds(context: Context, layers: List<Layer>, total: Long): List<EditedMediaItemSequence> =
    layers.filter { it.type == LayerType.Video && !it.muted }.mapNotNull { layer ->
        val uri = layer.uri ?: return@mapNotNull null
        val play = minOf(layer.end - layer.start, layer.length, total - layer.start)
        if (play < 100 || !hasSound(context, uri)) return@mapNotNull null
        val items = mutableListOf<EditedMediaItem>()
        if (layer.start >= 50) {
            items += EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(silence(context, layer.id, layer.start)))).build()
        }
        val media = MediaItem.Builder().setUri(uri)
            .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setEndPositionMs(play).build())
            .build()
        items += EditedMediaItem.Builder(media).setRemoveVideo(true).build()
        EditedMediaItemSequence.withAudioFrom(items)
    }
