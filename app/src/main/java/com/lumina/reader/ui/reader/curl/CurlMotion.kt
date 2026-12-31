package com.lumina.reader.ui.reader.curl

import kotlin.math.abs

internal object CurlMotion {
    // Velocity is signed in page widths per second, positive toward the destination.
    fun complete(progress: Float, velocity: Float): Boolean = when {
        velocity < -0.85f -> false
        velocity > 0.85f -> progress >= 0.025f
        else -> progress + velocity * 0.10f >= 0.26f
    }

    fun shortVelocity(distance: Float, elapsedMs: Long): Float =
        if (elapsedMs > 0) distance * 1000f / elapsedMs else 0f

    fun duration(distance: Float, speed: Float): Int =
        ((100f + 260f * abs(distance)) / (1f + speed.coerceIn(0f, 5f) * 0.16f))
            .toInt().coerceIn(85, 360)

    // Keep the crease inside the viewport even on tall screens.
    fun slope(open: Float, touchY: Float, aspect: Float): Float =
        (0.5f - touchY) * 4f * open * (1f - open) * minOf(0.36f, 0.9f * aspect)
}
