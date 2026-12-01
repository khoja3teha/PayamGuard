package ir.payamguard.sms.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class MetalPreset {
    CHROMATIC, SILVER, GOLD
}

/**
 * Native Jetpack Compose liquid-metal button inspired by Libraries.dev metal-fx:
 * - Real-time wandering metallic halo (chromatic / silver / gold)
 * - Soft ambient outer glow
 * - Optional innerShadow top specular rim
 * - Tactile press dent animation
 */
@Composable
fun MetalCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    preset: MetalPreset = MetalPreset.CHROMATIC,
    strength: Float = 1f,
    innerShadow: Boolean = true,
    isDark: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.91f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "metal_press_dent"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "metal_halo")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "metal_angle"
    )

    val ringColors = remember(preset, isDark) {
        when (preset) {
            MetalPreset.CHROMATIC -> if (isDark) {
                listOf(
                    Color(0xFF60A5FA), // Electric Blue
                    Color(0xFFC084FC), // Chrome Violet
                    Color(0xFFF472B6), // Iridescent Pink
                    Color(0xFFFDE68A), // Warm Specular
                    Color(0xFF34D399), // Mint Chrome
                    Color(0xFF38BDF8), // Cyan
                    Color(0xFF60A5FA)
                )
            } else {
                listOf(
                    Color(0xFF2563EB),
                    Color(0xFF9333EA),
                    Color(0xFFDB2777),
                    Color(0xFFD97706),
                    Color(0xFF059669),
                    Color(0xFF0284C7),
                    Color(0xFF2563EB)
                )
            }
            MetalPreset.SILVER -> listOf(
                Color(0xFFFFFFFF),
                Color(0xFF94A3B8),
                Color(0xFFE2E8F0),
                Color(0xFF475569),
                Color(0xFFF8FAFC),
                Color(0xFF64748B),
                Color(0xFFFFFFFF)
            )
            MetalPreset.GOLD -> listOf(
                Color(0xFFFFFBEB),
                Color(0xFFF59E0B),
                Color(0xFFFDE68A),
                Color(0xFF92400E),
                Color(0xFFFBBF24),
                Color(0xFFB45309),
                Color(0xFFFFFBEB)
            )
        }
    }

    val coreDark = if (isDark) Color(0xFF1D1A18) else Color(0xFFF1F5F9)
    val coreHighlight = if (isDark) Color(0xFF322C28) else Color(0xFFFFFFFF)
    val glowAlpha = (0.38f * strength).coerceIn(0f, 0.7f)

    Box(
        modifier = modifier
            .size(size + 10.dp)
            .scale(pressScale),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val btnRadius = size.toPx() / 2f
            val rad = (angle * PI / 180.0)
            val haloOffset = Offset(
                x = cx + (cos(rad) * btnRadius * 0.35f).toFloat(),
                y = cy + (sin(rad) * btnRadius * 0.35f).toFloat()
            )

            // 1. Wandering outer halo glow
            if (strength > 0.05f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ringColors[0].copy(alpha = glowAlpha),
                            ringColors[2].copy(alpha = glowAlpha * 0.55f),
                            Color.Transparent
                        ),
                        center = haloOffset,
                        radius = btnRadius * 1.45f
                    ),
                    radius = btnRadius * 1.45f,
                    center = Offset(cx, cy)
                )
            }

            // 2. Metallic core body
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(coreHighlight, coreDark),
                    center = Offset(cx - btnRadius * 0.25f, cy - btnRadius * 0.3f),
                    radius = btnRadius * 1.35f
                ),
                radius = btnRadius,
                center = Offset(cx, cy)
            )

            // 3. Liquid-metal rotating chromatic ring
            rotate(degrees = angle, pivot = Offset(cx, cy)) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = ringColors,
                        center = Offset(cx, cy)
                    ),
                    radius = btnRadius - 1.5.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.6.dp.toPx())
                )
            }

            // 4. innerShadow top light rim
            if (innerShadow) {
                drawCircle(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.42f else 0.75f),
                            Color.Transparent,
                            Color.Black.copy(alpha = if (isDark) 0.35f else 0.12f)
                        ),
                        startY = cy - btnRadius,
                        endY = cy + btnRadius
                    ),
                    radius = btnRadius - 3.2.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }
        }

        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}
