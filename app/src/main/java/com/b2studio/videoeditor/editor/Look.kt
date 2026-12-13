package com.b2studio.videoeditor.editor

import android.graphics.*

data class VideoFilter(
    val label: String, val sat: Float = 1f, val r: Float = 1f, val g: Float = 1f, val b: Float = 1f,
    val contrast: Float = 1f, val lift: Float = 0f
) {
    fun values(): FloatArray {
        val m = ColorMatrix().apply { setSaturation(sat) }
        val shift = 128f * (1 - contrast) + lift
        m.postConcat(ColorMatrix(floatArrayOf(
            r * contrast, 0f, 0f, 0f, shift,
            0f, g * contrast, 0f, 0f, shift,
            0f, 0f, b * contrast, 0f, shift,
            0f, 0f, 0f, 1f, 0f
        )))
        return m.array
    }

    companion object {
        val Original = VideoFilter("Original")
        val all by lazy {
            listOf(
                Original, VideoFilter("B&W", 0f), VideoFilter("Noir", 0f, contrast = 1.45f),
                VideoFilter("Silver", 0f, lift = 25f), VideoFilter("Warm", r = 1.15f, g = 1.03f, b = .85f),
                VideoFilter("Cool", r = .88f, b = 1.18f), VideoFilter("Vivid", 1.6f), VideoFilter("Pop", 1.9f, contrast = 1.15f),
                VideoFilter("Sepia", 0f, 1.2f, 1f, .75f), VideoFilter("Vintage", .6f, 1.1f, 1f, .8f, .9f, 15f),
                VideoFilter("Fade", .8f, contrast = .8f, lift = 15f), VideoFilter("Retro", .8f, 1.2f, .95f, .9f, 1.1f),
                VideoFilter("Cinema", .85f, 1.05f, 1f, 1.1f, 1.2f, -8f), VideoFilter("Teal", 1.1f, .85f, 1.08f, 1.1f),
                VideoFilter("Golden", 1.15f, 1.2f, 1.08f, .7f), VideoFilter("Rose", 1f, 1.18f, .92f, 1.02f),
                VideoFilter("Purple", 1f, 1.1f, .85f, 1.2f), VideoFilter("Forest", 1.1f, .9f, 1.15f, .9f),
                VideoFilter("Sunset", 1.25f, 1.25f, .95f, .8f), VideoFilter("Ice", .7f, .9f, 1.05f, 1.25f, lift = 10f),
                VideoFilter("Bright", lift = 30f), VideoFilter("Dark", lift = -35f),
                VideoFilter("Contrast", contrast = 1.35f), VideoFilter("Soft", .9f, contrast = .88f, lift = 12f)
            )
        }
    }
}

enum class VideoEffect(val label: String) {
    None("None"), Vignette("Vignette"), Mirror("Mirror"), Flip("Flip"), Zoom("Zoom"), Pulse("Pulse"),
    Shake("Shake"), Swing("Swing"), Spin("Spin"), Flash("Flash"), Disco("Disco"), Snow("Snow"),
    Rain("Rain"), Hearts("Hearts"), Stars("Stars"), Confetti("Confetti"), Bars("Cinema bars"),
    Frame("Frame"), Lines("Scanlines")
}

class Move(val sx: Float = 1f, val sy: Float = 1f, val rotation: Float = 0f, val shift: Float = 0f)

fun VideoEffect.move(t: Long): Move {
    val wave = kotlin.math.sin(t / 250.0).toFloat()
    return when (this) {
        VideoEffect.Mirror -> Move(sx = -1f)
        VideoEffect.Flip -> Move(sy = -1f)
        VideoEffect.Zoom -> Move(1.25f, 1.25f)
        VideoEffect.Pulse -> Move(1.1f + .1f * wave, 1.1f + .1f * wave)
        VideoEffect.Shake -> Move(1.1f, 1.1f, shift = .04f * kotlin.math.sin(t / 25.0).toFloat())
        VideoEffect.Swing -> Move(1.15f, 1.15f, 6f * wave)
        VideoEffect.Spin -> Move(rotation = (t % 3000) * .12f)
        else -> Move()
    }
}

/** Preview aur export dono isi se effect draw karte hain */
fun VideoEffect.draw(canvas: Canvas, w: Float, h: Float, t: Long) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    fun fall(count: Int, speed: Float, item: (Float, Float, Int) -> Unit) {
        for (i in 0 until count) item((i * 137 % 100) / 100f * w, ((i * 61 % 100) / 100f + t / speed) % 1f * h, i)
    }
    val colors = intArrayOf(Color.RED, Color.YELLOW, Color.CYAN, Color.MAGENTA, Color.GREEN)
    when (this) {
        VideoEffect.Vignette -> {
            p.shader = RadialGradient(w / 2, h / 2, maxOf(w, h) * .65f, Color.TRANSPARENT, 0xD9000000.toInt(), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, p)
        }
        VideoEffect.Flash -> if (t % 800 < 100) canvas.drawColor(0xAAFFFFFF.toInt())
        VideoEffect.Disco -> canvas.drawColor((colors[(t / 300 % 5).toInt()] and 0x00FFFFFF) or 0x44000000)
        VideoEffect.Snow -> fall(60, 4000f) { x, y, i -> p.color = Color.WHITE; canvas.drawCircle(x, y, w * (.005f + i % 3 * .003f), p) }
        VideoEffect.Rain -> fall(80, 800f) { x, y, _ -> p.color = 0x99AACCFF.toInt(); p.strokeWidth = w * .004f; canvas.drawLine(x, y, x - w * .01f, y + h * .04f, p) }
        VideoEffect.Hearts, VideoEffect.Stars -> fall(18, 3500f) { x, y, _ -> p.textSize = w * .08f; canvas.drawText(if (this == VideoEffect.Hearts) "❤️" else "✨", x, y, p) }
        VideoEffect.Confetti -> fall(70, 2500f) { x, y, i -> p.color = colors[i % 5]; canvas.drawRect(x, y, x + w * .02f, y + w * .012f, p) }
        VideoEffect.Bars -> { p.color = Color.BLACK; canvas.drawRect(0f, 0f, w, h * .11f, p); canvas.drawRect(0f, h * .89f, w, h, p) }
        VideoEffect.Frame -> { p.color = Color.WHITE; p.style = Paint.Style.STROKE; p.strokeWidth = w * .06f; canvas.drawRect(0f, 0f, w, h, p) }
        VideoEffect.Lines -> { p.color = 0x55000000; var y = 0f; while (y < h) { canvas.drawRect(0f, y, w, y + h * .004f, p); y += h * .012f } }
        else -> {}
    }
}

enum class CanvasRatio(val label: String, val value: Float, val width: Int, val height: Int) {
    Portrait("9:16", 9f / 16f, 720, 1280), Square("1:1", 1f, 720, 720), Landscape("16:9", 16f / 9f, 1280, 720)
}
