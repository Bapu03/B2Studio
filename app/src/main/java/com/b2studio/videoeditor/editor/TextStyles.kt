@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.b2studio.videoeditor.editor

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class TextFont(val label: String, family: String, style: Int = Typeface.NORMAL) {
    val face: Typeface = Typeface.create(family, style)
}

val textFonts by lazy {
    listOf(
        TextFont("Bold", "sans-serif", Typeface.BOLD), TextFont("Normal", "sans-serif"),
        TextFont("Italic", "sans-serif", Typeface.ITALIC), TextFont("Thin", "sans-serif-thin"),
        TextFont("Light", "sans-serif-light"), TextFont("Medium", "sans-serif-medium"),
        TextFont("Heavy", "sans-serif-black"), TextFont("Narrow", "sans-serif-condensed"),
        TextFont("Narrow Bold", "sans-serif-condensed", Typeface.BOLD), TextFont("Serif", "serif"),
        TextFont("Serif Bold", "serif", Typeface.BOLD), TextFont("Serif Italic", "serif", Typeface.BOLD_ITALIC),
        TextFont("Mono", "monospace"), TextFont("Typewriter", "serif-monospace"),
        TextFont("Casual", "casual"), TextFont("Cursive", "cursive"),
        TextFont("Cursive Bold", "cursive", Typeface.BOLD), TextFont("Small Caps", "sans-serif-smallcaps")
    )
}

val textColors = listOf(
    0xFFFFFFFF, 0xFF000000, 0xFFFF1744, 0xFFFF4081, 0xFFE040FB, 0xFF9B5CFF, 0xFF536DFE, 0xFF448AFF,
    0xFF00E5FF, 0xFF1DE9B6, 0xFF00E676, 0xFFC6FF00, 0xFFFFEA00, 0xFFFFC400, 0xFFFF9100, 0xFF8D6E63
).map { Color(it) }

enum class TextEffect(val label: String, vararg val gradient: Long) {
    None("None"), Shadow("Shadow"), Outline("Outline"), Neon("Neon"), ThreeD("3D"),
    Box("Black box"), Label("Color box"), Underline("Underline"), Hollow("Hollow"),
    Rainbow("Rainbow", 0xFFFF1744, 0xFFFFEA00, 0xFF00E676, 0xFF448AFF, 0xFFE040FB),
    Gold("Gold", 0xFFFFF3B0, 0xFFFFC400, 0xFFB8860B), Fire("Fire", 0xFFFFEA00, 0xFFFF9100, 0xFFD50000),
    Ocean("Ocean", 0xFF00E5FF, 0xFF2962FF), Candy("Candy", 0xFFFF4081, 0xFF7C4DFF),
    Silver("Silver", 0xFFFFFFFF, 0xFF9E9E9E, 0xFFFFFFFF)
}

private fun paint(layer: Layer, px: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textSize = px
    typeface = textFonts[layer.font].face
    color = layer.color.toArgb()
}

/** Text + aas-paas ki jagah (shadow/outline ke liye) */
fun textBounds(layer: Layer, px: Float): Pair<Float, Float> {
    val p = paint(layer, px)
    return (p.measureText(layer.text) + px * .8f) to (p.descent() - p.ascent() + px * .5f)
}

// Preview aur export dono isi se text banate hain
fun drawStyledText(canvas: Canvas, layer: Layer, px: Float, left: Float, top: Float) {
    val p = paint(layer, px)
    val (w, h) = textBounds(layer, px)
    val x = left + px * .4f
    val y = top + px * .25f - p.ascent()
    fun text(on: Paint, dx: Float = 0f) = canvas.drawText(layer.text, x + dx, y + dx, on)
    fun stroke(argb: Int, width: Float) = Paint(p).apply {
        style = Paint.Style.STROKE; strokeWidth = width; strokeJoin = Paint.Join.ROUND; color = argb
    }
    val black = android.graphics.Color.BLACK
    val white = android.graphics.Color.WHITE
    when (layer.effect) {
        TextEffect.Shadow -> p.setShadowLayer(px * .12f, px * .08f, px * .08f, black)
        TextEffect.Outline -> text(stroke(if (layer.color == Color.Black) white else black, px * .16f))
        TextEffect.Neon -> { p.setShadowLayer(px * .35f, 0f, 0f, p.color); text(p); text(p); p.color = white }
        TextEffect.ThreeD -> for (i in 6 downTo 1) text(Paint(p).apply { color = 0xFF555555.toInt() }, px * .02f * i)
        TextEffect.Box, TextEffect.Label -> {
            val back = Paint(Paint.ANTI_ALIAS_FLAG)
            back.color = if (layer.effect == TextEffect.Box) 0xCC000000.toInt() else p.color
            canvas.drawRoundRect(left, top, left + w, top + h, px * .25f, px * .25f, back)
            if (layer.effect == TextEffect.Label) p.color = if (layer.color == Color.White) black else white
        }
        TextEffect.Underline -> canvas.drawRect(x, y + px * .15f, left + w - px * .4f, y + px * .25f, p)
        TextEffect.Hollow -> { canvas.drawText(layer.text, x, y, stroke(p.color, px * .05f)); return }
        else -> if (layer.effect.gradient.isNotEmpty()) {
            val colors = IntArray(layer.effect.gradient.size) { layer.effect.gradient[it].toInt() }
            p.shader = LinearGradient(left, top, left + w, top + h, colors, null, Shader.TileMode.CLAMP)
        }
    }
    text(p)
}

@Composable
fun StyledText(layer: Layer) {
    val density = LocalDensity.current
    val px = with(density) { (20 * layer.scale).sp.toPx() }
    val (w, h) = textBounds(layer, px)
    androidx.compose.foundation.Canvas(Modifier.size(with(density) { w.toDp() }, with(density) { h.toDp() })) {
        drawIntoCanvas { drawStyledText(it.nativeCanvas, layer, px, 0f, 0f) }
    }
}

@Composable
fun TextStyleOptions(video: VideoState, onTime: () -> Unit) {
    val layer = video.layers.find { it.id == video.selectedLayer } ?: return
    @Composable
    fun chip(label: String, selected: Boolean, family: FontFamily? = null, pick: () -> Unit) {
        Text(
            label, color = Color.White, fontSize = 15.sp, fontFamily = family,
            modifier = Modifier.clip(RoundedCornerShape(10.dp))
                .background(if (selected) Color(0xFF9B5CFF) else Color(0xFF2A2A36))
                .clickable { pick() }.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
    Column(Modifier.padding(16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = onTime) { Text("Time: kab se kab tak") }
        Text("Font")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            textFonts.forEachIndexed { i, font -> chip(font.label, layer.font == i, FontFamily(font.face)) { video.setFont(i) } }
        }
        Text("Color")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            textColors.forEach { color ->
                Box(Modifier.size(36.dp).clip(CircleShape).background(color)
                    .border(if (layer.color == color) 4.dp else 1.dp, Color.Gray, CircleShape)
                    .clickable { video.setTextColor(color) })
            }
        }
        Text("Color effect")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextEffect.values().forEach { chip(it.label, layer.effect == it) { video.setTextEffect(it) } }
        }
    }
}
