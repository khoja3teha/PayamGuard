package ir.payamguard.sms.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalTextInputService
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Full-screen matte tactile paper texture + seamless continuous volumetric lamp beam.
 * Because the beam renders on the full chat backdrop (instead of being clipped to the bottom composer),
 * the warm desk-lamp cone flows naturally all the way up to the top of the screen with zero hard edges.
 */
@Composable
fun PlatenPaperBackdrop(
    isDarkTheme: Boolean,
    lampOn: Boolean,
    carriageFraction: Float = 0.5f,
    lampOriginYPx: Float = -1f,
    modifier: Modifier = Modifier
) {
    val targetBg = when {
        lampOn && isDarkTheme -> Color(0xFF1A1B1E)
        lampOn && !isDarkTheme -> Color(0xFF26272A)
        isDarkTheme -> Color(0xFF3A3C40)
        else -> Color(0xFFEBE7DF)
    }
    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(320),
        label = "platen_paper_bg"
    )
    val vignetteAlpha by animateFloatAsState(
        targetValue = if (lampOn) 0.44f else 0.14f,
        animationSpec = tween(320),
        label = "platen_vignette"
    )
    val lampGlowAlpha by animateFloatAsState(
        targetValue = if (lampOn) 1f else 0f,
        animationSpec = tween(340),
        label = "platen_backdrop_lamp_glow"
    )

    // Precomputed deterministic fine paper speckle coordinates
    val grainDots = remember {
        List(160) { i ->
            val fx = ((i * 73 + 19) % 100) / 100f
            val fy = ((i * 41 + 37) % 100) / 100f
            val isLightSpeck = i % 2 == 0
            Triple(fx, fy, isLightSpeck)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        val w = size.width
        val h = size.height

        // 1. Subtle organic paper grain across the entire screen
        val speckAlpha = if (lampOn) 0.042f else 0.055f
        for ((fx, fy, light) in grainDots) {
            drawCircle(
                color = if (light) Color.White.copy(alpha = speckAlpha) else Color.Black.copy(alpha = speckAlpha),
                radius = 1.1.dp.toPx(),
                center = Offset(w * fx, h * fy)
            )
        }

        // 2. Cozy edge vignette across the screen
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.Black.copy(alpha = vignetteAlpha)
                ),
                center = Offset(w * 0.5f, h * 0.55f),
                radius = maxOf(w, h) * 0.85f
            )
        )

        // 3. Continuous, unclipped volumetric warm lamp spotlight flowing ALL THE WAY to the top (y = 0)
        if (lampGlowAlpha > 0.01f && w > 1f && h > 1f) {
            val cx = (w * carriageFraction).coerceIn(36.dp.toPx(), w - 36.dp.toPx())
            val lampTopY = if (lampOriginYPx > 20f && lampOriginYPx < h) {
                lampOriginYPx
            } else {
                (h - 92.dp.toPx()).coerceAtLeast(h * 0.65f)
            }
            val beamHeight = lampTopY.coerceAtLeast(h * 0.45f)

            // Outer soft ambient light wash (smooth feathered edges extending to y = 0)
            val outerConeHalfTop = maxOf(w * 0.92f, beamHeight * 0.72f)
            val outerCone = Path().apply {
                moveTo(cx - 12.dp.toPx(), lampTopY)
                lineTo(cx + 12.dp.toPx(), lampTopY)
                lineTo(cx + outerConeHalfTop, 0f)
                lineTo(cx - outerConeHalfTop, 0f)
                close()
            }
            drawPath(
                path = outerCone,
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFFFFF8E1).copy(alpha = 0.24f * lampGlowAlpha),
                        0.28f to Color(0xFFFDF0CA).copy(alpha = 0.16f * lampGlowAlpha),
                        0.62f to Color(0xFFEAD9A8).copy(alpha = 0.08f * lampGlowAlpha),
                        0.88f to Color(0xFFE2CF9B).copy(alpha = 0.025f * lampGlowAlpha),
                        1.00f to Color.Transparent
                    ),
                    center = Offset(cx, lampTopY),
                    radius = beamHeight * 1.18f
                )
            )

            // Inner focused volumetric lamp cone rising all the way to the top of the screen
            val innerConeHalfTop = maxOf(w * 0.58f, beamHeight * 0.46f)
            val innerCone = Path().apply {
                moveTo(cx - 7.dp.toPx(), lampTopY)
                lineTo(cx + 7.dp.toPx(), lampTopY)
                lineTo(cx + innerConeHalfTop, 0f)
                lineTo(cx - innerConeHalfTop, 0f)
                close()
            }
            drawPath(
                path = innerCone,
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFFFFFCEB).copy(alpha = 0.48f * lampGlowAlpha),
                        0.20f to Color(0xFFFFF4D2).copy(alpha = 0.28f * lampGlowAlpha),
                        0.50f to Color(0xFFF5E3B3).copy(alpha = 0.13f * lampGlowAlpha),
                        0.80f to Color(0xFFE8D39E).copy(alpha = 0.045f * lampGlowAlpha),
                        1.00f to Color.Transparent
                    ),
                    center = Offset(cx, lampTopY),
                    radius = beamHeight * 1.08f
                )
            )

            // Concentrated warm tungsten halo right above the lamp head illuminating the typing line
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF).copy(alpha = 0.62f * lampGlowAlpha),
                        Color(0xFFFFF3C4).copy(alpha = 0.22f * lampGlowAlpha),
                        Color.Transparent
                    ),
                    center = Offset(cx, lampTopY - 8.dp.toPx()),
                    radius = 64.dp.toPx()
                ),
                radius = 64.dp.toPx(),
                center = Offset(cx, lampTopY - 8.dp.toPx())
            )
        }
    }
}

