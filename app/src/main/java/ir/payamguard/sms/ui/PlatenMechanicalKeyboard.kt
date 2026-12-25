package ir.payamguard.sms.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardCapslock
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.North
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class TypewriterKeyPage {
    LETTERS,
    NUMBERS,
    SYMBOLS
}

private val EnRow1 = listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P")
private val EnRow2 = listOf("A", "S", "D", "F", "G", "H", "J", "K", "L")
private val EnRow3 = listOf("Z", "X", "C", "V", "B", "N", "M")

private val FaRow1 = listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج")
private val FaRow2 = listOf("ش", "س", "ی", "ب", "ل", "ا", "ت", "ن", "م", "ک", "گ")
private val FaRow3 = listOf("ظ", "ط", "ز", "ر", "ذ", "د", "پ", "و", "چ")
private val FaShiftRow1 = listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "چ")
private val FaShiftRow2 = listOf("ش", "س", "ئ", "ب", "ل", "آ", "ت", "ن", "م", "ک", "گ")
private val FaShiftRow3 = listOf("ژ", "ط", "ز", "ر", "ذ", "د", "پ", "ؤ", "\u200C")

private val NumRow1En = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
private val NumRow1Fa = listOf("۱", "۲", "۳", "۴", "۵", "۶", "۷", "۸", "۹", "۰")
private val NumRow2 = listOf("-", "/", ":", ";", "(", ")", "$", "&", "@", "\"")
private val NumRow3 = listOf(".", ",", "?", "!", "'", "،", "؟")

private val SymRow1 = listOf("[", "]", "{", "}", "#", "%", "^", "*", "+", "=")
private val SymRow2 = listOf("_", "\\", "|", "~", "<", ">", "€", "£", "¥", "•")
private val SymRow3 = listOf(".", ",", "?", "!", "«", "»", "…")

private val OfflineFaWords = listOf(
    "سلام", "خوبی", "ممنون", "مرسی", "باشه", "حتماً", "عزیزم", "الان", "چشم", "فردا",
    "امروز", "رسیدم", "ببخشید", "خسته نباشید", "درسته", "عالیه", "کجایی", "زنگ بزن", "موفق باشی"
)
private val OfflineEnWords = listOf(
    "I'm", "I", "The", "Thanks", "Okay", "Sure", "Hello", "Please", "Great", "Sorry",
    "Today", "Tomorrow", "Coming", "Awesome", "Perfect", "Wait", "Done", "Yes", "No"
)

private fun computeOfflineSuggestions(
    currentText: String,
    isPersian: Boolean
): List<String> {
    val trimmedEnd = currentText.trimEnd()
    val lastSpace = currentText.lastIndexOfAny(charArrayOf(' ', '\n'))
    val activeWord = if (lastSpace >= 0) currentText.substring(lastSpace + 1) else currentText
    val pool = if (isPersian) OfflineFaWords else OfflineEnWords

    if (activeWord.isBlank()) {
        return if (trimmedEnd.isEmpty()) {
            if (isPersian) listOf("سلام", "خوبی؟", "ممنون") else listOf("I'm", "I", "The")
        } else {
            if (isPersian) listOf("باشه", "ممنون", "الان") else listOf("thanks", "okay", "sure")
        }
    }

    val matches = pool.filter { it.startsWith(activeWord, ignoreCase = true) && !it.equals(activeWord, ignoreCase = true) }
    val res = mutableListOf("\"$activeWord\"")
    res.addAll(matches.take(2))
    val fillers = if (isPersian) listOf("باشه", "ممنون", "سلام") else listOf("the", "and", "you")
    for (f in fillers) {
        if (res.size >= 3) break
        if (res.none { it.equals(f, ignoreCase = true) }) res.add(f)
    }
    return res.take(3)
}

