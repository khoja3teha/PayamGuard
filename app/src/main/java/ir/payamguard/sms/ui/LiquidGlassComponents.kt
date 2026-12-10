package ir.payamguard.sms.ui

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.ui.draw.shadow
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ============================================================================
// Liquid Glass + Glisse (iOS 26) Design System for Jetpack Compose
// Inspired by:
//   - bilalgursen/liquid-glass (Press, Travel, Flip, Slide, Drag, Type, Hold, Flow, Share, Rise)
//   - 0kzh/glisse (iOS 26 specular caustic rims, traveling glass capsule, luminous glass materials)
// 100% Native Jetpack Compose & Offline (API 24+)
// ============================================================================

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
            animation = tween(durationMillis = 15000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "mesh_phase"
    )

    val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(54.dp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .background(
                if (isDark) Color(0xFF070A12) else Color(0xFFEEF3FC)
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
                x = w * (0.20f + 0.13f * cos(phase)),
                y = h * (0.16f + 0.10f * sin(phase))
            )
            val orb2Center = Offset(
                x = w * (0.80f + 0.14f * sin(phase * 0.8f)),
                y = h * (0.36f + 0.12f * cos(phase * 0.9f))
            )
            val orb3Center = Offset(
                x = w * (0.34f + 0.16f * cos(phase * 1.1f + 1.5f)),
                y = h * (0.84f + 0.10f * sin(phase * 0.7f))
            )

            val alphaMain = if (isDark) 0.44f else 0.30f
            val alphaSub = if (isDark) 0.34f else 0.24f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryOrb.copy(alpha = alphaMain), Color.Transparent),
                    center = orb1Center,
                    radius = w * 0.68f
                ),
                center = orb1Center,
                radius = w * 0.68f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryOrb.copy(alpha = alphaSub), Color.Transparent),
                    center = orb2Center,
                    radius = w * 0.64f
                ),
                center = orb2Center,
                radius = w * 0.64f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF38BDF8).copy(alpha = alphaSub * 0.88f), Color.Transparent),
                    center = orb3Center,
                    radius = w * 0.60f
                ),
                center = orb3Center,
                radius = w * 0.60f
            )
        }
    }
}

/**
 * HOLD — Multi-layered Glisse / Liquid Glass surface with frosted translucent body,
 * top-left caustic sheen, subtle chromatic rim refraction, and crisp 1.dp specular border.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    tint: Color = MaterialTheme.colorScheme.surfaceVariant,
    tintAlpha: Float = 0.46f,
    borderWidth: Dp = 1.dp,
    highlightAlpha: Float = 0.56f,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val glassBase = if (isDark) {
        tint.copy(alpha = tintAlpha.coerceIn(0.08f, 0.88f))
    } else {
        Color.White.copy(alpha = (tintAlpha + 0.24f).coerceIn(0.45f, 0.88f))
    }

    // Directional caustic sheen (top-left bright specular reflection -> clear center -> subtle bottom bounce)
    val sheenBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.17f else 0.52f),
            Color.White.copy(alpha = if (isDark) 0.04f else 0.14f),
            Color.Transparent,
            tint.copy(alpha = if (isDark) 0.10f else 0.06f)
        )
    )

    // Glisse chromatic-edge specular rim
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = (highlightAlpha * 1.12f).coerceAtMost(0.92f)),
            Color(0xFFBAE6FD).copy(alpha = highlightAlpha * 0.36f),
            Color.White.copy(alpha = highlightAlpha * 0.16f),
            Color(0xFFC4B5FD).copy(alpha = highlightAlpha * 0.34f),
            Color.White.copy(alpha = highlightAlpha * 0.52f)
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

/**
 * PRESS — Refracting Liquid Glass Button that swells gently under press with spring physics
 * and luminous specular boost (inspired by bilalgursen/liquid-glass GlassButton).
 */
@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tinted: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.primary,
    shape: Shape = CircleShape,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 11.dp),
    content: @Composable RowScope.() -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            !enabled -> 0.98f
            pressed -> 1.045f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 480f),
        label = "glass_btn_scale"
    )
    val dynamicHighlight by animateFloatAsState(
        targetValue = if (pressed) 0.85f else 0.60f,
        animationSpec = tween(140),
        label = "glass_btn_highlight"
    )
    val dynamicTintAlpha = when {
        !enabled -> 0.14f
        tinted && pressed -> 0.44f
        tinted -> 0.32f
        pressed -> 0.24f
        else -> 0.16f
    }

    LiquidGlassSurface(
        modifier = modifier
            .scale(scale)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            ),
        shape = shape,
        tint = if (tinted) tint else MaterialTheme.colorScheme.surfaceVariant,
        tintAlpha = dynamicTintAlpha,
        highlightAlpha = dynamicHighlight,
        contentPadding = contentPadding
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content
        )
    }
}

