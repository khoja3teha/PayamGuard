package ir.payamguard.sms.ui

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Animated ambient mesh gradient behind Liquid Glass panels so translucent surfaces
 * visibly refract color and depth across all Android versions (API 24+).
 */
@Composable
fun LiquidAmbientMeshBackground(
    modifier: Modifier = Modifier,
    primaryOrb: Color = MaterialTheme.colorScheme.primary,
    secondaryOrb: Color = MaterialTheme.colorScheme.tertiary,
    surfaceBase: Color = MaterialTheme.colorScheme.surface
) {
    val isDark = surfaceBase.luminance() < 0.5f
    val transition = rememberInfiniteTransition(label = "liquid_mesh")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "mesh_phase"
    )

    val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(48.dp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .background(
                if (isDark) Color(0xFF0A0D14) else Color(0xFFF2F5FB)
            )
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(blurMod)
        ) {
            val w = size.width
            val h = size.height

            val orb1Center = Offset(
                x = w * (0.22f + 0.12f * cos(phase)),
                y = h * (0.18f + 0.10f * sin(phase))
            )
            val orb2Center = Offset(
                x = w * (0.78f + 0.14f * sin(phase * 0.8f)),
                y = h * (0.38f + 0.12f * cos(phase * 0.9f))
            )
            val orb3Center = Offset(
                x = w * (0.35f + 0.15f * cos(phase * 1.1f + 1.5f)),
                y = h * (0.82f + 0.10f * sin(phase * 0.7f))
            )

            val alphaMain = if (isDark) 0.42f else 0.30f
            val alphaSub = if (isDark) 0.34f else 0.24f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryOrb.copy(alpha = alphaMain), Color.Transparent),
                    center = orb1Center,
                    radius = w * 0.65f
                ),
                center = orb1Center,
                radius = w * 0.65f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryOrb.copy(alpha = alphaSub), Color.Transparent),
                    center = orb2Center,
                    radius = w * 0.62f
                ),
                center = orb2Center,
                radius = w * 0.62f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF38BDF8).copy(alpha = alphaSub * 0.85f), Color.Transparent),
                    center = orb3Center,
                    radius = w * 0.58f
                ),
                center = orb3Center,
                radius = w * 0.58f
            )
        }
    }
}

/**
 * Multi-layered Liquid Glass surface with translucent frosted fill, diagonal specular
 * sheen, and refractive 1.dp rim highlight.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    tint: Color = MaterialTheme.colorScheme.surfaceVariant,
    tintAlpha: Float = 0.46f,
    borderWidth: Dp = 1.dp,
    highlightAlpha: Float = 0.52f,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val glassBase = if (isDark) {
        tint.copy(alpha = tintAlpha)
    } else {
        Color.White.copy(alpha = (tintAlpha + 0.22f).coerceAtMost(0.84f))
    }

    val sheenBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.14f else 0.42f),
            Color.White.copy(alpha = 0.02f),
            Color.Transparent
        )
    )

    val rimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = highlightAlpha),
            Color.White.copy(alpha = highlightAlpha * 0.18f),
            Color.White.copy(alpha = highlightAlpha * 0.42f)
        )
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(glassBase)
            .background(sheenBrush)
            .border(width = borderWidth, brush = rimBrush, shape = shape)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun LiquidGlassBadge(
    text: String,
    modifier: Modifier = Modifier,
    dotColor: Color = Color(0xFF34D399)
) {
    val pulse = rememberInfiniteTransition(label = "badge_pulse")
    val dotScale by pulse.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_scale"
    )

    LiquidGlassSurface(
        modifier = modifier,
        shape = CircleShape,
        tint = dotColor,
        tintAlpha = 0.16f,
        highlightAlpha = 0.45f,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .scale(dotScale)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LiquidGlassTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        tintAlpha = 0.34f,
        highlightAlpha = 0.38f,
        contentPadding = PaddingValues(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEachIndexed { idx, label ->
                val selected = idx == selectedIndex
                val bgAlpha by animateFloatAsState(
                    targetValue = if (selected) 0.30f else 0f,
                    animationSpec = tween(220),
                    label = "tab_bg"
                )
                val textColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f),
                    animationSpec = tween(200),
                    label = "tab_text"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = bgAlpha)
                            } else {
                                Color.Transparent
                            }
                        )
                        .then(
                            if (selected) {
                                Modifier.border(
                                    1.dp,
                                    Brush.linearGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.55f),
                                            Color.White.copy(alpha = 0.14f)
                                        )
                                    ),
                                    RoundedCornerShape(14.dp)
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable { onSelect(idx) }
                        .padding(vertical = 7.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun LiquidGlassChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "chip_scale"
    )

    LiquidGlassSurface(
        modifier = modifier
            .scale(scale)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        shape = CircleShape,
        tint = MaterialTheme.colorScheme.primary,
        tintAlpha = 0.16f,
        highlightAlpha = 0.48f,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

/**
 * Interactive Liquid Glass "Slide to Confirm" pill inspired by LiquidGlass UI.
 * Supports both RTL and LTR dragging plus tap-friendly fallback.
 */
