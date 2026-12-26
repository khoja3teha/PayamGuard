package ir.payamguard.sms.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Assistant orb states matching FabricUI's Moon specification.
 */
enum class MoonState(val defaultLabelEn: String, val defaultLabelFa: String) {
    IDLE("Ready", "آماده"),
    LISTENING("Listening", "در حال گوش دادن"),
    THINKING("Thinking", "در حال فکر کردن"),
    SEARCHING("Searching", "در حال جستجو"),
    SPEAKING("Speaking", "در حال پاسخ‌گویی"),
    DONE("Done", "انجام شد"),
    ERROR("Something went wrong", "خطایی رخ داد")
}

private val MOON_BAYER_4X4 = floatArrayOf(
    0f / 16f,  8f / 16f,  2f / 16f, 10f / 16f,
    12f / 16f, 4f / 16f, 14f / 16f,  6f / 16f,
    3f / 16f, 11f / 16f,  1f / 16f,  9f / 16f,
    15f / 16f, 7f / 16f, 13f / 16f,  5f / 16f
)

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Native Jetpack Compose port of FabricUI's `Moon` orb:
 * A 1-bit dithered dot-matrix moon with an eclipse shadow and distinct motion behaviors:
 * - THINKING: eclipse shadow glides smoothly across the face and loops seamlessly
 * - SEARCHING: bright scanning band sweeps across the lunar disc
 * - LISTENING: dots breathe radially with the voice [level] (synthesized if omitted)
 * - SPEAKING: swells rhythmically with each spoken phrase
 * - DONE: steady illuminated full moon
 * - IDLE: poised crescent/gibbous moon with slow subtle drift
 * - ERROR: shifts to danger red with pulsing dark eclipse core
 *
 * Tuned automatically for compact inline indicators (~20dp) and avatar/hero sizes (~64dp+).
 */