/**
 * FLIP — Liquid Glass Switch whose knob swells into a clear refracting glass capsule
 * as it crosses the track with spring physics (inspired by bilalgursen/liquid-glass & Glisse).
 */
@Composable
fun LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    activeColor: Color = MaterialTheme.colorScheme.primary
) {
    val haptic = LocalHapticFeedback.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val density = LocalDensity.current

    val trackWidth = 54.dp
    val trackHeight = 32.dp
    val pad = 3.dp
    val knobHeight = trackHeight - pad * 2
    val knobWidth by animateDpAsState(
        targetValue = if (pressed) 32.dp else 26.dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 500f),
        label = "switch_knob_w"
    )
    val thumbFraction by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 440f),
        label = "switch_frac"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) activeColor.copy(alpha = 0.72f)
        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f),
        animationSpec = tween(220),
        label = "switch_track"
    )

    val maxTravelPx = with(density) { (trackWidth - knobWidth - pad * 2).toPx().coerceAtLeast(0f) }
    val offsetPx = (thumbFraction * maxTravelPx).roundToInt()

    Box(
        modifier = modifier
            .size(width = trackWidth, height = trackHeight)
            .clip(CircleShape)
            .background(trackColor)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = if (checked) 0.65f else 0.35f),
                        Color.White.copy(alpha = 0.12f)
                    )
                ),
                shape = CircleShape
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
            .padding(pad),
        contentAlignment = Alignment.CenterStart
    ) {
        // Refracting glass knob
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = if (isRtl) -offsetPx else offsetPx,
                        y = 0
                    )
                }
                .size(width = knobWidth, height = knobHeight)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (pressed) 0.82f else 0.96f),
                            Color.White.copy(alpha = if (pressed) 0.56f else 0.84f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.95f),
                            activeColor.copy(alpha = if (checked) 0.35f else 0.10f)
                        )
                    ),
                    shape = CircleShape
                )
        )
    }
}

/**
 * SLIDE — Liquid Glass Slider whose glass pill thumb opens into a wider refracting lens
 * while held or dragged (inspired by bilalgursen/liquid-glass RangeSlider).
 */
@Composable
fun LiquidGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    val thumbWidth by animateDpAsState(
        targetValue = if (isDragging) 38.dp else 26.dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 460f),
        label = "slider_thumb_w"
    )
    val thumbHeight by animateDpAsState(
        targetValue = if (isDragging) 28.dp else 22.dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 460f),
        label = "slider_thumb_h"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val totalWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
        val thumbWidthPx = with(density) { thumbWidth.toPx() }
        val usablePx = (totalWidthPx - thumbWidthPx).coerceAtLeast(1f)

        fun updateFromX(xPx: Float) {
            val rawFrac = if (isRtl) {
                1f - ((xPx - thumbWidthPx / 2f) / usablePx)
            } else {
                (xPx - thumbWidthPx / 2f) / usablePx
            }.coerceIn(0f, 1f)
            onValueChange(valueRange.start + rawFrac * span)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(valueRange, isRtl) {
                    detectTapGestures { offset ->
                        updateFromX(offset.x)
                    }
                }
                .pointerInput(valueRange, isRtl) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            updateFromX(offset.x)
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            updateFromX(change.position.x)
                        }
                    )
                },
            contentAlignment = Alignment.CenterStart
        ) {
            // Frosted track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.30f), CircleShape)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(accentColor.copy(alpha = 0.72f), accentColor)
                            )
                        )
                )
            }

            // Refracting glass lens thumb
            val offsetPx = (fraction * usablePx).roundToInt()
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = if (isRtl) -offsetPx else offsetPx,
                            y = 0
                        )
                    }
                    .size(width = thumbWidth, height = thumbHeight)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (isDragging) 0.74f else 0.94f),
                                Color.White.copy(alpha = if (isDragging) 0.42f else 0.78f)
                            )
                        )
                    )
                    .border(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.95f),
                                accentColor.copy(alpha = 0.55f),
                                Color.White.copy(alpha = 0.65f)
                            )
                        ),
                        shape = CircleShape
                    )
            )
        }
    }
}

/**
 * TYPE / FIND — Frosted Liquid Glass input field whose clear button pinches off as a
 * glass droplet when text is present and melts away when empty.
 */
