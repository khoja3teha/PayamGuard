package ir.payamguard.sms.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sign

enum class SwipeActionTone { NEUTRAL, ACCENT, SPAM, DANGER }

data class SwipeRowAction(
    val label: String,
    val icon: ImageVector,
    val tone: SwipeActionTone = SwipeActionTone.NEUTRAL,
    val keepRow: Boolean = false,
    val onSelect: () -> Unit
)

/**
 * Native Jetpack Compose port of the multi-action Mail Inbox SwipeActionsRow.
 * - Leading actions reveal under the physical Left edge (swipe right).
 * - Trailing actions reveal under the physical Right edge (swipe left).
 * - Resting open width is 76dp per action; only one row in the list stays open at a time.
 * - Pulling past the full-swipe threshold arms the outermost action with haptic feedback
 *   and stretches it smoothly across the revealed space to commit on release.
 */
@Composable
fun MailSwipeActionsRow(
    rowKey: String,
    openRowKey: String?,
    onOpenRowChange: (String?) -> Unit,
    leading: List<SwipeRowAction>,
    trailing: List<SwipeRowAction>,
    enabled: Boolean = true,
    fullSwipe: Boolean = true,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    val actionWidthPx = with(density) { 76.dp.toPx() }
    val extraCommitPadPx = with(density) { 48.dp.toPx() }
    val disarmHysteresisPx = with(density) { 20.dp.toPx() }

    val latestLeading by rememberUpdatedState(leading)
    val latestTrailing by rememberUpdatedState(trailing)
    val latestOnOpenRowChange by rememberUpdatedState(onOpenRowChange)

    var rowWidthPx by remember { mutableFloatStateOf(0f) }
    val offsetX = remember(rowKey) { Animatable(0f) }
    val coverProgress = remember(rowKey) { Animatable(0f) }
    var armedSide by remember(rowKey) { mutableStateOf<Int>(0) } // 1 = leading, -1 = trailing, 0 = none

    // Close this row smoothly whenever another row opens or openRowKey is cleared
    LaunchedEffect(openRowKey) {
        if (openRowKey != rowKey && abs(offsetX.value) > 0.5f) {
            armedSide = 0
            launch { coverProgress.animateTo(0f, spring(stiffness = 500f, dampingRatio = 0.85f)) }
            offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.88f))
        }
    }

    fun rubberBand(overshoot: Float, dimension: Float): Float {
        val d = dimension.coerceAtLeast(320f)
        return (1f - 1f / (overshoot * 0.55f / d + 1f)) * d
    }

    fun openWidthFor(dir: Int): Float {
        val count = if (dir > 0) latestLeading.size else latestTrailing.size
        return count * actionWidthPx
    }

    fun thresholdFor(dir: Int): Float {
        val dim = if (rowWidthPx > 0f) rowWidthPx else 360f
        return max(openWidthFor(dir) + extraCommitPadPx, dim * 0.56f)
    }

    fun constrain(raw: Float): Float {
        if (raw == 0f) return 0f
        val dir = if (raw > 0f) 1 else -1
        val actions = if (dir > 0) latestLeading else latestTrailing
        if (actions.isEmpty()) return 0f
        val dim = if (rowWidthPx > 0f) rowWidthPx else 360f
        val limit = if (fullSwipe) dim else openWidthFor(dir)
        val dist = abs(raw)
        return dir * if (dist <= limit) dist else limit + rubberBand(dist - limit, dim)
    }

    fun toneColor(tone: SwipeActionTone): Color = when (tone) {
        SwipeActionTone.ACCENT -> Color(0xFF0A84FF)
        SwipeActionTone.SPAM -> Color(0xFFD97706)
        SwipeActionTone.DANGER -> Color(0xFFEF4444)
        SwipeActionTone.NEUTRAL -> if (isDark) Color(0xFF3A3A40) else Color(0xFF64748B)
    }

    fun commitAction(dir: Int, index: Int) {
        val actions = if (dir > 0) latestLeading else latestTrailing
        val action = actions.getOrNull(index) ?: return
        scope.launch {
            armedSide = dir
            launch { coverProgress.animateTo(1f, spring(stiffness = 480f, dampingRatio = 0.82f)) }
            if (action.keepRow) {
                action.onSelect()
                latestOnOpenRowChange(null)
                armedSide = 0
                launch { coverProgress.animateTo(0f, spring(stiffness = 480f, dampingRatio = 0.85f)) }
                offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.88f))
            } else {
                val target = dir * ((if (rowWidthPx > 0f) rowWidthPx else 420f) + 12f)
                offsetX.animateTo(target, spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.9f))
                latestOnOpenRowChange(null)
                action.onSelect()
                // Reset back to 0 cleanly if the list retains the row (e.g., undo or toggle)
                armedSide = 0
                coverProgress.snapTo(0f)
                offsetX.snapTo(0f)
            }
        }
    }

    fun settleTo(target: Float) {
        scope.launch {
            armedSide = 0
            launch { coverProgress.animateTo(0f, spring(stiffness = 480f, dampingRatio = 0.85f)) }
            offsetX.animateTo(
                target,
                spring(
                    stiffness = if (target == 0f) Spring.StiffnessMediumLow else Spring.StiffnessMedium,
                    dampingRatio = 0.86f
                )
            )
            if (target == 0f) {
                if (openRowKey == rowKey) latestOnOpenRowChange(null)
            } else {
                latestOnOpenRowChange(rowKey)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clipToBounds()
            .onSizeChanged { rowWidthPx = it.width.toFloat() }
    ) {
        val currentX = offsetX.value
        val cover = coverProgress.value

        // Leading actions (physical Left edge, revealed when swiping right: currentX > 0)
        if (currentX > 0.5f && latestLeading.isNotEmpty()) {
            val revealedPx = currentX
            val revealedDp = with(density) { revealedPx.toDp() }
            val count = latestLeading.size
            val sharePx = revealedPx / count

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier
                    .align(AbsoluteAlignment.CenterLeft)
                    .width(revealedDp)
                    .fillMaxHeight()
            ) {
                latestLeading.forEachIndexed { idx, action ->
                    val isOutermost = idx == 0
                    val isCoveringThis = armedSide > 0 && isOutermost
                    val weightValue = when {
                        armedSide > 0 && isOutermost -> 1f + cover * 18f
                        armedSide > 0 && !isOutermost -> (1f - cover).coerceAtLeast(0.001f)
                        else -> 1f
                    }
                    val ownIconReveal = ((sharePx - actionWidthPx * 0.25f) / (actionWidthPx * 0.55f)).coerceIn(0f, 1f)
                    val ownLabelReveal = ((sharePx - actionWidthPx * 0.72f) / (actionWidthPx * 0.24f)).coerceIn(0f, 1f)
                    val iconAlpha = if (isCoveringThis) max(ownIconReveal, cover) else if (armedSide > 0) ownIconReveal * (1f - cover) else ownIconReveal
                    val labelAlpha = if (isCoveringThis) max(ownLabelReveal, cover) else if (armedSide > 0) ownLabelReveal * (1f - cover) else ownLabelReveal

                    Box(
                        modifier = Modifier
                            .weight(weightValue)
                            .fillMaxHeight()
                            .background(toneColor(action.tone))
                            .clickable { commitAction(1, idx) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = action.label,
                                tint = Color.White,
                                modifier = Modifier
                                    .scale(0.6f + 0.4f * iconAlpha)
                                    .alpha(iconAlpha)
                                    .height(20.dp)
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = action.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.alpha(labelAlpha)
                            )
                        }
                    }
                }
            }
            }
        }

        // Trailing actions (physical Right edge, revealed when swiping left: currentX < 0)
        if (currentX < -0.5f && latestTrailing.isNotEmpty()) {
            val revealedPx = -currentX
            val revealedDp = with(density) { revealedPx.toDp() }
            val count = latestTrailing.size
            val sharePx = revealedPx / count

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier
                    .align(AbsoluteAlignment.CenterRight)
                    .width(revealedDp)
                    .fillMaxHeight()
            ) {
                latestTrailing.forEachIndexed { idx, action ->
                    val isOutermost = idx == count - 1
                    val isCoveringThis = armedSide < 0 && isOutermost
                    val weightValue = when {
                        armedSide < 0 && isOutermost -> 1f + cover * 18f
                        armedSide < 0 && !isOutermost -> (1f - cover).coerceAtLeast(0.001f)
                        else -> 1f
                    }
                    val ownIconReveal = ((sharePx - actionWidthPx * 0.25f) / (actionWidthPx * 0.55f)).coerceIn(0f, 1f)
                    val ownLabelReveal = ((sharePx - actionWidthPx * 0.72f) / (actionWidthPx * 0.24f)).coerceIn(0f, 1f)
                    val iconAlpha = if (isCoveringThis) max(ownIconReveal, cover) else if (armedSide < 0) ownIconReveal * (1f - cover) else ownIconReveal
                    val labelAlpha = if (isCoveringThis) max(ownLabelReveal, cover) else if (armedSide < 0) ownLabelReveal * (1f - cover) else ownLabelReveal

                    Box(
                        modifier = Modifier
                            .weight(weightValue)
                            .fillMaxHeight()
                            .background(toneColor(action.tone))
                            .clickable { commitAction(-1, idx) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = action.label,
                                tint = Color.White,
                                modifier = Modifier
                                    .scale(0.6f + 0.4f * iconAlpha)
                                    .alpha(iconAlpha)
                                    .height(20.dp)
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = action.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.alpha(labelAlpha)
                            )
                        }
                    }
                }
            }
            }
        }

        // Foreground Row Content (moves with physical absoluteOffset — 100% RTL-safe)
        val rowBg = LocalAppPaletteTokens.current.canvasBg
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .absoluteOffset { IntOffset(offsetX.value.roundToInt(), 0) }
                .background(rowBg)
                .then(
                    if (!enabled) Modifier else Modifier.pointerInput(rowKey, fullSwipe) {
                        val slop = viewConfiguration.touchSlop.coerceAtLeast(24f)
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (down.isConsumed) return@awaitEachGesture
                            var lockedAxis = 0 // 0 = undecided, 1 = horizontal swipe, 2 = vertical scroll
                            var totalDx = 0f
                            var totalDy = 0f
                            var lastDeltaX = 0f

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break

                                val delta = change.positionChange()
                                if (lockedAxis == 0) {
                                    totalDx += delta.x
                                    totalDy += delta.y
                                    val dist = hypot(totalDx.toDouble(), totalDy.toDouble()).toFloat()
                                    if (dist < slop) continue

                                    // Require a clearly intentional horizontal swipe so LazyColumn vertical scroll is never stolen
                                    if (abs(totalDx) > abs(totalDy) * 1.45f) {
                                        lockedAxis = 1
                                        latestOnOpenRowChange(rowKey)
                                    } else {
                                        lockedAxis = 2
                                        break
                                    }
                                }

                                if (lockedAxis == 1) {
                                    change.consume()
                                    val dx = delta.x
                                    lastDeltaX = dx
                                    val nextRaw = offsetX.value + dx
                                    val nextVal = constrain(nextRaw)
                                    scope.launch { offsetX.snapTo(nextVal) }

                                    val dir = if (nextVal > 0f) 1 else if (nextVal < 0f) -1 else 0
                                    val actions = if (dir > 0) latestLeading else if (dir < 0) latestTrailing else emptyList()
                                    val canFull = fullSwipe && actions.isNotEmpty()
                                    val limit = if (dir != 0) thresholdFor(dir) else Float.MAX_VALUE
                                    val wasArmed = armedSide == dir && dir != 0
                                    val shouldArm = dir != 0 && canFull && abs(nextVal) > (if (wasArmed) limit - disarmHysteresisPx else limit)

                                    if (shouldArm && armedSide != dir) {
                                        armedSide = dir
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        scope.launch { coverProgress.animateTo(1f, spring(stiffness = 520f, dampingRatio = 0.80f)) }
                                    } else if (!shouldArm && armedSide != 0) {
                                        armedSide = 0
                                        scope.launch { coverProgress.animateTo(0f, spring(stiffness = 520f, dampingRatio = 0.84f)) }
                                    }
                                }
                            }

                            val isDragging = lockedAxis == 1
                            if (isDragging) {
                                val finalX = offsetX.value
                                val dir = if (finalX > 0f) 1 else if (finalX < 0f) -1 else 0
                                val actions = if (dir > 0) latestLeading else if (dir < 0) latestTrailing else emptyList()
                                if (dir == 0 || actions.isEmpty()) {
                                    settleTo(0f)
                                } else {
                                    val openW = openWidthFor(dir)
                                    val outwardFlick = lastDeltaX * dir
                                    if (fullSwipe && armedSide == dir && outwardFlick > -18f) {
                                        val outerIdx = if (dir > 0) 0 else actions.lastIndex
                                        commitAction(dir, outerIdx)
                                    } else if (abs(finalX) > openW * 0.45f || (outwardFlick > 10f && abs(finalX) > openW * 0.22f)) {
                                        settleTo(dir * openW)
                                    } else {
                                        settleTo(0f)
                                    }
                                }
                            } else if (abs(offsetX.value) > 0.5f) {
                                // Tapping an already-open row closes it smoothly
                                settleTo(0f)
                            }
                        }
                    }
                )
        ) {
            content()
        }
    }
}
