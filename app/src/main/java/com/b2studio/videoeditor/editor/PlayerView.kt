package com.b2studio.videoeditor.editor

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.media3.common.VideoSize
import kotlinx.coroutines.delay

data class Clip(val uri: Uri, val start: Long, val end: Long, val speed: Float = 1f,
    val filter: VideoFilter = VideoFilter.Original, val effect: VideoEffect = VideoEffect.None) {
    val length: Long get() = ((end - start) / speed).toLong()
}

data class Snapshot(val clips: List<Clip>, val layers: List<Layer>, val music: Uri?)

class VideoState(val player: ExoPlayer, private val audio: ExoPlayer) {
    var layers by mutableStateOf(listOf<Layer>())
        private set
    var selectedLayer by mutableStateOf<Long?>(null)
    var music by mutableStateOf<Uri?>(null)
        private set
    var muted by mutableStateOf(false)
        private set
    private var nextId = 0L
    var clips by mutableStateOf(listOf<Clip>())
        private set
    var isPlaying by mutableStateOf(false)
    var position by mutableLongStateOf(0L)
    var ratio by mutableStateOf(CanvasRatio.Portrait)
    var videoAspect by mutableFloatStateOf(9f / 16f)

    private var undoStack by mutableStateOf(listOf<Snapshot>())
    private var redoStack by mutableStateOf(listOf<Snapshot>())
    val canUndo get() = undoStack.isNotEmpty()
    val canRedo get() = redoStack.isNotEmpty()

    val duration: Long get() = clips.sumOf { it.length }
    val progress: Float
        get() = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f

    private fun startOf(index: Int) = clips.take(index).sumOf { it.length }

    /** Playhead ke neeche wali clip */
    val currentIndex: Int
        get() {
            var end = 0L
            clips.forEachIndexed { i, clip ->
                end += clip.length
                if (position < end) return i
            }
            return clips.lastIndex
        }