@Composable
fun LiquidGlassInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    shape: Shape = RoundedCornerShape(20.dp)
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val placeholderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.52f)

    LiquidGlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        tint = MaterialTheme.colorScheme.surfaceVariant,
        tintAlpha = 0.36f,
        highlightAlpha = 0.52f,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(10.dp))
            }
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = placeholderColor,
                        maxLines = if (singleLine) 1 else minLines,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    minLines = minLines,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            AnimatedVisibility(
                visible = value.isNotEmpty(),
                enter = scaleIn(spring(dampingRatio = 0.58f, stiffness = 520f)) + fadeIn(tween(140)),
                exit = scaleOut(tween(120)) + fadeOut(tween(120))
            ) {
                Box(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                        .clickable { onValueChange("") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

/**
 * SHARE — Unified Liquid Glass button group housing related actions in one glass body.
 */
@Composable
fun LiquidGlassButtonGroup(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    content: @Composable RowScope.() -> Unit
) {
    LiquidGlassSurface(
        modifier = modifier,
        shape = shape,
        tint = MaterialTheme.colorScheme.surfaceVariant,
        tintAlpha = 0.46f,
        highlightAlpha = 0.58f,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            content = content
        )
    }
}

/**
 * FLOW — Luminous Liquid Glass pill badge with pulsing status dot.
 */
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
        tintAlpha = 0.18f,
        highlightAlpha = 0.48f,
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

/**
 * TRAVEL — Liquid Glass Segmented Tabs with a continuously sliding refracting GlassLens
 * that travels smoothly across tabs with spring physics (RTL & LTR aware).
 */
@Composable
fun LiquidGlassTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (options.isEmpty()) return
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val safeIndex = selectedIndex.coerceIn(0, options.lastIndex)

    val lensPosition by animateFloatAsState(
        targetValue = safeIndex.toFloat(),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "liquid_tabs_lens"
    )

    LiquidGlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        tintAlpha = 0.34f,
        highlightAlpha = 0.42f,
        contentPadding = PaddingValues(4.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
        ) {
            val slotWidth = maxWidth / options.size
            val slotWidthPx = with(density) { slotWidth.toPx() }
            val lensOffsetPx = (lensPosition * slotWidthPx).roundToInt()

            // Traveling GlassLens capsule
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = if (isRtl) -lensOffsetPx else lensOffsetPx,
                            y = 0
                        )
                    }
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.34f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.72f),
                                Color(0xFFBAE6FD).copy(alpha = 0.32f),
                                Color.White.copy(alpha = 0.18f)
                            )
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )
            )

            Row(modifier = Modifier.fillMaxSize()) {
                options.forEachIndexed { idx, label ->
                    val selected = idx == safeIndex
                    val textColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.66f),
                        animationSpec = tween(180),
                        label = "tab_text"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelect(idx) }
                            .padding(horizontal = 6.dp),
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
}

@Composable
fun LiquidGlassChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 480f),
        label = "chip_scale"
    )

    LiquidGlassSurface(
        modifier = modifier
            .scale(scale)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        shape = CircleShape,
        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        tintAlpha = if (selected) 0.32f else 0.24f,
        highlightAlpha = if (selected) 0.68f else 0.46f,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

/**
 * DRAG — Interactive Liquid Glass "Slide to Confirm" pill inspired by bilalgursen/liquid-glass.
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
            tintAlpha = 0.22f + 0.28f * animatedProgress,
            highlightAlpha = 0.60f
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
                                    accentColor.copy(alpha = 0.80f)
                                )
                            )
                        )
                        .border(1.2.dp, Color.White.copy(alpha = 0.75f), CircleShape)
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
        tintAlpha = 0.16f,
        highlightAlpha = 0.50f,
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
 * GLISSE — Floating iOS 26 Liquid Glass Tab Bar capsule with a continuously traveling
 * refracting glass lens across tabs (RTL & LTR aware).
 */
@Composable
fun GlisseFloatingTabBar(
    items: List<GlisseTabItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val selectedIdx = items.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)

    val animatedIndex by animateFloatAsState(
        targetValue = selectedIdx.toFloat(),
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 400f),
        label = "glisse_lens_pos"
    )

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        shape = CircleShape,
        tint = MaterialTheme.colorScheme.surfaceVariant,
        tintAlpha = 0.58f,
        highlightAlpha = 0.68f,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
        ) {
            val slotWidth = maxWidth / items.size
            val slotWidthPx = with(density) { slotWidth.toPx() }
            val lensOffsetPx = (animatedIndex * slotWidthPx).roundToInt()

            // Traveling Glisse refracting glass lens capsule
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = if (isRtl) -lensOffsetPx else lensOffsetPx,
                            y = 0
                        )
                    }
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.34f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.78f),
                                Color(0xFFBAE6FD).copy(alpha = 0.36f),
                                Color.White.copy(alpha = 0.22f)
                            )
                        ),
                        shape = CircleShape
                    )
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val selected = item.id == selectedId
                    val tintColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.64f)
                        },
                        animationSpec = tween(200),
                        label = "glisse_tab_tint"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.08f else 0.96f,
                        animationSpec = spring(dampingRatio = 0.60f, stiffness = 460f),
                        label = "glisse_icon_scale"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(item.id)
                            }
                            .padding(horizontal = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = tintColor,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .scale(iconScale)
                                )
                                if (item.badgeCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 7.dp, y = (-4).dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.error)
                                            .border(0.8.dp, Color.White.copy(alpha = 0.7f), CircleShape)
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
                            Text(
                                text = item.label,
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f),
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


