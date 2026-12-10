package ir.payamguard.sms.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Native Jetpack Compose Canvas port of Libraries.dev VoiceRingKit (.ring glassy spectrum style):
 * Parameters matched to spec: rings = 6, lean = 0.91, ringGap = 0.02, deform = 1.45, halo = 0.5, radius = 0.56.
 * Reacts smoothly to real-time microphone rmsLevel (0f..1f) with fluid harmonic deformation and luminous halo.
 */
@Composable
fun LibrariesDevVoiceRing(
    rmsLevel: Float,
    isListening: Boolean,
    size: Dp = 240.dp,
    modifier: Modifier = Modifier
) {
    val smoothLevel by animateFloatAsState(
        targetValue = if (isListening) rmsLevel.coerceIn(0f, 1f) else 0.04f,
        animationSpec = tween(durationMillis = 95),
        label = "voice_ring_level"
    )
    val infinite = rememberInfiniteTransition(label = "voice_ring_phase")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "voice_ring_t"
    )
    val secondaryPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "voice_ring_t2"
    )

    val spectrumColors = remember {
        listOf(
            Color(0xFF38BDF8), // Sky cyan
            Color(0xFF60A5FA), // Luminous blue
            Color(0xFF818CF8), // Indigo
            Color(0xFFC084FC), // Violet
            Color(0xFFF472B6), // Rose
            Color(0xFF34D399)  // Mint
        )
    }

    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val minDim = minOf(this.size.width, this.size.height)

        val baseRadiusFrac = 0.56f
        val ringCount = 6
        val ringGap = 0.02f
        val lean = 0.91f
        val deformStrength = 1.45f
        val haloAlpha = (0.28f + smoothLevel * 0.28f).coerceIn(0.18f, 0.55f)

        val coreRadius = (minDim * 0.5f) * baseRadiusFrac * (0.94f + smoothLevel * 0.14f)

        // 1. Soft atmospheric radial halo behind the glassy ribbon
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF38BDF8).copy(alpha = haloAlpha * 0.85f),
                    Color(0xFF6366F1).copy(alpha = haloAlpha * 0.45f),
                    Color(0xFF0A84FF).copy(alpha = haloAlpha * 0.14f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = minDim * (0.48f + smoothLevel * 0.08f)
            ),
            radius = minDim * 0.50f,
            center = Offset(cx, cy)
        )

        // 2. Subtle translucent inner glass orb body
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF60A5FA).copy(alpha = 0.18f + smoothLevel * 0.12f),
                    Color(0xFF1D4ED8).copy(alpha = 0.24f),
                    Color(0xFF0F172A).copy(alpha = 0.36f)
                ),
                center = Offset(cx - coreRadius * 0.18f, cy - coreRadius * 0.22f),
                radius = coreRadius * 1.15f
            ),
            radius = coreRadius * 0.96f,
            center = Offset(cx, cy)
        )

        // 3. Six layered fluid-deforming glassy spectrum ribbons
        val steps = 96
        for (ringIdx in 0 until ringCount) {
            val ringProgress = ringIdx.toFloat() / ringCount.toFloat()
            val radiusOffset = (ringIdx - ringCount / 2f) * (minDim * ringGap)
            val rBase = coreRadius + radiusOffset
            val ringPhase = phase * (1f + ringIdx * 0.14f) + ringIdx * 0.85f
            val amp = (minDim * 0.014f) + (smoothLevel * minDim * 0.052f * deformStrength * (0.65f + ringProgress * 0.55f))

            val path = Path()
            for (s in 0..steps) {
                val theta = (s.toFloat() / steps.toFloat()) * (2.0 * PI).toFloat()
                val harmonic1 = sin(theta * 2f + ringPhase) * 0.52f
                val harmonic2 = cos(theta * 3f - secondaryPhase + ringIdx * 0.6f) * 0.32f
                val harmonic3 = sin(theta * 5f + ringPhase * 1.3f) * 0.16f
                val wave = (harmonic1 + harmonic2 + harmonic3) * amp

                val r = rBase + wave
                // Slight elliptical tilt matching lean = 0.91
                val x = cx + cos(theta) * r
                val y = cy + sin(theta) * r * (lean + (1f - lean) * (0.5f + 0.5f * sin(ringPhase)))
                if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()

            val c1 = spectrumColors[ringIdx % spectrumColors.size]
            val c2 = spectrumColors[(ringIdx + 2) % spectrumColors.size]
            val c3 = spectrumColors[(ringIdx + 4) % spectrumColors.size]

            val strokeAlpha = if (isListening) {
                (0.42f + (1f - ringProgress) * 0.42f + smoothLevel * 0.16f).coerceIn(0.25f, 0.95f)
            } else {
                0.28f + (1f - ringProgress) * 0.18f
            }

            // Outer glow pass
            drawPath(
                path = path,
                brush = Brush.sweepGradient(
                    colors = listOf(
                        c1.copy(alpha = strokeAlpha * 0.32f),
                        c2.copy(alpha = strokeAlpha * 0.36f),
                        c3.copy(alpha = strokeAlpha * 0.28f),
                        c1.copy(alpha = strokeAlpha * 0.32f)
                    ),
                    center = Offset(cx, cy)
                ),
                style = Stroke(
                    width = (7.5f + smoothLevel * 5f).dp.toPx() * 0.45f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Crisp glassy ribbon core
            drawPath(
                path = path,
                brush = Brush.sweepGradient(
                    colors = listOf(
                        c1.copy(alpha = strokeAlpha),
                        Color.White.copy(alpha = (strokeAlpha * 0.85f).coerceAtMost(0.92f)),
                        c2.copy(alpha = strokeAlpha),
                        c3.copy(alpha = strokeAlpha * 0.85f),
                        c1.copy(alpha = strokeAlpha)
                    ),
                    center = Offset(cx, cy)
                ),
                style = Stroke(
                    width = (1.6f + (1f - ringProgress) * 1.4f + smoothLevel * 0.9f).dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

/**
 * Semi-transparent blurred Voice Typing overlay matching voice-mode-dark.3515b33ef7.mp4:
 * - Translucent scrim over blurred chat so user stays grounded in the conversation
 * - Top title + live timer
 * - Center LibrariesDevVoiceRing reacting live to microphone RMS
 * - Status + live interim transcription
 * - Bottom 3 circular controls (Auto-Correct CC, Red Close X, Pause/Resume Mic)
 * - Persistent message input box at the bottom so all recognized words appear directly in it
 */
@Composable
fun VoiceTypingModeOverlay(
    visible: Boolean,
    isListening: Boolean,
    rmsLevel: Float,
    interimText: String,
    languageTag: String,
    isDarkTheme: Boolean,
    isEnglish: Boolean,
    autoCorrectEnabled: Boolean,
    inputField: TextFieldValue,
    inputHint: String,
    onInputChange: (TextFieldValue) -> Unit,
    onToggleAutoCorrect: () -> Unit,
    onTogglePauseResume: () -> Unit,
    onLaunchSystemVoice: () -> Unit,
    onSend: () -> Unit,
    onClose: () -> Unit
) {
    if (visible) {
        BackHandler(enabled = true) { onClose() }
    }

    var elapsedSeconds by remember(visible) { mutableIntStateOf(0) }
    LaunchedEffect(visible, isListening) {
        while (visible && isListening) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(160))
    ) {
        // Translucent backdrop so the blurred chat behind remains softly visible
        val scrimBg = if (isDarkTheme) {
            Color(0xFF0E0D0C).copy(alpha = 0.72f)
        } else {
            Color(0xFFF8FAFC).copy(alpha = 0.80f)
        }
        val primaryText = if (isDarkTheme) Color.White else Color(0xFF111827)
        val secondaryText = if (isDarkTheme) Color(0xFFB4B4BC) else Color(0xFF4B5563)
        val btnBg = if (isDarkTheme) Color(0xFF23262C).copy(alpha = 0.92f) else Color(0xFFE5E7EB)
        val btnActiveBg = Color(0xFF253852)
        val composerBg = if (isDarkTheme) Color(0xFF1E1A17).copy(alpha = 0.95f) else Color.White.copy(alpha = 0.96f)
        val composerBorder = if (isDarkTheme) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)

        val mins = elapsedSeconds / 60
        val secs = elapsedSeconds % 60
        val timerText = "%d:%02d".format(mins, secs)
        val langShort = if (languageTag.startsWith("fa", ignoreCase = true)) {
            if (isEnglish) "Persian" else "فارسی"
        } else {
            if (isEnglish) "English" else "انگلیسی"
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimBg)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top title + timer matching video
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Text(
                    text = if (isEnglish) "Voice Mode · $langShort" else "تایپ صوتی · $langShort",
                    color = primaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = timerText,
                    color = secondaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(Modifier.weight(1f))

            // Center Libraries.dev VoiceRing (tap to pause/resume)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTogglePauseResume
                )
            ) {
                LibrariesDevVoiceRing(
                    rmsLevel = rmsLevel,
                    isListening = isListening,
                    size = 236.dp
                )
            }

            Spacer(Modifier.height(14.dp))

            // Status label + hint matching video
            Text(
                text = when {
                    !isListening -> if (isEnglish) "Paused" else "توقف موقت"
                    rmsLevel > 0.25f -> if (isEnglish) "Listening..." else "در حال دریافت صدا..."
                    else -> if (isEnglish) "Listening" else "در حال شنیدن"
                },
                color = primaryText,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isEnglish) {
                    if (isListening) "Tap the ring to pause" else "Tap the ring to resume"
                } else {
                    if (isListening) "برای توقف موقت روی حلقه بزنید" else "برای ادامه روی حلقه بزنید"
                },
                color = secondaryText,
                fontSize = 13.sp
            )

            Spacer(Modifier.height(18.dp))

            // Live interim transcription text
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                if (interimText.isNotBlank()) {
                    Text(
                        text = interimText,
                        color = primaryText.copy(alpha = 0.88f),
                        fontSize = 15.5.sp,
                        lineHeight = 22.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (autoCorrectEnabled) {
                    Text(
                        text = if (isEnglish) "Auto-correction active" else "اصلاح خودکار کلمات فعال است",
                        color = secondaryText.copy(alpha = 0.72f),
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            // 3 Circular bottom controls matching voice-mode-dark.3515b33ef7.mp4
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 14.dp)
            ) {
                // Left: Auto-Correction toggle (CC icon matching video)
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(if (autoCorrectEnabled) btnActiveBg else btnBg)
                        .clickable { onToggleAutoCorrect() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ClosedCaption,
                        contentDescription = if (isEnglish) "Auto-correct" else "اصلاح خودکار",
                        tint = if (autoCorrectEnabled) Color(0xFF60A5FA) else primaryText,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Center: Coral Red Close (X) button
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFED6464))
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = if (isEnglish) "Close" else "بستن",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }

                // Right: Pause / Resume Mic button
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(btnBg)
                        .clickable { onTogglePauseResume() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Default.Mic else Icons.Default.MicOff,
                        contentDescription = if (isEnglish) "Microphone" else "میکروفون",
                        tint = if (isListening) primaryText else Color(0xFFF87171),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Persistent live message composer at the bottom so all recognized words flow directly into it
            val hasText = inputField.text.isNotBlank()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(composerBg)
                    .border(1.dp, composerBorder, RoundedCornerShape(28.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onLaunchSystemVoice,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.RecordVoiceOver,
                        contentDescription = if (isEnglish) "Google Voice" else "میکروفون گوگل",
                        tint = secondaryText,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (inputField.text.isEmpty()) {
                        Text(
                            text = inputHint,
                            color = secondaryText,
                            fontSize = 15.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = inputField,
                        onValueChange = onInputChange,
                        maxLines = 4,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = primaryText,
                            fontSize = 15.5.sp
                        ),
                        cursorBrush = SolidColor(Color(0xFF38BDF8)),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (hasText) Color(0xFF0A84FF) else btnBg)
                        .clickable(enabled = hasText) {
                            onClose()
                            onSend()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = if (isEnglish) "Send" else "ارسال",
                        tint = if (hasText) Color.White else secondaryText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
