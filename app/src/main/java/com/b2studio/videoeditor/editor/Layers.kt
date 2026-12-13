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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

enum class LayerType { Text, Sticker, Photo }

// x, y: -1 (left/top) se 1 (right/bottom)
data class Layer(
    val id: Long, val type: LayerType, val text: String = "", val uri: Uri? = null,
    val x: Float = 0f, val y: Float = 0f, val scale: Float = 1f, val color: Color = Color.White
)

val stickers = listOf("😀", "😂", "😍", "🔥", "❤️", "⭐", "👍", "🎉")
val textColors = listOf(Color.White, Color.Yellow, Color.Red, Color.Cyan, Color.Black)

@Composable
fun LayersView(video: VideoState, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.clipToBounds()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        video.layers.forEach { layer ->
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
                        LayerType.Photo -> AsyncImage(layer.uri, null, Modifier.size((90 * layer.scale).dp))
                        LayerType.Sticker -> Text(layer.text, fontSize = (36 * layer.scale).sp)
                        LayerType.Text -> Text(layer.text, color = layer.color, fontWeight = FontWeight.Bold, fontSize = (20 * layer.scale).sp)
                    }
                }
            }
        }
    }
}
