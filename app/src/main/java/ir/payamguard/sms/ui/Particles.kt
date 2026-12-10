package ir.payamguard.sms.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/* ══ Particles (Native Jetpack Compose port of Bencho's Particles) ══════════
   MIT licensed — bencho.dev/licence

   A shape made of dots. Move over it and the dots are pushed
   away from the pointer and spring home behind it; press and a
   shockwave throws them out, and they gather again into the
   NEXT shape — circle, square, flower, round again.

   ── ONE SET OF DOTS, MANY SHAPES ────────────────────────
   The dots never change, only where home is. Every shape is
   sampled to the same number of points, and a change of shape
   pairs each dot with a new home by angle round the middle, so
   the swarm sweeps round into the new outline rather than
   crossing itself.

   ── STRETCHED BY SPEED ──────────────────────────────────
   A dot at rest is round; a moving one is drawn a little long
   along the way it is going, which is what makes a burst read
   as a splash rather than a scatter of points. */

private const val PTC_W = 480f
private const val PTC_H = 400f
private const val PTC_CX = PTC_W / 2f
private const val PTC_CY = PTC_H / 2f
private const val PTC_N = 520

private enum class ParticleShape { CIRCLE, SQUARE, FLOWER }

private class ParticleDot(
    var hx: Float,
    var hy: Float,
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f
)

private fun isInsideShape(shape: ParticleShape, x: Float, y: Float): Boolean {
    return when (shape) {
        ParticleShape.CIRCLE -> {
            val dx = x - PTC_CX
            val dy = y - PTC_CY
            dx * dx + dy * dy <= 150f * 150f
        }
        ParticleShape.SQUARE -> {
            // Rounded square: 280x280, corner radius 36
            val half = 140f
            val r = 36f
            val dx = abs(x - PTC_CX) - (half - r)
            val dy = abs(y - PTC_CY) - (half - r)
            if (dx <= 0f && dy <= 0f) true
            else if (dx > r || dy > r) false
            else {
                val ox = dx.coerceAtLeast(0f)
                val oy = dy.coerceAtLeast(0f)
                ox * ox + oy * oy <= r * r
            }
        }
        ParticleShape.FLOWER -> {
            // Five round petals round a smaller middle
            val cy = PTC_CY + 8f
            val dcx = x - PTC_CX
            val dcy = y - cy
            if (dcx * dcx + dcy * dcy <= 58f * 58f) return true
            for (i in 0 until 5) {
                val a = -PI / 2.0 + (i * PI * 2.0) / 5.0
                val px = PTC_CX + cos(a).toFloat() * 104f
                val py = cy + sin(a).toFloat() * 104f
                val dx = x - px
                val dy = y - py
                if (dx * dx + dy * dy <= 60f * 60f) return true
            }
            false
        }
    }
}

/* N points spread evenly over the inside of a shape using a hex grid */
private fun sampleShapeHomes(shape: ParticleShape): List<Pair<Float, Float>> {
    var area = 0f
    var y = 1f
    while (y < PTC_H) {
        var x = 1f
        while (x < PTC_W) {
            if (isInsideShape(shape, x, y)) area += 16f
            x += 4f
        }
        y += 4f
    }
    val sp = sqrt((area / PTC_N) * (2f / sqrt(3f)))
    val rowH = (sp * sqrt(3f)) / 2f
    val pts = ArrayList<Pair<Float, Float>>(PTC_N + 40)
    var row = 0
    var py = rowH / 2f
    while (py < PTC_H) {
        var px = sp / 2f + (row % 2) * (sp / 2f)
        while (px < PTC_W) {
            if (isInsideShape(shape, px, py)) pts.add(px to py)
            px += sp
        }
        py += rowH
        row++
    }
    if (pts.isEmpty()) return List(PTC_N) { PTC_CX to PTC_CY }
    return List(PTC_N) { i ->
        pts[(i * pts.size) / PTC_N]
    }
}

