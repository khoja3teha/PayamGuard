package ir.payamguard.sms.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Native Jetpack Compose port of the `thinking-orbs` component (libraries.dev/orbs.html).
 * Replaces generic AI spinners with nine hand-tuned animated states, separately tuned
 * for inline-text scale (<= 24dp) and chat-avatar / hero scale (64dp+).
 */
enum class ThinkingOrbState {
    WORKING,
    SEARCHING,
    SOLVING,
    LISTENING,
    CONNECTING,
    WEAVING,
    COMPOSING,
    BREATHING,
    SHAPING
}

@Composable
fun ThinkingOrb(
    state: ThinkingOrbState = ThinkingOrbState.WORKING,
    size: Dp = 64.dp,
    speed: Float = 1f,
    dark: Boolean = true,
    paused: Boolean = false,
    modifier: Modifier = Modifier
) {
    val safeSpeed = speed.coerceIn(0.25f, 3f)
    val cycleMs = (4800f / safeSpeed).toInt().coerceAtLeast(1200)

    val phase = if (paused) {
        0.22f
    } else {
        val infinite = rememberInfiniteTransition(label = "thinking_orb_clock")
        val p by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = cycleMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "thinking_orb_phase"
        )
        p
    }

    val isInline = size <= 26.dp

    // Light vs Dark palette tuning
    val coreDeep = if (dark) Color(0xFF0A2463) else Color(0xFF1D4ED8)
    val primaryGlow = if (dark) Color(0xFF0A84FF) else Color(0xFF2563EB)
    val cyanAccent = if (dark) Color(0xFF38BDF8) else Color(0xFF0284C7)
    val violetAccent = if (dark) Color(0xFF818CF8) else Color(0xFF6366F1)
    val highlightWhite = if (dark) Color(0xFFE0F2FE) else Color(0xFFFFFFFF)

    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val center = Offset(cx, cy)
        val t = phase * (2.0 * PI)
        val strokeBase = if (isInline) (r * 0.16f).coerceAtLeast(1.4f) else (r * 0.065f).coerceAtLeast(1.6f)

        // Ambient halo (subtle on inline, richer on avatar/hero)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryGlow.copy(alpha = if (dark) 0.34f else 0.24f),
                    primaryGlow.copy(alpha = 0.06f),
                    Color.Transparent
                ),
                center = center,
                radius = r * 1.18f
            ),
            radius = r * 1.18f,
            center = center
        )

        // Base glass sphere
        val breathScale = if (state == ThinkingOrbState.BREATHING) {
            0.84f + 0.09f * sin(t).toFloat()
        } else {
            0.88f
        }
        val sphereR = r * breathScale

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryGlow.copy(alpha = 0.92f),
                    coreDeep,
                    if (dark) Color(0xFF050B1C) else Color(0xFF1E3A8A)
                ),
                center = Offset(cx - sphereR * 0.24f, cy - sphereR * 0.24f),
                radius = sphereR * 1.25f
            ),
            radius = sphereR,
            center = center
        )

        when (state) {
            ThinkingOrbState.SEARCHING -> {
                // Sweeping luminous lens caustic scanning inside the orb
                val sweepDeg = (phase * 360f)
                rotate(degrees = sweepDeg, pivot = center) {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                highlightWhite.copy(alpha = 0.92f),
                                cyanAccent.copy(alpha = 0.75f),
                                Color.Transparent
                            ),
                            start = Offset(cx - sphereR * 0.9f, cy - sphereR * 0.4f),
                            end = Offset(cx + sphereR * 0.7f, cy + sphereR * 0.6f)
                        ),
                        radius = sphereR * 0.92f,
                        center = center
                    )
                }
                val dotX = cx + cos(t).toFloat() * sphereR * 0.42f
                val dotY = cy + sin(t).toFloat() * sphereR * 0.42f
                drawCircle(
                    color = highlightWhite.copy(alpha = 0.95f),
                    radius = if (isInline) sphereR * 0.24f else sphereR * 0.14f,
                    center = Offset(dotX, dotY)
                )
            }

            ThinkingOrbState.SOLVING -> {
                // Interlocking geometric orbital rings converging on the core
                val deg1 = phase * 360f
                val deg2 = -phase * 360f + 60f
                rotate(degrees = deg1, pivot = center) {
                    drawOval(
                        color = cyanAccent.copy(alpha = 0.85f),
                        topLeft = Offset(cx - sphereR * 0.78f, cy - sphereR * 0.34f),
                        size = androidx.compose.ui.geometry.Size(sphereR * 1.56f, sphereR * 0.68f),
                        style = Stroke(width = strokeBase)
                    )
                }
                rotate(degrees = deg2, pivot = center) {
                    drawOval(
                        color = violetAccent.copy(alpha = 0.85f),
                        topLeft = Offset(cx - sphereR * 0.78f, cy - sphereR * 0.34f),
                        size = androidx.compose.ui.geometry.Size(sphereR * 1.56f, sphereR * 0.68f),
                        style = Stroke(width = strokeBase)
                    )
                }
                drawCircle(
                    color = highlightWhite.copy(alpha = 0.92f),
                    radius = sphereR * (0.18f + 0.06f * sin(t * 2).toFloat()),
                    center = center
                )
            }

            ThinkingOrbState.WORKING -> {
                // Dual-lobe kinetic plasma swirl
                val a1 = t
                val a2 = t + PI
                val o1 = Offset(cx + cos(a1).toFloat() * sphereR * 0.30f, cy + sin(a1).toFloat() * sphereR * 0.30f)
                val o2 = Offset(cx + cos(a2).toFloat() * sphereR * 0.30f, cy + sin(a2).toFloat() * sphereR * 0.30f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(cyanAccent.copy(alpha = 0.9f), Color.Transparent),
                        center = o1,
                        radius = sphereR * 0.72f
                    ),
                    radius = sphereR * 0.72f,
                    center = o1
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(violetAccent.copy(alpha = 0.88f), Color.Transparent),
                        center = o2,
                        radius = sphereR * 0.68f
                    ),
                    radius = sphereR * 0.68f,
                    center = o2
                )
            }

            ThinkingOrbState.LISTENING -> {
                // Concentric acoustic ripple waves pulsing outward
                for (i in 0..2) {
                    val wavePhase = (phase + i * 0.33f) % 1f
                    val waveR = sphereR * (0.28f + wavePhase * 0.72f)
                    val alpha = (1f - wavePhase).coerceIn(0f, 1f) * 0.85f
                    drawCircle(
                        color = highlightWhite.copy(alpha = alpha),
                        radius = waveR,
                        center = center,
                        style = Stroke(width = strokeBase)
                    )
                }
            }

            ThinkingOrbState.CONNECTING -> {
                // Twin orbiting nodes arcing and bridging energy
                val n1 = Offset(cx + cos(t).toFloat() * sphereR * 0.52f, cy + sin(t).toFloat() * sphereR * 0.52f)
                val n2 = Offset(cx + cos(t + PI).toFloat() * sphereR * 0.52f, cy + sin(t + PI).toFloat() * sphereR * 0.52f)
                drawLine(
                    color = cyanAccent.copy(alpha = 0.75f),
                    start = n1,
                    end = n2,
                    strokeWidth = strokeBase
                )
                val nodeR = if (isInline) sphereR * 0.22f else sphereR * 0.14f
                drawCircle(color = highlightWhite, radius = nodeR, center = n1)
                drawCircle(color = cyanAccent, radius = nodeR, center = n2)
            }

            ThinkingOrbState.WEAVING -> {
                // Figure-8 Lissajous luminous threads braiding inside
                val path = Path()
                val steps = if (isInline) 24 else 48
                for (i in 0..steps) {
                    val u = (i.toFloat() / steps) * (2.0 * PI) + t
                    val px = cx + sin(u).toFloat() * sphereR * 0.56f
                    val py = cy + sin(u * 2.0).toFloat() * sphereR * 0.34f
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(
                    path = path,
                    color = highlightWhite.copy(alpha = 0.88f),
                    style = Stroke(width = strokeBase)
                )
            }

            ThinkingOrbState.COMPOSING -> {
                // Rhythmic luminous particles rising and coalescing
                val count = if (isInline) 3 else 5
                for (i in 0 until count) {
                    val localPhase = (phase + i.toFloat() / count) % 1f
                    val angle = i * 1.25 + t * 0.5
                    val spread = sphereR * 0.44f * sin(localPhase * PI).toFloat()
                    val px = cx + cos(angle).toFloat() * spread
                    val py = cy + (0.48f - localPhase * 0.96f) * sphereR
                    val pr = (if (isInline) sphereR * 0.18f else sphereR * 0.11f) * sin(localPhase * PI).toFloat()
                    drawCircle(
                        color = highlightWhite.copy(alpha = sin(localPhase * PI).toFloat() * 0.95f),
                        radius = pr.coerceAtLeast(1f),
                        center = Offset(px, py)
                    )
                }
            }

            ThinkingOrbState.BREATHING -> {
                // Serene rotating atmospheric wave band inside the breathing sphere
                rotate(degrees = phase * 360f, pivot = center) {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                cyanAccent.copy(alpha = 0.88f),
                                highlightWhite.copy(alpha = 0.95f),
                                primaryGlow.copy(alpha = 0.42f),
                                Color.Transparent
                            ),
                            start = Offset(cx - sphereR * 0.86f, cy - sphereR * 0.62f),
                            end = Offset(cx + sphereR * 0.86f, cy + sphereR * 0.54f)
                        ),
                        radius = sphereR * 0.96f,
                        center = center
                    )
                }
            }

            ThinkingOrbState.SHAPING -> {
                // Morphing multi-harmonic liquid contour
                val path = Path()
                val steps = if (isInline) 28 else 56
                for (i in 0..steps) {
                    val a = (i.toFloat() / steps) * (2.0 * PI)
                    val wobble = 1f + 0.14f * sin(a * 3.0 + t * 2.0).toFloat() + 0.08f * cos(a * 2.0 - t).toFloat()
                    val pr = sphereR * 0.62f * wobble
                    val px = cx + cos(a).toFloat() * pr
                    val py = cy + sin(a).toFloat() * pr
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(
                    path = path,
                    color = cyanAccent.copy(alpha = 0.88f),
                    style = Stroke(width = strokeBase * 1.1f)
                )
            }
        }

        // Crisp specular top-left glass reflection
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.50f),
                    Color.White.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = Offset(cx - sphereR * 0.30f, cy - sphereR * 0.32f),
                radius = sphereR * 0.58f
            ),
            radius = sphereR * 0.95f,
            center = center
        )
    }
}
