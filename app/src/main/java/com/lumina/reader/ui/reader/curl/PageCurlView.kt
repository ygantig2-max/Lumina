package com.lumina.reader.ui.reader.curl

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlin.math.atan
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import com.lumina.reader.ui.theme.ReaderPalette
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class CurlDirection {
    NONE,
    NEXT,
    PREVIOUS
}

/**
 * Efek Page Curl ala Google Play Books berbasis bitmap halaman.
 * - Ganti halaman HANYA dengan geser horizontal (swipe/drag), tidak ada tap samping.
 * - Tap untuk catatan kaki / zoom gambar / toggle toolbar, long-press kata untuk memunculkan stabilo.
 */
@Composable
fun PageCurlView(
    currentBitmap: ImageBitmap?,
    nextBitmap: ImageBitmap?,
    previousBitmap: ImageBitmap?,
    canGoNext: Boolean,
    canGoPrevious: Boolean,
    palette: ReaderPalette,
    hapticFeedbackEnabled: Boolean = true,
    selectionActive: Boolean = false,
    onTurnNext: () -> Unit,
    onTurnPrevious: () -> Unit,
    onTap: (Offset) -> Unit,
    onLongPress: (Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var progress by remember { mutableFloatStateOf(0f) }
    var activeDirection by remember { mutableStateOf(CurlDirection.NONE) }
    var touchYFraction by remember { mutableFloatStateOf(0.5f) }
    var isAnimating by remember { mutableStateOf(false) }

    val latestCanGoNext by rememberUpdatedState(canGoNext)
    val latestCanGoPrevious by rememberUpdatedState(canGoPrevious)
    val latestHapticEnabled by rememberUpdatedState(hapticFeedbackEnabled)
    val latestSelectionActive by rememberUpdatedState(selectionActive)
    val latestOnTurnNext by rememberUpdatedState(onTurnNext)
    val latestOnTurnPrevious by rememberUpdatedState(onTurnPrevious)
    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnLongPress by rememberUpdatedState(onLongPress)

    val down = remember { mutableStateOf<Pair<Long, Float>?>(null) }
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { offset ->
                        if (!isAnimating && activeDirection == CurlDirection.NONE) {
                            latestOnTap(offset)
                        }
                    },
                    onLongPress = { offset ->
                        if (!isAnimating && activeDirection == CurlDirection.NONE) {
                            if (latestHapticEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            latestOnLongPress(offset)
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    down.value = first.uptimeMillis to first.position.x
                }
            }
            .pointerInput(Unit) {
                val tracker = VelocityTracker()
                var lastMove = 0L
                var samples = 0
                var lastX = 0f
                var tracking = false
                var distance = 0f

                fun settle(cancel: Boolean) {
                    if (!tracking) return
                    tracking = false
                    val dir = activeDirection
                    if (dir == CurlDirection.NONE) return
                    val sign = if (dir == CurlDirection.NEXT) -1f else 1f
                    val first = down.value
                    val pixelsPerSecond = when {
                        android.os.SystemClock.uptimeMillis() - lastMove > 90L -> 0f
                        samples <= 2 && first != null -> CurlMotion.shortVelocity(lastX - first.second, lastMove - first.first)
                        else -> tracker.calculateVelocity().x
                    }
                    val velocity = sign * pixelsPerSecond / size.width.coerceAtLeast(1)
                    val complete = !cancel && !latestSelectionActive && CurlMotion.complete(progress, velocity)
                    val target = if (complete) 1f else 0f
                    val speed = if (complete) velocity else -velocity
                    isAnimating = true
                    scope.launch {
                        try {
                            if (abs(target - progress) > 0.001f) {
                                animate(
                                    initialValue = progress,
                                    targetValue = target,
                                    animationSpec = tween(
                                        durationMillis = CurlMotion.duration(target - progress, speed),
                                        easing = if (speed > 0.5f) CubicBezierEasing(0.18f, 0.55f, 0.35f, 1f)
                                            else FastOutSlowInEasing
                                    )
                                ) { value, _ -> progress = value }
                            }
                            val allowed = if (dir == CurlDirection.NEXT) latestCanGoNext else latestCanGoPrevious
                            if (complete && allowed && !latestSelectionActive) {
                                if (latestHapticEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                if (dir == CurlDirection.NEXT) latestOnTurnNext() else latestOnTurnPrevious()
                            }
                        } finally {
                            progress = 0f
                            activeDirection = CurlDirection.NONE
                            isAnimating = false
                        }
                    }
                }

                detectHorizontalDragGestures(
                    onDragStart = {
                        tracking = !isAnimating && !latestSelectionActive
                        distance = 0f
                        tracker.resetTracking()
                        samples = 0
                        down.value?.let { tracker.addPosition(it.first, Offset(it.second, 0f)) }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        if (!tracking) return@detectHorizontalDragGestures
                        change.consume()
                        samples++
                        lastX = change.position.x
                        lastMove = change.uptimeMillis
                        tracker.addPosition(change.uptimeMillis, change.position)
                        touchYFraction = (change.position.y / size.height.coerceAtLeast(1).toFloat())
                            .coerceIn(0.04f, 0.96f)
                        distance += dragAmount
                        if (activeDirection == CurlDirection.NONE) {
                            activeDirection = when {
                                distance < -0.5f && latestCanGoNext -> CurlDirection.NEXT
                                distance > 0.5f && latestCanGoPrevious -> CurlDirection.PREVIOUS
                                else -> CurlDirection.NONE
                            }
                        }
                        val signed = when (activeDirection) {
                            CurlDirection.NEXT -> -distance
                            CurlDirection.PREVIOUS -> distance
                            CurlDirection.NONE -> 0f
                        }
                        progress = (signed / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    },
                    onDragEnd = { settle(false) },
                    onDragCancel = { settle(true) }
                )
            }
    ) {
        if (currentBitmap == null || size.isEmpty()) {
            drawRect(palette.background)
            return@Canvas
        }
        if (activeDirection == CurlDirection.NONE || progress <= 0f) {
            drawImage(currentBitmap)
            return@Canvas
        }

        val forward = activeDirection == CurlDirection.NEXT
        val front = if (forward) currentBitmap else previousBitmap
        val under = if (forward) nextBitmap else currentBitmap
        if (front == null || under == null) {
            drawImage(currentBitmap)
            return@Canvas
        }
        val w = size.width
        val h = size.height
        val open = if (forward) 1f - progress else progress
        val x = w * open
        val pivot = Offset(x, h / 2f)
        val angle = -atan(CurlMotion.slope(open, touchYFraction, w / h)) * 180f / Math.PI.toFloat()
        val lift = 4f * open * (1f - open)
        val radius = w * (0.045f + 0.12f * lift)
        val shadow = palette.pageCurlShadow
        val clear = shadow.copy(alpha = 0f)
        val extent = w + h

        drawImage(under)
        // Work in crease coordinates. Undo rotation for the stationary text and
        // reflect the entire sheet across the same axis for the moving back.
        clipRect {
            withTransform({ rotate(angle, pivot) }) {
                drawRect(
                    Brush.horizontalGradient(
                        0f to shadow, 0.28f to shadow.copy(alpha = shadow.alpha * 0.4f), 1f to clear,
                        startX = x, endX = x + radius
                    ),
                    topLeft = Offset(x, -extent),
                    size = Size(radius, 3f * extent),
                    alpha = minOf(1f, lift * 5f)
                )
                clipRect(-extent, -extent, x, 2f * extent) {
                    withTransform({ rotate(-angle, pivot) }) {
                        drawImage(front)
                    }
                    withTransform({
                        scale(-1f, 1f, pivot)
                        rotate(-angle, pivot)
                    }) {
                        // The free edge casts a narrow shadow onto the still-flat page.
                        drawRect(
                            Brush.horizontalGradient(
                                listOf(shadow, clear), startX = w, endX = w + radius * 0.55f
                            ),
                            topLeft = Offset(w, 0f),
                            size = Size(radius * 0.55f, h),
                            alpha = minOf(0.75f, lift * 5f)
                        )
                        drawRect(palette.pageCurlBack)
                        drawImage(front, alpha = if (palette.isDark) 0.09f else 0.13f)
                        drawRect(
                            Brush.horizontalGradient(
                                listOf(clear, shadow.copy(alpha = 0.18f)),
                                startX = w - radius * 0.35f, endX = w
                            )
                        )
                        drawLine(Color.White.copy(alpha = 0.28f), Offset(w, 0f), Offset(w, h), 1.5f)
                    }
                    drawRect(
                        Brush.horizontalGradient(
                            0f to clear,
                            0.43f to Color.White.copy(alpha = if (palette.isDark) 0.08f else 0.32f),
                            0.83f to shadow.copy(alpha = 0.09f),
                            1f to shadow.copy(alpha = 0.32f),
                            startX = x - radius, endX = x
                        ),
                        topLeft = Offset(x - radius, -extent),
                        size = Size(radius, 3f * extent),
                        alpha = minOf(1f, lift * 6f)
                    )
                }
            }
        }
    }
}
