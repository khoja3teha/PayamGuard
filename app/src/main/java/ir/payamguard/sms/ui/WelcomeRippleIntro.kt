package ir.payamguard.sms.ui

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * First-launch cinematic liquid-ripple welcome sequence shown immediately after the user
 * sets Amessages as their default SMS app.
 */
@Composable
fun AmessagesWelcomeRippleIntro(
    appName: String = "Amessages",
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val timelineSec = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        timelineSec.snapTo(0f)
        timelineSec.animateTo(5.15f, tween(durationMillis = 5150, easing = LinearEasing))
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        SoundEffectsManager.play(context, AmessagesSound.STAR_POP)
        timelineSec.animateTo(8.50f, tween(durationMillis = 3350, easing = LinearEasing))
        delay(60)
        onFinished()
    }

    val t = timelineSec.value

    val screenAlpha = when {
        t < 0.45f -> smoothStep(0f, 0.45f, t)
        t > 7.75f -> 1f - smoothStep(7.75f, 8.45f, t)
        else -> 1f
    }.coerceIn(0f, 1f)

    val helloAlpha = when {
        t < 0.65f -> 0f
        t < 1.35f -> smoothStep(0.65f, 1.35f, t)
        t < 2.15f -> 1f
        t < 2.75f -> 1f - smoothStep(2.15f, 2.75f, t)
        else -> 0f
    }
    val helloOffsetY = when {
        t < 1.35f -> (1f - smoothStep(0.65f, 1.35f, t)) * 14f
        t > 2.15f -> -smoothStep(2.15f, 2.75f, t) * 14f
        else -> 0f
    }

    val welcomeAlpha = when {
        t < 2.80f -> 0f
        t < 3.45f -> smoothStep(2.80f, 3.45f, t)
        t < 4.40f -> 1f
        t < 5.05f -> 1f - smoothStep(4.40f, 5.05f, t)
        else -> 0f
    }
    val welcomeOffsetY = when {
        t < 3.45f -> (1f - smoothStep(2.80f, 3.45f, t)) * 14f
        t > 4.40f -> -smoothStep(4.40f, 5.05f, t) * 10f
        else -> 0f
    }

    val rippleElapsed = (t - 5.05f).coerceAtLeast(0f)
    val brandAlpha = when {
        t < 5.45f -> 0f
        t < 6.45f -> smoothStep(5.45f, 6.45f, t)
        t < 7.60f -> 1f
        t < 8.20f -> 1f - smoothStep(7.60f, 8.20f, t)
        else -> 0f
    }
    val brandScale = if (t < 5.45f) 0.92f else 0.92f + 0.08f * smoothStep(5.45f, 6.65f, t)
    val brandBlurDp = if (t < 5.45f) 10f else (1f - smoothStep(5.45f, 6.40f, t)) * 9f
    val bottomGlowBoost = 0.55f + 0.45f * smoothStep(0.5f, 2.2f, t) - 0.25f * smoothStep(7.6f, 8.4f, t)

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = screenAlpha }
            .background(Color(0xFF071118))
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        if (timelineSec.value > 1.5f) onFinished()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas
            val maxDim = maxOf(w, h)
            val cx = w * 0.5f
            val cy = h * 0.5f

            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFF060E14),
                        0.45f to Color(0xFF0A1620),
                        0.82f to Color(0xFF0D202E),
                        1.00f to Color(0xFF102839)
                    )
                )
            )

            val glowAlpha = bottomGlowBoost.coerceIn(0f, 1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFF285C7A).copy(alpha = 0.44f * glowAlpha),
                        0.38f to Color(0xFF173D54).copy(alpha = 0.26f * glowAlpha),
                        0.72f to Color(0xFF0C2232).copy(alpha = 0.10f * glowAlpha),
                        1.00f to Color.Transparent
                    ),
                    center = Offset(cx, h * 0.96f),
                    radius = w * 0.88f
                ),
                radius = w * 0.88f,
                center = Offset(cx, h * 0.96f)
            )

            if (rippleElapsed > 0.001f && rippleElapsed < 3.4f) {
                val lightDir = Offset(0.55f, 0.83f)

                if (rippleElapsed < 1.15f) {
                    val dropP = (rippleElapsed / 1.15f).coerceIn(0f, 1f)
                    val dropEnv = sin(dropP * PI).toFloat()
                    val dropR = w * (0.04f + 0.18f * dropP)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF02070B).copy(alpha = 0.72f * dropEnv), Color(0xFF040D14).copy(alpha = 0.32f * dropEnv), Color.Transparent),
                            center = Offset(cx - dropR * 0.12f, cy - dropR * 0.12f),
                            radius = dropR * 1.15f
                        ),
                        radius = dropR * 1.15f,
                        center = Offset(cx - dropR * 0.12f, cy - dropR * 0.12f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF4F8CAF).copy(alpha = 0.42f * dropEnv), Color(0xFF23526E).copy(alpha = 0.18f * dropEnv), Color.Transparent),
                            center = Offset(cx + dropR * 0.16f, cy + dropR * 0.16f),
                            radius = dropR * 0.75f
                        ),
                        radius = dropR * 0.75f,
                        center = Offset(cx + dropR * 0.16f, cy + dropR * 0.16f)
                    )
                }

                val waveDelays = floatArrayOf(0.00f, 0.36f, 0.78f)
                val waveWeights = floatArrayOf(1.00f, 0.78f, 0.52f)
                val waveSpeeds = floatArrayOf(0.46f, 0.41f, 0.36f)

                for (i in waveDelays.indices) {
                    val wt = rippleElapsed - waveDelays[i]
                    if (wt <= 0f) continue
                    val p = (wt / 2.45f).coerceIn(0f, 1f)
                    val env = (sin(minOf(p * 3.5f, 1f) * PI * 0.5).toFloat()) * exp(-wt * 0.92).toFloat() * waveWeights[i]
                    if (env < 0.01f) continue

                    val radius = (wt * maxDim * waveSpeeds[i]).coerceAtLeast(6.dp.toPx())
                    val bandWidth = (28.dp.toPx() + radius * 0.14f).coerceAtMost(78.dp.toPx())
                    val shift = bandWidth * 0.34f

                    drawCircle(
                        color = Color(0xFF02070C).copy(alpha = 0.54f * env),
                        radius = radius + shift * 0.35f,
                        center = Offset(cx - lightDir.x * shift, cy - lightDir.y * shift),
                        style = Stroke(width = bandWidth * 0.85f)
                    )

                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF0A1C29).copy(alpha = 0.16f * env), Color(0xFF285875).copy(alpha = 0.42f * env), Color(0xFF538EAD).copy(alpha = 0.52f * env)),
                            start = Offset(cx - radius, cy - radius),
                            end = Offset(cx + radius, cy + radius)
                        ),
                        radius = radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = bandWidth * 0.62f)
                    )

                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, Color(0xFF3E7899).copy(alpha = 0.32f * env), Color(0xFF7CB7D4).copy(alpha = 0.44f * env)),
                            start = Offset(cx - radius * 0.85f, cy - radius * 0.85f),
                            end = Offset(cx + radius * 0.85f, cy + radius * 0.85f)
                        ),
                        radius = (radius - bandWidth * 0.10f).coerceAtLeast(2f),
                        center = Offset(cx + lightDir.x * shift * 0.55f, cy + lightDir.y * shift * 0.55f),
                        style = Stroke(width = bandWidth * 0.24f)
                    )
                }

                if (rippleElapsed > 0.75f) {
                    val wakeP = ((rippleElapsed - 0.75f) / 2.2f).coerceIn(0f, 1f)
                    val wakeEnv = sin(wakeP * PI).toFloat() * 0.48f
                    val wakeCx = cx + w * 0.12f * cos((wakeP * PI).toDouble()).toFloat() + w * 0.08f
                    val wakeCy = cy + h * 0.14f + h * 0.22f * wakeP
                    val wakeR = w * (0.22f + 0.16f * wakeP)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF427A9B).copy(alpha = wakeEnv * 0.42f), Color(0xFF1A435B).copy(alpha = wakeEnv * 0.22f), Color.Transparent),
                            center = Offset(wakeCx, wakeCy),
                            radius = wakeR
                        ),
                        radius = wakeR,
                        center = Offset(wakeCx, wakeCy)
                    )
                }
            }
        }

        if (helloAlpha > 0.005f) {
            Text(
                text = "Hello!", color = Color(0xFFD5E1EB), fontSize = 26.sp, fontWeight = FontWeight.Medium,
                letterSpacing = 0.2.sp, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp).graphicsLayer { alpha = helloAlpha; translationY = helloOffsetY }
            )
        }

        if (welcomeAlpha > 0.005f) {
            Text(
                text = "Welcome to", color = Color(0xFFD5E1EB), fontSize = 26.sp, fontWeight = FontWeight.Medium,
                letterSpacing = 0.2.sp, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp).graphicsLayer { alpha = welcomeAlpha; translationY = welcomeOffsetY }
            )
        }

        if (brandAlpha > 0.005f) {
            val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && brandBlurDp > 0.25f) Modifier.blur(brandBlurDp.dp) else Modifier
            Text(
                text = appName, color = Color(0xFFEAF2F8), fontSize = 34.sp, fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp).then(blurMod).graphicsLayer { alpha = brandAlpha; scaleX = brandScale; scaleY = brandScale }
            )
        }
    }
}

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
