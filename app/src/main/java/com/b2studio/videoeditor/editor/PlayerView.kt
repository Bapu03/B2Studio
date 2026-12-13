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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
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
import org.json.JSONArray
import org.json.JSONObject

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
    var videoVolume by mutableFloatStateOf(1f)
        private set
    var musicVolume by mutableFloatStateOf(0.8f)
        private set
    var fadeInMs by mutableLongStateOf(0L)
        private set
    var fadeOutMs by mutableLongStateOf(0L)
        private set
    private var nextId = 0L
    var clips by mutableStateOf(listOf<Clip>())
        private set
    var isPlaying by mutableStateOf(false)
    var position by mutableLongStateOf(0L)
    var ratio by mutableStateOf(CanvasRatio.Portrait)
    var previewWidth = 200f
    fun addMedia(type: LayerType, uri: Uri, aspect: Float, length: Long = 0L) {
        checkpoint()
        val start = if (type == LayerType.Video) position.coerceAtMost((duration - 100).coerceAtLeast(0)) else 0L
        val end = if (type == LayerType.Video) start + length else Long.MAX_VALUE
        val layer = Layer(nextId++, type, uri = uri, aspect = aspect, length = length, start = start, end = end)
        layers = layers + layer
        selectedLayer = layer.id
    }
    fun toggleLayerSound() = changeSelected { it.copy(muted = !it.muted) }
    fun setFont(font: Int) = changeSelected { it.copy(font = font) }
    fun setTextColor(color: Color) = changeSelected { it.copy(color = color) }
    fun setTextEffect(effect: TextEffect) = changeSelected { it.copy(effect = effect) }
    fun replaceClip(old: Clip, uri: Uri, length: Long) {
        val i = clips.indexOf(old)
        if (i >= 0 && length > 0) edit(replace(i, old.copy(uri = uri, start = 0, end = length)), startOf(i))
    }
    fun setLayerFilter(filter: VideoFilter) = changeSelected { it.copy(filter = filter) }
    fun setCrop(l: Float, t: Float, r: Float, b: Float) =
        changeSelected { it.copy(cropLeft = l, cropTop = t, cropRight = r, cropBottom = b) }
    fun setTime(start: Long, end: Long) = changeSelected {
        it.copy(start = start, end = if (it.type == LayerType.Video) minOf(end, start + it.length) else end)
    }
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
        applyAudioVolumes()
    }

    fun seekToFraction(fraction: Float) = seekTo((duration * fraction.coerceIn(0f, 1f)).toLong())

    fun refreshPosition() {
        val i = player.currentMediaItemIndex
        val clip = clips.getOrNull(i) ?: return
        position = (startOf(i) + (player.currentPosition / clip.speed).toLong()).coerceAtMost(duration)
        applyAudioVolumes()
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

    /** Reorder timeline clips while keeping the playhead on the same clip and offset. */
    fun reorderClip(fromIndex: Int, toIndex: Int) {
        if (fromIndex !in clips.indices || toIndex !in clips.indices || fromIndex == toIndex) return
        val oldClips = clips
        val activeIndex = currentIndex.coerceIn(oldClips.indices)
        val activeClip = oldClips[activeIndex]
        val offsetInActiveClip = (position - startOf(activeIndex)).coerceIn(0L, activeClip.length)
        val reordered = oldClips.toMutableList().apply {
            val moved = removeAt(fromIndex)
            add(toIndex, moved)
        }
        val newActiveIndex = reordered.indexOf(activeClip)
        val newPosition = reordered.take(newActiveIndex).sumOf { it.length } +
            offsetInActiveClip.coerceAtMost(activeClip.length)
        checkpoint()
        load(reordered, newPosition)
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

    /** Adds an auto-caption as an ordinary editable/exportable text layer. */
    fun addCaption(text: String, startMs: Long, endMs: Long) {
        if (text.isBlank() || endMs <= startMs) return
        checkpoint()
        val layer = Layer(
            id = nextId++, type = LayerType.Text, text = text,
            x = 0f, y = 0.78f, scale = 1.15f, color = Color.White,
            start = startMs.coerceAtLeast(0L), end = endMs.coerceAtMost(duration).coerceAtLeast(startMs + 1L),
            font = 0, effect = TextEffect.Box
        )
        layers = layers + layer
        selectedLayer = layer.id
    }

    fun updateLayerText(id: Long, text: String) {
        if (text.isBlank() || layers.none { it.id == id && it.type == LayerType.Text }) return
        checkpoint()
        layers = layers.map { if (it.id == id) it.copy(text = text) else it }
        selectedLayer = id
    }

    private fun changeSelected(change: (Layer) -> Layer) {
        if (layers.none { it.id == selectedLayer }) return
        checkpoint()
        layers = layers.map { if (it.id == selectedLayer) change(it) else it }
    }

    fun resizeLayer(factor: Float) = changeSelected { it.copy(scale = (it.scale * factor).coerceIn(.4f, 4f)) }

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
        applyAudioVolumes()
    }

    fun setMusicTrack(uri: Uri?) {
        player.pause()
        checkpoint()
        loadMusic(uri)
    }

    fun toggleMute() {
        muted = !muted
        applyAudioVolumes()
    }

    fun setVideoVolume(value: Float) {
        videoVolume = value.coerceIn(0f, 1f)
        applyAudioVolumes()
    }

    fun setMusicVolume(value: Float) {
        musicVolume = value.coerceIn(0f, 1f)
        applyAudioVolumes()
    }

    fun setFadeIn(value: Long) {
        fadeInMs = value.coerceIn(0L, 10_000L)
        applyAudioVolumes()
    }

    fun setFadeOut(value: Long) {
        fadeOutMs = value.coerceIn(0L, 10_000L)
        applyAudioVolumes()
    }

    private fun fadeFactor(timeMs: Long): Float {
        if (duration <= 0L) return 1f
        val fadeIn = fadeInMs.coerceAtMost(duration / 2)
        val fadeOut = fadeOutMs.coerceAtMost(duration / 2)
        val inGain = if (fadeIn > 0L) (timeMs.toFloat() / fadeIn).coerceIn(0f, 1f) else 1f
        val remaining = duration - timeMs
        val outGain = if (fadeOut > 0L) (remaining.toFloat() / fadeOut).coerceIn(0f, 1f) else 1f
        return minOf(inGain, outGain)
    }

    private fun applyAudioVolumes() {
        val fade = fadeFactor(position)
        player.volume = if (muted) 0f else videoVolume * fade
        audio.volume = musicVolume * fade
    }

    fun syncMusic(playing: Boolean) {
        applyAudioVolumes()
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

    /** Serialize the complete editable timeline for local draft autosave. */
    fun projectJson(): String = JSONObject().apply {
        put("version", 1)
        put("ratio", ratio.name)
        put("videoAspect", videoAspect.toDouble())
        put("muted", muted)
        put("videoVolume", videoVolume.toDouble())
        put("musicVolume", musicVolume.toDouble())
        put("fadeInMs", fadeInMs)
        put("fadeOutMs", fadeOutMs)
        put("position", position)
        put("music", music?.toString() ?: JSONObject.NULL)
        put("clips", JSONArray().apply {
            clips.forEach { c -> put(JSONObject().apply {
                put("uri", c.uri.toString()); put("start", c.start); put("end", c.end); put("speed", c.speed.toDouble())
                put("filter", c.filter.label); put("effect", c.effect.name)
            }) }
        })
        put("layers", JSONArray().apply {
            layers.forEach { l -> put(JSONObject().apply {
                put("id", l.id); put("type", l.type.name); put("text", l.text)
                put("uri", l.uri?.toString() ?: JSONObject.NULL); put("x", l.x.toDouble()); put("y", l.y.toDouble())
                put("scale", l.scale.toDouble()); put("color", l.color.toArgb()); put("start", l.start); put("end", l.end)
                put("aspect", l.aspect.toDouble()); put("length", l.length); put("muted", l.muted)
                put("font", l.font); put("effect", l.effect.name); put("filter", l.filter.label)
                put("cropLeft", l.cropLeft.toDouble()); put("cropTop", l.cropTop.toDouble())
                put("cropRight", l.cropRight.toDouble()); put("cropBottom", l.cropBottom.toDouble())
            }) }
        })
    }.toString()

    /** Restore a saved draft into the player and editor state. */
    fun restoreProjectJson(json: String) {
        val root = JSONObject(json)
        val restoredClips = mutableListOf<Clip>()
        val clipArray = root.optJSONArray("clips") ?: JSONArray()
        for (i in 0 until clipArray.length()) {
            val o = clipArray.optJSONObject(i) ?: continue
            val uri = Uri.parse(o.optString("uri"))
            val filter = VideoFilter.all.firstOrNull { it.label == o.optString("filter") } ?: VideoFilter.Original
            val effect = runCatching { VideoEffect.valueOf(o.optString("effect")) }.getOrDefault(VideoEffect.None)
            restoredClips += Clip(uri, o.optLong("start"), o.optLong("end"), o.optDouble("speed", 1.0).toFloat(), filter, effect)
        }
        val restoredLayers = mutableListOf<Layer>()
        val layerArray = root.optJSONArray("layers") ?: JSONArray()
        var maxId = -1L
        for (i in 0 until layerArray.length()) {
            val o = layerArray.optJSONObject(i) ?: continue
            val id = o.optLong("id"); maxId = maxOf(maxId, id)
            val type = runCatching { LayerType.valueOf(o.optString("type")) }.getOrDefault(LayerType.Text)
            val uriText = o.optString("uri").takeUnless { it == "null" || it.isBlank() }
            val filter = VideoFilter.all.firstOrNull { it.label == o.optString("filter") } ?: VideoFilter.Original
            val effect = runCatching { TextEffect.valueOf(o.optString("effect")) }.getOrDefault(TextEffect.None)
            restoredLayers += Layer(id, type, o.optString("text"), uriText?.let(Uri::parse),
                o.optDouble("x").toFloat(), o.optDouble("y").toFloat(), o.optDouble("scale", 1.0).toFloat(),
                color = Color(o.optInt("color", android.graphics.Color.WHITE)), start = o.optLong("start"), end = o.optLong("end", Long.MAX_VALUE),
                aspect = o.optDouble("aspect", 1.0).toFloat(), length = o.optLong("length"), filter = filter,
                muted = o.optBoolean("muted"), font = o.optInt("font"), effect = effect,
                cropLeft = o.optDouble("cropLeft").toFloat(), cropTop = o.optDouble("cropTop").toFloat(),
                cropRight = o.optDouble("cropRight").toFloat(), cropBottom = o.optDouble("cropBottom").toFloat())
        }
        ratio = runCatching { CanvasRatio.valueOf(root.optString("ratio")) }.getOrDefault(CanvasRatio.Portrait)
        videoAspect = root.optDouble("videoAspect", 9.0 / 16.0).toFloat()
        muted = root.optBoolean("muted")
        videoVolume = root.optDouble("videoVolume", 1.0).toFloat().coerceIn(0f, 1f)
        musicVolume = root.optDouble("musicVolume", 0.8).toFloat().coerceIn(0f, 1f)
        fadeInMs = root.optLong("fadeInMs", 0L).coerceIn(0L, 10_000L)
        fadeOutMs = root.optLong("fadeOutMs", 0L).coerceIn(0L, 10_000L)
        layers = restoredLayers
        selectedLayer = restoredLayers.lastOrNull()?.id
        nextId = maxId + 1
        val musicText = root.optString("music").takeUnless { it == "null" || it.isBlank() }
        loadMusic(musicText?.let(Uri::parse))
        undoStack = emptyList(); redoStack = emptyList()
        load(restoredClips, root.optLong("position", 0L))
        applyAudioVolumes()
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
                    colorFilter = ColorMatrixColorFilter(clip.filter.values())
                })
                val move = clip.effect.move(video.position)
                view.scaleX = move.sx
                view.scaleY = move.sy
                view.rotation = move.rotation
                view.translationX = move.shift * view.width / 2
            },
            onRelease = { video.player.clearVideoTextureView(it) },
            modifier = Modifier.aspectRatio(video.videoAspect)
        )
        Canvas(Modifier.fillMaxSize()) {
            val time = video.position
            drawIntoCanvas { clip.effect.draw(it.nativeCanvas, size.width, size.height, time) }
        }
    }
}

