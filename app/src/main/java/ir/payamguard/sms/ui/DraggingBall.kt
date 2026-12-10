package ir.payamguard.sms.ui

import android.content.Context
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/* ══ Dragging ball (Native Jetpack Compose port of Bencho's DraggingBall) ═══
   MIT licensed — bencho.dev/licence

   One circle, and the only thing it does is follow your finger.
   ── how the grab reads ────────────────────────────────────
   A ball you can drag and a ball you have to GRAB are the same
   interaction with one thing added: the object has to answer
   the hand before it moves.
     long-press  unlocks drag mode with haptic feedback and
                 PINCHES the ball, narrower and taller, the way
                 a soft thing does between two fingers
     let go      rounds back out on a spring and locks in place

   Area is roughly kept — 0.16 out of the width against 0.08
   into the height — so it reads as squeezed rather than as
   resized.

   ── NO TRAIL. STRETCH INSTEAD. ────────────────────────────
   `stretch` deforms the ONE body along its own direction of
   travel — it lengthens into the move and rounds back out
   when it stops. A little wobble on top so the recovery is
   not a dead ease, and springiness decides how quickly the
   circle comes back.

   ── THE BALL IS A RAISED SURFACE, NOT INK ─────────────────
   Raised dark charcoal under a dark theme, crisp white under
   a light theme, while the icon rides crisp on top untouched
   by the liquid deformation.
   No throw on release — this is a thing you place, not a
   thing you flick. */

