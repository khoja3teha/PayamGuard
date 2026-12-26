package ir.payamguard.sms.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun BeuiLiquidStringSliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    @Suppress("UNUSED_PARAMETER") valueLabel: (Float) -> String = { "${(it * 100f).roundToInt()}" },
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = BeuiSettingsTokens.isDark()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scope = rememberCoroutineScope()

    val latestOnChange by rememberUpdatedState(onChange)
    val span = (range.endInclusive - range.start).coerceAtLeast(0.0001f)
    val clampedFrac = ((value - range.start) / span).coerceIn(0f, 1f)
    val physFrac = if (isRtl) (1f - clampedFrac) else clampedFrac

    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragVelocity by remember { mutableFloatStateOf(0f) }
    var lastHapticBucket by remember { mutableIntStateOf(((value * 100f) / 5f).roundToInt()) }

    val pressSag by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = 360f),
        label = "liquid_slider_sag"
    )
    val releasePluck = remember { Animatable(0f) }
    val sloshTilt = remember { Animatable(0f) }

    val infinite = rememberInfiniteTransition(label = "liquid_orb_wave")
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "liquid_wave_phase"
    )

    LaunchedEffect(dragVelocity, isDragging) {
        if (!isDragging) {
            sloshTilt.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.36f, stiffness = 190f)
            )
        }
    }

    val endPadPx = with(density) { 18.dp.toPx() }

    fun updateFromPhysicalX(rawX: Float, deltaX: Float = 0f) {
        val startX = endPadPx
        val endX = (trackWidthPx - endPadPx).coerceAtLeast(startX + 1f)
        val rawFrac = ((rawX - startX) / (endX - startX)).coerceIn(0f, 1f)
        val logicalFrac = if (isRtl) (1f - rawFrac) else rawFrac
        val nextVal = (range.start + logicalFrac * span).coerceIn(range.start, range.endInclusive)
        val bucket = ((nextVal * 100f) / 5f).roundToInt()
        if (bucket != lastHapticBucket) {
            lastHapticBucket = bucket
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        if (abs(deltaX) > 0.1f) {
            dragVelocity = (deltaX / 18f).coerceIn(-1f, 1f)
            scope.launch {
                sloshTilt.snapTo((sloshTilt.value * 0.55f + dragVelocity * 0.65f).coerceIn(-1f, 1f))
            }
        }
        latestOnChange(nextVal)
    }

    fun triggerReleaseBounce() {
        isDragging = false
        dragVelocity = 0f
        scope.launch {
            releasePluck.snapTo(1f)
            releasePluck.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 640, easing = LinearEasing)
            )
        }
    }

    val midAquaCol = if (isDark) Color(0xFF67E8F9) else Color(0xFF06B6D4)
    val cyanCol = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
    val stageBg = if (isDark) Color(0xFF0A1016) else Color(0xFF0F1722)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                color = BeuiSettingsTokens.primaryInk(),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "${(value * 100f).roundToInt()}%",
                color = if (isDark) midAquaCol else cyanCol,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(stageBg)
                .border(
                    width = 0.8.dp,
                    color = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFF1E293B).copy(alpha = 0.25f),
                    shape = RoundedCornerShape(16.dp)
                )
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(range, isRtl) {
                    detectTapGestures { offset ->
                        updateFromPhysicalX(offset.x)
                        triggerReleaseBounce()
                    }
                }
                .pointerInput(range, isRtl) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            updateFromPhysicalX(offset.x)
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            updateFromPhysicalX(change.position.x, dragAmount)
                        },
                        onDragEnd = { triggerReleaseBounce() },
                        onDragCancel = { triggerReleaseBounce() }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 2f || h <= 2f) return@Canvas

                val anchorY = h * 0.56f
                val anchorL = Offset(endPadPx, anchorY)
                val anchorR = Offset((w - endPadPx).coerceAtLeast(endPadPx + 1f), anchorY)
                val xOrb = anchorL.x + (anchorR.x - anchorL.x) * physFrac

                val edgeFactor = sin(clampedFrac * PI).toFloat().coerceIn(0.28f, 1f)
                val pluckBounce = if (releasePluck.value > 0.005f) {
                    val p = 1f - releasePluck.value
                    (sin(p * 3.5 * PI) * exp(-p * 4.2)).toFloat() * 7.dp.toPx()
                } else 0f
                val sagDp = 8.0f + 4.5f * pressSag
                val contactY = anchorY + sagDp.dp.toPx() * edgeFactor + pluckBounce

                val orbR = (13.5.dp.toPx() + 1.2.dp.toPx() * pressSag)
                val orbCenter = Offset(xOrb, contactY - orbR * 0.96f)

                val limeCol = Color(0xFFE3FF6B)
                val mintCol = Color(0xFFBDF7A8)
                val aquaCol = Color(0xFF67E8F9)
                val blueCol = Color(0xFF38BDF8)

                val stringGrad = if (isRtl) {
                    Brush.horizontalGradient(
                        colorStops = arrayOf(0.00f to blueCol, 0.22f to aquaCol, 0.55f to mintCol, 1.00f to limeCol),
                        startX = anchorL.x, endX = anchorR.x
                    )
                } else {
                    Brush.horizontalGradient(
                        colorStops = arrayOf(0.00f to limeCol, 0.45f to mintCol, 0.78f to aquaCol, 1.00f to blueCol),
                        startX = anchorL.x, endX = anchorR.x
                    )
                }

                val orbColor = lerp(limeCol, blueCol, clampedFrac)
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(orbColor.copy(alpha = 0.42f), blueCol.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(xOrb, contactY + 6.dp.toPx()),
                        radius = orbR * 1.95f
                    ),
                    topLeft = Offset(xOrb - orbR * 1.75f, contactY - 1.dp.toPx()),
                    size = Size(orbR * 3.5f, 14.dp.toPx())
                )

                val stringPath = Path().apply {
                    moveTo(anchorL.x, anchorL.y)
                    val leftMidX = (anchorL.x + xOrb) * 0.5f
                    val ctrlY = anchorY + (contactY - anchorY) * 0.68f
                    quadraticTo(leftMidX, ctrlY, xOrb, contactY)
                    val rightMidX = (xOrb + anchorR.x) * 0.5f
                    quadraticTo(rightMidX, ctrlY, anchorR.x, anchorR.y)
                }

                drawPath(path = stringPath, brush = stringGrad, style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round), alpha = 0.24f)
                drawPath(path = stringPath, brush = stringGrad, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))

                val endR = 4.2.dp.toPx()
                val leftDotCol = if (isRtl) blueCol else limeCol
                val rightDotCol = if (isRtl) limeCol else blueCol

                drawCircle(leftDotCol.copy(alpha = 0.26f), endR * 2.1f, anchorL)
                drawCircle(stageBg, endR, anchorL)
                drawCircle(leftDotCol, endR, anchorL, style = Stroke(width = 1.5.dp.toPx()))

                drawCircle(rightDotCol.copy(alpha = 0.28f), endR * 2.1f, anchorR)
                drawCircle(stageBg, endR, anchorR)
                drawCircle(rightDotCol, endR, anchorR, style = Stroke(width = 1.5.dp.toPx()))

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF162430).copy(alpha = 0.86f), Color(0xFF0A1219).copy(alpha = 0.94f)),
                        center = Offset(orbCenter.x - orbR * 0.25f, orbCenter.y - orbR * 0.25f),
                        radius = orbR * 1.15f
                    ),
                    radius = orbR, center = orbCenter
                )

                val orbClip = Path().apply {
                    addOval(Rect(orbCenter.x - orbR * 0.90f, orbCenter.y - orbR * 0.90f, orbCenter.x + orbR * 0.90f, orbCenter.y + orbR * 0.90f))
                }
                clipPath(orbClip) {
                    val fillFrac = 0.34f + clampedFrac * 0.34f
                    val baseWaterY = (orbCenter.y + orbR) - (orbR * 2f * fillFrac)
                    val sloshAngle = sloshTilt.value * 0.38f
                    val amp1 = 2.2.dp.toPx() + abs(sloshTilt.value) * 2.0.dp.toPx()
                    val amp2 = 1.6.dp.toPx() + abs(sloshTilt.value) * 1.4.dp.toPx()

                    val backWave = Path().apply {
                        val xStart = orbCenter.x - orbR - 2f; val xEnd = orbCenter.x + orbR + 2f; val steps = 18
                        for (i in 0..steps) {
                            val frac = i.toFloat() / steps.toFloat()
                            val px = xStart + (xEnd - xStart) * frac
                            val dxNorm = (px - orbCenter.x) / orbR
                            val py = baseWaterY + dxNorm * sloshAngle * orbR + sin((frac * 2.2 * PI - wavePhase * 1.2)).toFloat() * amp2 - 1.dp.toPx()
                            if (i == 0) moveTo(px, py) else lineTo(px, py)
                        }
                        lineTo(xEnd, orbCenter.y + orbR + 4f); lineTo(xStart, orbCenter.y + orbR + 4f); close()
                    }
                    drawPath(path = backWave, color = blueCol.copy(alpha = 0.32f))

                    val frontWave = Path()
                    val crestLine = Path()
                    val xStart = orbCenter.x - orbR - 2f; val xEnd = orbCenter.x + orbR + 2f; val steps = 20
                    for (i in 0..steps) {
                        val frac = i.toFloat() / steps.toFloat()
                        val px = xStart + (xEnd - xStart) * frac
                        val dxNorm = (px - orbCenter.x) / orbR
                        val py = baseWaterY + dxNorm * sloshAngle * orbR + sin((frac * 2.0 * PI + wavePhase)).toFloat() * amp1
                        if (i == 0) { frontWave.moveTo(px, py); crestLine.moveTo(px, py) }
                        else { frontWave.lineTo(px, py); crestLine.lineTo(px, py) }
                    }
                    frontWave.lineTo(xEnd, orbCenter.y + orbR + 4f); frontWave.lineTo(xStart, orbCenter.y + orbR + 4f); frontWave.close()

                    drawPath(
                        path = frontWave,
                        brush = Brush.verticalGradient(
                            colors = listOf(lerp(Color(0xFFC5F87A), blueCol, clampedFrac).copy(alpha = 0.48f), Color(0xFF0E7490).copy(alpha = 0.56f)),
                            startY = baseWaterY - amp1, endY = orbCenter.y + orbR
                        )
                    )
                    drawPath(
                        path = crestLine,
                        color = lerp(limeCol, Color(0xFFBAE6FD), clampedFrac).copy(alpha = 0.82f),
                        style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(limeCol, aquaCol, blueCol),
                        start = Offset(orbCenter.x - orbR, orbCenter.y - orbR),
                        end = Offset(orbCenter.x + orbR, orbCenter.y + orbR)
                    ),
                    radius = orbR, center = orbCenter, style = Stroke(width = 1.6.dp.toPx())
                )

                drawArc(
                    color = Color.White.copy(alpha = 0.72f),
                    startAngle = 205f, sweepAngle = 68f, useCenter = false,
                    topLeft = Offset(orbCenter.x - orbR * 0.74f, orbCenter.y - orbR * 0.74f),
                    size = Size(orbR * 1.48f, orbR * 1.48f),
                    style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
    }
}
