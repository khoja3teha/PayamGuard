package ir.payamguard.sms.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Dual-Row Frosted Glass Floating Dock Tab Bar:
 * - Row 1: 5 uniform-library tabs with an elastic sliding high-contrast glossy pill expanding around Icon + Label.
 * - Row 2 (smart-collapses smoothly when scrolling down):
 *     - Full-width frosted "New Message ↗" action pill (replaces separate floating FAB)
 *     - Tactile Sun / Moon pill switch that crossfades the entire dock & app between Light & Dark mode
 */
@Composable
fun GlassDualDockTabBar(
    items: List<MagnifyingDockItem>,
    activeKey: String,
    isDarkTheme: Boolean,
    isEnglish: Boolean,
    barOpacity: Float = 0.88f,
    isCollapsed: Boolean = false,
    monochromeStyle: Boolean = true,
    onSelect: (String) -> Unit,
    onNewMessage: () -> Unit,
    onToggleTheme: () -> Unit,
    composeButtonModifier: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val tokens = LocalAppPaletteTokens.current

    val activeIdx = remember(items, activeKey) {
        items.indexOfFirst { it.key == activeKey }.coerceAtLeast(0)
    }

    val effectiveAlpha = barOpacity.coerceIn(0.76f, 0.96f)

    // Smooth Light <-> Dark frosted glass color crossfades
    val outerBgTop by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFF1A1C24).copy(alpha = effectiveAlpha)
        else Color(0xFFFAFBFD).copy(alpha = effectiveAlpha),
        animationSpec = tween(320),
        label = "glass_dock_bg_top"
    )
    val outerBgBot by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFF101218).copy(alpha = (effectiveAlpha + 0.04f).coerceAtMost(0.98f))
        else Color(0xFFECEFF5).copy(alpha = (effectiveAlpha + 0.04f).coerceAtMost(0.98f)),
        animationSpec = tween(320),
        label = "glass_dock_bg_bot"
    )
    val outerBorderTop by animateColorAsState(
        targetValue = if (isDarkTheme) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.92f),
        animationSpec = tween(320),
        label = "glass_dock_rim_top"
    )
    val outerBorderBot by animateColorAsState(
        targetValue = if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.09f),
        animationSpec = tween(320),
        label = "glass_dock_rim_bot"
    )

    // Active sliding pill colors (Monochrome video signature vs custom palette accent)
    val useAccentPill = !monochromeStyle && tokens.isCustomPalette
    val pillBgTop by animateColorAsState(
        targetValue = when {
            useAccentPill -> tokens.accent
            isDarkTheme -> Color(0xFFFFFFFF)
            else -> Color(0xFF282B33)
        },
        animationSpec = tween(300),
        label = "glass_pill_top"
    )
    val pillBgBot by animateColorAsState(
        targetValue = when {
            useAccentPill -> tokens.accentSecondary
            isDarkTheme -> Color(0xFFF1F3F7)
            else -> Color(0xFF0A0B0E)
        },
        animationSpec = tween(300),
        label = "glass_pill_bot"
    )
    val activeContentInk by animateColorAsState(
        targetValue = when {
            useAccentPill -> tokens.onAccent
            isDarkTheme -> Color(0xFF111216)
            else -> Color(0xFFFFFFFF)
        },
        animationSpec = tween(260),
        label = "glass_active_ink"
    )
    val inactiveIconInk by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFFD4D7E0).copy(alpha = 0.78f) else Color(0xFF202229).copy(alpha = 0.76f),
        animationSpec = tween(260),
        label = "glass_inactive_ink"
    )

    // Row 2 frosted action pill & Sun/Moon switch colors
    val actionPillBg by animateColorAsState(
        targetValue = if (isDarkTheme) Color.White.copy(alpha = 0.085f) else Color.Black.copy(alpha = 0.055f),
        animationSpec = tween(300),
        label = "glass_action_bg"
    )
    val actionPillBorder by animateColorAsState(
        targetValue = if (isDarkTheme) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.05f),
        animationSpec = tween(300),
        label = "glass_action_border"
    )
    val actionPillInk by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFFF3F4F6) else Color(0xFF14151A),
        animationSpec = tween(300),
        label = "glass_action_ink"
    )

    val outerCorner by animateDpAsState(
        targetValue = if (isCollapsed) 28.dp else 30.dp,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 420f),
        label = "glass_outer_corner"
    )
    val outerShape = RoundedCornerShape(outerCorner)

    // Measure exact physical left & width of each tab slot so the glossy pill slides cleanly in BOTH RTL & LTR
    val slotBounds = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    var rowWidthPx by remember { mutableFloatStateOf(0f) }

    val targetSlot = slotBounds[activeIdx]
    val pillXAnim = remember { Animatable(0f) }
    val pillWAnim = remember { Animatable(0f) }
    val pillStretchAnim = remember { Animatable(0f) }
    var initializedBounds by remember { mutableIntStateOf(0) }

    LaunchedEffect(targetSlot?.first, targetSlot?.second) {
        val bounds = targetSlot ?: return@LaunchedEffect
        val (targetX, targetW) = bounds
        if (targetW <= 1f) return@LaunchedEffect
        if (initializedBounds == 0) {
            pillXAnim.snapTo(targetX)
            pillWAnim.snapTo(targetW)
            initializedBounds = 1
        } else {
            launch {
                pillXAnim.animateTo(
                    targetValue = targetX,
                    animationSpec = spring(dampingRatio = 0.74f, stiffness = 360f)
                )
            }
            launch {
                pillWAnim.animateTo(
                    targetValue = targetW,
                    animationSpec = spring(dampingRatio = 0.74f, stiffness = 360f)
                )
            }
        }
    }

    LaunchedEffect(activeIdx) {
        if (initializedBounds > 0) {
            pillStretchAnim.snapTo(1f)
            pillStretchAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.58f, stiffness = 320f)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .padding(bottom = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (isDarkTheme) 22.dp else 16.dp,
                    shape = outerShape,
                    ambientColor = Color.Black.copy(alpha = if (isDarkTheme) 0.55f else 0.16f),
                    spotColor = Color.Black.copy(alpha = if (isDarkTheme) 0.65f else 0.22f)
                )
                .clip(outerShape)
                .background(Brush.verticalGradient(listOf(outerBgTop, outerBgBot)))
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(listOf(outerBorderTop, outerBorderBot)),
                    shape = outerShape
                )
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            // ── ROW 1: 5 Uniform-Library Tabs + Sliding Glossy Pill ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .onGloballyPositioned { rowWidthPx = it.size.width.toFloat() }
            ) {
                // Physical sliding glossy capsule (always uses AbsoluteAlignment.CenterLeft + absoluteOffset for RTL+LTR perfection)
                val stretchPx = pillStretchAnim.value * with(density) { 8.dp.toPx() }
                val drawW = (pillWAnim.value + stretchPx).coerceAtLeast(0f)
                val drawX = (pillXAnim.value - stretchPx * 0.5f)
                    .coerceIn(0f, (rowWidthPx - drawW).coerceAtLeast(0f))

                if (drawW > 2f) {
                    val drawWDp = with(density) { drawW.toDp() }
                    Box(
                        modifier = Modifier
                            .align(AbsoluteAlignment.CenterLeft)
                            .absoluteOffset { IntOffset(drawX.roundToInt(), 0) }
                            .width(drawWDp)
                            .fillMaxHeight()
                            .shadow(
                                elevation = if (isDarkTheme) 10.dp else 8.dp,
                                shape = CircleShape,
                                ambientColor = Color.Black.copy(alpha = 0.30f),
                                spotColor = Color.Black.copy(alpha = 0.36f)
                            )
                            .clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(pillBgTop, pillBgBot)))
                            .border(
                                width = 0.7.dp,
                                color = if (isDarkTheme) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f),
                                shape = CircleShape
                            )
                    )
                }

                // Foreground 5 Tab Slots
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { idx, item ->
                        val isSelected = idx == activeIdx
                        val slotWeight by animateFloatAsState(
                            targetValue = if (isSelected) 2.30f else 1f,
                            animationSpec = spring(dampingRatio = 0.76f, stiffness = 380f),
                            label = "glass_slot_w_$idx"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.0f else 0.96f,
                            animationSpec = spring(dampingRatio = 0.70f, stiffness = 420f),
                            label = "glass_icon_s_$idx"
                        )
                        val tint by animateColorAsState(
                            targetValue = if (isSelected) activeContentInk else inactiveIconInk,
                            animationSpec = tween(220),
                            label = "glass_tint_$idx"
                        )

                        Box(
                            modifier = Modifier
                                .weight(slotWeight)
                                .fillMaxHeight()
                                .onGloballyPositioned { coords ->
                                    slotBounds[idx] = coords.positionInParent().x to coords.size.width.toFloat()
                                }
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    if (!isSelected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onSelect(item.key)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = if (isSelected) 10.dp else 2.dp)
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = tint,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                )
                                AnimatedVisibility(
                                    visible = isSelected,
                                    enter = fadeIn(tween(190, delayMillis = 55)),
                                    exit = fadeOut(tween(90))
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = item.label,
                                            color = tint,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ── ROW 2: Smart-Collapsible Action Row (New Message ↗  +  Sun/Moon Theme Toggle) ──
            AnimatedVisibility(
                visible = !isCollapsed,
                enter = fadeIn(tween(220)) + expandVertically(
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 420f),
                    expandFrom = Alignment.Top
                ),
                exit = fadeOut(tween(160)) + shrinkVertically(
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 460f),
                    shrinkTowards = Alignment.Top
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Wide frosted "New Message ↗" pill button
                    Row(
                        modifier = composeButtonModifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(actionPillBg)
                            .border(0.8.dp, actionPillBorder, CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNewMessage()
                            }
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isEnglish) "New message" else "پیام جدید",
                            color = actionPillInk,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Rounded.NorthEast,
                            contentDescription = if (isEnglish) "New message" else "پیام جدید",
                            tint = actionPillInk.copy(alpha = 0.86f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Tactile Sun / Moon Theme Toggle Pill (exact LTR track motion: Sun left, Moon right)
                    GlassThemeTogglePill(
                        isDarkTheme = isDarkTheme,
                        onToggle = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleTheme()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassThemeTogglePill(
    isDarkTheme: Boolean,
    onToggle: () -> Unit
) {
    val trackBg by animateColorAsState(
        targetValue = if (isDarkTheme) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.06f),
        animationSpec = tween(300),
        label = "theme_toggle_track"
    )
    val trackBorder by animateColorAsState(
        targetValue = if (isDarkTheme) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.06f),
        animationSpec = tween(300),
        label = "theme_toggle_border"
    )
    val knobOffsetX by animateDpAsState(
        targetValue = if (isDarkTheme) 34.dp else 4.dp,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 400f),
        label = "theme_knob_x"
    )
    val iconRotation by animateFloatAsState(
        targetValue = if (isDarkTheme) 0f else 180f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "theme_knob_rot"
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = Modifier
                .width(74.dp)
                .height(44.dp)
                .clip(CircleShape)
                .background(trackBg)
                .border(0.9.dp, trackBorder, CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onToggle
                )
        ) {
            Box(
                modifier = Modifier
                    .align(AbsoluteAlignment.CenterLeft)
                    .absoluteOffset(x = knobOffsetX)
                    .size(36.dp)
                    .shadow(
                        elevation = 6.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.25f),
                        spotColor = Color.Black.copy(alpha = 0.35f)
                    )
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Rounded.DarkMode else Icons.Rounded.WbSunny,
                    contentDescription = if (isDarkTheme) "Dark theme" else "Light theme",
                    tint = Color(0xFF14151A),
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = iconRotation }
                )
            }
        }
    }
}