/** Timeline: tap to seek; long-press/drag a clip to change its order. */
@Composable
fun ClipTimeline(video: VideoState, zoom: Float, color: Color) {
    val scroll = rememberScrollState()
    var dragFrom by remember { mutableIntStateOf(-1) }
    var dragTo by remember { mutableIntStateOf(-1) }
    var dragX by remember { mutableFloatStateOf(0f) }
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
                        detectTapGestures { offset ->
                            if (dragFrom < 0) video.seekToFraction(offset.x / size.width)
                        }
                    }
                    .pointerInput(video.clips, zoom) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val duration = video.duration.coerceAtLeast(1L).toFloat()
                                val time = (offset.x / size.width).coerceIn(0f, 1f) * duration
                                var accumulated = 0f
                                dragFrom = video.clips.indexOfFirst { clip ->
                                    accumulated += clip.length.toFloat()
                                    time < accumulated
                                }.let { if (it < 0) video.clips.lastIndex else it }
                                dragTo = dragFrom
                                dragX = offset.x
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                if (dragFrom >= 0 && video.duration > 0L) {
                                    dragX = (dragX + amount.x).coerceIn(0f, size.width.toFloat())
                                    val targetTime = dragX / size.width * video.duration
                                    var accumulated = 0f
                                    dragTo = video.clips.indexOfFirst { clip ->
                                        accumulated += clip.length.toFloat()
                                        targetTime < accumulated
                                    }.let { if (it < 0) video.clips.lastIndex else it }
                                }
                            },
                            onDragEnd = {
                                if (dragFrom >= 0 && dragTo >= 0) video.reorderClip(dragFrom, dragTo)
                                dragFrom = -1
                                dragTo = -1
                            },
                            onDragCancel = {
                                dragFrom = -1
                                dragTo = -1
                            }
                        )
                    }
                    .drawBehind {
                        if (video.duration <= 0L) return@drawBehind
                        var x = 0f
                        video.clips.forEachIndexed { i, clip ->
                            val w = size.width * clip.length / video.duration.toFloat()
                            val isDragged = i == dragFrom
                            val isTarget = i == dragTo && dragFrom >= 0
                            drawRect(
                                color.copy(alpha = when { isDragged -> .9f; isTarget -> .55f; i == video.currentIndex -> .55f; else -> .25f }),
                                topLeft = Offset(x + 2f, if (isDragged) 3f else 0f),
                                size = Size((w - 4f).coerceAtLeast(1f), if (isDragged) size.height - 6f else size.height)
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
