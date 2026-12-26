package ir.payamguard.sms.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.payamguard.sms.data.BankCardStore
import ir.payamguard.sms.data.SavedBankCard

internal val bankFolderGradients = listOf(
    listOf(Color(0xFF383A38), Color(0xFF202120), Color(0xFF111211)), // 0: Obsidian Graphite
    listOf(Color(0xFF134436), Color(0xFF0E2C23), Color(0xFF071712)), // 1: Deep Emerald
    listOf(Color(0xFF1A355B), Color(0xFF10223C), Color(0xFF08111F)), // 2: Midnight Ocean
    listOf(Color(0xFF3B2163), Color(0xFF22123A), Color(0xFF11091E)), // 3: Royal Violet
    listOf(Color(0xFF533315), Color(0xFF311E0C), Color(0xFF190F06)), // 4: Brushed Bronze Gold
    listOf(Color(0xFF571C31), Color(0xFF33101D), Color(0xFF19080E))  // 5: Deep Crimson
)

internal val bankFolderSwatches = listOf(
    Color(0xFF2D2F2D),
    Color(0xFF196850),
    Color(0xFF1D4E89),
    Color(0xFF5B2D90),
    Color(0xFF9A5518),
    Color(0xFF9B264E)
)

@Composable
fun BankDigitSwapText(
    value: String,
    revealed: Boolean,
    suffixLength: Int = 0,
    fontSize: TextUnit = 13.5.sp,
    letterSpacing: TextUnit = 1.6.sp,
    prefixColor: Color = Color.White.copy(alpha = 0.90f),
    suffixColor: Color = Color.White.copy(alpha = 0.94f),
    fontWeight: FontWeight = FontWeight.Medium,
    modifier: Modifier = Modifier
) {
    val splitAt = (value.length - suffixLength).coerceAtLeast(0)
    val prefixPart = value.substring(0, splitAt)
    val suffixPart = value.substring(splitAt)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically
        ) {
            prefixPart.forEachIndexed { idx, ch ->
                if (ch == ' ') {
                    Spacer(Modifier.width(5.dp))
                } else {
                    val delayMs = (idx * 14).coerceAtMost(180)
                    AnimatedContent(
                        targetState = ch to revealed,
                        transitionSpec = {
                            val dir = if (targetState.second) 1 else -1
                            (slideInVertically(
                                animationSpec = tween(durationMillis = 230, delayMillis = delayMs)
                            ) { fullH -> (fullH * 0.72f * dir).toInt() } +
                                fadeIn(tween(durationMillis = 190, delayMillis = delayMs))) togetherWith
                                (slideOutVertically(
                                    animationSpec = tween(durationMillis = 190, delayMillis = delayMs)
                                ) { fullH -> (-fullH * 0.72f * dir).toInt() } +
                                    fadeOut(tween(durationMillis = 150, delayMillis = delayMs)))
                        },
                        label = "digit_swap_$idx"
                    ) { (glyph, _) ->
                        Text(
                            text = glyph.toString(),
                            color = prefixColor,
                            fontFamily = FontFamily.Monospace,
                            fontSize = fontSize,
                            fontWeight = fontWeight,
                            letterSpacing = letterSpacing,
                            maxLines = 1
                        )
                    }
                }
            }
            if (suffixPart.isNotEmpty()) {
                Text(
                    text = suffixPart,
                    color = suffixColor,
                    fontFamily = FontFamily.Monospace,
                    fontSize = fontSize,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = letterSpacing,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun BankCardContourArtwork(
    card: SavedBankCard,
    detailsVisible: Boolean,
    isEnglish: Boolean,
    modifier: Modifier = Modifier
) {
    val gradColors = bankFolderGradients[card.accentIndex.coerceIn(0, bankFolderGradients.lastIndex)]
    val topLabel = remember(card.holderName, isEnglish) {
        card.holderName.trim().ifBlank {
            if (isEnglish) "CARD NUMBER" else "شماره کارت"
        }.uppercase()
    }
    val bottomBrand = remember(card.bankName, isEnglish) {
        card.bankName.trim().ifBlank { if (isEnglish) "Bank Card" else "کارت بانکی" }
    }

    val rawDigits = remember(card.cardNumber) { card.cardNumber.filter { it.isDigit() } }
    val revealedNumber = remember(card.cardNumber) {
        if (card.cardNumber.isNotBlank()) BankCardStore.formatCardNumber(card.cardNumber)
        else "•••• •••• •••• ••••"
    }
    val maskedNumber = remember(card.cardNumber) {
        BankCardStore.maskedFullCardNumber(card.cardNumber)
    }
    val suffixLen = if (rawDigits.length >= 4) 4 else 0

    val cleanAcc = remember(card.accountNumber) { card.accountNumber.trim() }
    val maskedAcc = remember(cleanAcc) {
        if (cleanAcc.length >= 4) "••••${cleanAcc.takeLast(4)}" else cleanAcc
    }
    val formattedSheba = remember(card.shebaNumber) {
        if (card.shebaNumber.isNotBlank()) BankCardStore.formatSheba(card.shebaNumber) else ""
    }
    val shortSheba = remember(formattedSheba) {
        if (formattedSheba.length >= 6) "IR…${formattedSheba.takeLast(4)}" else formattedSheba
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(640f / 404f)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to gradColors[0],
                            0.48f to gradColors[1],
                            1.00f to gradColors[2]
                        ),
                        start = Offset.Zero,
                        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                    )
                )
                .border(0.9.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(20.dp))
        ) {
            val cardW = maxWidth
            val cardH = maxHeight

            Canvas(modifier = Modifier.fillMaxSize()) {
                val sx = size.width / 640f
                val sy = size.height / 404f
                val cx = -20f * sx
                val cy = -28f * sy
                val strokeW = (1.5f * sx).coerceAtLeast(1.dp.toPx() * 0.9f)

                for (i in 0 until 18) {
                    val r = (72f + i * 24f) * sx
                    val alpha = (0.32f - i * 0.009f).coerceAtLeast(0.06f)
                    drawCircle(
                        color = Color.White.copy(alpha = alpha),
                        radius = r,
                        center = Offset(cx, cy),
                        style = Stroke(width = strokeW)
                    )
                }

                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.13f), Color.Transparent),
                        center = Offset(size.width * 0.78f, size.height * 0.08f),
                        radius = size.width * 0.42f
                    )
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = cardW * 0.06f, top = cardH * 0.085f, end = cardW * 0.24f),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    text = topLabel,
                    color = Color.White.copy(alpha = 0.58f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.0.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                BankDigitSwapText(
                    value = if (detailsVisible) revealedNumber else maskedNumber,
                    revealed = detailsVisible,
                    suffixLength = suffixLen,
                    fontSize = 13.5.sp,
                    letterSpacing = 1.5.sp,
                    prefixColor = Color.White.copy(alpha = if (detailsVisible) 0.92f else 0.65f),
                    suffixColor = Color.White.copy(alpha = 0.94f)
                )
            }

            MetallicEmvChip(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = cardW * 0.07f, top = cardH * 0.085f)
                    .width(cardW * 0.13f)
                    .height(cardH * 0.20f)
            )

            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = cardW * 0.06f, bottom = cardH * 0.095f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = bottomBrand,
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.4).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .rotate(45f)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.86f))
                )
            }

            if (cleanAcc.isNotBlank() || shortSheba.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = cardW * 0.07f, bottom = cardH * 0.10f),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (cleanAcc.isNotBlank()) {
                        Text(
                            text = if (isEnglish) "ACCOUNT" else "شماره حساب",
                            color = Color.White.copy(alpha = 0.44f),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.2.sp
                        )
                        BankDigitSwapText(
                            value = if (detailsVisible) cleanAcc else maskedAcc,
                            revealed = detailsVisible,
                            suffixLength = if (cleanAcc.length >= 4) 4 else 0,
                            fontSize = 11.5.sp,
                            letterSpacing = 0.8.sp,
                            prefixColor = Color.White.copy(alpha = 0.88f),
                            suffixColor = Color.White.copy(alpha = 0.92f)
                        )
                    } else {
                        Text(
                            text = if (isEnglish) "SHEBA" else "شماره شبا",
                            color = Color.White.copy(alpha = 0.44f),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = shortSheba,
                            color = Color.White.copy(alpha = 0.90f),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetallicEmvChip(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(
                Brush.linearGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFFF2F0EA),
                        0.45f to Color(0xFFB9B7B1),
                        1.00f to Color(0xFFE4E1D9)
                    )
                )
            )
            .border(0.8.dp, Color.Black.copy(alpha = 0.32f), RoundedCornerShape(7.dp))
    ) {
        val w = size.width
        val h = size.height
        val lineCol = Color.Black.copy(alpha = 0.30f)
        val strokePx = 0.9.dp.toPx()

        drawLine(lineCol, Offset(w * 0.5f, 0f), Offset(w * 0.5f, h), strokeWidth = strokePx)
        drawLine(lineCol, Offset(0f, h * 0.33f), Offset(w, h * 0.33f), strokeWidth = strokePx)
        drawLine(lineCol, Offset(0f, h * 0.67f), Offset(w, h * 0.67f), strokeWidth = strokePx)

        val padW = w * 0.28f
        val padH = h * 0.34f
        val padTop = (h - padH) * 0.5f
        val cr = CornerRadius(padH * 0.35f, padH * 0.35f)
        drawRoundRect(
            color = lineCol,
            topLeft = Offset(-strokePx, padTop),
            size = Size(padW, padH),
            cornerRadius = cr,
            style = Stroke(width = strokePx)
        )
        drawRoundRect(
            color = lineCol,
            topLeft = Offset(w - padW + strokePx, padTop),
            size = Size(padW, padH),
            cornerRadius = cr,
            style = Stroke(width = strokePx)
        )
    }
}

