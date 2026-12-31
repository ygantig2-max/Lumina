package com.lumina.reader.ui.reader.curl

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
    val curlProgress = remember { Animatable(0f) }
    var activeDirection by remember { mutableStateOf(CurlDirection.NONE) }
    var touchYFraction by remember { mutableFloatStateOf(0.5f) }
    var lastDragDelta by remember { mutableFloatStateOf(0f) }
    var isAnimating by remember { mutableStateOf(false) }

    val latestCanGoNext by rememberUpdatedState(canGoNext)
    val latestCanGoPrevious by rememberUpdatedState(canGoPrevious)
    val latestHapticEnabled by rememberUpdatedState(hapticFeedbackEnabled)
    val latestSelectionActive by rememberUpdatedState(selectionActive)
    val latestOnTurnNext by rememberUpdatedState(onTurnNext)
    val latestOnTurnPrevious by rememberUpdatedState(onTurnPrevious)
    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnLongPress by rememberUpdatedState(onLongPress)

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
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        if (isAnimating || latestSelectionActive) return@detectHorizontalDragGestures
                        touchYFraction = (startOffset.y / size.height.toFloat().coerceAtLeast(1f))
                            .coerceIn(0.15f, 0.85f)
                        activeDirection = CurlDirection.NONE
                        lastDragDelta = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        if (isAnimating || latestSelectionActive) return@detectHorizontalDragGestures
                        change.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        touchYFraction = (change.position.y / size.height.toFloat().coerceAtLeast(1f))
                            .coerceIn(0.15f, 0.85f)
                        lastDragDelta = dragAmount

                        if (activeDirection == CurlDirection.NONE) {
                            activeDirection = when {
                                dragAmount < -0.5f && latestCanGoNext -> CurlDirection.NEXT
                                dragAmount > 0.5f && latestCanGoPrevious -> CurlDirection.PREVIOUS
                                else -> CurlDirection.NONE
                            }
                        }

                        if (activeDirection != CurlDirection.NONE) {
                            val delta = when (activeDirection) {
                                CurlDirection.NEXT -> -dragAmount / w
                                CurlDirection.PREVIOUS -> dragAmount / w
                                CurlDirection.NONE -> 0f
                            }
                            scope.launch {
                                curlProgress.snapTo((curlProgress.value + delta).coerceIn(0f, 1f))
                            }
                        }
                    },
                    onDragEnd = {
                        val dir = activeDirection
                        if (dir == CurlDirection.NONE || isAnimating) return@detectHorizontalDragGestures
                        val fastFlingForward = (dir == CurlDirection.NEXT && lastDragDelta < -14f) ||
                            (dir == CurlDirection.PREVIOUS && lastDragDelta > 14f)
                        val shouldComplete = curlProgress.value > 0.20f || fastFlingForward
                        scope.launch {
                            isAnimating = true
                            if (shouldComplete) {
                                curlProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(
                                        durationMillis = ((1f - curlProgress.value) * 260).toInt().coerceIn(90, 260),
                                        easing = FastOutSlowInEasing
                                    )
                                )
                                if (latestHapticEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                if (dir == CurlDirection.NEXT) latestOnTurnNext() else latestOnTurnPrevious()
                            } else {
                                curlProgress.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(
                                        durationMillis = (curlProgress.value * 220).toInt().coerceIn(80, 220),
                                        easing = FastOutSlowInEasing
                                    )
                                )
                            }
                            curlProgress.snapTo(0f)
                            activeDirection = CurlDirection.NONE
                            isAnimating = false
                        }
                    },
                    onDragCancel = {
                        if (activeDirection == CurlDirection.NONE) return@detectHorizontalDragGestures
                        scope.launch {
                            isAnimating = true
                            curlProgress.animateTo(0f, tween(180))
                            activeDirection = CurlDirection.NONE
                            isAnimating = false
                        }
                    }
                )
            }
    ) {
        val w = size.width
        val h = size.height
        val p = curlProgress.value

        if (currentBitmap == null) {
            drawRect(color = palette.background)
            return@Canvas
        }

        if (activeDirection == CurlDirection.NONE || p <= 0.001f) {
            drawImage(currentBitmap)
            return@Canvas
        }

        val frontBitmap: ImageBitmap
        val underBitmap: ImageBitmap?
        val foldX: Float

        if (activeDirection == CurlDirection.NEXT) {
            frontBitmap = currentBitmap
            underBitmap = nextBitmap
            foldX = w * (1f - p)
        } else {
            frontBitmap = previousBitmap ?: currentBitmap
            underBitmap = currentBitmap
            foldX = w * p
        }

        val tiltDegrees = ((touchYFraction - 0.5f) * 8f * (1f - abs(p - 0.5f) * 1.4f)).coerceIn(-4.5f, 4.5f)

        // 1. Halaman di bawah lipatan
        if (underBitmap != null) {
            drawImage(underBitmap)
        } else {
            drawRect(color = palette.background)
        }

        // 2. Halaman depan yang belum terlipat
        clipRect(left = 0f, top = 0f, right = foldX.coerceIn(0f, w), bottom = h) {
            drawImage(frontBitmap)
        }

        // 3. Bayangan gradasi jatuh di atas halaman bawah
        val castShadowWidth = (w * (if (palette.isDark) 0.16f else 0.14f) * (1f - p * 0.35f)).coerceAtLeast(20f)
        if (foldX < w) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        if (palette.isDark) Color.Black.copy(alpha = 0.72f) else palette.pageCurlShadow,
                        if (palette.isDark) Color.Black.copy(alpha = 0.28f) else palette.pageCurlShadow.copy(alpha = palette.pageCurlShadow.alpha * 0.35f),
                        Color.Transparent
                    ),
                    startX = foldX,
                    endX = (foldX + castShadowWidth).coerceAtMost(w)
                ),
                topLeft = Offset(foldX, 0f),
                size = Size(castShadowWidth.coerceAtMost(w - foldX), h)
            )
            // Garis kilap halus di punggung lipatan khusus tema Gelap/AMOLED agar kontras tepi tetap jelas
            if (palette.isDark) {
                drawLine(
                    color = Color.White.copy(alpha = 0.10f),
                    start = Offset(foldX, 0f),
                    end = Offset(foldX, h),
                    strokeWidth = 1.5f
                )
            }
        }

        // 4. Lapisan belakang kertas yang melengkung
        val visibleFoldedWidth = ((w - foldX) * 0.42f).coerceIn(0f, foldX.coerceAtLeast(0f))
        if (visibleFoldedWidth > 1f) {
            val flapLeft = (foldX - visibleFoldedWidth).coerceAtLeast(0f)

            withTransform({
                rotate(degrees = tiltDegrees, pivot = Offset(foldX, h * touchYFraction))
            }) {
                clipRect(left = flapLeft, top = 0f, right = foldX, bottom = h) {
                    withTransform({
                        scale(scaleX = -1f, scaleY = 1f, pivot = Offset(foldX, h / 2f))
                    }) {
                        drawImage(image = frontBitmap, alpha = if (palette.isDark) 0.16f else 0.22f)
                    }

                    drawRect(
                        color = palette.pageCurlBack.copy(alpha = if (palette.isDark) 0.88f else 0.82f),
                        topLeft = Offset(flapLeft, 0f),
                        size = Size(visibleFoldedWidth, h)
                    )

                    drawRect(
                        brush = Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.0f to palette.pageCurlShadow.copy(alpha = palette.pageCurlShadow.alpha * 0.55f),
                                0.32f to Color.White.copy(alpha = if (palette.isDark) 0.09f else 0.35f),
                                0.78f to Color.Transparent,
                                1.0f to palette.pageCurlShadow.copy(alpha = palette.pageCurlShadow.alpha * (if (palette.isDark) 0.85f else 0.7f))
                            ),
                            startX = flapLeft,
                            endX = foldX
                        ),
                        topLeft = Offset(flapLeft, 0f),
                        size = Size(visibleFoldedWidth, h)
                    )
                }

                // Garis tipis tepi luar lipatan pada tema gelap/AMOLED agar tidak menyatu dengan latar hitam
                if (palette.isDark && flapLeft > 0f) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(flapLeft, 0f),
                        end = Offset(flapLeft, h),
                        strokeWidth = 1f
                    )
                }

                val outerShadowWidth = (visibleFoldedWidth * 0.30f).coerceIn(8f, 32f)
                val shadowStart = (flapLeft - outerShadowWidth).coerceAtLeast(0f)
                if (flapLeft > 0f) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                if (palette.isDark) Color.Black.copy(alpha = 0.55f)
                                else palette.pageCurlShadow.copy(alpha = palette.pageCurlShadow.alpha * 0.45f)
                            ),
                            startX = shadowStart,
                            endX = flapLeft
                        ),
                        topLeft = Offset(shadowStart, 0f),
                        size = Size(flapLeft - shadowStart, h)
                    )
                }
            }
        }
    }
}
