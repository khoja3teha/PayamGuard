package ir.payamguard.sms.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay

@Composable
fun <T> SortablePinnedList(
    items: List<T>,
    itemKey: (T) -> String,
    itemLabel: (T) -> String,
    reorderEnabled: Boolean,
    isEnglish: Boolean,
    onReorderCommit: (List<String>) -> Unit,
    onDraggingChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    rowContent: @Composable (item: T, isDragging: Boolean, dragHandle: (@Composable () -> Unit)?) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accent = LocalAppPaletteTokens.current.accent

    val latestOnCommit by rememberUpdatedState(onReorderCommit)
    val latestOnDraggingChange by rememberUpdatedState(onDraggingChange)
    val latestItemKey by rememberUpdatedState(itemKey)
    val latestItemLabel by rememberUpdatedState(itemLabel)

    var workingItems by remember { mutableStateOf(items) }
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragDeltaY by remember { mutableFloatStateOf(0f) }
    var pendingCommittedOrder by remember { mutableStateOf<List<String>?>(null) }

    var undoPreviousOrder by remember { mutableStateOf<List<String>?>(null) }
    var undoMovedName by remember { mutableStateOf("") }
    var undoNonce by remember { mutableIntStateOf(0) }

    var containerRootPos by remember { mutableStateOf(Offset.Zero) }
    val itemHeightsPx = remember { mutableStateMapOf<String, Float>() }
    val handleRootRects = remember { mutableStateMapOf<String, Rect>() }

    LaunchedEffect(items, draggingKey, pendingCommittedOrder) {
        if (draggingKey != null) return@LaunchedEffect
        val pending = pendingCommittedOrder
        if (pending != null) {
            val upstreamKeys = items.map(latestItemKey)
            if (upstreamKeys == pending) {
                pendingCommittedOrder = null
                workingItems = items
            } else if (upstreamKeys.toSet() != pending.toSet()) {
                pendingCommittedOrder = null
                workingItems = items
            } else {
                val byKey = items.associateBy(latestItemKey)
                workingItems = pending.mapNotNull { byKey[it] }
            }
        } else {
            workingItems = items
        }
    }

    LaunchedEffect(undoNonce) {
        if (undoPreviousOrder != null) {
            delay(5000L)
            undoPreviousOrder = null
        }
    }

    val canDragNow = reorderEnabled && workingItems.size >= 2
    val hitPadX = with(density) { 12.dp.toPx() }
    val hitPadY = with(density) { 10.dp.toPx() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords -> containerRootPos = coords.positionInRoot() }
            .pointerInput(canDragNow) {
                if (!canDragNow) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    val downRootX = containerRootPos.x + down.position.x
                    val downRootY = containerRootPos.y + down.position.y

                    val matchedItem = workingItems.firstOrNull { candidate ->
                        val rect = handleRootRects[latestItemKey(candidate)] ?: return@firstOrNull false
                        downRootX >= (rect.left - hitPadX) &&
                            downRootX <= (rect.right + hitPadX) &&
                            downRootY >= (rect.top - hitPadY) &&
                            downRootY <= (rect.bottom + hitPadY)
                    } ?: return@awaitEachGesture

                    val k = latestItemKey(matchedItem)
                    val label = latestItemLabel(matchedItem)
                    val orderBeforeDrag = workingItems.map(latestItemKey)

                    down.consume()
                    draggingKey = k
                    dragDeltaY = 0f
                    latestOnDraggingChange(true)
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)

                    var anchorY = down.position.y
                    try {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()

                            val curY = change.position.y
                            dragDeltaY = curY - anchorY

                            val list = workingItems.toMutableList()
                            var idx = list.indexOfFirst { latestItemKey(it) == k }
                            if (idx >= 0) {
                                while (idx < list.lastIndex) {
                                    val nextKey = latestItemKey(list[idx + 1])
                                    val nextH = (itemHeightsPx[nextKey] ?: 160f).coerceAtLeast(48f)
                                    if (dragDeltaY > nextH * 0.45f) {
                                        val moved = list.removeAt(idx)
                                        list.add(idx + 1, moved)
                                        workingItems = list.toList()
                                        anchorY += nextH
                                        dragDeltaY = curY - anchorY
                                        idx++
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        SoundEffectsManager.play(context, AmessagesSound.WHEEL_TICK)
                                    } else break
                                }
                                while (idx > 0) {
                                    val prevKey = latestItemKey(list[idx - 1])
                                    val prevH = (itemHeightsPx[prevKey] ?: 160f).coerceAtLeast(48f)
                                    if (dragDeltaY < -prevH * 0.45f) {
                                        val moved = list.removeAt(idx)
                                        list.add(idx - 1, moved)
                                        workingItems = list.toList()
                                        anchorY -= prevH
                                        dragDeltaY = curY - anchorY
                                        idx--
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        SoundEffectsManager.play(context, AmessagesSound.WHEEL_TICK)
                                    } else break
                                }
                            }
                        }
                    } finally {
                        SoundEffectsManager.cancelPendingTicks()
                        val finalOrder = workingItems.map(latestItemKey)
                        draggingKey = null
                        dragDeltaY = 0f
                        latestOnDraggingChange(false)
                        if (orderBeforeDrag.isNotEmpty() && finalOrder != orderBeforeDrag) {
                            pendingCommittedOrder = finalOrder
                            undoPreviousOrder = orderBeforeDrag
                            undoMovedName = label
                            undoNonce++
                            latestOnCommit(finalOrder)
                        }
                    }
                }
            }
    ) {
        workingItems.forEach { item ->
            val k = itemKey(item)
            key(k) {
                DisposableEffect(k) {
                    onDispose {
                        handleRootRects.remove(k)
                        itemHeightsPx.remove(k)
                    }
                }

                val isDragging = draggingKey == k

                val scale by animateFloatAsState(
                    targetValue = if (isDragging) 1.02f else 1f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                    label = "sort_scale_$k"
                )
                val liftElevation by animateDpAsState(
                    targetValue = if (isDragging) 10.dp else 0.dp,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                    label = "sort_elev_$k"
                )
                val liftShape = RoundedCornerShape(if (isDragging) 16.dp else 0.dp)
                val dragBg = if (isDragging) {
                    if (isDark) Color(0xFF1A1D26) else Color.White
                } else Color.Transparent
                val dragBorder = if (isDragging) accent.copy(alpha = 0.48f) else Color.Transparent

                val handleComposable: (@Composable () -> Unit)? = if (canDragNow) {
                    {
                        Box(
                            modifier = Modifier
                                .size(width = 34.dp, height = 50.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .onGloballyPositioned { coords ->
                                    if (draggingKey == null) handleRootRects[k] = coords.boundsInRoot()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DragIndicator,
                                contentDescription = if (isEnglish) "Reorder pinned chat" else "جابه‌جایی ترتیب سنجاق",
                                tint = if (isDragging) accent
                                else if (isDark) Color(0xFF7D8590) else Color(0xFF9CA3AF),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else null

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 10f else 0f)
                        .onGloballyPositioned { coords -> itemHeightsPx[k] = coords.size.height.toFloat() }
                        .graphicsLayer {
                            translationY = if (isDragging) dragDeltaY else 0f
                            scaleX = scale
                            scaleY = scale
                        }
                        .then(
                            if (isDragging) {
                                Modifier
                                    .padding(horizontal = 6.dp)
                                    .shadow(liftElevation, liftShape)
                                    .clip(liftShape)
                                    .background(dragBg)
                                    .border(1.dp, dragBorder, liftShape)
                            } else Modifier
                        )
                ) {
                    rowContent(item, isDragging, handleComposable)
                }
            }
        }

        AnimatedVisibility(
            visible = undoPreviousOrder != null,
            enter = fadeIn(tween(180)) + expandVertically(),
            exit = fadeOut(tween(160)) + shrinkVertically()
        ) {
            val prevKeys = undoPreviousOrder
            if (prevKeys != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDark) Color(0xFF161922) else Color(0xFFF3F4F6),
                    border = BorderStroke(
                        0.8.dp,
                        if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isEnglish) "Reordered «$undoMovedName»" else "جایگاه «$undoMovedName» تغییر کرد",
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(accent.copy(alpha = 0.15f))
                                .clickable {
                                    SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    pendingCommittedOrder = prevKeys
                                    latestOnCommit(prevKeys)
                                    undoPreviousOrder = null
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, null, tint = accent, modifier = Modifier.size(14.dp))
                            Text(
                                text = if (isEnglish) "Undo" else "بازگردانی",
                                color = accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
