@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.b2studio.videoeditor.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.emoji2.emojipicker.EmojiPickerView

@Composable
fun EditorSheet(kind: String, video: VideoState, onClose: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose) {
        val clip = video.clips.getOrNull(video.currentIndex)
        var current by remember(kind) { mutableStateOf(kind) }
        when (current) {
            "Stickers" -> AndroidView(
                factory = { context ->
                    EmojiPickerView(context).apply {
                        setOnEmojiPickedListener { video.addLayer(LayerType.Sticker, it.emoji); onClose() }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(360.dp)
            )
            "Filters" -> Options(VideoFilter.all, { it.label }, { it == clip?.filter }) { video.setFilter(it) }
            "Effects" -> Options(VideoEffect.values().toList(), { it.label }, { it == clip?.effect }) { video.setEffect(it) }
            "Layer filter" -> {
                val layer = video.layers.find { it.id == video.selectedLayer }
                Options(VideoFilter.all, { it.label }, { it == layer?.filter }) { video.setLayerFilter(it) }
            }
            "Crop" -> video.layers.find { it.id == video.selectedLayer }?.let { layer ->
                var cuts by remember { mutableStateOf(listOf(layer.cropLeft, layer.cropTop, layer.cropRight, layer.cropBottom)) }
                Column(Modifier.padding(horizontal = 24.dp)) {
                    listOf("Left", "Top", "Right", "Bottom").forEachIndexed { i, name ->
                        Text("$name: ${(cuts[i] * 100).toInt()}%", fontSize = 12.sp)
                        Slider(value = cuts[i], valueRange = 0f..0.45f,
                            onValueChange = { v -> cuts = cuts.toMutableList().also { it[i] = v } })
                    }
                    Button(onClick = { video.setCrop(cuts[0], cuts[1], cuts[2], cuts[3]); onClose() }) { Text("Crop lagao") }
                    Spacer(Modifier.height(24.dp))
                }
            } ?: Unit
            "Text style" -> TextStyleOptions(video) { current = "Time" }
            "Time" -> {
                val layer = video.layers.find { it.id == video.selectedLayer }
                val total = video.duration.toFloat().coerceAtLeast(1f)
                if (layer != null) {
                    var range by remember { mutableStateOf(layer.start.toFloat().coerceAtMost(total)..layer.end.toFloat().coerceAtMost(total)) }
                    Column(Modifier.padding(24.dp)) {
                        Text("Kab se kab tak: ${formatTime(range.start.toLong())} - ${formatTime(range.endInclusive.toLong())}")
                        RangeSlider(value = range, onValueChange = { range = it; video.seekTo(it.start.toLong()) }, valueRange = 0f..total)
                        Button(onClick = { video.setTime(range.start.toLong(), range.endInclusive.toLong()); onClose() }) { Text("Set") }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> Options(items: List<T>, label: (T) -> String, selected: (T) -> Boolean, pick: (T) -> Unit) {
    LazyVerticalGrid(GridCells.Fixed(4), Modifier.fillMaxWidth().height(280.dp).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items) { item ->
            Text(
                label(item), fontSize = 12.sp, textAlign = TextAlign.Center, color = Color.White,
                modifier = Modifier.clip(RoundedCornerShape(12.dp))
                    .background(if (selected(item)) Color(0xFF9B5CFF) else Color(0xFF2A2A36))
                    .clickable { pick(item) }.padding(vertical = 20.dp)
            )
        }
    }
}

@Composable
fun ExportDialog(durationMs: Long, onClose: () -> Unit, onExport: (ExportSettings) -> Unit) {
    var settings by remember { mutableStateOf(ExportSettings()) }
    val sizeMb = settings.bitrate.toLong() * durationMs / 1000 / 8 / 1_000_000

    @Composable
    fun <T> choice(title: String, items: List<T>, current: T, label: (T) -> String, pick: (T) -> Unit) {
        Text(title, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items.forEach { item ->
                Text(
                    label(item), fontSize = 12.sp, color = Color.White,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp))
                        .background(if (item == current) Color(0xFF9B5CFF) else Color(0xFF3A3A48))
                        .clickable { pick(item) }.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Export settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                choice("Resolution", listOf(480, 720, 1080, 1440), settings.res,
                    { if (it == 1440) "2K" else "${it}p" }) { settings = settings.copy(res = it) }
                choice("Frame rate (FPS)", listOf(0, 24, 30), settings.fps,
                    { if (it == 0) "Original" else "$it" }) { settings = settings.copy(fps = it) }
                choice("Quality", listOf("Low", "Medium", "High"), settings.quality, { it }) { settings = settings.copy(quality = it) }
                Text("Andaazan size: $sizeMb MB", fontSize = 12.sp)
            }
        },
        confirmButton = { Button(onClick = { onExport(settings) }) { Text("Export") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}