@Composable
fun MoonOrb(
    state: MoonState = MoonState.THINKING,
    size: Dp = 64.dp,
    speed: Float = 1f,
    paused: Boolean = false,
    level: Float? = null,
    color: Color = LocalContentColor.current,
    errorColor: Color = Color(0xFFEF4444),
    label: String? = null,
    modifier: Modifier = Modifier
) {
    val activeColor by animateColorAsState(
        targetValue = if (state == MoonState.ERROR) errorColor else color,
        animationSpec = tween(durationMillis = 260),
        label = "moon_orb_color"
    )

    var timeSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(paused, speed) {
        if (paused) return@LaunchedEffect
        var lastNanos = 0L
        val safeSpeed = speed.coerceIn(0.1f, 4f)
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.06f)
                    timeSec += dt * safeSpeed
                }
                lastNanos = frameNanos
            }
        }
    }

    val semanticLabel = label ?: state.defaultLabelEn

    // Size-tuned dot matrix density (20dp inline vs 64dp avatar vs hero display)
    val gridN = remember(size) {
        when {
            size <= 28.dp -> 11
            size <= 46.dp -> 15
            size <= 80.dp -> 21
            else -> 27
        }
    }

    Canvas(
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = semanticLabel
                role = Role.Image
            }
    ) {
        val minDim = this.size.minDimension
        if (minDim <= 1f) return@Canvas

        val t = timeSec
        val pad = minDim * 0.04f
        val drawSize = minDim - pad * 2f
        val cell = drawSize / gridN.toFloat()
        val ox = (this.size.width - drawSize) * 0.5f
        val oy = (this.size.height - drawSize) * 0.5f

        val dotBaseRadius = when {
            gridN <= 11 -> cell * 0.38f
            gridN <= 15 -> cell * 0.36f
            gridN <= 21 -> cell * 0.34f
            else -> cell * 0.33f
        }

        // Precompute per-frame state kinematics
        val eclipseCycle = (t * 0.36f) % 1f
        val thinkShadowX = -2.20f + eclipseCycle * 4.40f
        val thinkShadowY = -0.10f + sin(eclipseCycle * PI).toFloat() * 0.14f

        val idleShadowX = 0.82f + sin(t * 0.52f) * 0.24f
        val idleShadowY = -0.18f + cos(t * 0.42f) * 0.08f

        val searchBandPos = sin(t * 2.15f) * 1.18f

        val voiceLevel = (level ?: (
            0.40f +
                0.28f * sin(t * 4.3f) +
                0.18f * sin(t * 9.1f + 1.2f) +
                0.10f * cos(t * 14.5f)
            )).coerceIn(0f, 1f)

        val speakPhrase = (
            (0.50f + 0.50f * sin(t * 2.2f)) *
                (0.45f + 0.55f * abs(sin(t * 5.6f)))
            ).coerceIn(0f, 1f)

        val scalePulse = when (state) {
            MoonState.SPEAKING -> 1f + 0.055f * speakPhrase
            MoonState.LISTENING -> 0.96f + 0.06f * voiceLevel
            else -> 1f
        }

        val cxCanvas = this.size.width * 0.5f
        val cyCanvas = this.size.height * 0.5f
        val ghostAlpha = if (gridN <= 11) 0.10f else 0.075f

        for (iy in 0 until gridN) {
            val ny = ((iy + 0.5f) / gridN.toFloat()) * 2f - 1f
            val ny2 = ny * ny
            val rowOff = (iy and 3) * 4

            for (ix in 0 until gridN) {
                val nx = ((ix + 0.5f) / gridN.toFloat()) * 2f - 1f
                val r2 = nx * nx + ny2
                if (r2 > 0.985f) continue

                val r = sqrt(r2)
                val nz = sqrt((1f - r2).coerceAtLeast(0f))

                // Subtle 3D lunar hemisphere shading + gentle crater texture
                val ndl = (nx * -0.34f + ny * -0.36f + nz * 0.87f).coerceIn(0f, 1f)
                val maria = 0.055f * sin(nx * 5.1f + ny * 2.3f) * cos(ny * 4.6f - nx * 1.8f)
                val moonBase = (0.34f + 0.66f * ndl + maria).coerceIn(0.08f, 1f)
                val limbCorona = smoothStep(0.82f, 0.98f, r)

                val lum: Float = when (state) {
                    MoonState.THINKING -> {
                        val d = hypot(nx - thinkShadowX, ny - thinkShadowY)
                        val shadowMask = smoothStep(0.76f, 1.06f, d)
                        val eclipseCorona = (1f - shadowMask) * limbCorona * 0.42f
                        (moonBase * shadowMask + eclipseCorona).coerceIn(0f, 1f)
                    }

                    MoonState.IDLE -> {
                        val d = hypot(nx - idleShadowX, ny - idleShadowY)
                        val shadowMask = smoothStep(0.70f, 1.04f, d)
                        val rim = (1f - shadowMask) * limbCorona * 0.28f
                        (moonBase * (0.20f + 0.80f * shadowMask) + rim).coerceIn(0f, 1f)
                    }

                    MoonState.SEARCHING -> {
                        val proj = nx * 0.86f + ny * 0.51f
                        val bandDist = (proj - searchBandPos) / 0.34f
                        val bandGlow = exp(-(bandDist * bandDist).toDouble()).toFloat()
                        val backLit = moonBase * 0.24f
                        (backLit + bandGlow * 0.96f).coerceIn(0f, 1f)
                    }

                    MoonState.LISTENING -> {
                        val breathRadius = 0.42f + voiceLevel * 0.56f
                        val core = 1f - smoothStep(breathRadius - 0.22f, breathRadius + 0.22f, r)
                        val ripple = (0.5f + 0.5f * sin(r * 9.5f - t * 6.5f)) * voiceLevel * 0.35f
                        (moonBase * 0.24f + core * (0.52f + 0.36f * voiceLevel) + ripple).coerceIn(0f, 1f)
                    }

                    MoonState.SPEAKING -> {
                        val swell = smoothStep(1.02f, 0.12f, r) * (0.38f + 0.62f * speakPhrase)
                        val wave = (0.5f + 0.5f * sin((nx * 3.5f - t * 7.2f))) * 0.16f * speakPhrase
                        (moonBase * 0.35f + swell * 0.72f + wave).coerceIn(0f, 1f)
                    }

                    MoonState.DONE -> {
                        val gentleShimmer = 0.04f * sin(t * 2.0f + nx * 2f)
                        (0.66f + 0.34f * moonBase + gentleShimmer).coerceIn(0f, 1f)
                    }

                    MoonState.ERROR -> {
                        val pulseR = 0.44f + 0.12f * sin(t * 5.2f)
                        val ringMask = smoothStep(pulseR - 0.16f, pulseR + 0.18f, r)
                        (0.18f + 0.82f * ringMask * moonBase).coerceIn(0f, 1f)
                    }
                }

                // 1-bit Bayer 4×4 ordered dithering with micro anti-flicker edge (0.06)
                val threshold = MOON_BAYER_4X4[rowOff + (ix and 3)] + 0.03125f
                val bitOn = smoothStep(threshold - 0.045f, threshold + 0.045f, lum)

                val pxRaw = ox + (ix + 0.5f) * cell
                val pyRaw = oy + (iy + 0.5f) * cell
                val px = cxCanvas + (pxRaw - cxCanvas) * scalePulse
                val py = cyCanvas + (pyRaw - cyCanvas) * scalePulse

                if (bitOn > 0.02f) {
                    val alpha = (ghostAlpha + (1f - ghostAlpha) * bitOn).coerceIn(0f, 1f)
                    val rDot = dotBaseRadius * (0.86f + 0.16f * bitOn)
                    drawCircle(
                        color = activeColor.copy(alpha = alpha),
                        radius = rDot,
                        center = Offset(px, py)
                    )
                } else {
                    drawCircle(
                        color = activeColor.copy(alpha = ghostAlpha),
                        radius = dotBaseRadius * 0.62f,
                        center = Offset(px, py)
                    )
                }
            }
        }
    }
}
