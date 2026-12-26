package ir.payamguard.sms.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

enum class FabricProgressState {
    ACTIVE,
    DONE,
    PAUSED,
    ERROR
}

enum class FabricProgressSize(val heightDp: Dp) {
    SM(4.dp),
    MD(6.dp),
    LG(8.dp)
}

private val PROGRESS_BAYER_4X4 = floatArrayOf(
    0f / 16f,  8f / 16f,  2f / 16f, 10f / 16f,
    12f / 16f, 4f / 16f, 14f / 16f,  6f / 16f,
    3f / 16f, 11f / 16f,  1f / 16f,  9f / 16f,
    15f / 16f, 7f / 16f, 13f / 16f,  5f / 16f
)

@Composable
private fun rememberProgressFillColor(state: FabricProgressState, accent: Color): Color {
    val target = when (state) {
        FabricProgressState.DONE -> Color(0xFF10B981)
        FabricProgressState.PAUSED -> Color(0xFF8E95A3)
        FabricProgressState.ERROR -> Color(0xFFEF4444)
        FabricProgressState.ACTIVE -> accent
    }
    val col by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 320),
        label = "fui_prog_col"
    )
    return col
}

@Composable
fun FabricDitherProgress(
    value: Float = 0f,
    indeterminate: Boolean = false,
    state: FabricProgressState = FabricProgressState.ACTIVE,
    size: FabricProgressSize = FabricProgressSize.MD,
    label: String = "Progress",
    modifier: Modifier = Modifier
) {
    val isDark = BeuiSettingsTokens.isDark()
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val accent = LocalAppPaletteTokens.current.accent
    val fillCol = rememberProgressFillColor(state, accent)
    val trackCol = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)

    val clamped = value.coerceIn(0f, 100f)
    val animatedVal by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "fui_prog_val"
    )

    val infinite = rememberInfiniteTransition(label = "fui_prog_sweep")
    val sweep by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fui_prog_ind_sweep"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(size.heightDp)
            .clip(RoundedCornerShape(999.dp))
            .semantics {
                contentDescription = label
                progressBarRangeInfo = if (indeterminate) {
                    ProgressBarRangeInfo.Indeterminate
                } else {
                    ProgressBarRangeInfo(clamped / 100f, 0f..1f)
                }
            }
    ) {
        val w = this.size.width
        val h = this.size.height
        if (w <= 2f || h <= 2f) return@Canvas

        drawRoundRect(
            color = trackCol,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(h * 0.5f, h * 0.5f)
        )

        val dotCell = 2.dp.toPx().coerceAtLeast(1.5f)
        val cols = (w / dotCell).toInt().coerceAtLeast(1)
        val rows = (h / dotCell).toInt().coerceAtLeast(1)
        val dotSize = (dotCell * 0.84f).coerceAtLeast(1.2f)

        if (indeterminate) {
            val bandCenter = -0.18f + sweep * 1.36f
            val bandWidth = 0.24f
            for (r in 0 until rows) {
                val py = r * dotCell + (dotCell - dotSize) * 0.5f
                val rowOff = (r and 3) * 4
                for (c in 0 until cols) {
                    val normX = (c + 0.5f) / cols.toFloat()
                    val logicalX = if (isRtl) (1f - normX) else normX
                    val dist = abs(logicalX - bandCenter) / bandWidth
                    if (dist > 1.35f) continue
                    val density = exp(-(dist * dist * 1.85).toDouble()).toFloat()
                    val threshold = PROGRESS_BAYER_4X4[rowOff + (c and 3)]
                    if (density > threshold + 0.04f) {
                        val px = c * dotCell + (dotCell - dotSize) * 0.5f
                        drawRect(
                            color = fillCol.copy(alpha = (0.45f + 0.55f * density).coerceIn(0f, 1f)),
                            topLeft = Offset(px, py),
                            size = Size(dotSize, dotSize)
                        )
                    }
                }
            }
            return@Canvas
        }

        val frac = (animatedVal / 100f).coerceIn(0f, 1f)
        if (frac <= 0.002f) return@Canvas

        val finishTighten = ((frac - 0.92f) / 0.08f).coerceIn(0f, 1f)
        val ditherZonePx = (20.dp.toPx() * (1f - finishTighten)).coerceAtLeast(0f)
        val leadPx = w * frac
        val solidEndPx = (leadPx - ditherZonePx).coerceAtLeast(0f)

        if (solidEndPx > 0.5f) {
            val leftX = if (isRtl) (w - solidEndPx) else 0f
            drawRect(
                color = fillCol,
                topLeft = Offset(leftX, 0f),
                size = Size(solidEndPx, h)
            )
        }

        if (ditherZonePx > 0.5f) {
            val startCol = (solidEndPx / dotCell).toInt().coerceIn(0, cols - 1)
            val endCol = ((leadPx + dotCell * 2f) / dotCell).toInt().coerceIn(startCol, cols - 1)
            for (r in 0 until rows) {
                val py = r * dotCell + (dotCell - dotSize) * 0.5f
                val rowOff = (r and 3) * 4
                for (c in startCol..endCol) {
                    val logicalPx = (c + 0.5f) * dotCell
                    val t = ((logicalPx - solidEndPx) / ditherZonePx).coerceIn(0f, 1.15f)
                    val density = (1f - t).coerceIn(0f, 1f)
                    if (density <= 0.02f) continue
                    val threshold = PROGRESS_BAYER_4X4[rowOff + (c and 3)]
                    if (density > threshold) {
                        val physX = if (isRtl) (w - (c + 1) * dotCell) else (c * dotCell)
                        drawRect(
                            color = fillCol.copy(alpha = (0.55f + 0.45f * density).coerceIn(0f, 1f)),
                            topLeft = Offset(physX + (dotCell - dotSize) * 0.5f, py),
                            size = Size(dotSize, dotSize)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FabricDitherProgressRing(
    value: Float = 0f,
    indeterminate: Boolean = false,
    state: FabricProgressState = FabricProgressState.ACTIVE,
    size: Dp = 72.dp,
    strokeWidth: Dp = 6.dp,
    label: String = "Progress Ring",
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val isDark = BeuiSettingsTokens.isDark()
    val accent = LocalAppPaletteTokens.current.accent
    val fillCol = rememberProgressFillColor(state, accent)
    val trackCol = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)

    val clamped = value.coerceIn(0f, 100f)
    val animatedVal by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "fui_ring_val"
    )

    val infinite = rememberInfiniteTransition(label = "fui_ring_spin")
    val spinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fui_ring_spin_deg"
    )

    Box(
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = if (indeterminate) {
                    ProgressBarRangeInfo.Indeterminate
                } else {
                    ProgressBarRangeInfo(clamped / 100f, 0f..1f)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val minDim = this.size.minDimension
            if (minDim <= 4f) return@Canvas

            val strokePx = strokeWidth.toPx().coerceAtMost(minDim * 0.22f)
            val radius = (minDim - strokePx) * 0.5f
            val cx = this.size.width * 0.5f
            val cy = this.size.height * 0.5f
            val arcTopLeft = Offset(cx - radius, cy - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            drawCircle(
                color = trackCol,
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = strokePx)
            )

            val dotPx = (strokePx * 0.34f).coerceIn(1.4.dp.toPx(), 2.3.dp.toPx())
            val radialRows = if (strokePx >= 5.dp.toPx()) 3 else 2

            if (indeterminate) {
                val bandSpanDeg = 108f
                val stepDeg = (360f / ((2.0 * PI * radius / (dotPx * 1.35f)).coerceIn(28.0, 96.0))).toFloat()
                var d = 0f
                var idx = 0
                while (d < bandSpanDeg) {
                    val norm = d / bandSpanDeg
                    val density = sin(norm * PI).toFloat().coerceIn(0f, 1f)
                    val angleRad = ((-90f + spinDeg + d) * PI / 180.0)
                    for (rr in 0 until radialRows) {
                        val rOff = if (radialRows == 1) 0f else ((rr.toFloat() / (radialRows - 1)) - 0.5f) * (strokePx - dotPx)
                        val rPos = radius + rOff
                        val threshold = PROGRESS_BAYER_4X4[(rr and 3) * 4 + (idx and 3)]
                        if (density > threshold) {
                            val px = cx + (rPos * cos(angleRad)).toFloat()
                            val py = cy + (rPos * sin(angleRad)).toFloat()
                            drawCircle(
                                color = fillCol.copy(alpha = (0.45f + 0.55f * density).coerceIn(0f, 1f)),
                                radius = dotPx * 0.52f,
                                center = Offset(px, py)
                            )
                        }
                    }
                    d += stepDeg
                    idx++
                }
                return@Canvas
            }

            val frac = (animatedVal / 100f).coerceIn(0f, 1f)
            if (frac <= 0.002f) return@Canvas

            val totalSweepDeg = 360f * frac
            val finishTighten = ((frac - 0.92f) / 0.08f).coerceIn(0f, 1f)
            val ditherDeg = (42f * (1f - finishTighten)).coerceAtMost(totalSweepDeg)
            val solidSweepDeg = (totalSweepDeg - ditherDeg).coerceAtLeast(0f)

            if (solidSweepDeg > 0.5f) {
                drawArc(
                    color = fillCol,
                    startAngle = -90f,
                    sweepAngle = solidSweepDeg,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = if (finishTighten > 0.9f) StrokeCap.Round else StrokeCap.Butt)
                )
            }

            if (ditherDeg > 0.5f) {
                val stepDeg = (360f / ((2.0 * PI * radius / (dotPx * 1.30f)).coerceIn(28.0, 110.0))).toFloat()
                var d = 0f
                var idx = 0
                while (d <= ditherDeg) {
                    val density = (1f - (d / ditherDeg)).coerceIn(0f, 1f)
                    val angleRad = ((-90f + solidSweepDeg + d) * PI / 180.0)
                    for (rr in 0 until radialRows) {
                        val rOff = if (radialRows == 1) 0f else ((rr.toFloat() / (radialRows - 1)) - 0.5f) * (strokePx - dotPx)
                        val rPos = radius + rOff
                        val threshold = PROGRESS_BAYER_4X4[(rr and 3) * 4 + (idx and 3)]
                        if (density > threshold) {
                            val px = cx + (rPos * cos(angleRad)).toFloat()
                            val py = cy + (rPos * sin(angleRad)).toFloat()
                            drawCircle(
                                color = fillCol.copy(alpha = (0.52f + 0.48f * density).coerceIn(0f, 1f)),
                                radius = dotPx * 0.52f,
                                center = Offset(px, py)
                            )
                        }
                    }
                    d += stepDeg
                    idx++
                }
            }
        }
        content()
    }
}

@Composable
fun FabricDitherProgressSteps(
    value: Int,
    steps: Int,
    state: FabricProgressState = FabricProgressState.ACTIVE,
    isActiveStepRunning: Boolean = true,
    label: String = "Progress Steps",
    modifier: Modifier = Modifier
) {
    val safeSteps = steps.coerceAtLeast(1)
    val doneCount = value.coerceIn(0, safeSteps)
    val isDark = BeuiSettingsTokens.isDark()
    val accent = LocalAppPaletteTokens.current.accent
    val fillCol = rememberProgressFillColor(state, accent)
    val trackCol = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)

    val infinite = rememberInfiniteTransition(label = "fui_steps_pulse")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fui_steps_phase"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(doneCount.toFloat() / safeSteps.toFloat(), 0f..1f)
            },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (idx in 0 until safeSteps) {
            val isDone = idx < doneCount || state == FabricProgressState.DONE
            val isCurrent = !isDone && idx == doneCount && isActiveStepRunning && state != FabricProgressState.ERROR

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            ) {
                val w = this.size.width
                val h = this.size.height
                if (w <= 1f || h <= 1f) return@Canvas

                drawRoundRect(
                    color = trackCol,
                    topLeft = Offset.Zero,
                    size = Size(w, h),
                    cornerRadius = CornerRadius(h * 0.5f, h * 0.5f)
                )

                if (isDone) {
                    drawRoundRect(
                        color = fillCol,
                        topLeft = Offset.Zero,
                        size = Size(w, h),
                        cornerRadius = CornerRadius(h * 0.5f, h * 0.5f)
                    )
                } else if (isCurrent) {
                    val dotCell = 2.dp.toPx().coerceAtLeast(1.5f)
                    val cols = (w / dotCell).toInt().coerceAtLeast(1)
                    val rows = (h / dotCell).toInt().coerceAtLeast(1)
                    val dotSize = (dotCell * 0.84f).coerceAtLeast(1.2f)
                    for (r in 0 until rows) {
                        val py = r * dotCell + (dotCell - dotSize) * 0.5f
                        val rowOff = (r and 3) * 4
                        for (c in 0 until cols) {
                            val normX = (c + 0.5f) / cols.toFloat()
                            val shimmer = (0.42f + 0.34f * sin(normX * 4.5f - phase)).coerceIn(0.15f, 0.82f)
                            val threshold = PROGRESS_BAYER_4X4[rowOff + (c and 3)]
                            if (shimmer > threshold) {
                                val px = c * dotCell + (dotCell - dotSize) * 0.5f
                                drawRect(
                                    color = fillCol.copy(alpha = 0.82f),
                                    topLeft = Offset(px, py),
                                    size = Size(dotSize, dotSize)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