private fun isRtlChar(ch: Char): Boolean {
    return (ch in '\u0600'..'\u06FF') ||
        (ch in '\u0750'..'\u077F') ||
        (ch in '\u08A0'..'\u08FF') ||
        (ch in '\uFB50'..'\uFDFF') ||
        (ch in '\uFE70'..'\uFEFF') ||
        (ch in '\u0590'..'\u05FF')
}

private fun isLtrChar(ch: Char): Boolean {
    return (ch in 'a'..'z') || (ch in 'A'..'Z')
}

/**
 * Determines whether the currently active line (or text) is Persian/Arabic RTL or Latin LTR.
 * Works accurately even when the app UI language is English while the user types Persian!
 */
private fun detectActiveLineRtl(inputField: TextFieldValue, defaultRtl: Boolean): Boolean {
    val text = inputField.text
    if (text.isEmpty()) return defaultRtl
    val cursor = inputField.selection.end.coerceIn(0, text.length)
    val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
    val lineEnd = text.indexOf('\n', cursor).let { if (it < 0) text.length else it }
    val activeLine = text.substring(lineStart, lineEnd)
    for (ch in activeLine) {
        if (isRtlChar(ch)) return true
        if (isLtrChar(ch)) return false
    }
    for (ch in text) {
        if (isRtlChar(ch)) return true
        if (isLtrChar(ch)) return false
    }
    return defaultRtl
}

/**
 * Fallback horizontal fraction (0.10..0.90) when TextLayoutResult has not measured yet.
 */
private fun computeFallbackCarriageFraction(
    inputField: TextFieldValue,
    isLineRtl: Boolean
): Float {
    val text = inputField.text
    if (text.isEmpty()) return if (isLineRtl) 0.86f else 0.14f
    val cursor = inputField.selection.end.coerceIn(0, text.length)
    val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
    val currentLine = text.substring(lineStart, cursor)
    val progress = (currentLine.length.toFloat() / 28f).coerceIn(0f, 1f)
    return if (isLineRtl) {
        0.86f - progress * 0.72f
    } else {
        0.14f + progress * 0.72f
    }
}

/**
 * Signature Platen Mechanical Typewriter Composer:
 * - True bidirectional Persian RTL & English LTR text flow with pixel-exact cursor tracking
 * - Reports exact animated carriage X fraction & lamp-head window Y to PlatenPaperBackdrop
 *   so the volumetric light beam extends seamlessly all the way to the top of the screen
 * - Brushed metallic horizontal rail with sliding gunmetal carriage shuttle & glowing LED dots
 * - Tap carriage/lamp to toggle light ON/OFF; drag rail to glide the light smoothly
 * - Authentic offline synthesized mechanical keystrokes, spacebar clacks, backspace ratchet, and bell ding
 */
