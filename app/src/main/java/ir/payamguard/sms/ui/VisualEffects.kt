package ir.payamguard.sms.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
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

/**
 * Native Jetpack Compose BorderBeam effect inspired by Libraries.dev border-beam.
 * Rides an animated glowing beam around the border of any card, popup, or input box.
 */
@Composable
fun BorderBeamBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    colorVariant: String = "COLORFUL", // "COLORFUL", "OCEAN", "SUNSET", "MONO"
    strength: Float = 0.75f,
    active: Boolean = true,
    strokeWidth: Dp = 1.8.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "border_beam")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "beam_angle"
    )

    val colors = remember(colorVariant, strength) {
        val a = strength.coerceIn(0.2f, 1f)
        when (colorVariant) {
            "OCEAN" -> listOf(
                Color.Transparent,
                Color(0xFF38BDF8).copy(alpha = a),
                Color(0xFF818CF8).copy(alpha = a),
                Color(0xFF2DD4BF).copy(alpha = a * 0.8f),
                Color.Transparent,
                Color.Transparent
            )
            "SUNSET" -> listOf(
                Color.Transparent,
                Color(0xFFF59E0B).copy(alpha = a),
                Color(0xFFFB7185).copy(alpha = a),
                Color(0xFFF6B889).copy(alpha = a * 0.9f),
                Color.Transparent,
                Color.Transparent
            )
            "MONO" -> listOf(
                Color.Transparent,
                Color.White.copy(alpha = a * 0.9f),
                Color(0xFFCBD5E1).copy(alpha = a * 0.5f),
                Color.Transparent,
                Color.Transparent
            )
            else -> listOf(
                Color.Transparent,
                Color(0xFF38BDF8).copy(alpha = a),
                Color(0xFFC084FC).copy(alpha = a),
                Color(0xFFF472B6).copy(alpha = a),
                Color(0xFFFBBF24).copy(alpha = a * 0.85f),
                Color.Transparent,
                Color.Transparent
            )
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .drawWithContent {
                drawContent()
                if (active) {
                    val cr = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
                    val sw = strokeWidth.toPx()
                    rotate(degrees = angle, pivot = center) {
                        drawRoundRect(
                            brush = Brush.sweepGradient(colors = colors, center = center),
                            cornerRadius = cr,
                            style = Stroke(width = sw)
                        )
                    }
                }
            },
        content = content
    )
}

/**
 * Native Jetpack Compose VoiceListeningOrb inspired by Libraries.dev thinking-orbs (state="listening").
 * Audio-reactive pulsing liquid orb with harmonic sound rings.
 */
@Composable
fun VoiceListeningOrb(
    rmsLevel: Float,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    isLocked: Boolean = false
) {
    val infiniteTransition = rememberInfiniteTransition(label = "voice_orb")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_phase"
    )
    val spin by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_spin"
    )

    val amp = rmsLevel.coerceIn(0f, 1f)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val baseR = this.size.minDimension * 0.28f

            // Outer harmonic sound-wave rings
            for (i in 1..3) {
                val wave = ((sin(phase + i * 1.4f) + 1f) / 2f)
                val r = baseR * (1.05f + i * 0.26f + amp * 0.28f * wave)
                val alpha = (0.38f - i * 0.09f) * (0.65f + 0.35f * amp)
                drawCircle(
                    color = if (isLocked) Color(0xFF34D399).copy(alpha = alpha)
                    else Color(0xFF38BDF8).copy(alpha = alpha),
                    radius = r.coerceAtMost(this.size.minDimension / 2f),
                    center = Offset(cx, cy),
                    style = Stroke(width = (2.2f - i * 0.4f).dp.toPx())
                )
            }

            // Liquid glowing orb core
            val coreShiftX = cos(phase) * baseR * 0.25f
            val coreShiftY = sin(phase) * baseR * 0.25f
            rotate(degrees = spin, pivot = Offset(cx, cy)) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = if (isLocked) listOf(
                            Color(0xFFA7F3D0),
                            Color(0xFF10B981),
                            Color(0xFF065F46)
                        ) else listOf(
                            Color(0xFFE0F2FE),
                            Color(0xFF38BDF8),
                            Color(0xFFA855F7),
                            Color(0xFFEC4899)
                        ),
                        center = Offset(cx + coreShiftX, cy + coreShiftY),
                        radius = baseR * 1.35f
                    ),
                    radius = baseR * (0.95f + amp * 0.22f),
                    center = Offset(cx, cy)
                )
            }
        }
    }
}
