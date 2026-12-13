package com.b2studio.videoeditor.editor

import android.content.ContentValues
import android.content.Context
import android.graphics.*
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.audio.GainProcessor
import androidx.media3.common.audio.DefaultGainProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.*
import androidx.media3.transformer.*
import com.google.common.collect.ImmutableList
import java.io.File

// res = chhoti side (720p = 720); fps 0 = original
data class ExportSettings(val res: Int = 1080, val fps: Int = 0, val quality: String = "Medium") {
    val bitrate: Int
        get() {
            val medium = when (res) { 480 -> 2_500_000; 720 -> 5_000_000; 1080 -> 10_000_000; else -> 18_000_000 }
            return when (quality) { "Low" -> medium / 2; "High" -> medium * 8 / 5; else -> medium }
        }
}

internal fun photo(context: Context, uri: Uri): Bitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            d.setTargetSampleSize(maxOf(1, info.size.width / 1000))
        }
    } else context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
}.getOrNull()

// Effect, text, sticker aur photo har frame par draw hote hain
private class FrameOverlay(
    val layers: List<Layer>, val photos: Map<Long, Bitmap>, val videos: Map<Long, MediaMetadataRetriever>, val effect: VideoEffect,
    val offset: Long, val w: Int, val h: Int, val unit: Float
) : BitmapOverlay() {
    private val frames by lazy { Array(2) { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) } }
    private var index = 0
    private var first = -1L

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        if (first < 0) first = presentationTimeUs
        val time = offset + (presentationTimeUs - first) / 1000
        index = 1 - index
        val frame = frames[index]
        frame.eraseColor(Color.TRANSPARENT)
        val canvas = Canvas(frame)
        effect.draw(canvas, w.toFloat(), h.toFloat(), time)
        layers.filter { time >= it.start && time <= it.end }.forEach { layer ->
            fun place(size: Float, room: Int, bias: Float) = (room - size) * (bias + 1) / 2
            val image = photos[layer.id] ?: videos[layer.id]?.let { frameAt(it, (time - layer.start).coerceIn(0, layer.length)) }
            if (image != null) {
                val (bw, bh) = layer.boxSize()
                val iw = bw * unit
                val ih = bh * unit
                val x = place(iw, w, layer.x)
                val y = place(ih, h, layer.y)
                val source = Rect(
                    (image.width * layer.cropLeft).toInt(), (image.height * layer.cropTop).toInt(),
                    (image.width * (1 - layer.cropRight)).toInt(), (image.height * (1 - layer.cropBottom)).toInt()
                )
                val paint = Paint(Paint.FILTER_BITMAP_FLAG)
                paint.colorFilter = ColorMatrixColorFilter(layer.filter.values())
                canvas.drawBitmap(image, source, RectF(x, y, x + iw, y + ih), paint)
            } else if (layer.type == LayerType.Text) {
                val px = 20 * layer.scale * unit
                val (tw, th) = textBounds(layer, px)
                drawStyledText(canvas, layer, px, place(tw, w, layer.x), place(th, h, layer.y))
            } else if (layer.type == LayerType.Sticker) {
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                p.textSize = 36 * layer.scale * unit
                val height = p.descent() - p.ascent()
                canvas.drawText(layer.text, place(p.measureText(layer.text), w, layer.x), place(height, h, layer.y) - p.ascent(), p)
            }
        }
        return frame
    }
}

// Video overlay ka frame; choti size mein taaki memory bache
private fun frameAt(retriever: MediaMetadataRetriever, ms: Long): Bitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= 27) {
        retriever.getScaledFrameAtTime(ms * 1000, MediaMetadataRetriever.OPTION_CLOSEST, 720, 720)
    } else retriever.getFrameAtTime(ms * 1000, MediaMetadataRetriever.OPTION_CLOSEST)
}.getOrNull()

private fun rgb(filter: VideoFilter): RgbMatrix {
    val v = filter.values()
    // 4x4 column-major; offset aakhri column mein
    val m = floatArrayOf(
        v[0], v[5], v[10], 0f, v[1], v[6], v[11], 0f, v[2], v[7], v[12], 0f,
        v[4] / 255f, v[9] / 255f, v[14] / 255f, 1f
    )
    return RgbMatrix { _, _ -> m }
}

