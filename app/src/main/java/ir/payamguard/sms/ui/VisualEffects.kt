package ir.payamguard.sms.ui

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Enhanced BorderBeamBox (V1.9):
 * - 5 border styles: SWEEP, DUAL, PULSE, DASHED, RAINBOW_FLOW
 * - 4 color variants: COLORFUL, OCEAN, SUNSET, MONO
 * - Optional inner-box ambient animation: NONE, AURORA, SHIMMER, WAVE, PARTICLES
 */
@Composable
fun BorderBeamBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    colorVariant: String = "COLORFUL",
    borderStyle: String = "SWEEP",
    innerGlowEnabled: Boolean = false,
    innerGlowStyle: String = "AURORA",
    strength: Float = 0.78f,
    active: Boolean = true,
    strokeWidth: Dp = 1.9.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "border_beam_v19")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "beam_angle"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "beam_pulse"
    )
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_phase"
    )

    val palette = remember(colorVariant, strength) {
        val a = strength.coerceIn(0.2f, 1f)
        when (colorVariant) {
            "OCEAN" -> listOf(
                Color(0xFF38BDF8).copy(alpha = a),
                Color(0xFF818CF8).copy(alpha = a),
                Color(0xFF2DD4BF).copy(alpha = a)
            )
            "SUNSET" -> listOf(
                Color(0xFFF59E0B).copy(alpha = a),
                Color(0xFFFB7185).copy(alpha = a),
                Color(0xFFF6B889).copy(alpha = a)
            )
            "MONO" -> listOf(
                Color.White.copy(alpha = a),
                Color(0xFFCBD5E1).copy(alpha = a * 0.7f),
                Color(0xFF94A3B8).copy(alpha = a * 0.6f)
            )
            else -> listOf(
                Color(0xFF38BDF8).copy(alpha = a),
                Color(0xFFC084FC).copy(alpha = a),
                Color(0xFFF472B6).copy(alpha = a),
                Color(0xFFFBBF24).copy(alpha = a)
            )
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .drawBehind {
                if (innerGlowEnabled && innerGlowStyle != "NONE") {
                    val w = size.width
                    val h = size.height
                    when (innerGlowStyle) {
                        "AURORA" -> {
                            val rad = phase * 2.0 * PI
                            val cx1 = w * (0.25f + 0.2f * cos(rad).toFloat())
                            val cy1 = h * (0.35f + 0.25f * sin(rad).toFloat())
                            val cx2 = w * (0.75f - 0.2f * cos(rad).toFloat())
                            val cy2 = h * (0.65f - 0.25f * sin(rad).toFloat())
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(palette[0].copy(alpha = 0.20f), Color.Transparent),
                                    center = Offset(cx1, cy1),
                                    radius = w * 0.65f
                                )
                            )
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(palette.last().copy(alpha = 0.18f), Color.Transparent),
                                    center = Offset(cx2, cy2),
                                    radius = w * 0.65f
                                )
                            )
                        }
                        "SHIMMER" -> {
                            val xPos = -w * 0.4f + (w * 1.8f) * phase
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        palette[0].copy(alpha = 0.16f),
                                        Color.White.copy(alpha = 0.14f),
                                        Color.Transparent
                                    ),
                                    start = Offset(xPos - w * 0.25f, 0f),
                                    end = Offset(xPos + w * 0.25f, h)
                                )
                            )
                        }
                        "WAVE" -> {
                            val path = Path()
                            path.moveTo(0f, h)
                            var x = 0f
                            while (x <= w + 16f) {
                                val y = h * 0.68f + sin((x / w) * 4.0 * PI + phase * 2.0 * PI).toFloat() * (h * 0.18f)
                                path.lineTo(x, y)
                                x += 16f
                            }
                            path.lineTo(w, h)
                            path.close()
                            drawPath(
                                path = path,
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        palette[0].copy(alpha = 0.20f),
                                        palette.last().copy(alpha = 0.22f)
                                    )
                                )
                            )
                        }
                        "PARTICLES" -> {
                            for (i in 0 until 7) {
                                val pPhase = (phase + i * 0.14f) % 1f
                                val px = w * ((i * 0.15f + 0.08f) % 0.92f)
                                val py = h * (1f - pPhase)
                                val r = (2.5f + (i % 3) * 1.5f).dp.toPx()
                                val a = sin(pPhase * PI).toFloat().coerceIn(0f, 1f) * 0.38f
                                drawCircle(
                                    color = palette[i % palette.size].copy(alpha = a),
                                    radius = r,
                                    center = Offset(px, py)
                                )
                            }
                        }
                    }
                }
            }
            .drawWithContent {
                drawContent()
                if (active) {
                    val cr = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
                    val sw = strokeWidth.toPx()
                    when (borderStyle) {
                        "DUAL" -> {
                            val dualColors = listOf(
                                Color.Transparent,
                                palette[0],
                                palette[1 % palette.size],
                                Color.Transparent,
                                Color.Transparent,
                                palette.last(),
                                palette[0],
                                Color.Transparent
                            )
                            rotate(degrees = angle, pivot = center) {
                                drawRoundRect(
                                    brush = Brush.sweepGradient(colors = dualColors, center = center),
                                    cornerRadius = cr,
                                    style = Stroke(width = sw)
                                )
                            }
                        }
                        "PULSE" -> {
                            drawRoundRect(
                                brush = Brush.linearGradient(
                                    colors = palette.map { it.copy(alpha = it.alpha * pulse) }
                                ),
                                cornerRadius = cr,
                                style = Stroke(width = sw * (0.85f + 0.55f * pulse))
                            )
                        }
                        "DASHED" -> {
                            val dashLen = 14.dp.toPx()
                            val gapLen = 8.dp.toPx()
                            drawRoundRect(
                                brush = Brush.linearGradient(colors = palette),
                                cornerRadius = cr,
                                style = Stroke(
                                    width = sw,
                                    cap = StrokeCap.Round,
                                    pathEffect = PathEffect.dashPathEffect(
                                        intervals = floatArrayOf(dashLen, gapLen),
                                        phase = -phase * (dashLen + gapLen) * 2f
                                    )
                                )
                            )
                        }
                        "RAINBOW_FLOW" -> {
                            val full = palette + palette.first()
                            rotate(degrees = angle, pivot = center) {
                                drawRoundRect(
                                    brush = Brush.sweepGradient(colors = full, center = center),
                                    cornerRadius = cr,
                                    style = Stroke(width = sw)
                                )
                            }
                        }
                        else -> { // "SWEEP"
                            val sweepColors = listOf(Color.Transparent) + palette + listOf(Color.Transparent, Color.Transparent)
                            rotate(degrees = angle, pivot = center) {
                                drawRoundRect(
                                    brush = Brush.sweepGradient(colors = sweepColors, center = center),
                                    cornerRadius = cr,
                                    style = Stroke(width = sw)
                                )
                            }
                        }
                    }
                }
            },
        content = content
    )
}