@Composable
fun LiquidSlideToConfirm(
    label: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val thumbSize = 42.dp
    val trackPadding = 4.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
    ) {
        val maxOffsetPx = with(density) {
            (maxWidth - thumbSize - trackPadding * 2).toPx().coerceAtLeast(1f)
        }
        var dragProgress by remember { mutableFloatStateOf(0f) }
        val animatedProgress by animateFloatAsState(
            targetValue = dragProgress,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 380f),
            label = "slide_progress"
        )

        LiquidGlassSurface(
            modifier = Modifier.fillMaxSize(),
            shape = CircleShape,
            tint = accentColor,
            tintAlpha = 0.22f + 0.25f * animatedProgress,
            highlightAlpha = 0.55f
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(trackPadding)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = (1f - animatedProgress * 0.7f).coerceAtLeast(0.25f)),
                    modifier = Modifier.align(Alignment.Center)
                )

                val offsetPx = (animatedProgress * maxOffsetPx).roundToInt()
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = if (isRtl) -offsetPx else offsetPx,
                                y = 0
                            )
                        }
                        .size(thumbSize)
                        .align(Alignment.CenterStart)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    accentColor,
                                    accentColor.copy(alpha = 0.82f)
                                )
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                        .pointerInput(maxOffsetPx, isRtl) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (dragProgress >= 0.72f) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        dragProgress = 1f
                                        onConfirm()
                                    } else {
                                        dragProgress = 0f
                                    }
                                },
                                onDragCancel = { dragProgress = 0f },
                                onHorizontalDrag = { _, dragAmount ->
                                    val delta = if (isRtl) -dragAmount else dragAmount
                                    dragProgress = (dragProgress + delta / maxOffsetPx).coerceIn(0f, 1f)
                                }
                            )
                        }
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onConfirm()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (animatedProgress > 0.7f) Icons.Default.Check else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = label,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun LiquidThinkingPill(
    text: String = "در حال تحلیل آفلاین...",
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "thinking_dots")
    val dot1 by inf.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
        label = "d1"
    )
    val dot2 by inf.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550, delayMillis = 160), RepeatMode.Reverse),
        label = "d2"
    )
    val dot3 by inf.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550, delayMillis = 320), RepeatMode.Reverse),
        label = "d3"
    )

    LiquidGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        tint = MaterialTheme.colorScheme.primary,
        tintAlpha = 0.14f,
        highlightAlpha = 0.45f,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(dot1, dot2, dot3).forEach { alpha ->
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = alpha))
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
            )
        }
    }
}


data class GlisseTabItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0
)

/**
 * Floating iOS 26 / Glisse Liquid Glass Tab Bar capsule.
 */
@Composable
fun GlisseFloatingTabBar(
    items: List<GlisseTabItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        shape = CircleShape,
        tint = MaterialTheme.colorScheme.surfaceVariant,
        tintAlpha = 0.56f,
        highlightAlpha = 0.62f,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val selected = item.id == selectedId
                val bgAlpha by animateFloatAsState(
                    targetValue = if (selected) 0.30f else 0f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                    label = "glisse_tab_bg"
                )
                val tintColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.66f)
                    },
                    animationSpec = tween(200),
                    label = "glisse_tab_tint"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = bgAlpha)
                            } else {
                                Color.Transparent
                            }
                        )
                        .then(
                            if (selected) {
                                Modifier.border(
                                    1.dp,
                                    Brush.linearGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.58f),
                                            Color.White.copy(alpha = 0.14f)
                                        )
                                    ),
                                    CircleShape
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable { onSelect(item.id) }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = tintColor,
                                modifier = Modifier.size(20.dp)
                            )
                            if (item.badgeCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 6.dp, y = (-4).dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.error)
                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (item.badgeCount > 99) "99+" else "${item.badgeCount}",
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        if (selected) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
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
