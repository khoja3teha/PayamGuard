package ir.payamguard.sms.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun MinimalPillTabBar(
    items: List<MagnifyingDockItem>,
    activeKey: String,
    isDarkTheme: Boolean,
    barOpacity: Float = 0.94f,
    hasUnreadBadge: Boolean = false,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val tokens = LocalAppPaletteTokens.current

    val activeIdx = remember(items, activeKey) {
        items.indexOfFirst { it.key == activeKey }.coerceAtLeast(0)
    }

    val effectiveAlpha = barOpacity.coerceIn(0.84f, 0.98f)
    val capsuleShape = RoundedCornerShape(999.dp)

    val barBg by animateColorAsState(
        targetValue = if (isDarkTheme) {
            Color(0xFF141518).copy(alpha = effectiveAlpha)
        } else {
            Color(0xFFFCFDFF).copy(alpha = effectiveAlpha)
        },
        animationSpec = tween(240),
        label = "min_pill_bar_bg"
    )
    val barBorder by animateColorAsState(
        targetValue = if (isDarkTheme) {
            Color.White.copy(alpha = 0.09f)
        } else {
            Color.Black.copy(alpha = 0.07f)
        },
        animationSpec = tween(240),
        label = "min_pill_bar_border"
    )
    val activePillBg by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFF272930) else Color(0xFFECEFF4),
        animationSpec = tween(220),
        label = "min_pill_active_bg"
    )
    val activePillBorder by animateColorAsState(
        targetValue = if (isDarkTheme) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f),
        animationSpec = tween(220),
        label = "min_pill_active_border"
    )
    val activeIconTint by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFFFFFFFF) else Color(0xFF111318),
        animationSpec = tween(200),
        label = "min_pill_active_ink"
    )
    val inactiveIconTint by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFFE5E7EB).copy(alpha = 0.76f) else Color(0xFF374151).copy(alpha = 0.72f),
        animationSpec = tween(200),
        label = "min_pill_inactive_ink"
    )
    val dotRingBg = if (isDarkTheme) Color(0xFF141518) else Color(0xFFFCFDFF)
    val unreadDotCol = if (tokens.isCustomPalette) tokens.accent else Color(0xFFFF3B5C)

    val slotBounds = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val pillXAnim = remember { Animatable(0f) }
    val pillWAnim = remember { Animatable(0f) }
    var initializedBounds by remember { mutableIntStateOf(0) }

    val targetSlot = slotBounds[activeIdx]
    LaunchedEffect(targetSlot?.first, targetSlot?.second) {
        val bounds = targetSlot ?: return@LaunchedEffect
        val (tx, tw) = bounds
        if (tw <= 1f) return@LaunchedEffect
        if (initializedBounds == 0) {
            pillXAnim.snapTo(tx)
            pillWAnim.snapTo(tw)
            initializedBounds = 1
        } else {
            launch { pillXAnim.animateTo(tx, animationSpec = spring(dampingRatio = 0.78f, stiffness = 460f)) }
            launch { pillWAnim.animateTo(tw, animationSpec = spring(dampingRatio = 0.78f, stiffness = 460f)) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .shadow(
                    elevation = if (isDarkTheme) 14.dp else 10.dp,
                    shape = capsuleShape,
                    ambientColor = Color.Black.copy(alpha = if (isDarkTheme) 0.50f else 0.14f),
                    spotColor = Color.Black.copy(alpha = if (isDarkTheme) 0.60f else 0.18f)
                )
                .clip(capsuleShape)
                .background(barBg)
                .border(0.8.dp, barBorder, capsuleShape)
                .padding(6.dp)
        ) {
            if (pillWAnim.value > 2f) {
                val pillWDp = with(density) { pillWAnim.value.toDp() }
                Box(
                    modifier = Modifier
                        .align(AbsoluteAlignment.CenterLeft)
                        .absoluteOffset { IntOffset(pillXAnim.value.roundToInt(), 0) }
                        .width(pillWDp)
                        .fillMaxHeight()
                        .clip(capsuleShape)
                        .background(activePillBg)
                        .border(0.6.dp, activePillBorder, capsuleShape)
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { idx, item ->
                    val isSelected = idx == activeIdx
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.04f else 0.96f,
                        animationSpec = spring(dampingRatio = 0.62f, stiffness = 480f),
                        label = "min_pill_scale_$idx"
                    )
                    val tint = if (isSelected) activeIconTint else inactiveIconTint

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .onGloballyPositioned { coords ->
                                slotBounds[idx] = coords.positionInParent().x to coords.size.width.toFloat()
                            }
                            .clip(capsuleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (!isSelected) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(item.key)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            BeuiTabBarGlyph(
                                item = item,
                                tint = tint,
                                isSelected = isSelected,
                                showStaticUnreadDot = false,
                                modifier = Modifier
                                    .size(23.dp)
                                    .graphicsLayer { scaleX = iconScale; scaleY = iconScale }
                            )

                            if (item.key == "UNREAD") {
                                AnimatedVisibility(
                                    visible = hasUnreadBadge,
                                    enter = scaleIn(spring(dampingRatio = 0.62f, stiffness = 500f)) + fadeIn(tween(140)),
                                    exit = scaleOut(tween(120)) + fadeOut(tween(120)),
                                    modifier = Modifier.align(Alignment.BottomEnd)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.5.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) activePillBg else dotRingBg)
                                            .padding(1.5.dp)
                                            .clip(CircleShape)
                                            .background(unreadDotCol)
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