@Composable
fun ParticlesHero(
    modifier: Modifier = Modifier,
    size: Dp = 270.dp,
    reach: Float = 80f,
    force: Float = 60f,
    coarseGrain: Boolean = false
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    // Mapped to Amessages theme ink token (--fill-on / --ink)
    val dotColor = if (isDark) Color(0xFFF4F4F6) else Color(0xFF111827)

    val precomputed = remember {
        mapOf(
            ParticleShape.CIRCLE to sampleShapeHomes(ParticleShape.CIRCLE),
            ParticleShape.SQUARE to sampleShapeHomes(ParticleShape.SQUARE),
            ParticleShape.FLOWER to sampleShapeHomes(ParticleShape.FLOWER)
        )
    }

    var shapeIndex by remember { mutableIntStateOf(0) }
    val dots = remember {
        val initial = precomputed[ParticleShape.CIRCLE]!!
        initial.map { (hx, hy) -> ParticleDot(hx, hy, hx, hy) }
    }

    val pointerPos = remember { arrayOfNulls<Offset>(1) }
    var frameTick by remember { mutableLongStateOf(0L) }

    fun assignShape(nextShape: ParticleShape) {
        val nextHomes = precomputed[nextShape]!!
        // Pair by angle round the middle so the swarm sweeps cleanly without crossing itself
        val dotOrder = dots.indices.sortedBy { i ->
            atan2((dots[i].y - PTC_CY).toDouble(), (dots[i].x - PTC_CX).toDouble())
        }
        val homeOrder = nextHomes.indices.sortedBy { i ->
            atan2((nextHomes[i].second - PTC_CY).toDouble(), (nextHomes[i].first - PTC_CX).toDouble())
        }
        for (k in dotOrder.indices) {
            val d = dots[dotOrder[k]]
            val h = nextHomes[homeOrder[k]]
            d.hx = h.first
            d.hy = h.second
        }
    }

    // Physics loop using frame-rate-independent damping (0.84^dt)
    LaunchedEffect(reach, force) {
        var prevNanos = 0L
        val rPush = reach.coerceIn(30f, 160f)
        val sPush = (force.coerceIn(0f, 100f) / 100f) * 11f
        while (true) {
            withFrameNanos { frameNanos ->
                val dt = if (prevNanos == 0L) 1f else {
                    (((frameNanos - prevNanos) / 1_000_000f) / 16.67f).coerceIn(0.1f, 2.5f)
                }
                prevNanos = frameNanos
                val hand = pointerPos[0]
                val damp = 0.84.pow(dt.toDouble()).toFloat()
                var moved = false

                for (d in dots) {
                    if (hand != null) {
                        val dx = d.x - hand.x
                        val dy = d.y - hand.y
                        val dd = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                        if (dd < rPush && dd > 0.01f) {
                            val f = (1f - dd / rPush).let { it * it } * sPush
                            d.vx += (dx / dd) * f * dt
                            d.vy += (dy / dd) * f * dt
                        }
                    }
                    d.vx = (d.vx + (d.hx - d.x) * 0.05f * dt) * damp
                    d.vy = (d.vy + (d.hy - d.y) * 0.05f * dt) * damp
                    d.x += d.vx * dt
                    d.y += d.vy * dt

                    if (abs(d.hx - d.x) < 0.05f && abs(d.hy - d.y) < 0.05f && abs(d.vx) < 0.02f && abs(d.vy) < 0.02f) {
                        d.x = d.hx
                        d.y = d.hy
                        d.vx = 0f
                        d.vy = 0f
                    } else {
                        moved = true
                    }
                }
                if (moved || hand != null) {
                    frameTick = frameNanos
                }
            }
        }
    }

    Box(
        modifier = modifier
            .size(width = size, height = size * (PTC_H / PTC_W))
            .pointerInput(force) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val sx = PTC_W / this.size.width.toFloat().coerceAtLeast(1f)
                    val sy = PTC_H / this.size.height.toFloat().coerceAtLeast(1f)
                    val px = down.position.x * sx
                    val py = down.position.y * sy

                    // Radial shockwave burst + morph into the next shape
                    val shockStrength = 0.4f + (force.coerceIn(0f, 100f) / 100f) * 1.2f
                    for (d in dots) {
                        val dx = d.x - px
                        val dy = d.y - py
                        val dd = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                        if (dd <= 200f && dd > 0.01f) {
                            val f = (1f - dd / 200f) * 30f * shockStrength
                            d.vx += (dx / dd) * f
                            d.vy += (dy / dd) * f
                        }
                    }
                    val allShapes = ParticleShape.entries
                    shapeIndex = (shapeIndex + 1) % allShapes.size
                    assignShape(allShapes[shapeIndex])
                    pointerPos[0] = Offset(px, py)
                    frameTick += 1L

                    // Follow finger drag to part dots smoothly
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        pointerPos[0] = Offset(change.position.x * sx, change.position.y * sy)
                    }
                    pointerPos[0] = null
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val dotRadiusUnit = if (coarseGrain) 2.7f else 2.15f
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read frameTick so Canvas redraws on active physics frames
            @Suppress("UNUSED_VARIABLE")
            val tick = frameTick
            val scaleX = this.size.width / PTC_W
            val scaleY = this.size.height / PTC_H
            val scale = min(scaleX, scaleY)

            for (d in dots) {
                val cx = d.x * scaleX
                val cy = d.y * scaleY
                val sp = hypot(d.vx.toDouble(), d.vy.toDouble()).toFloat()
                val rPx = dotRadiusUnit * scale
                if (sp < 0.3f) {
                    drawCircle(
                        color = dotColor,
                        radius = rPx,
                        center = Offset(cx, cy)
                    )
                } else {
                    // Long along its path, a little thin across it
                    val stretch = min(2.6f, 1f + sp * 0.12f)
                    val rotDeg = Math.toDegrees(atan2(d.vy.toDouble(), d.vx.toDouble())).toFloat()
                    val rx = rPx * stretch
                    val ry = rPx / sqrt(stretch)
                    rotate(degrees = rotDeg, pivot = Offset(cx, cy)) {
                        drawOval(
                            color = dotColor,
                            topLeft = Offset(cx - rx, cy - ry),
                            size = Size(rx * 2f, ry * 2f)
                        )
                    }
                }
            }
        }
    }
}