    fun togglePlay() {
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) seekTo(0)
            player.play()
        }
    }

    fun seekTo(target: Long) {
        if (clips.isEmpty()) return
        position = target.coerceIn(0, duration)
        val i = currentIndex
        val clip = clips[i]
        player.setPlaybackSpeed(clip.speed)
        player.seekTo(i, ((position - startOf(i)) * clip.speed).toLong())
        audio.seekTo(position)
    }

    fun seekToFraction(fraction: Float) = seekTo((duration * fraction.coerceIn(0f, 1f)).toLong())

    fun refreshPosition() {
        val i = player.currentMediaItemIndex
        val clip = clips.getOrNull(i) ?: return
        position = (startOf(i) + (player.currentPosition / clip.speed).toLong()).coerceAtMost(duration)
    }

    fun applySpeed() {
        clips.getOrNull(player.currentMediaItemIndex)?.let { player.setPlaybackSpeed(it.speed) }
    }

    private fun load(newClips: List<Clip>, target: Long) {
        player.pause()
        clips = newClips
        player.setMediaItems(newClips.map { clip ->
            MediaItem.Builder()
                .setUri(clip.uri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.start)
                        .setEndPositionMs(clip.end)
                        .build()
                ).build()
        })
        player.prepare()
        position = 0
        seekTo(target)
    }

    private fun snapshot() = Snapshot(clips, layers, music)

    /** Badlav se pehle ki state undo ke liye rakho */
    fun checkpoint() {
        undoStack = undoStack + snapshot()
        redoStack = emptyList()
    }

    private fun edit(newClips: List<Clip>, target: Long) {
        checkpoint()
        load(newClips, target)
    }

    fun setFilter(filter: VideoFilter) = restyle { it.copy(filter = filter) }
    fun setEffect(effect: VideoEffect) = restyle { it.copy(effect = effect) }

    // Sirf look badalta hai, isliye player dobara load nahi hota
    private fun restyle(change: (Clip) -> Clip) {
        val i = currentIndex
        val clip = clips.getOrNull(i) ?: return
        val changed = change(clip)
        if (changed == clip) return
        checkpoint()
        clips = replace(i, changed)
    }

    fun addLayer(type: LayerType, text: String = "", uri: Uri? = null) {
        checkpoint()
        val layer = Layer(nextId++, type, text, uri)
        layers = layers + layer
        selectedLayer = layer.id
    }

    private fun changeSelected(change: (Layer) -> Layer) {
        if (layers.none { it.id == selectedLayer }) return
        checkpoint()
        layers = layers.map { if (it.id == selectedLayer) change(it) else it }
    }

    fun resizeLayer(factor: Float) = changeSelected { it.copy(scale = (it.scale * factor).coerceIn(.4f, 4f)) }
    fun nextColor() = changeSelected { it.copy(color = textColors[(textColors.indexOf(it.color) + 1) % textColors.size]) }

    fun deleteLayer() {
        if (layers.none { it.id == selectedLayer }) return
        checkpoint()
        layers = layers.filter { it.id != selectedLayer }
        selectedLayer = null
    }

    fun moveLayer(id: Long, dx: Float, dy: Float) {
        layers = layers.map {
            if (it.id == id) it.copy(x = (it.x + dx).coerceIn(-1f, 1f), y = (it.y + dy).coerceIn(-1f, 1f)) else it
        }
    }

    private fun loadMusic(uri: Uri?) {
        if (uri == music) return
        music = uri
        audio.clearMediaItems()
        if (uri != null) {
            audio.setMediaItem(MediaItem.fromUri(uri))
            audio.prepare()
            audio.seekTo(position)
        }
    }

    fun setMusicTrack(uri: Uri?) {
        player.pause()
        checkpoint()
        loadMusic(uri)
    }

    fun toggleMute() {
        muted = !muted
        player.volume = if (muted) 0f else 1f
    }

    fun syncMusic(playing: Boolean) {
        if (playing) {
            audio.seekTo(position)
            audio.play()
        } else {
            audio.pause()
        }
    }

    private fun restore(state: Snapshot) {
        player.pause()
        layers = state.layers
        loadMusic(state.music)
        // clips badle hon tabhi player dobara load karo
        if (state.clips.map { it.copy(filter = VideoFilter.Original, effect = VideoEffect.None) } ==
            clips.map { it.copy(filter = VideoFilter.Original, effect = VideoEffect.None) }
        ) clips = state.clips else load(state.clips, position)
    }

    fun addClip(uri: Uri, length: Long) {
        if (length > 0) edit(clips + Clip(uri, 0, length), duration)
    }

    fun undo() {
        val previous = undoStack.lastOrNull() ?: return
        undoStack = undoStack.dropLast(1)
        redoStack = redoStack + snapshot()
        restore(previous)
    }

    fun redo() {
        val next = redoStack.lastOrNull() ?: return
        redoStack = redoStack.dropLast(1)
        undoStack = undoStack + snapshot()
        restore(next)
    }

    // Playhead par clip ka original time; kinare se 0.1s door hona zaroori
    private fun cutPoint(): Long? {
        val i = currentIndex
        val clip = clips.getOrNull(i) ?: return null
        val at = clip.start + ((position - startOf(i)) * clip.speed).toLong()
        return at.takeIf { it - clip.start >= 100 && clip.end - it >= 100 }
    }

    private fun replace(i: Int, vararg parts: Clip) =
        clips.take(i) + parts + clips.drop(i + 1)

    fun split(): Boolean {
        val at = cutPoint() ?: return false
        val i = currentIndex
        edit(replace(i, clips[i].copy(end = at), clips[i].copy(start = at)), position)
        return true
    }

    fun trimStart(): Boolean {
        val at = cutPoint() ?: return false
        val i = currentIndex
        edit(replace(i, clips[i].copy(start = at)), startOf(i))
        return true
    }

    fun trimEnd(): Boolean {
        val at = cutPoint() ?: return false
        val i = currentIndex
        edit(replace(i, clips[i].copy(end = at)), position)
        return true
    }

    fun delete() {
        val i = currentIndex
        if (i >= 0) edit(replace(i), startOf(i))
    }

    fun nextSpeed() {
        val i = currentIndex
        val clip = clips.getOrNull(i) ?: return
        val speeds = listOf(0.5f, 1f, 1.5f, 2f)
        val speed = speeds[(speeds.indexOf(clip.speed) + 1) % speeds.size]
        edit(replace(i, clip.copy(speed = speed)), startOf(i))
    }
}

