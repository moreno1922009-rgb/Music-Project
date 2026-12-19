package com.mochyy.mochymusic.account

import kotlin.math.roundToInt

/** Center in source pixels, shared by the preview and the saved photo. */
internal data class PortraitCrop(val x: Float, val y: Float, val zoom: Float) {
    companion object {
        fun centered(width: Int, height: Int) = PortraitCrop(width / 2f, height / 2f, 1f)
    }

    data class Window(val left: Int, val top: Int, val side: Int)

    private fun side(width: Int, height: Int) =
        (minOf(width, height) / zoom.coerceIn(1f, 3f)).roundToInt().coerceAtLeast(1)

    fun window(width: Int, height: Int): Window {
        val side = side(width, height)
        return Window(
            (x - side / 2f).roundToInt().coerceIn(0, width - side),
            (y - side / 2f).roundToInt().coerceIn(0, height - side),
            side,
        )
    }

    // Drag and focus are fractions of the preview side. Keep the pinch point under the fingers.
    fun adjust(width: Int, height: Int, scale: Float, dx: Float = 0f, dy: Float = 0f,
               focusX: Float = 0f, focusY: Float = 0f): PortraitCrop {
        val next = copy(zoom = scale.coerceIn(1f, 3f))
        val size = next.side(width, height)
        val delta = side(width, height) - size
        val half = size / 2f
        return next.copy(
            x = (x - dx * size + focusX * delta).coerceIn(half, width - half),
            y = (y - dy * size + focusY * delta).coerceIn(half, height - half),
        )
    }
}