/**
 * Vintage Mechanical Typewriter Keyboard (100% offline Compose Canvas + round chrome-rimmed keys):
 * - Signature vertical chrome typebar hammer comb at the top that snaps upward on every key press
 * - Circular metallic-bezel keys with soft ivory keycaps and crisp depressed 3D travel
 * - Iconic glossy crimson-red Backspace key with press-and-hold rapid delete
 * - Built-in Persian (Standard Iranian) + English QWERTY + Numbers (123) + Symbols (#+=)
 * - Offline 3-slot predictive suggestion bar + quick Voice & Hide controls
 */
@Composable
fun PlatenMechanicalKeyboard(
    currentText: String,
    initialPersian: Boolean,
    isDarkTheme: Boolean,
    lampOn: Boolean,
    onInsertText: (String) -> Unit,
    onReplaceCurrentWord: (String) -> Unit,
    onBackspace: () -> Unit,
    onReturn: () -> Unit,
    onToggleVoice: () -> Unit,
    onHideKeyboard: () -> Unit,
    modifier: Modifier = Modifier,
    compactPreview: Boolean = false
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var isPersian by remember(initialPersian) { mutableStateOf(initialPersian) }
    var keyPage by remember { mutableStateOf(TypewriterKeyPage.LETTERS) }
    var shiftState by remember { mutableIntStateOf(0) }
    var keyClickAlt by remember { mutableIntStateOf(0) }

    var strikeColumnFrac by remember { mutableFloatStateOf(0.5f) }
    val strikeAnim = remember { Animatable(0f) }

    fun fireTypebarStrike(colFrac: Float, sound: AmessagesSound) {
        strikeColumnFrac = colFrac.coerceIn(0.05f, 0.95f)
        SoundEffectsManager.play(context, sound)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch {
            strikeAnim.snapTo(1f)
            strikeAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.52f, stiffness = 560f)
            )
        }
    }

    fun handleCharKey(rawKey: String, colFrac: Float) {
        val out = when {
            keyPage != TypewriterKeyPage.LETTERS -> rawKey
            isPersian -> rawKey
            shiftState > 0 -> rawKey.uppercase()
            else -> rawKey.lowercase()
        }
        keyClickAlt = (keyClickAlt + 1) % 2
        val snd = if (keyClickAlt == 0) AmessagesSound.PLATEN_KEY_CLICK else AmessagesSound.PLATEN_KEY_CLICK_ALT
        fireTypebarStrike(colFrac, snd)
        onInsertText(out)
        if (shiftState == 1) shiftState = 0
    }

    val suggestions = remember(currentText, isPersian) {
        computeOfflineSuggestions(currentText, isPersian)
    }

    val darkChassis = isDarkTheme && lampOn
    val chassisTop = if (darkChassis) Color(0xFF282B31) else Color(0xFFDDE0E5)
    val chassisMid = if (darkChassis) Color(0xFF1F2227) else Color(0xFFCFD4DA)
    val chassisBot = if (darkChassis) Color(0xFF191B20) else Color(0xFFC5CBD2)
    val bayDark = if (darkChassis) Color(0xFF0E1014) else Color(0xFF2B2E34)
    val bayMid = if (darkChassis) Color(0xFF1A1D23) else Color(0xFF3E434B)
    val barDivider = if (darkChassis) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.10f)
    val suggestionTextCol = if (darkChassis) Color(0xFFE4E4E7) else Color(0xFF27272A)

    val row1 = when (keyPage) {
        TypewriterKeyPage.LETTERS -> if (isPersian) (if (shiftState > 0) FaShiftRow1 else FaRow1) else EnRow1
        TypewriterKeyPage.NUMBERS -> if (isPersian) NumRow1Fa else NumRow1En
        TypewriterKeyPage.SYMBOLS -> SymRow1
    }
    val row2 = when (keyPage) {
        TypewriterKeyPage.LETTERS -> if (isPersian) (if (shiftState > 0) FaShiftRow2 else FaRow2) else EnRow2
        TypewriterKeyPage.NUMBERS -> NumRow2
        TypewriterKeyPage.SYMBOLS -> SymRow2
    }
    val row3 = when (keyPage) {
        TypewriterKeyPage.LETTERS -> if (isPersian) (if (shiftState > 0) FaShiftRow3 else FaRow3) else EnRow3
        TypewriterKeyPage.NUMBERS -> NumRow3
        TypewriterKeyPage.SYMBOLS -> SymRow3
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(chassisTop, chassisMid, chassisBot)))
                .border(0.6.dp, barDivider)
                .then(if (!compactPreview) Modifier.navigationBarsPadding() else Modifier)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compactPreview) 30.dp else 36.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                suggestions.forEachIndexed { idx, word ->
                    if (idx > 0) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(16.dp)
                                .background(barDivider)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                val clean = word.removeSurrounding("\"")
                                fireTypebarStrike((idx + 0.5f) / 3f, AmessagesSound.PLATEN_SPACE_CLACK)
                                onReplaceCurrentWord("$clean ")
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = word,
                            color = suggestionTextCol,
                            fontSize = if (compactPreview) 12.sp else 13.5.sp,
                            fontWeight = if (idx == 1) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.8.dp)
                    .background(barDivider)
            )

            val keyHeight = if (compactPreview) 34.dp else 40.dp
            val rowGap = if (compactPreview) 6.dp else 8.dp

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 2.dp)
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val w = size.width
                    val h = size.height
                    if (w <= 2f || h <= 2f) return@Canvas

                    val wellTop = 14.dp.toPx()
                    val wellBottom = h - 14.dp.toPx()
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(bayDark, bayMid, bayDark),
                            startY = wellTop,
                            endY = wellBottom
                        ),
                        topLeft = Offset(10.dp.toPx(), wellTop),
                        size = Size(w - 20.dp.toPx(), (wellBottom - wellTop).coerceAtLeast(10f)),
                        cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                    )

                    val barCount = 16
                    val barInset = w * 0.14f
                    val barSpan = w - barInset * 2f
                    val barWidth = 3.2.dp.toPx()
                    val strikeVal = strikeAnim.value

                    for (i in 0 until barCount) {
                        val frac = i.toFloat() / (barCount - 1).toFloat()
                        val bx = barInset + frac * barSpan
                        val dist = abs(frac - strikeColumnFrac)
                        val liftFactor = if (dist < 0.09f) {
                            (1f - dist / 0.09f) * strikeVal
                        } else 0f

                        val topY = (4.dp.toPx() - liftFactor * 9.dp.toPx()).coerceAtLeast(0f)
                        val botY = wellTop + 26.dp.toPx()

                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.45f),
                            topLeft = Offset(bx - barWidth / 2f + 1.2.dp.toPx(), topY + 1.dp.toPx()),
                            size = Size(barWidth, (botY - topY).coerceAtLeast(4f)),
                            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                        )
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF7B818A),
                                    Color(0xFFF3F4F6),
                                    Color(0xFF9CA3AF),
                                    Color(0xFF4B5563)
                                ),
                                startX = bx - barWidth / 2f,
                                endX = bx + barWidth / 2f
                            ),
                            topLeft = Offset(bx - barWidth / 2f, topY),
                            size = Size(barWidth, (botY - topY).coerceAtLeast(4f)),
                            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                        )
                        drawCircle(
                            color = if (liftFactor > 0.25f) Color(0xFFFFFFFF) else Color(0xFFD1D5DB),
                            radius = barWidth * 0.62f,
                            center = Offset(bx, topY + 1.5.dp.toPx())
                        )
                    }

                    val rodCount = 12
                    val rodInset = w * 0.28f
                    val rodSpan = w - rodInset * 2f
                    val rodTop = wellBottom - 8.dp.toPx()
                    val rodH = 14.dp.toPx()
                    for (i in 0 until rodCount) {
                        val rx = rodInset + (i.toFloat() / (rodCount - 1).toFloat()) * rodSpan
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color(0xFF6B7280), Color(0xFFE5E7EB), Color(0xFF4B5563)),
                                startX = rx - 1.5.dp.toPx(),
                                endX = rx + 1.5.dp.toPx()
                            ),
                            topLeft = Offset(rx - 1.4.dp.toPx(), rodTop),
                            size = Size(2.8.dp.toPx(), rodH),
                            cornerRadius = CornerRadius(1.4.dp.toPx(), 1.4.dp.toPx())
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 5.dp)
                        .padding(top = 18.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(rowGap)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (row1.size > 10) 2.5.dp else 4.dp)
                    ) {
                        row1.forEachIndexed { idx, ch ->
                            val label = if (keyPage == TypewriterKeyPage.LETTERS && !isPersian && shiftState == 0) ch.lowercase() else ch
                            VintageRoundKey(
                                label = label,
                                isPersian = isPersian && keyPage == TypewriterKeyPage.LETTERS,
                                keyHeight = keyHeight,
                                darkChassis = darkChassis,
                                modifier = Modifier.weight(1f),
                                onPress = { handleCharKey(ch, (idx + 0.5f) / row1.size.toFloat()) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (row2.size <= 9) 14.dp else 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (row2.size > 10) 2.5.dp else 4.dp)
                    ) {
                        row2.forEachIndexed { idx, ch ->
                            val label = if (keyPage == TypewriterKeyPage.LETTERS && !isPersian && shiftState == 0) ch.lowercase() else ch
                            VintageRoundKey(
                                label = label,
                                isPersian = isPersian && keyPage == TypewriterKeyPage.LETTERS,
                                keyHeight = keyHeight,
                                darkChassis = darkChassis,
                                modifier = Modifier.weight(1f),
                                onPress = { handleCharKey(ch, (idx + 0.5f) / row2.size.toFloat()) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VintagePillActionKey(
                            keyHeight = keyHeight,
                            isActiveHighlight = keyPage == TypewriterKeyPage.LETTERS && shiftState > 0,
                            isCrimsonRed = false,
                            darkChassis = darkChassis,
                            modifier = Modifier.weight(1.38f),
                            onPress = {
                                fireTypebarStrike(0.08f, AmessagesSound.PLATEN_KEY_CLICK)
                                when (keyPage) {
                                    TypewriterKeyPage.LETTERS -> shiftState = (shiftState + 1) % 3
                                    TypewriterKeyPage.NUMBERS -> keyPage = TypewriterKeyPage.SYMBOLS
                                    TypewriterKeyPage.SYMBOLS -> keyPage = TypewriterKeyPage.NUMBERS
                                }
                            }
                        ) { inkCol ->
                            when (keyPage) {
                                TypewriterKeyPage.LETTERS -> Icon(
                                    imageVector = if (shiftState == 2) Icons.Default.KeyboardCapslock else Icons.Default.North,
                                    contentDescription = "Shift",
                                    tint = inkCol,
                                    modifier = Modifier.size(18.dp)
                                )
                                TypewriterKeyPage.NUMBERS -> Text(
                                    text = "#+=",
                                    color = inkCol,
                                    fontFamily = FontFamily.Serif,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                TypewriterKeyPage.SYMBOLS -> Text(
                                    text = "123",
                                    color = inkCol,
                                    fontFamily = FontFamily.Serif,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        row3.forEachIndexed { idx, ch ->
                            val displayCh = when {
                                ch == "\u200C" -> "␣"
                                keyPage == TypewriterKeyPage.LETTERS && !isPersian && shiftState == 0 -> ch.lowercase()
                                else -> ch
                            }
                            VintageRoundKey(
                                label = displayCh,
                                isPersian = isPersian && keyPage == TypewriterKeyPage.LETTERS,
                                keyHeight = keyHeight,
                                darkChassis = darkChassis,
                                modifier = Modifier.weight(1f),
                                onPress = { handleCharKey(ch, 0.14f + (idx + 0.5f) / row3.size.toFloat() * 0.70f) }
                            )
                        }

                        VintagePillActionKey(
                            keyHeight = keyHeight,
                            isActiveHighlight = false,
                            isCrimsonRed = true,
                            darkChassis = darkChassis,
                            repeatWhileHeld = true,
                            modifier = Modifier.weight(1.42f),
                            onPress = {
                                fireTypebarStrike(0.92f, AmessagesSound.PLATEN_BACKSPACE)
                                onBackspace()
                            }
                        ) { inkCol ->
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "Backspace",
                                tint = inkCol,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VintagePillActionKey(
                            keyHeight = keyHeight,
                            isActiveHighlight = keyPage != TypewriterKeyPage.LETTERS,
                            isCrimsonRed = false,
                            darkChassis = darkChassis,
                            modifier = Modifier.weight(1.45f),
                            onPress = {
                                fireTypebarStrike(0.10f, AmessagesSound.PLATEN_KEY_CLICK)
                                keyPage = if (keyPage == TypewriterKeyPage.LETTERS) TypewriterKeyPage.NUMBERS else TypewriterKeyPage.LETTERS
                            }
                        ) { inkCol ->
                            Text(
                                text = if (keyPage == TypewriterKeyPage.LETTERS) {
                                    if (isPersian) "۱۲۳" else "123"
                                } else {
                                    if (isPersian) "ابپ" else "ABC"
                                },
                                color = inkCol,
                                fontFamily = if (isPersian) FontFamily.Default else FontFamily.Serif,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        VintageRoundKey(
                            label = if (isPersian) "EN" else "فا",
                            isPersian = !isPersian,
                            keyHeight = keyHeight,
                            darkChassis = darkChassis,
                            modifier = Modifier.weight(1.05f),
                            onPress = {
                                fireTypebarStrike(0.22f, AmessagesSound.PLATEN_LAMP_SWITCH)
                                isPersian = !isPersian
                                keyPage = TypewriterKeyPage.LETTERS
                                shiftState = 0
                            }
                        )

                        VintagePillActionKey(
                            keyHeight = keyHeight,
                            isActiveHighlight = false,
                            isCrimsonRed = false,
                            darkChassis = darkChassis,
                            modifier = Modifier.weight(4.3f),
                            onPress = {
                                fireTypebarStrike(0.50f, AmessagesSound.PLATEN_SPACE_CLACK)
                                onInsertText(" ")
                            }
                        ) { inkCol ->
                            Text(
                                text = if (isPersian) "فاصله · Platen" else "space · Platen",
                                color = inkCol.copy(alpha = 0.55f),
                                fontFamily = if (isPersian) FontFamily.Default else FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        VintagePillActionKey(
                            keyHeight = keyHeight,
                            isActiveHighlight = false,
                            isCrimsonRed = false,
                            darkChassis = darkChassis,
                            modifier = Modifier.weight(1.75f),
                            onPress = {
                                fireTypebarStrike(0.88f, AmessagesSound.PLATEN_BELL_DING)
                                onReturn()
                            }
                        ) { inkCol ->
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardReturn,
                                contentDescription = "Return",
                                tint = inkCol,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            if (!compactPreview) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(top = 2.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val footerInk = if (darkChassis) Color(0xFFA1A1AA) else Color(0xFF4B5563)
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable {
                                fireTypebarStrike(0.15f, AmessagesSound.PLATEN_LAMP_SWITCH)
                                isPersian = !isPersian
                                keyPage = TypewriterKeyPage.LETTERS
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = "Switch Language",
                            tint = footerInk,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                onHideKeyboard()
                            }
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Hide Keyboard",
                            tint = footerInk,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable {
                                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                onToggleVoice()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Voice Typing",
                            tint = footerInk,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VintageRoundKey(
    label: String,
    isPersian: Boolean,
    keyHeight: Dp,
    darkChassis: Boolean,
    onPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestPress by rememberUpdatedState(onPress)
    var pressed by remember { mutableStateOf(false) }

    val travelY by animateDpAsState(
        targetValue = if (pressed) 2.2.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessHigh),
        label = "vkey_travel"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = tween(durationMillis = 55),
        label = "vkey_scale"
    )

    val bezelBrush = Brush.linearGradient(
        colors = listOf(Color(0xFFF8FAFC), Color(0xFFB6BDC7), Color(0xFF6B7280), Color(0xFFE5E7EB))
    )
    val capBrush = if (pressed) {
        Brush.radialGradient(listOf(Color(0xFFD6DAE0), Color(0xFFBFC5CE)))
    } else if (darkChassis) {
        Brush.radialGradient(listOf(Color(0xFFF3F4F6), Color(0xFFD5DAE1)))
    } else {
        Brush.radialGradient(listOf(Color(0xFFFFFFFF), Color(0xFFE4E7EC)))
    }

    Box(
        modifier = modifier
            .height(keyHeight)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    latestPress()
                    waitForUpOrCancellation()
                    pressed = false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(keyHeight - 2.dp)
                .graphicsLayer {
                    translationY = travelY.toPx()
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(
                    elevation = if (pressed) 1.dp else 4.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.65f),
                    spotColor = Color.Black.copy(alpha = 0.70f)
                )
                .clip(CircleShape)
                .background(bezelBrush)
                .padding(2.3.dp)
                .clip(CircleShape)
                .background(capBrush)
                .border(0.6.dp, Color.Black.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = Color(0xFF1E2024),
                fontFamily = if (isPersian) FontFamily.Default else FontFamily.Serif,
                fontSize = if (label.length > 1) 11.5.sp else if (isPersian) 15.sp else 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun VintagePillActionKey(
    keyHeight: Dp,
    isActiveHighlight: Boolean,
    isCrimsonRed: Boolean,
    darkChassis: Boolean,
    onPress: () -> Unit,
    modifier: Modifier = Modifier,
    repeatWhileHeld: Boolean = false,
    content: @Composable (inkColor: Color) -> Unit
) {
    val latestPress by rememberUpdatedState(onPress)
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }

    val travelY by animateDpAsState(
        targetValue = if (pressed) 2.2.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessHigh),
        label = "vpill_travel"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(durationMillis = 55),
        label = "vpill_scale"
    )

    val pillShape = RoundedCornerShape(999.dp)
    val bezelBrush = Brush.linearGradient(
        colors = listOf(Color(0xFFF8FAFC), Color(0xFFB6BDC7), Color(0xFF5C6370), Color(0xFFE5E7EB))
    )
    val capBrush = when {
        isCrimsonRed && pressed -> Brush.verticalGradient(listOf(Color(0xFFB91C1C), Color(0xFF991B1B)))
        isCrimsonRed -> Brush.verticalGradient(listOf(Color(0xFFEF4444), Color(0xFFDC2626), Color(0xFFB91C1C)))
        isActiveHighlight -> Brush.verticalGradient(listOf(Color(0xFFFDE68A), Color(0xFFF59E0B)))
        pressed -> Brush.verticalGradient(listOf(Color(0xFFCFD4DC), Color(0xFFB8BFC9)))
        darkChassis -> Brush.verticalGradient(listOf(Color(0xFFECEEF2), Color(0xFFD0D5DD)))
        else -> Brush.verticalGradient(listOf(Color(0xFFF9FAFB), Color(0xFFE2E6EC)))
    }
    val inkCol = when {
        isCrimsonRed -> Color.White
        isActiveHighlight -> Color(0xFF18181B)
        else -> Color(0xFF1F2226)
    }

    Box(
        modifier = modifier
            .height(keyHeight)
            .pointerInput(repeatWhileHeld) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    latestPress()
                    val repeatJob = if (repeatWhileHeld) {
                        scope.launch {
                            delay(380)
                            while (pressed) {
                                latestPress()
                                delay(75)
                            }
                        }
                    } else null
                    waitForUpOrCancellation()
                    pressed = false
                    repeatJob?.cancel()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(keyHeight - 2.dp)
                .graphicsLayer {
                    translationY = travelY.toPx()
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(
                    elevation = if (pressed) 1.dp else 4.dp,
                    shape = pillShape,
                    ambientColor = Color.Black.copy(alpha = 0.65f),
                    spotColor = Color.Black.copy(alpha = 0.70f)
                )
                .clip(pillShape)
                .background(bezelBrush)
                .padding(2.3.dp)
                .clip(pillShape)
                .background(capBrush)
                .border(0.6.dp, Color.Black.copy(alpha = 0.16f), pillShape),
            contentAlignment = Alignment.Center
        ) {
            content(inkCol)
        }
    }
}
