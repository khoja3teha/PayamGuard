package ir.payamguard.sms.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/* ══ Eye tracker (Native Jetpack Compose port of Bencho's EyeTracker) ═══════
   MIT licensed — bencho.dev/licence

   A ball with two eyes that glances around and blinks on its own.

   ── THE EYES ARE ON THE BALL, NOT IN FRONT OF IT ───────────
   The easy version slides two shapes across a disc, and it reads
   as stickers on a circle. Here each eye is a point on the
   sphere's surface: looking left turns the ball, so an eye
   travels along the curve, and the one heading for the rim
   moves less and narrows as it turns away from you while the
   other swings wide. That foreshortening is the whole trick —
   it is what makes a flat circle read as something round.

   ── the size is written as a size, never as a scale ────────
   A scale stretches the corner with the shape: an eye narrowed
   for depth or squashed by a blink had elliptical corners.
   Writing the width and height directly keeps every corner the
   same radius, clamped so it never exceeds half a side.

   ── idle mark ──────────────────────────────────────────────
   Straight ahead, glancing somewhere every few seconds for
   900ms before springing back to centre, and blinking for
   160ms now and then. Automatically stops when off-screen
   because Compose's `withFrameNanos` suspends on detach. */

@Composable
fun EyeTrackerIcon(
    size: Dp = 38.dp,
    eyeScale: Float = 1.42f,
    bounce: Float = 30f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    // Mapped to Amessages theme tokens (--fill-slab / --fill-on)
    val bodyFill = if (isDark) Color(0xFF1A1A1E) else Color(0xFFF3F4F6)
    val eyeFill = if (isDark) Color(0xFFFBFBFA) else Color(0xFF0B0B0D)
    val borderCol = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)

    // Spring-driven face coordinates on the sphere (-1..1) and blink lid factor (0.1..1.0)
    var faceX by remember { mutableFloatStateOf(0f) }
    var faceY by remember { mutableFloatStateOf(0f) }
    var lidFactor by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(bounce) {
        var x = 0f
        var y = 0f
        var vx = 0f
        var vy = 0f
        var tx = 0f
        var ty = 0f

        var prevNanos = 0L
        var blinkStartMs = -1000L
        var nextBlinkMs = 1800L
        var nextGlanceMs = 2600L
        var glanceEndMs = -1L

        val startNanos = withFrameNanos { it }
        val k = 0.06f
        val d = 0.34f - (bounce.coerceIn(0f, 100f) / 100f) * 0.22f

        while (true) {
            withFrameNanos { frameNanos ->
                val nowMs = (frameNanos - startNanos) / 1_000_000L
                val dt = if (prevNanos == 0L) 1f else {
                    (((frameNanos - prevNanos) / 1_000_000f) / 16.67f).coerceIn(0.1f, 2.5f)
                }
                prevNanos = frameNanos

                // Random glance scheduler (holds 900ms, then returns to centre)
                if (glanceEndMs > 0L && nowMs >= glanceEndMs) {
                    tx = 0f
                    ty = 0f
                    glanceEndMs = -1L
                    nextGlanceMs = nowMs + 3400L + Random.nextLong(0L, 1800L)
                } else if (glanceEndMs < 0L && nowMs >= nextGlanceMs) {
                    val angle = Random.nextDouble(0.0, PI * 2.0)
                    val far = (0.48 + Random.nextDouble(0.0, 0.26)).toFloat()
                    tx = cos(angle).toFloat() * far
                    ty = sin(angle).toFloat() * far
                    glanceEndMs = nowMs + 900L
                }

                // 160ms natural blink squash
                if (nowMs >= nextBlinkMs) {
                    blinkStartMs = nowMs
                    nextBlinkMs = nowMs + 2200L + Random.nextLong(0L, 2600L)
                }
                val sinceBlink = nowMs - blinkStartMs
                val lid = if (sinceBlink in 0L..160L) {
                    1f - 0.9f * sin((sinceBlink / 160f) * PI).toFloat()
                } else {
                    1f
                }

                // Frame-rate-independent spring step
                vx += ((tx - x) * k - vx * d) * dt
                vy += ((ty - y) * k - vy * d) * dt
                x += vx * dt
                y += vy * dt

                faceX = x
                faceY = y
                lidFactor = lid
            }
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(0.9.dp, borderCol, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val scale = this.size.minDimension / 100f
            val rUnit = 50f

            // Circular ball body
            drawCircle(
                color = bodyFill,
                radius = this.size.minDimension / 2f,
                center = Offset(this.size.width / 2f, this.size.height / 2f)
            )

            // Spherical projection constants (Slant style: w=9, h=15, r=4.5)
            val eyeW = 9f * eyeScale
            val eyeH = 15f * eyeScale
            val eyeR = 4.5f * eyeScale
            val gap = 0.19f * max(1f, eyeScale * 0.8f)
            val tiltDeg = 64f * faceX * faceY

            val yaw = asin(faceX.coerceIn(-0.92f, 0.92f))
            val pitch = -asin(faceY.coerceIn(-0.92f, 0.92f))
            val cy = cos(yaw)
            val sy = sin(yaw)
            val cp = cos(pitch)
            val sp = sin(pitch)

            val eyeOffsets = floatArrayOf(-gap, gap)
            for (x0 in eyeOffsets) {
                val z0 = sqrt((1f - x0 * x0).coerceAtLeast(0f))
                val x1 = x0 * cy + z0 * sy
                val z1 = -x0 * sy + z0 * cy
                val y2 = -z1 * sp
                val z2 = z1 * cp

                if (z2 < 0.05f) continue

                val near = z2.coerceIn(0f, 1f)
                val kDepth = 0.45f + 0.55f * near
                val sx = kDepth * (0.7f + 0.3f * near)

                val w = eyeW * sx
                val h = max(0.8f, eyeH * kDepth * lidFactor)
                val rx = min(eyeR, min(w / 2f, h / 2f))

                val cxPx = (50f + x1 * rUnit) * scale
                val cyPx = (50f + y2 * rUnit) * scale
                val wPx = w * scale
                val hPx = h * scale
                val rxPx = rx * scale

                rotate(degrees = tiltDeg, pivot = Offset(cxPx, cyPx)) {
                    drawRoundRect(
                        color = eyeFill,
                        topLeft = Offset(cxPx - wPx / 2f, cyPx - hPx / 2f),
                        size = Size(wPx, hPx),
                        cornerRadius = CornerRadius(rxPx, rxPx)
                    )
                }
            }
        }
    }
}