/**
 * VoiceBeamOverlay inspired by Libraries.dev voice-glow:
 * Sound-reactive colorful multi-lobe bloom rising along the bottom edge of the chat input.
 */
@Composable
fun VoiceBeamOverlay(
    level: Float,
    active: Boolean,
    colorVariant: String = "COLORFUL",
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "voice_beam")
    val drift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "beam_drift"
    )
    val smoothLevel by animateFloatAsState(
        targetValue = if (active) level.coerceIn(0.18f, 1f) else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "beam_level"
    )

    val lobeColors = remember(colorVariant) {
        when (colorVariant) {
            "OCEAN" -> listOf(Color(0xFF0EA5E9), Color(0xFF38BDF8), Color(0xFF2DD4BF))
            "SUNSET" -> listOf(Color(0xFFF97316), Color(0xFFFB7185), Color(0xFFFBBF24))
            "FOREST" -> listOf(Color(0xFF10B981), Color(0xFF34D399), Color(0xFF84CC16))
            "CANDY" -> listOf(Color(0xFFF472B6), Color(0xFFC084FC), Color(0xFF60A5FA))
            "ICE" -> listOf(Color(0xFFE0F2FE), Color(0xFF7DD3FC), Color(0xFF93C5FD))
            "GOLD" -> listOf(Color(0xFFFDE68A), Color(0xFFF59E0B), Color(0xFFFBBF24))
            "MONO" -> listOf(Color.White, Color(0xFFCBD5E1), Color(0xFF94A3B8))
            else -> listOf(Color(0xFF38BDF8), Color(0xFFC084FC), Color(0xFFF472B6))
        }
    }

    Box(
        modifier = modifier.drawWithContent {
            drawContent()
            if (smoothLevel > 0.02f) {
                val w = size.width
                val h = size.height
                val reach = h * (0.45f + 0.55f * smoothLevel)
                lobeColors.forEachIndexed { idx, col ->
                    val offsetFrac = 0.25f + idx * 0.25f + 0.08f * sin(drift + idx * 1.7f).toFloat()
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                col.copy(alpha = (0.48f * smoothLevel).coerceIn(0f, 0.72f)),
                                Color.Transparent
                            ),
                            center = Offset(w * offsetFrac, h),
                            radius = reach * (0.9f + 0.3f * smoothLevel)
                        ),
                        radius = reach * (0.9f + 0.3f * smoothLevel),
                        center = Offset(w * offsetFrac, h)
                    )
                }
            }
        },
        content = content
    )
}