@Composable
fun BankCardFolderHero(
    card: SavedBankCard,
    detailsVisible: Boolean,
    isEnglish: Boolean,
    onToggleDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val isDark = BeuiSettingsTokens.isDark()

    val cardLiftY by animateDpAsState(
        targetValue = if (detailsVisible) (-12).dp else 20.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 310f),
        label = "folder_card_lift"
    )
    val cardScale by animateFloatAsState(
        targetValue = if (detailsVisible) 1.0f else 0.945f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 340f),
        label = "folder_card_scale"
    )
    val cardRotX by animateFloatAsState(
        targetValue = if (detailsVisible) 0f else 5.5f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 320f),
        label = "folder_card_tilt"
    )
    val frontFlapOffsetY by animateDpAsState(
        targetValue = if (detailsVisible) 44.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 330f),
        label = "folder_flap_y"
    )
    val frontFlapAlpha by animateFloatAsState(
        targetValue = if (detailsVisible) 0f else 1f,
        animationSpec = tween(durationMillis = 260),
        label = "folder_flap_alpha"
    )
    val backPlateAlpha by animateFloatAsState(
        targetValue = if (detailsVisible) 0.35f else 1f,
        animationSpec = tween(durationMillis = 260),
        label = "folder_back_alpha"
    )

    val folderBackTop = if (isDark) Color(0xFF191C22) else Color(0xFFDCDFE6)
    val folderBackBot = if (isDark) Color(0xFF101217) else Color(0xFFC9CED8)
    val folderFrontTop = if (isDark) Color(0xFF232731) else Color(0xFFF3F5F9)
    val folderFrontBot = if (isDark) Color(0xFF14171D) else Color(0xFFE0E4EC)
    val folderRim = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.09f)
    val flapInk = if (isDark) Color.White.copy(alpha = 0.78f) else Color(0xFF1F232B)
    val flapSubInk = if (isDark) Color.White.copy(alpha = 0.45f) else Color(0xFF6B7280)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 6.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                onToggleDetails()
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(198.dp)
                .graphicsLayer { alpha = backPlateAlpha }
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(folderBackTop, folderBackBot)))
                .border(0.9.dp, folderRim, RoundedCornerShape(24.dp))
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .offset(y = cardLiftY)
                .graphicsLayer {
                    scaleX = cardScale
                    scaleY = cardScale
                    rotationX = cardRotX
                    cameraDistance = 14f * density.density
                }
                .shadow(
                    elevation = if (detailsVisible) 22.dp else 10.dp,
                    shape = RoundedCornerShape(20.dp),
                    ambientColor = Color.Black.copy(alpha = 0.55f),
                    spotColor = Color.Black.copy(alpha = 0.68f)
                )
        ) {
            BankCardContourArtwork(
                card = card,
                detailsVisible = detailsVisible,
                isEnglish = isEnglish
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp)
                .offset(y = frontFlapOffsetY)
                .graphicsLayer { alpha = frontFlapAlpha }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val corner = 24.dp.toPx()
                val notchW = w * 0.30f
                val notchDepth = 15.dp.toPx()
                val midX = w * 0.5f

                val path = Path().apply {
                    moveTo(0f, corner)
                    quadraticTo(0f, 0f, corner, 0f)
                    lineTo(midX - notchW * 0.5f, 0f)
                    cubicTo(
                        midX - notchW * 0.28f, 0f,
                        midX - notchW * 0.24f, notchDepth,
                        midX, notchDepth
                    )
                    cubicTo(
                        midX + notchW * 0.24f, notchDepth,
                        midX + notchW * 0.28f, 0f,
                        midX + notchW * 0.5f, 0f
                    )
                    lineTo(w - corner, 0f)
                    quadraticTo(w, 0f, w, corner)
                    lineTo(w, h - corner)
                    quadraticTo(w, h, w - corner, h)
                    lineTo(corner, h)
                    quadraticTo(0f, h, 0f, h - corner)
                    close()
                }

                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(listOf(folderFrontTop, folderFrontBot))
                )
                drawPath(
                    path = path,
                    color = folderRim,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = card.bankName.ifBlank { if (isEnglish) "Offline Vault" else "خزانه آفلاین" },
                        color = flapInk,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isEnglish) "Tap folder to slide & reveal" else "برای باز شدن و نمایش اطلاعات لمس کنید",
                        color = flapSubInk,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (detailsVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = null,
                        tint = flapInk,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