/**
 * Native Floating Tab Bar inspired by @beui-pro/native-tab-bar & iOS 26 Liquid Glass:
 * - Floating frosted glass dock with crisp specular rim & soft elevation shadow
 * - Active tab smoothly expands with spring physics into a luminous labeled pill
 * - Inactive tabs remain clean, spacious icons (zero truncated labels)
 * - Supports both tap and native horizontal drag-to-scrub switching (RTL & LTR aware)
 */
@Composable
fun BeuiNativeTabBar(
    items: List<GlisseTabItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .shadow(
                    elevation = if (isDark) 18.dp else 10.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.35f),
                    spotColor = Color.Black.copy(alpha = 0.45f)
                )
        ) {
            val totalWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }

            fun selectAtX(xPx: Float) {
                val frac = (xPx / totalWidthPx).coerceIn(0f, 0.999f)
                val logicalFrac = if (isRtl) 1f - frac else frac
                val targetIdx = (logicalFrac * items.size).toInt().coerceIn(0, items.lastIndex)
                val target = items[targetIdx]
                if (target.id != selectedId) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(target.id)
                }
            }

            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(items, selectedId, isRtl, totalWidthPx) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            selectAtX(change.position.x)
                        }
                    },
                shape = CircleShape,
                tint = if (isDark) Color(0xFF1F1B18) else Color.White,
                tintAlpha = if (isDark) 0.78f else 0.86f,
                borderWidth = 1.dp,
                highlightAlpha = if (isDark) 0.52f else 0.72f,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    items.forEach { item ->
                        val selected = item.id == selectedId
                        val interactionSource = remember { MutableInteractionSource() }
                        val pressed by interactionSource.collectIsPressedAsState()

                        val pillScale by animateFloatAsState(
                            targetValue = if (pressed) 0.94f else 1f,
                            animationSpec = spring(dampingRatio = 0.60f, stiffness = 500f),
                            label = "beui_tab_press"
                        )
                        val iconTint by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f)
                            },
                            animationSpec = tween(180),
                            label = "beui_tab_tint"
                        )

                        Box(
                            modifier = Modifier
                                .scale(pillScale)
                                .fillMaxHeight()
                                .animateContentSize(
                                    animationSpec = spring(dampingRatio = 0.74f, stiffness = 420f)
                                )
                                .clip(CircleShape)
                                .then(
                                    if (selected) {
                                        Modifier
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(
                                                        MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.28f else 0.20f),
                                                        MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.14f else 0.10f)
                                                    )
                                                )
                                            )
                                            .border(
                                                width = 1.dp,
                                                brush = Brush.linearGradient(
                                                    listOf(
                                                        Color.White.copy(alpha = if (isDark) 0.55f else 0.85f),
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                                        Color.White.copy(alpha = 0.18f)
                                                    )
                                                ),
                                                shape = CircleShape
                                            )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null
                                ) {
                                    if (!selected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onSelect(item.id)
                                }
                                .padding(horizontal = if (selected) 15.dp else 12.dp),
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
                                        tint = iconTint,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    if (item.badgeCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .offset(x = 7.dp, y = (-4).dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.error)
                                                .border(0.8.dp, Color.White.copy(alpha = 0.75f), CircleShape)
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
                                AnimatedVisibility(
                                    visible = selected,
                                    enter = expandHorizontally(
                                        animationSpec = spring(dampingRatio = 0.76f, stiffness = 420f)
                                    ) + fadeIn(tween(160)),
                                    exit = shrinkHorizontally(tween(140)) + fadeOut(tween(100))
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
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
}
