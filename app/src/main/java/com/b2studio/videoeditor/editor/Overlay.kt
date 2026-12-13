package com.b2studio.videoeditor.editor

import android.content.Context
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.TextureView
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import kotlin.math.abs

// Rotation ke hisaab se video ka width/height
fun videoRatio(context: Context, uri: Uri): Float {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        fun read(key: Int) = retriever.extractMetadata(key)?.toFloat() ?: 0f
        val w = read(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
        val h = read(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
        val turned = read(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) % 180 != 0f
        if (w <= 0 || h <= 0) 1f else if (turned) h / w else w / h
    } catch (e: Exception) {
        1f
    } finally {
        retriever.release()
    }
}

/** Crop ke baad layer ka size; lambi side = 120 * scale */
fun Layer.boxSize(): Pair<Float, Float> {
    val shape = aspect * (1 - cropLeft - cropRight) / (1 - cropTop - cropBottom)
    val long = 120 * scale
    return if (shape >= 1) long to long / shape else long * shape to long
}

@Composable
fun MediaLayer(layer: Layer, video: VideoState) {
    val (w, h) = layer.boxSize()
    val fullW = w / (1 - layer.cropLeft - layer.cropRight)
    val fullH = h / (1 - layer.cropTop - layer.cropBottom)
    Box(Modifier.size(w.dp, h.dp).clipToBounds()) {
        val inner = Modifier.wrapContentSize(Alignment.TopStart, unbounded = true)
            .offset((-fullW * layer.cropLeft).dp, (-fullH * layer.cropTop).dp)
            .size(fullW.dp, fullH.dp)
        if (layer.type == LayerType.Photo) {
            AsyncImage(
                layer.uri, null, inner, contentScale = ContentScale.FillBounds,
                colorFilter = ColorFilter.colorMatrix(ColorMatrix(layer.filter.values()))
            )
        } else {
            OverlayVideo(layer, video, inner)
        }
    }
}

@Composable
private fun OverlayVideo(layer: Layer, video: VideoState, modifier: Modifier) {
    val context = LocalContext.current
    val player = remember(layer.id) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(layer.uri!!))
            prepare()
        }
    }
    LaunchedEffect(player, layer.muted) { player.volume = if (layer.muted) 0f else 1f }
    DisposableEffect(player) { onDispose { player.release() } }
    // Main video ke saath sync
    LaunchedEffect(player, video.position, video.isPlaying, layer.start) {
        val at = (video.position - layer.start).coerceIn(0, layer.length)
        if (!video.isPlaying || abs(player.currentPosition - at) > 300) player.seekTo(at)
        player.playWhenReady = video.isPlaying
    }
    AndroidView(
        factory = { TextureView(it).also { view -> player.setVideoTextureView(view) } },
        update = { view ->
            view.setLayerPaint(Paint().apply { colorFilter = ColorMatrixColorFilter(layer.filter.values()) })
        },
        modifier = modifier
    )
}
