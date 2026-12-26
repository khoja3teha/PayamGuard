package ir.payamguard.sms.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
fun GlassMarbleHost(
    enabled: Boolean,
    zoom: Float = 1.60f,
    marbleSizeDp: Float = 112f,
    isDarkTheme: Boolean = false,
    isEnglish: Boolean = false,
    soundEnabled: Boolean = true,
    onCycleZoom: (Float) -> Unit = {},
    onDismissMarble: () -> Unit = {},
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val contentLayer = rememberGraphicsLayer()
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val safeZoom = zoom.coerceIn(1.25f, 2.35f)
    val safeSizeDp = marbleSizeDp.coerceIn(84f, 148f)
    val radiusPx = with(density) { (safeSizeDp * 0.5f).dp.toPx() }
    val marginPx = with(density) { 10.dp.toPx() }
    val topSafePx = with(density) { 36.dp.toPx() }
    val bottomSafePx = with(density) { 28.dp.toPx() }

    var posX by remember { mutableFloatStateOf(-1f) }
    var posY by remember { mutableFloatStateOf(-1f) }
    var velX by remember { mutableFloatStateOf(0f) }
    var velY by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var overDismissZone by remember { mutableStateOf(false) }
    var showZoomHint by remember { mutableStateOf(false) }
    var zoomHintNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(enabled, containerSize) {
        if (enabled && containerSize.width > 0 && containerSize.height > 0 && (posX < 0f || posY < 0f)) {
            posX = (containerSize.width * (if (isEnglish) 0.78f else 0.22f))
                .coerceIn(radiusPx + marginPx, (containerSize.width - radiusPx - marginPx).coerceAtLeast(radiusPx))
            posY = (containerSize.height * 0.42f)
                .coerceIn(radiusPx + topSafePx, (containerSize.height - radiusPx - bottomSafePx).coerceAtLeast(radiusPx))
        }
    }

    LaunchedEffect(zoomHintNonce) {
        if (zoomHintNonce > 0) {
            showZoomHint = true
            delay(1150L)
            showZoomHint = false
        }
    }

    LaunchedEffect(enabled, isDragging, containerSize, radiusPx) {
        if (!enabled || isDragging || containerSize.width <= 0 || containerSize.height <= 0) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            val speed = hypot(velX.toDouble(), velY.toDouble()).toFloat()
            if (speed < 8f) {
                velX = 0f
                velY = 0f
                break
            }
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.04f)
                    val minX = radiusPx + marginPx
                    val maxX = (containerSize.width - radiusPx - marginPx).coerceAtLeast(minX)
                    val minY = radiusPx + topSafePx
                    val maxY = (containerSize.height - radiusPx - bottomSafePx).coerceAtLeast(minY)

                    var nx = posX + velX * dt
                    var ny = posY + velY * dt
                    var bounced = false

                    if (nx < minX) {
                        nx = minX
                        velX = abs(velX) * 0.56f
                        bounced = true
                    } else if (nx > maxX) {
                        nx = maxX
                        velX = -abs(velX) * 0.56f
                        bounced = true
                    }

                    if (ny < minY) {
                        ny = minY
                        velY = abs(velY) * 0.56f
                        bounced = true
                    } else if (ny > maxY) {
                        ny = maxY
                        velY = -abs(velY) * 0.56f
                        bounced = true
                    }

                    posX = nx
                    posY = ny

                    val decay = 0.045.pow(dt.toDouble()).toFloat()
                    velX *= decay
                    velY *= decay

                    if (bounced && speed > 180f) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (soundEnabled) SoundEffectsManager.play(context, AmessagesSound.WHEEL_TICK)
                    }
                }
                lastNanos = frameNanos
            }
        }
    }

    val liftScale by animateFloatAsState(
        targetValue = if (overDismissZone) 0.84f else if (isDragging) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 420f),
        label = "marble_lift_scale"
    )
    val animatedZoom by animateFloatAsState(
        targetValue = safeZoom,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 360f),
        label = "marble_zoom"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { sz ->
                containerSize = sz
                if (posX >= 0f && sz.width > 0 && sz.height > 0) {
                    val minX = radiusPx + marginPx
                    val maxX = (sz.width - radiusPx - marginPx).coerceAtLeast(minX)
                    val minY = radiusPx + topSafePx
                    val maxY = (sz.height - radiusPx - bottomSafePx).coerceAtLeast(minY)
                    posX = posX.coerceIn(minX, maxX)
                    posY = posY.coerceIn(minY, maxY)
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (enabled && size.width >= 1f && size.height >= 1f) {
                        contentLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(contentLayer)
                    } else {
                        drawContent()
                    }
                }
        ) {
            content()
        }

        if (enabled && containerSize.width > 0 && containerSize.height > 0 && posX >= 0f && posY >= 0f) {
            val activeRadius = radiusPx * liftScale
            val center = Offset(posX, posY)

            Canvas(modifier = Modifier.fillMaxSize()) {
                if (contentLayer.size.width <= 0 || contentLayer.size.height <= 0) return@Canvas

                val r = activeRadius
                val cx = center.x
                val cy = center.y

                val shadowOffset = Offset(
                    x = cx + r * 0.14f,
                    y = cy + r * (if (isDragging) 0.28f else 0.18f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = if (isDarkTheme) 0.56f else 0.30f),
                            Color.Black.copy(alpha = if (isDarkTheme) 0.22f else 0.10f),
                            Color.Transparent
                        ),
                        center = shadowOffset,
                        radius = r * 1.18f
                    ),
                    radius = r * 1.18f,
                    center = shadowOffset
                )

                val causticCenter = Offset(cx + r * 0.30f, cy + r * 0.34f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFBAE6FD).copy(alpha = if (isDarkTheme) 0.20f else 0.26f),
                            Color.Transparent
                        ),
                        center = causticCenter,
                        radius = r * 0.52f
                    ),
                    radius = r * 0.52f,
                    center = causticCenter
                )

                val outerClip = Path().apply {
                    addOval(Rect(cx - r, cy - r, cx + r, cy + r))
                }
                val midClip = Path().apply {
                    val rm = r * 0.87f
                    addOval(Rect(cx - rm, cy - rm, cx + rm, cy + rm))
                }
                val coreClip = Path().apply {
                    val rc = r * 0.72f
                    addOval(Rect(cx - rc, cy - rc, cx + rc, cy + rc))
                }

                clipPath(outerClip) {
                    scale(scale = animatedZoom * 1.24f, pivot = center) {
                        drawLayer(contentLayer)
                    }
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF38BDF8).copy(alpha = 0.14f),
                                Color.Transparent,
                                Color(0xFFF472B6).copy(alpha = 0.11f)
                            ),
                            start = Offset(cx - r, cy - r),
                            end = Offset(cx + r, cy + r)
                        ),
                        radius = r,
                        center = center
                    )

                    clipPath(midClip) {
                        scale(scale = animatedZoom * 1.10f, pivot = center) {
                            drawLayer(contentLayer)
                        }
                    }

                    clipPath(coreClip) {
                        scale(scale = animatedZoom, pivot = center) {
                            drawLayer(contentLayer)
                        }
                    }

                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to Color.White.copy(alpha = 0.04f),
                                0.66f to Color.Transparent,
                                0.88f to Color.Black.copy(alpha = if (isDarkTheme) 0.24f else 0.14f),
                                1.00f to Color.Black.copy(alpha = if (isDarkTheme) 0.44f else 0.26f)
                            ),
                            center = center,
                            radius = r
                        ),
                        radius = r,
                        center = center
                    )

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isDarkTheme) 0.22f else 0.34f),
                                Color.Transparent
                            ),
                            center = Offset(cx + r * 0.36f, cy + r * 0.40f),
                            radius = r * 0.48f
                        ),
                        radius = r * 0.48f,
                        center = Offset(cx + r * 0.36f, cy + r * 0.40f)
                    )

                    drawArc(
                        color = Color.White.copy(alpha = if (isDarkTheme) 0.62f else 0.78f),
                        startAngle = 202f,
                        sweepAngle = 62f,
                        useCenter = false,
                        topLeft = Offset(cx - r * 0.79f, cy - r * 0.79f),
                        size = Size(r * 1.58f, r * 1.58f),
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = if (isDarkTheme) 0.70f else 0.86f),
                        radius = 2.2.dp.toPx(),
                        center = Offset(cx - r * 0.56f, cy - r * 0.36f)
                    )
                }

                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDarkTheme) 0.55f else 0.80f),
                            Color.White.copy(alpha = 0.16f),
                            if (overDismissZone) Color(0xFFEF4444).copy(alpha = 0.85f)
                            else Color(0xFF38BDF8).copy(alpha = 0.38f)
                        ),
                        start = Offset(cx - r, cy - r),
                        end = Offset(cx + r, cy + r)
                    ),
                    radius = r,
                    center = center,
                    style = Stroke(width = if (overDismissZone) 2.2.dp.toPx() else 1.2.dp.toPx())
                )
            }

            val diameterDp = safeSizeDp.dp
            Box(
                modifier = Modifier
                    .align(AbsoluteAlignment.TopLeft)
                    .absoluteOffset {
                        IntOffset(
                            x = (posX - radiusPx).roundToInt(),
                            y = (posY - radiusPx).roundToInt()
                        )
                    }
                    .size(diameterDp)
                    .clip(CircleShape)
                    .pointerInput(safeZoom, soundEnabled) {
                        detectTapGestures(
                            onDoubleTap = {
                                val nextZoom = when {
                                    safeZoom < 1.65f -> 1.85f
                                    safeZoom < 2.05f -> 2.25f
                                    else -> 1.45f
                                }
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (soundEnabled) SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                zoomHintNonce++
                                onCycleZoom(nextZoom)
                            }
                        )
                    }
                    .pointerInput(containerSize, radiusPx, soundEnabled) {
                        var lastMoveTimeNs = 0L
                        var smoothVx = 0f
                        var smoothVy = 0f
                        detectDragGestures(
                            onDragStart = {
                                isDragging = true
                                velX = 0f
                                velY = 0f
                                smoothVx = 0f
                                smoothVy = 0f
                                lastMoveTimeNs = System.nanoTime()
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val nowNs = System.nanoTime()
                                val dt = ((nowNs - lastMoveTimeNs) / 1_000_000_000.0).toFloat().coerceIn(0.004f, 0.08f)
                                lastMoveTimeNs = nowNs

                                val minX = radiusPx + marginPx
                                val maxX = (containerSize.width - radiusPx - marginPx).coerceAtLeast(minX)
                                val minY = radiusPx + topSafePx
                                val maxY = (containerSize.height - radiusPx - bottomSafePx).coerceAtLeast(minY)

                                posX = (posX + dragAmount.x).coerceIn(minX, maxX)
                                posY = (posY + dragAmount.y).coerceIn(minY, maxY)

                                val instVx = (dragAmount.x / dt).coerceIn(-2600f, 2600f)
                                val instVy = (dragAmount.y / dt).coerceIn(-2600f, 2600f)
                                smoothVx = smoothVx * 0.55f + instVx * 0.45f
                                smoothVy = smoothVy * 0.55f + instVy * 0.45f

                                val dismissCenterX = containerSize.width * 0.5f
                                val dismissCenterY = containerSize.height - with(density) { 74.dp.toPx() }
                                val distToDismiss = hypot((posX - dismissCenterX).toDouble(), (posY - dismissCenterY).toDouble()).toFloat()
                                val nowOver = distToDismiss < with(density) { 64.dp.toPx() }
                                if (nowOver != overDismissZone) {
                                    overDismissZone = nowOver
                                    if (nowOver) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            },
                            onDragEnd = {
                                val shouldDismiss = overDismissZone
                                isDragging = false
                                overDismissZone = false
                                if (shouldDismiss) {
                                    velX = 0f
                                    velY = 0f
                                    if (soundEnabled) SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                    onDismissMarble()
                                } else {
                                    velX = smoothVx
                                    velY = smoothVy
                                }
                            },
                            onDragCancel = {
                                isDragging = false
                                overDismissZone = false
                                velX = 0f
                                velY = 0f
                            }
                        )
                    },
                contentAlignment = Alignment.BottomCenter
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = showZoomHint,
                    enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.85f),
                    exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.85f),
                    modifier = Modifier.padding(bottom = 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xCC11141C))
                            .border(0.7.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.2f×", safeZoom),
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            val dismissBg by animateColorAsState(
                targetValue = if (overDismissZone) Color(0xEEEF4444) else Color(0xCC14171F),
                animationSpec = tween(160),
                label = "marble_dismiss_bg"
            )
            androidx.compose.animation.AnimatedVisibility(
                visible = isDragging,
                enter = fadeIn(tween(160)) + slideInVertically { it / 2 },
                exit = fadeOut(tween(140)) + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 26.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = dismissBg,
                    border = BorderStroke(
                        0.9.dp,
                        if (overDismissZone) Color.White.copy(alpha = 0.70f) else Color.White.copy(alpha = 0.18f)
                    ),
                    shadowElevation = 10.dp,
                    modifier = Modifier.graphicsLayer {
                        val s = if (overDismissZone) 1.08f else 1f
                        scaleX = s
                        scaleY = s
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isEnglish) "Drop to hide Marble" else "رها کنید برای بستن تیله",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