@Composable
fun rememberVideoState(): VideoState {
    val context = LocalContext.current
    val audio = remember { ExoPlayer.Builder(context).build() }
    val state = remember { VideoState(ExoPlayer.Builder(context).build(), audio) }

    DisposableEffect(state) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                state.isPlaying = isPlaying
                state.refreshPosition()
                state.syncMusic(isPlaying)
            }
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.height > 0) {
                    state.videoAspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                }
            }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = state.applySpeed()
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) state.position = state.duration
            }
        }
        state.player.addListener(listener)
        onDispose {
            state.player.removeListener(listener)
            state.player.release()
            audio.release()
        }
    }

    LaunchedEffect(state.isPlaying) {
        while (state.isPlaying) {
            state.refreshPosition()
            delay(50)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { state.player.pause() }
    return state
}

fun videoLength(context: Context, uri: Uri): Long {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L
    } catch (e: Exception) {
        0L
    } finally {
        retriever.release()
    }
}

// TextureView use kiya hai taaki filter turant (pause par bhi) dikhe
@Composable
fun VideoPreview(video: VideoState, modifier: Modifier = Modifier) {
    val clip = video.clips.getOrNull(video.currentIndex) ?: return
    Box(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { context -> TextureView(context).also { video.player.setVideoTextureView(it) } },
            update = { view ->
                view.setLayerPaint(Paint().apply {
                    colorFilter = ColorMatrixColorFilter(clip.filter.matrix())
                })
                val zoom = if (clip.effect == VideoEffect.Zoom) 1.25f else 1f
                view.scaleX = if (clip.effect == VideoEffect.Mirror) -zoom else zoom
                view.scaleY = zoom
            },
            onRelease = { video.player.clearVideoTextureView(it) },
            modifier = Modifier.aspectRatio(video.videoAspect)
        )
        if (clip.effect == VideoEffect.Vignette) {
            Box(Modifier.fillMaxSize().background(
                Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .85f)))
            ))
        }
    }
}

/** Clips ki timeline: tap/drag se seek, zoom par playhead ke saath scroll */
@Composable
fun ClipTimeline(video: VideoState, zoom: Float, color: Color) {
    val scroll = rememberScrollState()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val total = maxWidth * zoom
        val totalPx = with(LocalDensity.current) { total.toPx() }
        val viewPx = with(LocalDensity.current) { maxWidth.toPx() }
        LaunchedEffect(video.position, zoom) {
            scroll.scrollTo((totalPx * video.progress - viewPx / 2).toInt().coerceAtLeast(0))
        }
        Box(Modifier.horizontalScroll(scroll, enabled = false)) {
            Box(
                Modifier.width(total).fillMaxHeight()
                    .pointerInput(video, zoom) {
                        detectTapGestures { video.seekToFraction(it.x / size.width) }
                    }
                    .pointerInput(video, zoom) {
                        detectHorizontalDragGestures { change, _ ->
                            video.seekToFraction(change.position.x / size.width)
                        }
                    }
                    .drawBehind {
                        var x = 0f
                        video.clips.forEachIndexed { i, clip ->
                            val w = size.width * clip.length / video.duration.coerceAtLeast(1)
                            drawRect(
                                color.copy(alpha = if (i == video.currentIndex) .55f else .25f),
                                topLeft = Offset(x + 2f, 0f),
                                size = Size((w - 4f).coerceAtLeast(1f), size.height)
                            )
                            x += w
                        }
                        val head = size.width * video.progress
                        drawLine(Color.White, Offset(head, 0f), Offset(head, size.height), strokeWidth = 5f)
                    }
            )
        }
    }
}

fun formatTime(ms: Long): String {
    val seconds = ms / 1000
    return "%02d:%02d".format(seconds / 60, seconds % 60)
}
