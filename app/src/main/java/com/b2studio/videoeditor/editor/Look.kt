package com.b2studio.videoeditor.editor

import android.graphics.ColorMatrix

// Android ColorMatrix: har row = R, G, B, A, offset (0-255)
private fun matrix(vararg v: Float) = ColorMatrix(v)

private fun scaled(r: Float, g: Float, b: Float, lift: Float = 0f) = matrix(
    r, 0f, 0f, 0f, lift,
    0f, g, 0f, 0f, lift,
    0f, 0f, b, 0f, lift,
    0f, 0f, 0f, 1f, 0f
)

enum class VideoFilter(val label: String, val matrix: () -> ColorMatrix) {
    Original("Original", { ColorMatrix() }),
    BlackWhite("B&W", { ColorMatrix().apply { setSaturation(0f) } }),
    Warm("Warm", { scaled(1.15f, 1.03f, .85f) }),
    Cool("Cool", { scaled(.88f, 1f, 1.18f) }),
    Vivid("Vivid", { ColorMatrix().apply { setSaturation(1.6f) } }),
    Sepia("Sepia", {
        matrix(
            .393f, .769f, .189f, 0f, 0f,
            .349f, .686f, .168f, 0f, 0f,
            .272f, .534f, .131f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    }),
    Fade("Fade", { scaled(.8f, .8f, .8f, 35f) })
}

enum class VideoEffect(val label: String) {
    None("None"), Vignette("Vignette"), Mirror("Mirror"), Zoom("Zoom")
}

enum class CanvasRatio(val label: String, val value: Float) {
    Portrait("9:16", 9f / 16f), Square("1:1", 1f), Landscape("16:9", 16f / 9f)
}