@Composable
fun DraggingBallFab(
    defaultOnRight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /* how much the body deforms with its own speed, 0..100 */
    stretch: Int = 36,
    /* how quickly it recovers its shape, 0..100 */
    give: Int = 50,
    /* the ball size, dp */
    size: Dp = 56.dp,
    /* how hard it is squeezed while held, 0..100 */
    grip: Int = 50,
    /* long-press hold duration required to unlock dragging */
    longPressDelayMs: Long = 360L,
    bottomClearance: Dp = 104.dp,
    topClearance: Dp = 96.dp,
    sideMargin: Dp = 18.dp,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val viewConfig = LocalViewConfiguration.current
    val haptic = LocalHapticFeedback.current
    val currentOnClick by rememberUpdatedState(onClick)
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accentColor = MaterialTheme.colorScheme.primary

    val g = (grip / 100f).coerceIn(0f, 1f)
    val stretchStrength = (stretch / 100f).coerceIn(0f, 1f)
    val giveRatio = (give / 100f).coerceIn(0.1f, 1f)

    val prefs = remember { context.getSharedPreferences("payamguard_fab_pos", Context.MODE_PRIVATE) }
    var hasCustomPos by remember { mutableStateOf(prefs.getBoolean("has_custom_pos", false)) }
    var savedFracX by remember { mutableFloatStateOf(prefs.getFloat("frac_x", -1f)) }
    var savedFracY by remember { mutableFloatStateOf(prefs.getFloat("frac_y", -1f)) }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = AbsoluteAlignment.TopLeft
    ) {
        val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val maxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val ballPx = with(density) { size.toPx() }
        val marginPx = with(density) { sideMargin.toPx() }
        val topPx = with(density) { topClearance.toPx() }
        val bottomPx = with(density) { bottomClearance.toPx() }

        val minX = marginPx.coerceAtMost((maxW - ballPx).coerceAtLeast(0f))
        val maxX = (maxW - ballPx - marginPx).coerceAtLeast(minX)
        val minY = topPx.coerceAtMost((maxH - ballPx).coerceAtLeast(0f))
        val maxY = (maxH - ballPx - bottomPx).coerceAtLeast(minY)

        val defaultX = if (defaultOnRight) maxX else minX
        val defaultY = maxY

        var posX by remember { mutableFloatStateOf(defaultX) }
        var posY by remember { mutableFloatStateOf(defaultY) }

        // Keep position synced with screen bounds and language default when not manually moved
        LaunchedEffect(defaultOnRight, maxW, maxH, hasCustomPos) {
            if (hasCustomPos && savedFracX >= 0f && savedFracY >= 0f) {
                posX = (savedFracX * maxW).coerceIn(minX, maxX)
                posY = (savedFracY * maxH).coerceIn(minY, maxY)
            } else {
                posX = defaultX
                posY = defaultY
            }
        }

        var isGrabbed by remember { mutableStateOf(false) }
        var targetVelX by remember { mutableFloatStateOf(0f) }
        var targetVelY by remember { mutableFloatStateOf(0f) }

        // Pinch-on-grab spring: activates only after long-press unlocks drag mode
        val pinchScaleX by animateFloatAsState(
            targetValue = if (isGrabbed) 1f - 0.16f * g else 1f,
            animationSpec = spring(
                dampingRatio = 0.52f,
                stiffness = 500f
            ),
            label = "ball_pinch_x"
        )
        val pinchScaleY by animateFloatAsState(
            targetValue = if (isGrabbed) 1f + 0.08f * g else 1f,
            animationSpec = spring(
                dampingRatio = 0.52f,
                stiffness = 500f
            ),
            label = "ball_pinch_y"
        )
        val activeRingAlpha by animateFloatAsState(
            targetValue = if (isGrabbed) 0.72f else 0f,
            animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
            label = "ball_ring_alpha"
        )

        // Elastic velocity stretch & wobble recovery
        val recoveryStiffness = 140f + 260f * giveRatio
        val smoothVelX by animateFloatAsState(
            targetValue = targetVelX,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = recoveryStiffness
            ),
            label = "ball_vel_x"
        )
        val smoothVelY by animateFloatAsState(
            targetValue = targetVelY,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = recoveryStiffness
            ),
            label = "ball_vel_y"
        )

        // Raised liquid slab surface colors (--fill-slab doctrine)
        val slabFill = if (isDark) Color(0xFF232328) else Color(0xFFFFFFFF)
        val slabHighlight = if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.90f)
        val slabBorder = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.09f)
        val slabShadow = if (isDark) Color.Black.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.14f)

        val canvasPad = 18.dp
        val touchSlop = viewConfig.touchSlop

        Box(
            modifier = Modifier
                .absoluteOffset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
                .size(size)
                .pointerInput(minX, maxX, minY, maxY, maxW, maxH, longPressDelayMs) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var releasedEarly = false
                        var movedBeforeUnlock = false

                        // Wait for long-press before unlocking DraggingBall mode
                        val earlyOutcome = withTimeoutOrNull(longPressDelayMs) {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) {
                                    releasedEarly = true
                                    break
                                }
                                if ((change.position - down.position).getDistance() > touchSlop) {
                                    movedBeforeUnlock = true
                                    break
                                }
                            }
                            true
                        }

                        if (earlyOutcome == null) {
                            // Long-press reached -> unlock drag mode with haptic + pinch feedback
                            isGrabbed = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            try {
                                drag(down.id) { change ->
                                    val delta = change.positionChange()
                                    change.consume()
                                    posX = (posX + delta.x).coerceIn(minX, maxX)
                                    posY = (posY + delta.y).coerceIn(minY, maxY)
                                    targetVelX = (targetVelX * 0.40f + delta.x * 0.60f).coerceIn(-36f, 36f)
                                    targetVelY = (targetVelY * 0.40f + delta.y * 0.60f).coerceIn(-36f, 36f)
                                }
                            } finally {
                                isGrabbed = false
                                targetVelX = 0f
                                targetVelY = 0f
                                hasCustomPos = true
                                savedFracX = (posX / maxW).coerceIn(0f, 1f)
                                savedFracY = (posY / maxH).coerceIn(0f, 1f)
                                prefs.edit()
                                    .putBoolean("has_custom_pos", true)
                                    .putFloat("frac_x", savedFracX)
                                    .putFloat("frac_y", savedFracY)
                                    .apply()
                            }
                        } else if (releasedEarly && !movedBeforeUnlock) {
                            // Short tap -> open New Message directly without moving
                            currentOnClick()
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // Liquid deformable silhouette underneath; crisp icon rides on top untouched
            Canvas(modifier = Modifier.size(size + canvasPad * 2)) {
                val speed = hypot(smoothVelX.toDouble(), smoothVelY.toDouble()).toFloat()
                val speedNorm = (speed / 26f).coerceIn(0f, 1f)
                val motionStretch = speedNorm * 0.34f * stretchStrength
                val angleDeg = if (speed > 0.35f) {
                    Math.toDegrees(atan2(smoothVelY.toDouble(), smoothVelX.toDouble())).toFloat()
                } else 0f

                val cx = this.size.width / 2f
                val cy = this.size.height / 2f
                val baseDia = ballPx

                withTransform({
                    // 1. Pinch-on-grab transform
                    scale(scaleX = pinchScaleX, scaleY = pinchScaleY, pivot = Offset(cx, cy))
                    // 2. Directional velocity stretch along motion vector
                    if (motionStretch > 0.002f) {
                        rotate(degrees = angleDeg, pivot = Offset(cx, cy))
                        scale(
                            scaleX = 1f + motionStretch,
                            scaleY = 1f - motionStretch * 0.42f,
                            pivot = Offset(cx, cy)
                        )
                    }
                }) {
                    val left = cx - baseDia / 2f
                    val top = cy - baseDia / 2f
                    val ovalSize = Size(baseDia, baseDia)

                    // Subtle depth shadow
                    drawOval(
                        color = slabShadow,
                        topLeft = Offset(left, top + 4.dp.toPx()),
                        size = ovalSize
                    )

                    // Main raised liquid slab body
                    drawOval(
                        color = slabFill,
                        topLeft = Offset(left, top),
                        size = ovalSize
                    )

                    // Subtle top-left liquid specular sheen
                    drawOval(
                        brush = Brush.verticalGradient(
                            colors = listOf(slabHighlight, Color.Transparent),
                            startY = top,
                            endY = top + baseDia * 0.55f
                        ),
                        topLeft = Offset(left + 1.dp.toPx(), top + 1.dp.toPx()),
                        size = Size(baseDia - 2.dp.toPx(), baseDia - 2.dp.toPx())
                    )

                    // Crisp hairline glass rim (glows softly with primary accent when drag is unlocked)
                    drawOval(
                        color = if (activeRingAlpha > 0.02f) {
                            accentColor.copy(alpha = activeRingAlpha)
                        } else {
                            slabBorder
                        },
                        topLeft = Offset(left, top),
                        size = ovalSize,
                        style = Stroke(width = if (activeRingAlpha > 0.02f) 1.8.dp.toPx() else 1.dp.toPx())
                    )
                }
            }

            // Crisp icon riding on top of the liquid body
            content()
        }
    }
}