@Composable
fun PlatenTypewriterComposer(
    inputField: TextFieldValue,
    onInputChange: (TextFieldValue) -> Unit,
    hint: String,
    isDarkTheme: Boolean,
    isEnglish: Boolean,
    lampOn: Boolean,
    onToggleLamp: () -> Unit,
    showEmojiPicker: Boolean,
    isVoiceActive: Boolean,
    onToggleEmoji: () -> Unit,
    onOpenCardPicker: () -> Unit,
    onToggleVoice: () -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    compactPreview: Boolean = false,
    suppressSystemKeyboard: Boolean = false,
    onRequestShowMechanicalKeyboard: () -> Unit = {},
    onCarriageFractionChange: (Float) -> Unit = {},
    onLampOriginWindowYChange: (Float) -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val defaultRtl = !isEnglish

    val isInputRtl = remember(inputField.text, inputField.selection, defaultRtl) {
        detectActiveLineRtl(inputField, defaultRtl)
    }

    var manualDragFraction by remember { mutableStateOf<Float?>(null) }
    var keystrokeAlt by remember { mutableIntStateOf(0) }
    var lastTextLength by remember { mutableIntStateOf(inputField.text.length) }
    var railWidthPx by remember { mutableFloatStateOf(0f) }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    val horizontalPadPx = with(density) { 20.dp.toPx() }

    val autoFraction = remember(inputField.text, inputField.selection, isInputRtl, textLayoutResult, railWidthPx) {
        val layout = textLayoutResult
        val totalW = railWidthPx
        if (layout != null && totalW > 1f) {
            val safeOffset = inputField.selection.end.coerceIn(0, layout.layoutInput.text.length)
            try {
                val rect = layout.getCursorRect(safeOffset)
                val physicalX = horizontalPadPx + rect.left
                (physicalX / totalW).coerceIn(0.10f, 0.90f)
            } catch (_: Throwable) {
                computeFallbackCarriageFraction(inputField, isInputRtl)
            }
        } else {
            computeFallbackCarriageFraction(inputField, isInputRtl)
        }
    }

    val targetFraction = manualDragFraction ?: autoFraction
    val carriagePos = remember { Animatable(autoFraction) }

    LaunchedEffect(targetFraction) {
        if (manualDragFraction != null) {
            carriagePos.snapTo(targetFraction)
            onCarriageFractionChange(carriagePos.value)
        } else {
            carriagePos.animateTo(
                targetValue = targetFraction,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) {
                onCarriageFractionChange(value)
            }
        }
    }

    // Keep parent synced on initial composition
    LaunchedEffect(Unit) {
        onCarriageFractionChange(carriagePos.value)
    }

    val lampGlowAlpha by animateFloatAsState(
        targetValue = if (lampOn) 1f else 0f,
        animationSpec = tween(durationMillis = 340),
        label = "platen_lamp_glow"
    )

    val paperTextCol by animateColorAsState(
        targetValue = when {
            lampOn -> Color(0xFFF6F2E8)
            isDarkTheme -> Color(0xFFE4E4E7)
            else -> Color(0xFF1F2024)
        },
        animationSpec = tween(260),
        label = "platen_text_col"
    )
    val hintCol by animateColorAsState(
        targetValue = when {
            lampOn -> Color(0xFFA6A195)
            isDarkTheme -> Color(0xFF9CA3AF)
            else -> Color(0xFF6B7280)
        },
        animationSpec = tween(260),
        label = "platen_hint_col"
    )

    val hasText = inputField.text.isNotBlank()

    fun handlePlatenInput(newVal: TextFieldValue) {
        manualDragFraction = null
        val oldLen = lastTextLength
        val newLen = newVal.text.length
        if (newLen > oldLen) {
            val addedChar = newVal.text.getOrNull((newVal.selection.end - 1).coerceIn(0, newLen - 1))
            val sound = when (addedChar) {
                '\n' -> AmessagesSound.PLATEN_BELL_DING
                ' ' -> AmessagesSound.PLATEN_SPACE_CLACK
                else -> {
                    keystrokeAlt = (keystrokeAlt + 1) % 2
                    if (keystrokeAlt == 0) AmessagesSound.PLATEN_KEY_CLICK else AmessagesSound.PLATEN_KEY_CLICK_ALT
                }
            }
            SoundEffectsManager.play(context, sound)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        } else if (newLen < oldLen) {
            SoundEffectsManager.play(context, AmessagesSound.PLATEN_BACKSPACE)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        lastTextLength = newLen
        onInputChange(newVal)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (!compactPreview && !suppressSystemKeyboard) Modifier.navigationBarsPadding() else Modifier)
    ) {
        // Upper typing deck + interactive rail (light cone is drawn seamlessly on full PlatenPaperBackdrop)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (compactPreview) 110.dp else 104.dp)
        ) {
            // 1. Bidirectional Typing Line (RTL right-aligned for Persian, LTR left-aligned for English)
            CompositionLocalProvider(
                LocalLayoutDirection provides if (isInputRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 14.dp, bottom = 18.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (inputField.text.isEmpty()) {
                        Text(
                            text = if (isEnglish) "Type on the platen..." else "اینجا با حس ماشین تحریر بنویسید...",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 15.5.sp,
                            color = hintCol,
                            textAlign = TextAlign.Start,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    @Suppress("DEPRECATION")
                    val currentImeService = LocalTextInputService.current
                    @Suppress("DEPRECATION")
                    CompositionLocalProvider(
                        LocalTextInputService provides if (suppressSystemKeyboard) null else currentImeService
                    ) {
                        BasicTextField(
                            value = inputField,
                            onValueChange = { handlePlatenInput(it) },
                            onTextLayout = { textLayoutResult = it },
                            maxLines = 4,
                            textStyle = TextStyle(
                                color = paperTextCol,
                                fontFamily = if (isInputRtl) FontFamily.Default else FontFamily.Monospace,
                                fontSize = 16.sp,
                                lineHeight = 23.sp,
                                fontWeight = FontWeight.Normal,
                                textDirection = if (isInputRtl) TextDirection.Rtl else TextDirection.Ltr,
                                textAlign = TextAlign.Start
                            ),
                            cursorBrush = SolidColor(if (lampOn) Color(0xFFFFF3C4) else Color(0xFFF59E0B)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (suppressSystemKeyboard) {
                                        Modifier.pointerInput(Unit) {
                                            detectTapGestures { onRequestShowMechanicalKeyboard() }
                                        }
                                    } else Modifier
                                )
                        )
                    }
                }
            }

            // 2. Interactive Mechanical Platen Rail + Sliding Carriage Capsule + T-Lamp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .onSizeChanged { railWidthPx = it.width.toFloat() }
                    .onGloballyPositioned { coords ->
                        val hPx = coords.size.height.toFloat()
                        val railYLocal = hPx * 0.56f
                        val lampHeadTopOffsetPx = with(density) { (11.dp + 9.dp + 3.4.dp).toPx() }
                        val lampTopWindowY = coords.positionInWindow().y + (railYLocal - lampHeadTopOffsetPx)
                        onLampOriginWindowYChange(lampTopWindowY)
                    }
                    .pointerInput(lampOn) {
                        detectTapGestures { offset ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val carriageCenterPx = w * carriagePos.value
                            SoundEffectsManager.play(context, AmessagesSound.PLATEN_LAMP_SWITCH)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (kotlin.math.abs(offset.x - carriageCenterPx) > 70.dp.toPx()) {
                                val target = (offset.x / w).coerceIn(0.10f, 0.90f)
                                manualDragFraction = target
                            }
                            onToggleLamp()
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                manualDragFraction = (offset.x / w).coerceIn(0.10f, 0.90f)
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                manualDragFraction = (change.position.x / w).coerceIn(0.10f, 0.90f)
                            }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val railY = h * 0.56f
                    val railH = 9.dp.toPx()

                    // Recessed drop shadow below rail
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.45f),
                                Color.Transparent
                            ),
                            startY = railY + railH / 2f,
                            endY = railY + railH / 2f + 10.dp.toPx()
                        ),
                        topLeft = Offset(0f, railY + railH / 2f),
                        size = Size(w, 10.dp.toPx())
                    )

                    // Brushed metallic horizontal platen rail
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF0E0F12),
                                Color(0xFF34373D),
                                Color(0xFF1F2126),
                                Color(0xFF0A0B0D)
                            ),
                            startY = railY - railH / 2f,
                            endY = railY + railH / 2f
                        ),
                        topLeft = Offset(0f, railY - railH / 2f),
                        size = Size(w, railH)
                    )

                    // Subtle end-cap rings on left & right of rail
                    val capW = 6.dp.toPx()
                    drawRoundRect(
                        color = Color(0xFF2B2D32),
                        topLeft = Offset(10.dp.toPx(), railY - railH * 0.72f),
                        size = Size(capW, railH * 1.44f),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                    drawRoundRect(
                        color = Color(0xFF2B2D32),
                        topLeft = Offset(w - 10.dp.toPx() - capW, railY - railH * 0.72f),
                        size = Size(capW, railH * 1.44f),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )

                    // Carriage Shuttle Capsule coordinates (always physical left -> right)
                    val capWidth = 66.dp.toPx()
                    val capHeight = 22.dp.toPx()
                    val cx = (w * carriagePos.value).coerceIn(capWidth * 0.62f, w - capWidth * 0.62f)

                    // T-shaped Miniature Reading Lamp mounted on top of the carriage
                    val stemW = 3.2.dp.toPx()
                    val stemH = 9.dp.toPx()
                    val headW = 14.dp.toPx()
                    val headH = 3.4.dp.toPx()
                    val capTopY = railY - capHeight / 2f

                    // Lamp stem
                    drawRoundRect(
                        color = Color(0xFF18191D),
                        topLeft = Offset(cx - stemW / 2f, capTopY - stemH),
                        size = Size(stemW, stemH + 2.dp.toPx()),
                        cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                    )
                    // Lamp shade cap (T-bar)
                    drawRoundRect(
                        color = Color(0xFF121317),
                        topLeft = Offset(cx - headW / 2f, capTopY - stemH - headH),
                        size = Size(headW, headH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                    // Glowing bulb filament bar on top of lamp when ON
                    if (lampGlowAlpha > 0.02f) {
                        drawRoundRect(
                            color = Color(0xFFFFFBE6).copy(alpha = 0.96f * lampGlowAlpha),
                            topLeft = Offset(cx - headW * 0.42f, capTopY - stemH - headH - 1.5.dp.toPx()),
                            size = Size(headW * 0.84f, 2.2.dp.toPx()),
                            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                        )
                    }

                    // Soft carriage drop shadow
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.48f),
                        topLeft = Offset(cx - capWidth / 2f, capTopY + 3.dp.toPx()),
                        size = Size(capWidth, capHeight),
                        cornerRadius = CornerRadius(capHeight / 2f, capHeight / 2f)
                    )

                    // Main Gunmetal Carriage Capsule body
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = if (lampOn) {
                                listOf(Color(0xFF494B50), Color(0xFF2D2F34), Color(0xFF1E2024))
                            } else {
                                listOf(Color(0xFF56595F), Color(0xFF3A3C42), Color(0xFF26282C))
                            },
                            startY = capTopY,
                            endY = capTopY + capHeight
                        ),
                        topLeft = Offset(cx - capWidth / 2f, capTopY),
                        size = Size(capWidth, capHeight),
                        cornerRadius = CornerRadius(capHeight / 2f, capHeight / 2f)
                    )

                    // Crisp metallic rim around capsule
                    drawRoundRect(
                        color = Color.White.copy(alpha = if (lampOn) 0.16f else 0.12f),
                        topLeft = Offset(cx - capWidth / 2f, capTopY),
                        size = Size(capWidth, capHeight),
                        cornerRadius = CornerRadius(capHeight / 2f, capHeight / 2f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.9.dp.toPx())
                    )

                    // Two signature indicator LED dots on the capsule
                    val dot1X = cx - capWidth * 0.24f
                    val dot2X = cx - capWidth * 0.08f
                    val dotR = 2.6.dp.toPx()

                    drawCircle(
                        color = Color(0xFFFF5A52).copy(alpha = if (lampOn) 0.35f else 0.16f),
                        radius = dotR * 2.2f,
                        center = Offset(dot1X, railY)
                    )
                    drawCircle(
                        color = Color(0xFFFF6B61),
                        radius = dotR,
                        center = Offset(dot1X, railY)
                    )

                    val dot2Col = if (lampOn) Color(0xFFFBBF24) else Color(0xFF6B7280)
                    if (lampOn) {
                        drawCircle(
                            color = dot2Col.copy(alpha = 0.42f * lampGlowAlpha),
                            radius = dotR * 2.4f,
                            center = Offset(dot2X, railY)
                        )
                    }
                    drawCircle(
                        color = dot2Col,
                        radius = dotR,
                        center = Offset(dot2X, railY)
                    )
                }
            }
        }

        // 3. Bottom Minimalist Platen Action Bar
        val controlBg = if (lampOn || isDarkTheme) Color(0xFF2B2D32) else Color(0xFFDCD8CE)
        val controlInk = if (lampOn || isDarkTheme) Color(0xFFE4E4E7) else Color(0xFF1F2024)
        val sendPillBg = when {
            hasText && (lampOn || isDarkTheme) -> Color(0xFFF3EFE6)
            hasText -> Color(0xFF1E1F22)
            lampOn || isDarkTheme -> Color(0xFF2C2E33)
            else -> Color(0xFFD5D0C6)
        }
        val sendPillInk = when {
            hasText && (lampOn || isDarkTheme) -> Color(0xFF18191C)
            hasText -> Color(0xFFF6F2E8)
            else -> controlInk.copy(alpha = 0.55f)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (lampOn) Color(0xFFFBBF24).copy(alpha = 0.18f) else controlBg,
                    border = BorderStroke(
                        0.8.dp,
                        if (lampOn) Color(0xFFFBBF24).copy(alpha = 0.45f) else Color.White.copy(alpha = 0.08f)
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            SoundEffectsManager.play(context, AmessagesSound.PLATEN_LAMP_SWITCH)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleLamp()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (lampOn) Icons.Default.Lightbulb else Icons.Outlined.Lightbulb,
                            contentDescription = null,
                            tint = if (lampOn) Color(0xFFFDE68A) else controlInk.copy(alpha = 0.78f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isEnglish) {
                                if (lampOn) "Lamp On" else "Lamp Off"
                            } else {
                                if (lampOn) "چراغ روشن" else "چراغ خاموش"
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (lampOn) Color(0xFFFDE68A) else controlInk.copy(alpha = 0.80f)
                        )
                    }
                }

                if (!compactPreview) {
                    IconButton(
                        onClick = onToggleEmoji,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (showEmojiPicker) Icons.Default.Keyboard else Icons.Outlined.SentimentSatisfied,
                            contentDescription = null,
                            tint = controlInk.copy(alpha = 0.80f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenCardPicker,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CreditCard,
                            contentDescription = null,
                            tint = controlInk.copy(alpha = 0.80f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleVoice,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (isVoiceActive) Icons.Default.StopCircle else Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = if (isVoiceActive) Color(0xFFEF4444) else controlInk.copy(alpha = 0.80f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = sendPillBg,
                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.12f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(enabled = hasText) {
                        SoundEffectsManager.play(context, AmessagesSound.PLATEN_BELL_DING)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        manualDragFraction = null
                        lastTextLength = 0
                        onSend()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isEnglish) "Send" else "ارسال",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = sendPillInk
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        tint = sendPillInk,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

/**
 * Interactive Platen Sandbox card shown in Settings -> Platen Type Mode.
 * Uses the exact same full-card seamless PlatenPaperBackdrop light beam as the chat screen.
 */
@Composable
fun PlatenLivePreviewStage(
    isDarkTheme: Boolean,
    isEnglish: Boolean,
    lampOn: Boolean,
    onToggleLamp: () -> Unit,
    showMechanicalKeyboard: Boolean = false
) {
    var sampleField by remember(isEnglish) {
        val init = if (isEnglish) "Meet your platen light." else "سلام! این حالت تایپ Platen هست."
        mutableStateOf(TextFieldValue(init, TextRange(init.length)))
    }
    var lastSentPreview by remember { mutableStateOf<String?>(null) }
    var stageTopWindowY by remember { mutableFloatStateOf(0f) }
    var lampOriginWindowY by remember { mutableFloatStateOf(-1f) }
    var carriageFrac by remember(isEnglish) { mutableFloatStateOf(0.50f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(24.dp))
            .onGloballyPositioned { coords ->
                stageTopWindowY = coords.positionInWindow().y
            }
    ) {
        PlatenPaperBackdrop(
            isDarkTheme = isDarkTheme,
            lampOn = lampOn,
            carriageFraction = carriageFrac,
            lampOriginYPx = if (lampOriginWindowY > 0f) (lampOriginWindowY - stageTopWindowY) else -1f,
            modifier = Modifier.matchParentSize()
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isEnglish) "Meet your light." else "حالت ماشین تحریر Platen",
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (lampOn || isDarkTheme) Color(0xFFD6D3CC) else Color(0xFF2B2D30),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = lastSentPreview ?: if (isEnglish) {
                    "Tap the carriage lamp or type below to feel the rail"
                } else {
                    "روی چراغ بزنید یا زیر را تایپ کنید تا حرکت ارابه و صدا را تست کنید"
                },
                fontFamily = FontFamily.Monospace,
                fontSize = 11.5.sp,
                color = if (lampOn || isDarkTheme) Color(0xFF9CA3AF) else Color(0xFF52525B),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 18.dp)
            )

            PlatenTypewriterComposer(
                inputField = sampleField,
                onInputChange = { sampleField = it },
                hint = if (isEnglish) "Type here..." else "اینجا تایپ کنید...",
                isDarkTheme = isDarkTheme,
                isEnglish = isEnglish,
                lampOn = lampOn,
                onToggleLamp = onToggleLamp,
                showEmojiPicker = false,
                isVoiceActive = false,
                onToggleEmoji = {},
                onOpenCardPicker = {},
                onToggleVoice = {},
                onSend = {
                    val sent = sampleField.text.trim()
                    if (sent.isNotEmpty()) {
                        lastSentPreview = "✓ $sent"
                        sampleField = TextFieldValue("", TextRange(0))
                    }
                },
                compactPreview = true,
                suppressSystemKeyboard = showMechanicalKeyboard,
                onCarriageFractionChange = { carriageFrac = it },
                onLampOriginWindowYChange = { lampOriginWindowY = it }
            )

            if (showMechanicalKeyboard) {
                PlatenMechanicalKeyboard(
                    currentText = sampleField.text,
                    initialPersian = !isEnglish,
                    isDarkTheme = isDarkTheme,
                    lampOn = lampOn,
                    onInsertText = { ins ->
                        val t = sampleField.text
                        val s = sampleField.selection.start.coerceIn(0, t.length)
                        val e = sampleField.selection.end.coerceIn(0, t.length)
                        val lo = minOf(s, e); val hi = maxOf(s, e)
                        val next = t.substring(0, lo) + ins + t.substring(hi)
                        sampleField = TextFieldValue(next, TextRange(lo + ins.length))
                    },
                    onReplaceCurrentWord = { rep ->
                        val t = sampleField.text
                        val endPos = sampleField.selection.end.coerceIn(0, t.length)
                        val wordStart = t.lastIndexOfAny(charArrayOf(' ', '\n'), (endPos - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
                        val next = t.substring(0, wordStart) + rep + t.substring(endPos)
                        sampleField = TextFieldValue(next, TextRange(wordStart + rep.length))
                    },
                    onBackspace = {
                        val t = sampleField.text
                        val s = sampleField.selection.start.coerceIn(0, t.length)
                        val e = sampleField.selection.end.coerceIn(0, t.length)
                        val lo = minOf(s, e); val hi = maxOf(s, e)
                        if (lo != hi) {
                            sampleField = TextFieldValue(t.substring(0, lo) + t.substring(hi), TextRange(lo))
                        } else if (lo > 0) {
                            sampleField = TextFieldValue(t.substring(0, lo - 1) + t.substring(lo), TextRange(lo - 1))
                        }
                    },
                    onReturn = {
                        val sent = sampleField.text.trim()
                        if (sent.isNotEmpty()) {
                            lastSentPreview = "✓ $sent"
                            sampleField = TextFieldValue("", TextRange(0))
                        }
                    },
                    onToggleVoice = {},
                    onHideKeyboard = {},
                    compactPreview = true
                )
            }
        }
    }
}