@OptIn(UnstableApi::class)
fun exportVideo(context: Context, video: VideoState, settings: ExportSettings, onDone: (String?) -> Unit): Transformer {
    val size = video.ratio
    val width = size.width * settings.res / 720 / 2 * 2
    val height = size.height * settings.res / 720 / 2 * 2
    val unit = width / video.previewWidth.coerceAtLeast(1f)
    val photos = video.layers.filter { it.type == LayerType.Photo }
        .mapNotNull { l -> l.uri?.let { photo(context, it) }?.let { l.id to it } }.toMap()
    val videos = video.layers.filter { it.type == LayerType.Video }
        .associate { it.id to MediaMetadataRetriever().apply { setDataSource(context, it.uri!!) } }
    var offset = 0L
    val items = video.clips.mapIndexed { clipIndex, clip ->
        val media = MediaItem.Builder().setUri(clip.uri).setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder().setStartPositionMs(clip.start).setEndPositionMs(clip.end).build()
        ).build()
        val overlay = FrameOverlay(video.layers, photos, videos, clip.effect, offset, width, height, unit)
        offset += clip.length
        val visuals = mutableListOf<Effect>()
        if (clip.speed != 1f) visuals += SpeedChangeEffect(clip.speed)
        if (clip.filter != VideoFilter.Original) visuals += rgb(clip.filter)
        val aspect = size.value
        visuals += Presentation.createForWidthAndHeight(width, height, Presentation.LAYOUT_SCALE_TO_FIT)
        visuals += MatrixTransformation { us ->
            val move = clip.effect.move(us / 1000)
            Matrix().apply {
                postScale(move.sx * aspect, move.sy)
                postRotate(-move.rotation)
                postScale(1 / aspect, 1f)
                postTranslate(move.shift, 0f)
            }
        }
        if (settings.fps > 0) visuals += FrameDropEffect.createDefaultFrameDropEffect(settings.fps.toFloat())
        visuals += OverlayEffect(ImmutableList.of<TextureOverlay>(overlay))
        val sound = mutableListOf<androidx.media3.common.audio.AudioProcessor>()
        if (clip.speed != 1f) sound += SonicAudioProcessor().apply { setSpeed(clip.speed) }
        if (!video.muted && video.videoVolume > 0f) {
            val gain = DefaultGainProvider.Builder(video.videoVolume)
            if (clipIndex == 0 && video.fadeInMs > 0L) {
                gain.addFadeAt(0L, minOf(video.fadeInMs, video.duration / 2) * 1_000L, DefaultGainProvider.FADE_IN_LINEAR)
            }
            if (clipIndex == video.clips.lastIndex && video.fadeOutMs > 0L) {
                val fade = minOf(video.fadeOutMs, video.duration / 2)
                gain.addFadeAt((clip.length - fade).coerceAtLeast(0L) * 1_000L, fade * 1_000L, DefaultGainProvider.FADE_OUT_LINEAR)
            }
            sound += GainProcessor(gain.build())
        }
        EditedMediaItem.Builder(media).setRemoveAudio(video.muted || video.videoVolume <= 0f)
            .setEffects(Effects(sound, visuals)).build()
    }
    val sequences = mutableListOf(EditedMediaItemSequence.withAudioAndVideoFrom(items))
    video.music?.let { uri ->
        if (video.musicVolume > 0f && video.duration > 0L) {
            val songItem = MediaItem.Builder().setUri(uri).setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder().setEndPositionMs(video.duration).build()
            ).build()
            val gain = DefaultGainProvider.Builder(video.musicVolume)
            if (video.fadeInMs > 0L) gain.addFadeAt(0L, minOf(video.fadeInMs, video.duration / 2) * 1_000L, DefaultGainProvider.FADE_IN_LINEAR)
            if (video.fadeOutMs > 0L) {
                val fade = minOf(video.fadeOutMs, video.duration / 2)
                gain.addFadeAt((video.duration - fade).coerceAtLeast(0L) * 1_000L, fade * 1_000L, DefaultGainProvider.FADE_OUT_LINEAR)
            }
            val song = EditedMediaItem.Builder(songItem).setRemoveVideo(true)
                .setEffects(Effects(listOf(GainProcessor(gain.build())), emptyList())).build()
            sequences += EditedMediaItemSequence.withAudioFrom(listOf(song))
        }
    }
    sequences += overlaySounds(context, video.layers, video.duration)
    val file = File(context.cacheDir, "export.mp4")
    val transformer = Transformer.Builder(context)
        .setVideoMimeType(MimeTypes.VIDEO_H264)
        .setAudioMimeType(MimeTypes.AUDIO_AAC)
        .setEncoderFactory(
            DefaultEncoderFactory.Builder(context)
                .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(settings.bitrate).build())
                .build()
        )
        .addListener(object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                videos.values.forEach { it.release() }
                onDone(runCatching { save(context, file) }.getOrElse { "Save error: ${it.message}" })
            }
            override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                videos.values.forEach { it.release() }
                onDone("Export error: ${exportException.errorCodeName}")
            }
        }).build()
    transformer.start(Composition.Builder(sequences).experimentalSetForceAudioTrack(true).build(), file.absolutePath)
    return transformer
}

private fun save(context: Context, file: File): String {
    val name = "B2Studio_${System.currentTimeMillis()}.mp4"
    if (Build.VERSION.SDK_INT < 29) {
        val out = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), name)
        file.copyTo(out)
        return "Saved: ${out.absolutePath}"
    }
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, name)
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/B2Studio")
    }
    val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)!!
    context.contentResolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
    file.delete()
    rememberExport(context, uri, name)
    return "Gallery mein save ho gaya (Movies/B2Studio)"
}
