package ir.payamguard.sms.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToInt

/* ══ Slide to confirm (Native Jetpack Compose port of Bencho's SlideConfirm) ═
   MIT licensed — bencho.dev/licence

   A handle you push across a track. It follows the finger
   exactly, and past the mark it takes over and finishes the
   journey itself.

   THE HANDLE BECOMES THE ANSWER. On commit it does not hand
   over to a tick somewhere else — it unfurls leftward and
   fills the track it was crossing, and the arrow it was
   carrying becomes a check. One object changing shape, which
   is the case a morph is actually for, and the reason this
   needs no second element to say "done".

   The right edge does not move while that happens: the width
   grows by exactly what the offset loses (`GRIP + (anchor - x)`).
   So the handle arrives, plants itself, and opens out behind it.

   ── the track is the SLAB, the handle is the INK ───────────
   White track with a near-black handle in light mode, raised
   charcoal track with a light handle in dark mode. On commit
   the handle fills the track, so the confirmed state is a
   solid ink pill in both. */

@Composable
fun BenchoSlideToConfirm(
    label: String,
    confirmedLabel: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 292.dp,
    height: Dp = 56.dp,
    speed: Float = 50f
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val currentOnConfirm by rememberUpdatedState(onConfirm)

    // Theme-mapped Bencho tokens (--fill-slab, --fill-on, --pane-edge)
    val slabColor = if (isDark) Color(0xFF1E1E22) else Color(0xFFF3F4F6)
    val inkColor = if (isDark) Color(0xFFF4F4F6) else Color(0xFF17181A)
    val edgeColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
    val labelMuted = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)

    val padDp = 4.dp
    val gripDp = height - padDp * 2
    val trackCorner = height / 2
    val gripCorner = (trackCorner - padDp).coerceAtLeast(0.dp)

    val spanPx = with(density) { width.toPx() }
    val padPx = with(density) { padDp.toPx() }
    val gripPx = with(density) { gripDp.toPx() }
    val travelPx = (spanPx - padPx * 2f - gripPx).coerceAtLeast(1f)

    // Synchronous dragOffset avoids coroutine snapTo races during fast finger movement
    var isDragging by remember { mutableStateOf(false) }
    var dragOffset by remember { mutableFloatStateOf(0f) }

    val x = remember { Animatable(0f) }
    val anchor = remember { Animatable(0f) }
    val pulse = remember { Animatable(1f) }
    var done by remember { mutableStateOf(false) }

    val stiff = 260f + (speed.coerceIn(0f, 100f) / 100f) * 640f
    val commitSpring = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = stiff)
    val returnSpring = spring<Float>(dampingRatio = 0.62f, stiffness = stiff)

    val doneAlpha by animateFloatAsState(
        targetValue = if (done) 1f else 0f,
        animationSpec = tween(180),
        label = "sld_done_alpha"
    )
    val doneScale by animateFloatAsState(
        targetValue = if (done) 1f else 0.72f,
        animationSpec = tween(180),
        label = "sld_done_scale"
    )

    fun triggerCommit(fromX: Float) {
        if (done) return
        done = true
        isDragging = false
        val clamped = fromX.coerceIn(0f, travelPx)
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        currentOnConfirm()
        scope.launch {
            x.snapTo(clamped)
            anchor.snapTo(travelPx)
            launch { x.animateTo(0f, commitSpring) }
            launch {
                delay(90)
                pulse.animateTo(0.974f, tween(180))
                pulse.animateTo(1f, tween(220))
            }
            // Reset cleanly after 1500ms in case user dismisses the system default-SMS dialog
            delay(1500)
            done = false
            dragOffset = 0f
            anchor.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 380f))
        }
    }

    // Always run slide geometry in physical LTR so pushing left-to-right works consistently in Persian & English
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        val rawX = if (isDragging) dragOffset else x.value
        val seen = rawX.coerceIn(0f, travelPx)
        val over = (-rawX).coerceAtLeast(0f)
        // Wall-hit squash (max 8%, area preserved)
        val squash = 1f - min(0.08f, over / 110f)
        val widePx = gripPx + (anchor.value - seen).coerceIn(0f, travelPx)
        val washPx = seen + gripPx
        val sayAlpha = (1f - seen / (travelPx * 0.55f)).coerceIn(0f, 1f)
        val arrowAlpha = if (done) 0f else (1f - (seen - travelPx * 0.55f) / (travelPx * 0.40f)).coerceIn(0f, 1f)

        Box(
            modifier = modifier
                .width(width)
                .height(height)
                .graphicsLayer {
                    scaleX = pulse.value
                    scaleY = pulse.value
                }
                .clip(RoundedCornerShape(trackCorner))
                .background(slabColor)
                .border(0.9.dp, edgeColor, RoundedCornerShape(trackCorner))
                .pointerInput(travelPx, done) {
                    if (done) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        scope.launch { x.stop() }
                        var curX = x.value.coerceIn(0f, travelPx)
                        var lastX = down.position.x
                        dragOffset = curX
                        isDragging = true
                        var committedInDrag = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val dx = change.position.x - lastX
                            lastX = change.position.x
                            change.consume()
                            curX = (curX + dx).coerceIn(0f, travelPx)
                            dragOffset = curX
                            if (curX >= travelPx * 0.94f) {
                                committedInDrag = true
                                triggerCommit(travelPx)
                                break
                            }
                        }

                        if (!committedInDrag) {
                            isDragging = false
                            if (curX >= travelPx * 0.78f) {
                                triggerCommit(curX)
                            } else {
                                scope.launch {
                                    x.snapTo(curX)
                                    x.animateTo(0f, returnSpring)
                                }
                            }
                        }
                    }
                }
        ) {
            // Centered label inside the pill (wiped over by the advancing ink wash)
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = labelMuted,
                    modifier = Modifier.alpha(if (done) 0f else sayAlpha)
                )
            }

            // Ground already covered — same ink as handle, sitting over the label so it wipes it cleanly
            Box(
                modifier = Modifier
                    .align(AbsoluteAlignment.CenterLeft)
                    .padding(start = padDp, top = padDp, bottom = padDp)
                    .width(with(density) { washPx.toDp() })
                    .height(gripDp)
                    .clip(RoundedCornerShape(gripCorner))
                    .background(inkColor)
            )

            // Morphing ink handle: follows x, squashes gently on left-wall return, unfurls to full track on commit
            Box(
                modifier = Modifier
                    .align(AbsoluteAlignment.CenterLeft)
                    .padding(start = padDp, top = padDp, bottom = padDp)
                    .absoluteOffset { IntOffset(seen.roundToInt(), 0) }
                    .width(with(density) { widePx.toDp() })
                    .height(gripDp)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        scaleX = squash
                        scaleY = 1f / squash
                    }
                    .clip(RoundedCornerShape(gripCorner))
                    .background(inkColor),
                contentAlignment = Alignment.Center
            ) {
                // Arrow (fades out as handle approaches commit)
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = slabColor,
                    modifier = Modifier
                        .size(20.dp)
                        .alpha(arrowAlpha)
                )

                // Confirmed check + label (appears as handle unfurls to fill the track)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .alpha(doneAlpha)
                        .scale(doneScale)
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = slabColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = confirmedLabel,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = slabColor
                    )
                }
            }
        }
    }
}
