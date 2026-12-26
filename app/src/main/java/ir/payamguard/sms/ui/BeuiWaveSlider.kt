package ir.payamguard.sms.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt

@Composable
fun BeuiWaveSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..100f,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    soundEnabled: Boolean = true,
    barCount: Int = 37,
    onValueChangeFinished: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isDark = BeuiSettingsTokens.isDark()
    val scope = rememberCoroutineScope()

    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
    val latestSound by rememberUpdatedState(soundEnabled)
    val latestEnabled by rememberUpdatedState(enabled)

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    var isPressed by remember { mutableStateOf(false) }
    var lastTickBar by remember { mutableIntStateOf((fraction * (barCount - 1)).roundToInt()) }

    val waveBoost by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 360f),
        label = "wave_slider_boost"
    )
    val focalFracAnim = remember { Animatable(fraction) }

    LaunchedEffect(fraction, isPressed) {
        if (isPressed) {
            focalFracAnim.snapTo(fraction)
        } else {
            focalFracAnim.animateTo(
                targetValue = fraction,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f)
            )
        }
    }

    fun updateFromRawX(rawX: Float) {
        if (!latestEnabled) return
        val w = trackWidthPx.coerceAtLeast(1f)
        val physicalFrac = (rawX / w).coerceIn(0f, 1f)
        val logicalFrac = if (isRtl) (1f - physicalFrac) else physicalFrac
        val nextVal = (valueRange.start + logicalFrac * span)
            .coerceIn(valueRange.start, valueRange.endInclusive)

        val currentBar = (logicalFrac * (barCount - 1)).roundToInt().coerceIn(0, barCount - 1)
        if (currentBar != lastTickBar) {
            lastTickBar = currentBar
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            if (latestSound) {
                SoundEffectsManager.play(context, AmessagesSound.WHEEL_TICK)
            }
        }
        latestOnChange(nextVal)
    }

    val accent = BeuiSettingsTokens.activeAccent()
    val accentSecondary = LocalAppPaletteTokens.current.accentSecondary
    val inactiveBarCol = if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.14f)
    val thumbGlowCol = accent.copy(alpha = if (isDark) 0.34f else 0.24f)
    val disabledAlpha = if (enabled) 1f else 0.42f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(valueRange, isRtl, enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    isPressed = true
                    updateFromRawX(offset.x)
                    scope.launch {
                        isPressed = false
                        latestOnFinished()
                    }
                }
            }
            .pointerInput(valueRange, isRtl, enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isPressed = true
                        updateFromRawX(offset.x)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        updateFromRawX(change.position.x)
                    },
                    onDragEnd = {
                        isPressed = false
                        SoundEffectsManager.cancelPendingTicks()
                        latestOnFinished()
                    },
                    onDragCancel = {
                        isPressed = false
                        SoundEffectsManager.cancelPendingTicks()
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 2f || h <= 2f || barCount < 2) return@Canvas

            val padX = 5.dp.toPx()
            val usableW = (w - padX * 2f).coerceAtLeast(1f)
            val step = usableW / (barCount - 1).toFloat()
            val centerY = h * 0.5f

            val baseBarW = (step * 0.44f).coerceIn(2.dp.toPx(), 3.4.dp.toPx())
            val minBarH = 11.dp.toPx()
            val restPeakH = 21.dp.toPx()
            val activePeakH = 34.dp.toPx()

            val focalLogical = focalFracAnim.value.coerceIn(0f, 1f)
            val thumbPhysicalX = padX + (if (isRtl) (1f - focalLogical) else focalLogical) * usableW

            if (waveBoost > 0.02f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(thumbGlowCol.copy(alpha = thumbGlowCol.alpha * waveBoost), Color.Transparent),
                        center = Offset(thumbPhysicalX, centerY),
                        radius = 28.dp.toPx()
                    ),
                    radius = 28.dp.toPx(),
                    center = Offset(thumbPhysicalX, centerY)
                )
            }

            for (i in 0 until barCount) {
                val logicalFrac = i.toFloat() / (barCount - 1).toFloat()
                val physFrac = if (isRtl) (1f - logicalFrac) else logicalFrac
                val bx = padX + physFrac * usableW

                val dist = abs(logicalFrac - focalLogical)
                val sigma = 0.068f + 0.052f * waveBoost
                val gauss = exp(-((dist * dist) / (2f * sigma * sigma)).toDouble()).toFloat()

                val ripple = if (waveBoost > 0.01f && dist < 0.24f) {
                    (cos(dist * 34f) * 0.14f * (1f - dist / 0.24f) * waveBoost).coerceAtLeast(0f)
                } else 0f

                val peakH = restPeakH + (activePeakH - restPeakH) * waveBoost
                val barH = (minBarH + (peakH - minBarH) * (gauss + ripple).coerceIn(0f, 1.1f))
                    .coerceAtMost(h - 2.dp.toPx())

                val isFilled = logicalFrac <= (fraction + 0.008f)
                val isThumbBar = dist < (0.52f / (barCount - 1).toFloat())

                val barColor = when {
                    isThumbBar -> if (isDark) Color.White else accent
                    isFilled -> lerp(accent, accentSecondary, logicalFrac * 0.65f)
                        .copy(alpha = (0.78f + 0.22f * gauss) * disabledAlpha)
                    else -> lerp(inactiveBarCol, accent.copy(alpha = 0.45f), gauss * waveBoost * 0.65f)
                        .copy(alpha = (inactiveBarCol.alpha + gauss * 0.25f * waveBoost).coerceIn(0f, 1f) * disabledAlpha)
                }

                val barW = if (isThumbBar) (baseBarW * (1.28f + 0.18f * waveBoost)) else baseBarW
                val topY = centerY - barH * 0.5f

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(bx - barW * 0.5f, topY),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f)
                )
            }
        }
    }
}

@Composable
fun BeuiWaveSliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueText: String? = null,
    enabled: Boolean = true,
    soundEnabled: Boolean = true,
    onValueChangeFinished: () -> Unit = {}
) {
    val (parsedLabel, parsedValue) = remember(title, valueText) {
        if (valueText != null) {
            title to valueText
        } else {
            val sepIdx = title.lastIndexOf(':')
            if (sepIdx > 0 && sepIdx < title.lastIndex) {
                title.substring(0, sepIdx).trim() to title.substring(sepIdx + 1).trim()
            } else {
                title to ""
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = parsedLabel,
                color = BeuiSettingsTokens.primaryInk(),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium
            )
            if (parsedValue.isNotEmpty()) {
                Text(
                    text = parsedValue,
                    color = BeuiSettingsTokens.activeAccent(),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        BeuiWaveSlider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            enabled = enabled,
            soundEnabled = soundEnabled,
            onValueChangeFinished = onValueChangeFinished
        )
    }
}