/**
 * VoiceRingView inspired by Libraries.dev voice-ring + voice-position:
 * 4 selectable models:
 * - RIBBON_RING: glassy ribbon with rotating spectrum
 * - MONO_GLOBE: two interlocking monochrome loops opening into a globe
 * - EMOTION_SPECTRUM: vibrant emotion-tinted aurora ring
 * - SONAR_ORB: harmonic pulsing orb
 * Supports directional pan (-1 left .. +1 right) leaning the ring toward the voice.
 */
@Composable
fun VoiceRingView(
    styleKey: String,
    rmsLevel: Float,
    directionPan: Float = 0f,
    isLocked: Boolean = false,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "voice_ring")
    val spin by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_spin"
    )
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_phase"
    )

    val amp = rmsLevel.coerceIn(0.08f, 1f)
    val tiltX = directionPan.coerceIn(-1f, 1f)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f + tiltX * (w * 0.10f)
            val cy = h / 2f
            val baseR = this.size.minDimension * 0.34f

            when (styleKey) {
                "MONO_GLOBE" -> {
                    val expand = 1f + amp * 0.32f
                    rotate(degrees = spin, pivot = Offset(cx, cy)) {
                        drawOval(
                            color = Color(0xFFE2E8F0).copy(alpha = 0.85f),
                            topLeft = Offset(cx - baseR * expand, cy - baseR * 0.62f * expand),
                            size = Size(baseR * 2f * expand, baseR * 1.24f * expand),
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }
                    rotate(degrees = -spin * 0.8f + 60f, pivot = Offset(cx, cy)) {
                        drawOval(
                            color = Color(0xFF94A3B8).copy(alpha = 0.75f),
                            topLeft = Offset(cx - baseR * 0.62f * expand, cy - baseR * expand),
                            size = Size(baseR * 1.24f * expand, baseR * 2f * expand),
                            style = Stroke(width = 2.6.dp.toPx())
                        )
                    }
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.45f * amp), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = baseR * expand
                        ),
                        radius = baseR * expand,
                        center = Offset(cx, cy)
                    )
                }

                "EMOTION_SPECTRUM" -> {
                    val colors = if (isLocked) {
                        listOf(Color(0xFF34D399), Color(0xFFFDE68A), Color(0xFF10B981), Color(0xFF34D399))
                    } else {
                        listOf(Color(0xFFFB7185), Color(0xFFF59E0B), Color(0xFFA855F7), Color(0xFF38BDF8), Color(0xFFFB7185))
                    }
                    val r = baseR * (1f + amp * 0.25f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(colors[0].copy(alpha = 0.35f * amp), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = r * 1.45f
                        ),
                        radius = r * 1.45f,
                        center = Offset(cx, cy)
                    )
                    rotate(degrees = spin, pivot = Offset(cx, cy)) {
                        drawCircle(
                            brush = Brush.sweepGradient(colors = colors, center = Offset(cx, cy)),
                            radius = r,
                            center = Offset(cx, cy),
                            style = Stroke(width = (3.4f + amp * 2.2f).dp.toPx())
                        )
                    }
                }

                "SONAR_ORB" -> {
                    for (i in 1..3) {
                        val wave = ((sin(phase + i * 1.4f) + 1f) / 2f)
                        val r = baseR * (0.85f + i * 0.24f + amp * 0.26f * wave)
                        val alpha = (0.44f - i * 0.1f) * (0.65f + 0.35f * amp)
                        drawCircle(
                            color = if (isLocked) Color(0xFF34D399).copy(alpha = alpha)
                            else Color(0xFF38BDF8).copy(alpha = alpha),
                            radius = r.coerceAtMost(this.size.minDimension / 2f),
                            center = Offset(cx, cy),
                            style = Stroke(width = (2.4f - i * 0.4f).dp.toPx())
                        )
                    }
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = if (isLocked) listOf(Color(0xFFA7F3D0), Color(0xFF10B981))
                            else listOf(Color(0xFFE0F2FE), Color(0xFF38BDF8), Color(0xFFA855F7)),
                            center = Offset(cx, cy),
                            radius = baseR * (0.85f + amp * 0.2f)
                        ),
                        radius = baseR * (0.78f + amp * 0.2f),
                        center = Offset(cx, cy)
                    )
                }

                else -> { // "RIBBON_RING" (default glassy ribbon spectrum)
                    val ribbonColors = listOf(
                        Color(0xFF38BDF8),
                        Color(0xFFC084FC),
                        Color(0xFFF472B6),
                        Color(0xFFFDE68A),
                        Color(0xFF34D399),
                        Color(0xFF38BDF8)
                    )
                    val rOuter = baseR * (1.02f + amp * 0.24f)
                    val rInner = baseR * (0.86f + amp * 0.14f)
                    rotate(degrees = spin, pivot = Offset(cx, cy)) {
                        drawCircle(
                            brush = Brush.sweepGradient(colors = ribbonColors, center = Offset(cx, cy)),
                            radius = rOuter,
                            center = Offset(cx, cy),
                            style = Stroke(width = (3.5f + amp * 1.8f).dp.toPx())
                        )
                    }
                    rotate(degrees = -spin * 0.65f, pivot = Offset(cx, cy)) {
                        drawCircle(
                            brush = Brush.sweepGradient(
                                colors = ribbonColors.map { it.copy(alpha = 0.55f) },
                                center = Offset(cx, cy)
                            ),
                            radius = rInner,
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

/**
 * Large visible pulsing sonar aura around the Send/Mic button while holding for Voice Typing.
 */
@Composable
fun VoiceHoldSonarAura(
    active: Boolean,
    rmsLevel: Float,
    isLocked: Boolean,
    modifier: Modifier = Modifier
) {
    if (!active) return
    val infiniteTransition = rememberInfiniteTransition(label = "hold_sonar")
    val p1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sonar1"
    )
    val p2 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, delayMillis = 600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sonar2"
    )
    val tint = if (isLocked) Color(0xFF34D399) else Color(0xFFF59E0B)
    val amp = rmsLevel.coerceIn(0.2f, 1f)

    Canvas(modifier = modifier.size(104.dp)) {
        val maxR = size.minDimension / 2f
        val minR = maxR * 0.44f
        listOf(p1, p2).forEach { p ->
            val r = minR + (maxR - minR) * p * (0.85f + 0.25f * amp)
            val a = ((1f - p) * 0.65f).coerceIn(0f, 1f)
            drawCircle(
                color = tint.copy(alpha = a),
                radius = r.coerceAtMost(maxR),
                center = center,
                style = Stroke(width = 3.dp.toPx())
            )
            drawCircle(
                color = tint.copy(alpha = a * 0.22f),
                radius = r.coerceAtMost(maxR),
                center = center
            )
        }
    }
}

data class LiquidActionItem(
    val icon: ImageVector,
    val label: String,
    val tint: Color = Color.Unspecified,
    val onClick: () -> Unit
)

/**
 * LiquidGooeyActionMenu inspired by Libraries.dev liquid-gooey:
 * Bouncy spring-out round action blobs with liquid connecting bridges & crisp icons.
 */
@Composable
fun LiquidGooeyActionMenu(
    title: String,
    actions: List<LiquidActionItem>,
    onDismiss: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { expanded = true }

    val progress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.54f, stiffness = 360f),
        label = "gooey_open"
    )
    val blobBg = MaterialTheme.colorScheme.surfaceVariant
    val accent = MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.58f * progress.coerceIn(0f, 1f)))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(24.dp)
                .scale(0.82f + 0.18f * progress)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = blobBg,
                tonalElevation = 6.dp
            ) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
            Spacer(Modifier.height(14.dp))

            // Gooey liquid bridge + round buttons in 2 rows of 3
            Box(contentAlignment = Alignment.Center) {
                Canvas(
                    modifier = Modifier
                        .size(width = 270.dp, height = 175.dp)
                ) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val bridgeAlpha = (0.35f * progress).coerceIn(0f, 0.45f)
                    // Liquid melting aura behind the cluster
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = bridgeAlpha), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = size.width * 0.58f
                        ),
                        cornerRadius = CornerRadius(42.dp.toPx(), 42.dp.toPx())
                    )
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    actions.chunked(3).forEachIndexed { rowIdx, rowActions ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            rowActions.forEachIndexed { colIdx, item ->
                                val dx = ((colIdx - 1) * 28f * (1f - progress)).roundToInt()
                                val dy = ((rowIdx * 2 - 1) * 20f * (1f - progress)).roundToInt()
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .offset { IntOffset(-dx, -dy) }
                                        .scale(0.55f + 0.45f * progress)
                                        .clickable { item.onClick() }
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = blobBg,
                                        tonalElevation = 6.dp,
                                        shadowElevation = 8.dp,
                                        modifier = Modifier.size(60.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = item.icon,
                                                contentDescription = item.label,
                                                tint = if (item.tint != Color.Unspecified) item.tint else accent,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * BotAvatarCanvas inspired by Libraries.dev bot-avatars:
 * Lit 3D-shaded rounded vector bot head (CLOVER, CAT, STAR, DROID) with blinking eyes,
 * cute idle hop, and tap whirl ring.
 */
@Composable
fun BotAvatarCanvas(
    type: String = "CLOVER",
    size: Dp = 54.dp,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var hopping by remember { mutableStateOf(false) }
    LaunchedEffect(hopping) {
        if (hopping) {
            delay(550)
            hopping = false
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "bot_avatar")
    val breath by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bot_breath"
    )
    val lookX by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bot_look"
    )
    val hopOffset by animateFloatAsState(
        targetValue = if (hopping) -12f else 0f,
        animationSpec = spring(dampingRatio = 0.4f, stiffness = 420f),
        label = "bot_hop"
    )

    val bodyColor = when (type) {
        "CAT" -> Color(0xFFF59E0B)
        "STAR" -> Color(0xFF38BDF8)
        "DROID" -> Color(0xFFA855F7)
        else -> Color(0xFF22C55E) // CLOVER
    }
    val highlightColor = Color.White.copy(alpha = 0.55f)
    val shadowColor = Color.Black.copy(alpha = 0.25f)

    Box(
        modifier = modifier
            .size(size)
            .offset(y = hopOffset.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                hopping = true
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f + sin(breath).toFloat() * (h * 0.03f)
            val r = this.size.minDimension * 0.36f

            // Whirl ring when hopping
            if (hopping) {
                drawOval(
                    color = bodyColor.copy(alpha = 0.45f),
                    topLeft = Offset(w * 0.06f, h * 0.62f),
                    size = Size(w * 0.88f, h * 0.28f),
                    style = Stroke(width = 3.dp.toPx())
                )
            }

            // Soft drop shadow
            drawOval(
                color = shadowColor,
                topLeft = Offset(cx - r * 0.8f, h * 0.82f),
                size = Size(r * 1.6f, h * 0.14f)
            )

            // Body shape
            when (type) {
                "CLOVER" -> {
                    val lobeR = r * 0.62f
                    val d = r * 0.44f
                    val lobes = listOf(
                        Offset(cx - d, cy - d),
                        Offset(cx + d, cy - d),
                        Offset(cx - d, cy + d),
                        Offset(cx + d, cy + d)
                    )
                    lobes.forEach { pt ->
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(highlightColor, bodyColor),
                                center = Offset(pt.x - lobeR * 0.3f, pt.y - lobeR * 0.3f),
                                radius = lobeR * 1.4f
                            ),
                            radius = lobeR,
                            center = pt
                        )
                    }
                    drawCircle(color = bodyColor, radius = r * 0.68f, center = Offset(cx, cy))
                }
                "CAT" -> {
                    // Cat ears
                    val leftEar = Path().apply {
                        moveTo(cx - r * 0.82f, cy - r * 0.25f)
                        lineTo(cx - r * 0.72f, cy - r * 1.08f)
                        lineTo(cx - r * 0.15f, cy - r * 0.72f)
                        close()
                    }
                    val rightEar = Path().apply {
                        moveTo(cx + r * 0.82f, cy - r * 0.25f)
                        lineTo(cx + r * 0.72f, cy - r * 1.08f)
                        lineTo(cx + r * 0.15f, cy - r * 0.72f)
                        close()
                    }
                    drawPath(leftEar, color = bodyColor)
                    drawPath(rightEar, color = bodyColor)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(highlightColor, bodyColor),
                            center = Offset(cx - r * 0.3f, cy - r * 0.3f),
                            radius = r * 1.5f
                        ),
                        radius = r,
                        center = Offset(cx, cy)
                    )
                }
                "DROID" -> {
                    // Antenna
                    drawLine(
                        color = bodyColor,
                        start = Offset(cx, cy - r * 0.9f),
                        end = Offset(cx, cy - r * 1.25f),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = Color(0xFFFDE68A), radius = 3.5.dp.toPx(), center = Offset(cx, cy - r * 1.28f))
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(highlightColor, bodyColor),
                            center = Offset(cx - r * 0.3f, cy - r * 0.3f),
                            radius = r * 1.5f
                        ),
                        topLeft = Offset(cx - r, cy - r * 0.88f),
                        size = Size(r * 2f, r * 1.76f),
                        cornerRadius = CornerRadius(r * 0.65f, r * 0.65f)
                    )
                }
                else -> { // STAR / plush circle
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(highlightColor, bodyColor),
                            center = Offset(cx - r * 0.32f, cy - r * 0.32f),
                            radius = r * 1.45f
                        ),
                        radius = r * 1.04f,
                        center = Offset(cx, cy)
                    )
                }
            }

            // Glossy bead eyes + cute smile
            val eyeShift = lookX * (r * 0.12f)
            val eyeY = cy - r * 0.08f
            val eyeR = r * 0.14f
            val eyeGap = r * 0.36f
            // Left & right eyes
            drawCircle(color = Color(0xFF111827), radius = eyeR, center = Offset(cx - eyeGap + eyeShift, eyeY))
            drawCircle(color = Color(0xFF111827), radius = eyeR, center = Offset(cx + eyeGap + eyeShift, eyeY))
            // Eye catchlights
            drawCircle(color = Color.White, radius = eyeR * 0.36f, center = Offset(cx - eyeGap + eyeShift - eyeR * 0.25f, eyeY - eyeR * 0.25f))
            drawCircle(color = Color.White, radius = eyeR * 0.36f, center = Offset(cx + eyeGap + eyeShift - eyeR * 0.25f, eyeY - eyeR * 0.25f))

            // Smile arc
            val smile = Path().apply {
                moveTo(cx - r * 0.2f + eyeShift * 0.5f, cy + r * 0.22f)
                quadraticTo(
                    cx + eyeShift * 0.5f,
                    cy + r * 0.38f,
                    cx + r * 0.2f + eyeShift * 0.5f,
                    cy + r * 0.22f
                )
            }
            drawPath(smile, color = Color(0xFF111827), style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}
