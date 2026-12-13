package com.b2studio.videoeditor.editor

import android.net.Uri
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class LayerType { Text, Sticker, Photo, Video }

// x, y: -1 (left/top) se 1 (right/bottom)
data class Layer(
    val id: Long, val type: LayerType, val text: String = "", val uri: Uri? = null,
    val x: Float = 0f, val y: Float = 0f, val scale: Float = 1f, val color: Color = Color.White,
    val start: Long = 0L, val end: Long = Long.MAX_VALUE,
    val aspect: Float = 1f, val length: Long = 0L, val filter: VideoFilter = VideoFilter.Original,
    val muted: Boolean = false, val font: Int = 0, val effect: TextEffect = TextEffect.None,
    val cropLeft: Float = 0f, val cropTop: Float = 0f, val cropRight: Float = 0f, val cropBottom: Float = 0f
)


@Composable
fun LayersView(video: VideoState, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.clipToBounds()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        video.previewWidth = w / LocalDensity.current.density
        video.layers.filter { video.position >= it.start && video.position <= it.end }.forEach { layer ->
            key(layer.id) {
                Box(
                    Modifier.align(BiasAlignment(layer.x, layer.y))
                        .border(1.dp, if (video.selectedLayer == layer.id) Color.White else Color.Transparent)
                        .pointerInput(layer.id) { detectTapGestures { video.selectedLayer = layer.id } }
                        .pointerInput(layer.id, w, h) {
                            detectDragGestures(onDragStart = {
                                video.selectedLayer = layer.id
                                video.checkpoint()
                            }) { change, drag ->
                                change.consume()
                                video.moveLayer(layer.id, drag.x * 2 / w, drag.y * 2 / h)
                            }
                        }
                ) {
                    when (layer.type) {
                        LayerType.Photo, LayerType.Video -> MediaLayer(layer, video)
                        LayerType.Sticker -> Text(layer.text, fontSize = (36 * layer.scale).sp)
                        LayerType.Text -> StyledText(layer)
                    }
                }
            }
        }
    }
}
