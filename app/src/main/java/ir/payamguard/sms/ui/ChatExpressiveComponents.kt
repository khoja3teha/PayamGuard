package ir.payamguard.sms.ui

import android.content.Context
import android.provider.Telephony
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.EmojiFoodBeverage
import androidx.compose.material.icons.outlined.EmojiNature
import androidx.compose.material.icons.outlined.EmojiPeople
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Computes grouped Material You Expressive pill corners for consecutive chat bubbles
 * matching the warm Google Messages layout (1.jpg).
 */
fun computeGroupedBubbleShape(
    isSent: Boolean,
    isRtlLayout: Boolean,
    samePrev: Boolean,
    sameNext: Boolean,
    baseRadius: Dp
): RoundedCornerShape {
    val full = baseRadius.coerceIn(16.dp, 26.dp)
    val tight = 6.dp
    // Inner edge is on the right for sent messages (in LTR & AbsoluteAlignment.CenterRight),
    // and on the left for received messages.
    val innerIsEnd = if (isRtlLayout) !isSent else isSent
    val topInner = if (samePrev) tight else full
    val bottomInner = if (sameNext) tight else full
    return if (innerIsEnd) {
        RoundedCornerShape(
            topStart = full,
            topEnd = topInner,
            bottomStart = full,
            bottomEnd = bottomInner
        )
    } else {
        RoundedCornerShape(
            topStart = topInner,
            topEnd = full,
            bottomStart = bottomInner,
            bottomEnd = full
        )
    }
}

/**
 * Expressive chat composer bar matching 1.jpg & 6.jpg:
 * Rounded pill with (+) quick menu, text field, Emoji/Sticker toggle, Bank Card icon,
 * plus separate circular olive/accent Voice/Send action button on the side.
 */
@Composable
fun ExpressiveChatComposer(
    inputField: TextFieldValue,
    onInputChange: (TextFieldValue) -> Unit,
    hint: String,
    isDarkTheme: Boolean,
    isEnglish: Boolean,
    showEmojiPicker: Boolean,
    isVoiceActive: Boolean,
    onToggleEmoji: () -> Unit,
    onOpenCardPicker: () -> Unit,
    onOpenSearchInChat: () -> Unit,
    onOpenChatTheme: () -> Unit,
    onToggleVoice: () -> Unit,
    onSend: () -> Unit
) {
    val palTokens = LocalAppPaletteTokens.current
    val pillBg = if (palTokens.isCustomPalette) palTokens.chipBg else if (isDarkTheme) Color(0xFF241E1A) else Color(0xFFF3F4F6)
    val iconTint = if (palTokens.isCustomPalette) palTokens.primaryInk.copy(alpha = 0.80f) else if (isDarkTheme) Color(0xFFD6CCC4) else Color(0xFF4B5563)
    val hintColor = if (palTokens.isCustomPalette) palTokens.secondaryInk else if (isDarkTheme) Color(0xFFA69B92) else Color(0xFF9CA3AF)
    val textColor = if (palTokens.isCustomPalette) palTokens.primaryInk else if (isDarkTheme) Color(0xFFF5EFEA) else Color(0xFF111827)
    val hasText = inputField.text.isNotBlank()

    val actionCircleBg = when {
        isVoiceActive -> MaterialTheme.colorScheme.error
        hasText -> if (palTokens.isCustomPalette) palTokens.accent else if (isDarkTheme) Color(0xFFFFBE92) else Color(0xFF0A84FF)
        else -> if (palTokens.isCustomPalette) palTokens.accent.copy(alpha = 0.22f) else if (isDarkTheme) Color(0xFF465224) else Color(0xFF4F5D2F)
    }
    val actionCircleTint = when {
        isVoiceActive -> Color.White
        hasText -> if (palTokens.isCustomPalette) palTokens.onAccent else if (isDarkTheme) Color(0xFF1A120B) else Color.White
        else -> if (palTokens.isCustomPalette) palTokens.accent else Color(0xFFE7F0C8)
    }

    var plusMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(pillBg)
                .border(
                    width = 0.8.dp,
                    color = if (isDarkTheme) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(30.dp)
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                IconButton(
                    onClick = { plusMenuExpanded = true },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AddCircleOutline,
                        contentDescription = if (isEnglish) "More actions" else "گزینه‌های بیشتر",
                        tint = iconTint,
                        modifier = Modifier.size(23.dp)
                    )
                }
                DropdownMenu(
                    expanded = plusMenuExpanded,
                    onDismissRequest = { plusMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(if (isEnglish) "Insert Bank Card" else "ارسال شماره کارت / شبا") },
                        leadingIcon = { Icon(Icons.Default.CreditCard, null) },
                        onClick = {
                            plusMenuExpanded = false
                            onOpenCardPicker()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isEnglish) "Search in chat" else "جستجو در گفتگو") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        onClick = {
                            plusMenuExpanded = false
                            onOpenSearchInChat()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isEnglish) "Chat theme" else "تم گفتگو") },
                        leadingIcon = { Icon(Icons.Default.EmojiEmotions, null) },
                        onClick = {
                            plusMenuExpanded = false
                            onOpenChatTheme()
                        }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (inputField.text.isEmpty()) {
                    Text(
                        text = hint,
                        fontSize = 15.5.sp,
                        color = hintColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = inputField,
                    onValueChange = onInputChange,
                    maxLines = 4,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = textColor,
                        fontSize = 15.5.sp
                    ),
                    cursorBrush = SolidColor(if (isDarkTheme) Color(0xFFFFBE92) else Color(0xFF0A84FF)),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            IconButton(
                onClick = onToggleEmoji,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = if (showEmojiPicker) Icons.Default.Keyboard else Icons.Outlined.SentimentSatisfied,
                    contentDescription = if (isEnglish) "Emoji & Stickers" else "ایموجی و استیکر",
                    tint = if (showEmojiPicker) (if (isDarkTheme) Color(0xFFFFBE92) else Color(0xFF0A84FF)) else iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }

            IconButton(
                onClick = onOpenCardPicker,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CreditCard,
                    contentDescription = if (isEnglish) "Bank Card" else "کارت بانکی",
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Separate circular Voice / Send button matching 1.jpg & 6.jpg
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(actionCircleBg)
                .clickable {
                    if (hasText) onSend() else onToggleVoice()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when {
                    isVoiceActive -> Icons.Default.StopCircle
                    hasText -> Icons.AutoMirrored.Filled.Send
                    else -> Icons.Default.GraphicEq
                },
                contentDescription = if (hasText) {
                    if (isEnglish) "Send" else "ارسال"
                } else {
                    if (isEnglish) "Voice typing" else "تایپ صوتی"
                },
                tint = actionCircleTint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * Full-screen blurred focus overlay for long-pressed chat messages matching 2.jpg:
 * Keeps the selected message crisp and unblurred while blurring the rest of the chat,
 * with a sleek dark floating action card right beneath the message.
 */
@Composable
fun BlurredMessageActionOverlay(
    visible: Boolean,
    messageBody: String,
    isSent: Boolean,
    bubbleBg: Color,
    bubbleTextColor: Color,
    bubbleShape: RoundedCornerShape,
    isStarred: Boolean,
    isDarkTheme: Boolean,
    isEnglish: Boolean,
    currentBubbleColorKey: String,
    fontScale: Float,
    strings: AppStrings,
    onForward: () -> Unit,
    onCopy: () -> Unit,
    onToggleStar: () -> Unit,
    onDelete: () -> Unit,
    onSelectMore: () -> Unit,
    onShare: () -> Unit,
    onChangeGlobalBubbleColor: (String) -> Unit,
    onInfo: () -> Unit,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(170)),
        exit = fadeOut(tween(140))
    ) {
        val scrimColor = if (isDarkTheme) Color.Black.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.30f)
        val menuBg = if (isDarkTheme) Color(0xFF251E19) else Color(0xFFFFFFFF)
        val menuText = if (isDarkTheme) Color(0xFFF3ECE6) else Color(0xFF111827)
        val menuIconTint = if (isDarkTheme) Color(0xFFD9CFC6) else Color(0xFF374151)
        val menuBorder = if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                horizontalAlignment = if (isSent) AbsoluteAlignment.Right else AbsoluteAlignment.Left,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Focused crisp message bubble
                Surface(
                    color = bubbleBg,
                    contentColor = bubbleTextColor,
                    shape = bubbleShape,
                    shadowElevation = 10.dp,
                    modifier = Modifier.widthIn(max = 315.dp)
                ) {
                    Text(
                        text = messageBody,
                        fontSize = (15.5f * fontScale).sp,
                        lineHeight = (21.5f * fontScale).sp,
                        color = bubbleTextColor,
                        maxLines = 8,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }

                // Floating action menu card matching 2.jpg
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.92f),
                    exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.94f)
                ) {
                    Surface(
                        color = menuBg,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(0.75.dp, menuBorder),
                        shadowElevation = 14.dp,
                        modifier = Modifier.width(220.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            BlurMenuRow(
                                icon = Icons.AutoMirrored.Filled.Forward,
                                label = strings.forwardAction,
                                iconTint = menuIconTint,
                                textColor = menuText,
                                onClick = onForward
                            )
                            BlurMenuRow(
                                icon = Icons.Outlined.ContentCopy,
                                label = strings.copyAction,
                                iconTint = menuIconTint,
                                textColor = menuText,
                                onClick = onCopy
                            )
                            BlurMenuRow(
                                icon = if (isStarred) Icons.Default.Star else Icons.Outlined.StarBorder,
                                label = strings.starAction,
                                iconTint = if (isStarred) Color(0xFFFFC107) else menuIconTint,
                                textColor = menuText,
                                onClick = onToggleStar
                            )
                            BlurMenuRow(
                                icon = Icons.Outlined.Delete,
                                label = strings.delete,
                                iconTint = menuIconTint,
                                textColor = menuText,
                                onClick = onDelete
                            )
                            BlurMenuRow(
                                icon = Icons.Default.Checklist,
                                label = strings.selectMoreAction,
                                iconTint = menuIconTint,
                                textColor = menuText,
                                onClick = onSelectMore
                            )
                            BlurMenuRow(
                                icon = Icons.Outlined.Share,
                                label = strings.shareSubmenuLabel,
                                iconTint = menuIconTint,
                                textColor = menuText,
                                onClick = onShare
                            )
                            var showColorRow by remember { mutableStateOf(false) }
                            BlurMenuRow(
                                icon = Icons.Outlined.Palette,
                                label = if (isEnglish) "Bubble color" else "رنگ حباب گفتگو",
                                iconTint = menuIconTint,
                                textColor = menuText,
                                onClick = { showColorRow = !showColorRow }
                            )
                            AnimatedVisibility(visible = showColorRow) {
                                val paletteOptions = remember {
                                    listOf(
                                        "PEACH" to Color(0xFFF6B889),
                                        "OCEAN" to Color(0xFF38BDF8),
                                        "EMERALD" to Color(0xFF34D399),
                                        "VIOLET" to Color(0xFFC084FC),
                                        "ROSE" to Color(0xFFFB7185),
                                        "PRIMARY" to Color(0xFF0A84FF)
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    paletteOptions.forEach { (key, swatch) ->
                                        val selected = currentBubbleColorKey == key
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(swatch)
                                                .border(
                                                    width = if (selected) 2.5.dp else 1.dp,
                                                    color = if (selected) Color.White else Color.Black.copy(alpha = 0.2f),
                                                    shape = CircleShape
                                                )
                                                .clickable {
                                                    onChangeGlobalBubbleColor(key)
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = Color.Black,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            BlurMenuRow(
                                icon = Icons.Outlined.Info,
                                label = strings.infoAction,
                                iconTint = menuIconTint,
                                textColor = menuText,
                                onClick = onInfo
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BlurMenuRow(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = label,
            color = textColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private data class EmojiEntry(
    val char: String,
    val keywords: String
)

private data class EmojiCategoryData(
    val id: String,
    val titleEn: String,
    val titleFa: String,
    val icon: ImageVector,
    val items: List<EmojiEntry>
)

private val DefaultRecentEmojis = listOf(
    "🙏", "😂", "😄", "🌹", "😀", "😘", "❤️", "👍", "🤦",
    "😍", "😐", "🙁", "👌", "😅", "👏", "😢", "✅", "🥰"
)

private val ExpressiveEmojiCategories: List<EmojiCategoryData> = listOf(
    EmojiCategoryData(
        id = "smileys",
        titleEn = "SMILEYS AND EMOTIONS",
        titleFa = "شکلک‌ها و احساسات",
        icon = Icons.Outlined.SentimentSatisfied,
        items = listOf(
            EmojiEntry("😀", "smile happy خنده لبخند"),
            EmojiEntry("😃", "smile grin شاد"),
            EmojiEntry("😄", "happy laugh خنده"),
            EmojiEntry("😁", "grin teeth خوشحال"),
            EmojiEntry("😆", "laugh haha قهقهه"),
            EmojiEntry("😅", "sweat laugh عرق خنده"),
            EmojiEntry("😂", "joy lol cry laugh خنده گریه"),
            EmojiEntry("🤣", "rofl laugh قهقهه"),
            EmojiEntry("😭", "cry sad tears گریه ناراحت"),
            EmojiEntry("😉", "wink چشمک"),
            EmojiEntry("😊", "blush smile لبخند"),
            EmojiEntry("😇", "angel halo فرشته"),
            EmojiEntry("🥰", "love hearts عاشق"),
            EmojiEntry("😍", "heart eyes عشق"),
            EmojiEntry("🤩", "star eyes ذوق"),
            EmojiEntry("😘", "kiss بوس"),
            EmojiEntry("😗", "kiss بوسه"),
            EmojiEntry("☺️", "warm smile مهربان"),
            EmojiEntry("😋", "yum delicious خوشمزه"),
            EmojiEntry("😜", "crazy wink شیطون"),
            EmojiEntry("🤪", "zany دیوونه"),
            EmojiEntry("🤔", "think hmm فکر"),
            EmojiEntry("🤨", "skeptic شک"),
            EmojiEntry("😐", "neutral پوکر"),
            EmojiEntry("😑", "expressionless بی‌حس"),
            EmojiEntry("🙄", "eyeroll چشم"),
            EmojiEntry("😏", "smirk پوزخند"),
            EmojiEntry("😴", "sleep خواب"),
            EmojiEntry("🤒", "sick مریض"),
            EmojiEntry("🤯", "mindblown تعجب"),
            EmojiEntry("🥳", "party celebrate جشن تبریک"),
            EmojiEntry("😎", "cool sunglasses خفن"),
            EmojiEntry("🤓", "nerd عینکی"),
            EmojiEntry("🙁", "sad frown ناراحت"),
            EmojiEntry("😢", "sad tear اشک"),
            EmojiEntry("😡", "angry mad عصبانی"),
            EmojiEntry("🤬", "rage فحش عصبانی")
        )
    ),
    EmojiCategoryData(
        id = "people",
        titleEn = "GESTURES & HEARTS",
        titleFa = "دست‌ها و قلب‌ها",
        icon = Icons.Outlined.EmojiPeople,
        items = listOf(
            EmojiEntry("🙏", "pray thanks please ممنون مرسی التماس"),
            EmojiEntry("👍", "thumbs up ok like اوکی خوب تایید"),
            EmojiEntry("👎", "thumbs down bad بد"),
            EmojiEntry("👌", "ok perfect عالی باشه"),
            EmojiEntry("👏", "clap bravo دست زدن آفرین"),
            EmojiEntry("🤝", "handshake deal توافق دست"),
            EmojiEntry("🙌", "celebrate hands هورا"),
            EmojiEntry("💪", "strong power قوی"),
            EmojiEntry("👋", "wave hi bye سلام خداحافظ"),
            EmojiEntry("🤦", "facepalm ای بابا"),
            EmojiEntry("🤷", "shrug نمیدونم"),
            EmojiEntry("❤️", "red heart love قلب عشق"),
            EmojiEntry("🧡", "orange heart قلب نارنجی"),
            EmojiEntry("💛", "yellow heart قلب زرد"),
            EmojiEntry("💚", "green heart قلب سبز"),
            EmojiEntry("💙", "blue heart قلب آبی"),
            EmojiEntry("💜", "purple heart قلب بنفش"),
            EmojiEntry("🖤", "black heart قلب مشکی"),
            EmojiEntry("🤍", "white heart قلب سفید"),
            EmojiEntry("💔", "broken heart دل شکسته"),
            EmojiEntry("💯", "100 perfect صد"),
            EmojiEntry("🔥", "fire hot lit آتیش خفن"),
            EmojiEntry("✨", "sparkles shine درخشش"),
            EmojiEntry("⭐", "star ستاره"),
            EmojiEntry("🎉", "party confetti تبریک جشن"),
            EmojiEntry("🎁", "gift present کادو هدیه"),
            EmojiEntry("✅", "check done ok تیک تایید")
        )
    ),
    EmojiCategoryData(
        id = "nature",
        titleEn = "NATURE & FLOWERS",
        titleFa = "طبیعت و گل‌ها",
        icon = Icons.Outlined.EmojiNature,
        items = listOf(
            EmojiEntry("🌹", "rose flower گل رز"),
            EmojiEntry("🌷", "tulip flower لاله"),
            EmojiEntry("🌸", "blossom شکوفه"),
            EmojiEntry("💐", "bouquet دسته گل"),
            EmojiEntry("🌻", "sunflower آفتابگردان"),
            EmojiEntry("🌿", "herb leaf برگ"),
            EmojiEntry("☀️", "sun morning آفتاب صبح"),
            EmojiEntry("🌙", "moon night ماه شب"),
            EmojiEntry("⛅", "cloud ابر"),
            EmojiEntry("🌧️", "rain بارون"),
            EmojiEntry("❄️", "snow برف"),
            EmojiEntry("🌈", "rainbow رنگین کمان"),
            EmojiEntry("🐱", "cat گربه"),
            EmojiEntry("🐶", "dog سگ"),
            EmojiEntry("🦋", "butterfly پروانه"),
            EmojiEntry("🕊️", "dove peace کبوتر"),
            EmojiEntry("🦁", "lion شیر"),
            EmojiEntry("🦅", "eagle عقاب")
        )
    ),
    EmojiCategoryData(
        id = "food",
        titleEn = "FOOD & DRINK",
        titleFa = "غذا و نوشیدنی",
        icon = Icons.Outlined.EmojiFoodBeverage,
        items = listOf(
            EmojiEntry("☕", "coffee tea قهوه چای"),
            EmojiEntry("🍵", "tea چای"),
            EmojiEntry("🍕", "pizza پیتزا"),
            EmojiEntry("🍔", "burger برگر"),
            EmojiEntry("🍟", "fries سیب زمینی"),
            EmojiEntry("🍗", "chicken مرغ"),
            EmojiEntry("🍉", "watermelon هندوانه"),
            EmojiEntry("🍎", "apple سیب"),
            EmojiEntry("🍓", "strawberry توت فرنگی"),
            EmojiEntry("🍰", "cake کیک"),
            EmojiEntry("🎂", "birthday cake تولد"),
            EmojiEntry("🍫", "chocolate شکلات"),
            EmojiEntry("🍦", "ice cream بستنی"),
            EmojiEntry("🥤", "drink نوشیدنی"),
            EmojiEntry("🍽️", "dinner lunch شام ناهار"),
            EmojiEntry("🥘", "food غذا"),
            EmojiEntry("🍩", "donut دونات"),
            EmojiEntry("🍿", "popcorn پاپ کورن")
        )
    ),
    EmojiCategoryData(
        id = "places",
        titleEn = "TRAVEL & OBJECTS",
        titleFa = "سفر و اشیاء",
        icon = Icons.Outlined.LocationCity,
        items = listOf(
            EmojiEntry("🚗", "car drive ماشین"),
            EmojiEntry("🚕", "taxi تاکسی"),
            EmojiEntry("✈️", "plane flight هواپیما"),
            EmojiEntry("🏠", "home house خونه"),
            EmojiEntry("🏢", "office work شرکت کار"),
            EmojiEntry("🏥", "hospital بیمارستان"),
            EmojiEntry("📍", "pin location لوکیشن مکان"),
            EmojiEntry("📞", "phone call تلفن تماس"),
            EmojiEntry("📱", "mobile گوشی"),
            EmojiEntry("💳", "card bank کارت بانکی"),
            EmojiEntry("💰", "money cash پول"),
            EmojiEntry("📄", "document سند"),
            EmojiEntry("🔑", "key کلید"),
            EmojiEntry("⏰", "alarm time ساعت"),
            EmojiEntry("📅", "calendar تقویم"),
            EmojiEntry("📷", "camera دوربین"),
            EmojiEntry("🎵", "music آهنگ"),
            EmojiEntry("💼", "briefcase کیف کار")
        )
    ),
    EmojiCategoryData(
        id = "symbols",
        titleEn = "ACTIVITY & SYMBOLS",
        titleFa = "نمادها و فعالیت",
        icon = Icons.Outlined.EmojiEvents,
        items = listOf(
            EmojiEntry("🏆", "trophy win جام قهرمان"),
            EmojiEntry("⚽", "soccer football فوتبال"),
            EmojiEntry("🎯", "target goal هدف"),
            EmojiEntry("🎮", "game بازی"),
            EmojiEntry("❗", "exclamation مهم"),
            EmojiEntry("❓", "question سوال"),
            EmojiEntry("❌", "cross no cancel لغو"),
            EmojiEntry("⚠️", "warning هشدار"),
            EmojiEntry("🔔", "bell alert زنگ"),
            EmojiEntry("🔕", "mute سایلنت"),
            EmojiEntry("🔒", "lock قفل"),
            EmojiEntry("💬", "chat پیام"),
            EmojiEntry("📌", "pin پین"),
            EmojiEntry("🕒", "clock ساعت"),
            EmojiEntry("➡️", "arrow فلش"),
            EmojiEntry("✔️", "check تیک"),
            EmojiEntry("➕", "plus بعلاوه"),
            EmojiEntry("➖", "minus منها")
        )
    )
)

private data class OfflineStickerItem(
    val emoji: String,
    val labelFa: String,
    val labelEn: String,
    val tintHex: Long
)

private val OfflineStickers = listOf(
    OfflineStickerItem("👋", "سلام!", "Hello!", 0xFF3A2D25),
    OfflineStickerItem("🙏", "ممنون", "Thanks!", 0xFF2D3627),
    OfflineStickerItem("👌", "باشه", "Sounds good", 0xFF27333D),
    OfflineStickerItem("🔥", "عالیه!", "Awesome!", 0xFF3E2924),
    OfflineStickerItem("❤️", "مرسی عزیزم", "Love it", 0xFF3E242E),
    OfflineStickerItem("🎉", "مبارکه!", "Congrats!", 0xFF382C3D),
    OfflineStickerItem("🚗", "در راهم", "On my way", 0xFF273536),
    OfflineStickerItem("📍", "رسیدم", "Arrived", 0xFF2E3829),
    OfflineStickerItem("📞", "زنگ بزن", "Call me", 0xFF363125),
    OfflineStickerItem("☀️", "صبح بخیر", "Good morning", 0xFF3D3422),
    OfflineStickerItem("🌙", "شب بخیر", "Good night", 0xFF24283B),
    OfflineStickerItem("🌹", "فدات", "For you", 0xFF3D2529)
)

private val OfflineKaomojis = listOf(
    "(◕‿◕)", "¯\\_(ツ)_/¯", "(づ｡◕‿‿◕｡)づ", "(•̀ᴗ•́)و",
    "♥‿♥", "(╯°□°）╯︵ ┻━┻", "(っ˘ω˘ς)", "(¬‿¬)",
    "(*^▽^*)", "(；一_一)", "(T_T)", "(ง •̀_•́)ง"
)

private val OfflineQuickRepliesFa = listOf(
    "سلام، خوب هستید؟",
    "الان سر کارم، بعدا تماس می‌گیرم.",
    "باشه، هماهنگ می‌کنیم.",
    "رسیدم.",
    "لطفاً شماره کارتت رو بفرست.",
    "تاییده ✅"
)

private val OfflineQuickRepliesEn = listOf(
    "Hey, how are you?",
    "I'm busy right now, I'll call you back.",
    "Sounds good, let's do it.",
    "I've arrived.",
    "Please send your card number.",
    "Confirmed ✅"
)

/**
 * Expressive Emoji / Stickers / Kaomoji / Quick panel matching 6.jpg:
 * - Top 4-tab pill bar (Emoji | Stickers | Kaomoji | Quick)
 * - Live search bar ("Search emoji")
 * - RECENTS + categorized 9-column emoji grid
 * - Bottom category strip with circular active highlight + Backspace key on the right
 */
@Composable
fun ExpressiveEmojiStickerPanel(
    isDarkTheme: Boolean,
    isEnglish: Boolean,
    onInsertText: (String) -> Unit,
    onBackspace: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("payamguard_emoji_recents", Context.MODE_PRIVATE) }
    var recents by remember {
        val saved = prefs.getString("recents_csv", null)
        val initial = if (saved.isNullOrBlank()) DefaultRecentEmojis
        else saved.split(",").filter { it.isNotBlank() }.ifEmpty { DefaultRecentEmojis }
        mutableStateOf(initial)
    }

    fun recordRecent(emoji: String) {
        val updated = (listOf(emoji) + recents.filterNot { it == emoji }).take(18)
        recents = updated
        prefs.edit().putString("recents_csv", updated.joinToString(",")).apply()
    }

    var selectedTopTab by remember { mutableIntStateOf(0) } // 0=Emoji, 1=Stickers, 2=Kaomoji, 3=Quick
    var selectedCategoryIdx by remember { mutableIntStateOf(0) } // 0=Recents, 1..N=Categories
    var searchQuery by remember { mutableStateOf("") }

    val panelBg = if (isDarkTheme) Color(0xFF1C1612) else Color(0xFFF3F4F6)
    val tabTrackBg = if (isDarkTheme) Color(0xFF140F0C) else Color(0xFFE5E7EB)
    val activeTabBg = if (isDarkTheme) Color(0xFFE7C5AA) else Color(0xFF111827)
    val activeTabText = if (isDarkTheme) Color(0xFF1A120B) else Color.White
    val inactiveTabText = if (isDarkTheme) Color(0xFFE7DFD8) else Color(0xFF374151)
    val searchBg = if (isDarkTheme) Color(0xFF120D0A) else Color.White
    val mutedText = if (isDarkTheme) Color(0xFFA69B92) else Color(0xFF6B7280)
    val activeCatBg = if (isDarkTheme) Color(0xFF4A372B) else Color(0xFFE5E7EB)
    val activeCatTint = if (isDarkTheme) Color(0xFFFFBE92) else Color(0xFF111827)
    val inactiveCatTint = if (isDarkTheme) Color(0xFFD0C5BC) else Color(0xFF6B7280)

    val topTabs = if (isEnglish) {
        listOf("Emoji", "Stickers", "Kaomoji", "Quick")
    } else {
        listOf("ایموجی", "استیکر", "شکلک", "سریع")
    }

    Surface(
        color = panelBg,
        modifier = Modifier
            .fillMaxWidth()
            .height(332.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 8.dp)
        ) {
            // 1. Segmented 4-tab pill bar matching 6.jpg
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(tabTrackBg)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                topTabs.forEachIndexed { idx, title ->
                    val isSelected = selectedTopTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(21.dp))
                            .background(if (isSelected) activeTabBg else Color.Transparent)
                            .clickable { selectedTopTab = idx }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            color = if (isSelected) activeTabText else inactiveTabText,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // 2. Search pill ("Search emoji") matching 6.jpg
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(searchBg)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = mutedText,
                    modifier = Modifier.size(19.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = if (isEnglish) "Search emoji" else "جستجوی ایموجی...",
                            color = mutedText,
                            fontSize = 14.5.sp
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = if (isDarkTheme) Color(0xFFF3ECE6) else Color(0xFF111827),
                            fontSize = 14.5.sp
                        ),
                        cursorBrush = SolidColor(if (isDarkTheme) Color(0xFFFFBE92) else Color(0xFF0A84FF)),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // 3. Content area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (selectedTopTab) {
                    0 -> {
                        val query = searchQuery.trim()
                        if (query.isNotEmpty()) {
                            val filtered = remember(query) {
                                ExpressiveEmojiCategories
                                    .flatMap { it.items }
                                    .filter { it.keywords.contains(query, ignoreCase = true) || it.char == query }
                                    .map { it.char }
                                    .distinct()
                            }
                            if (filtered.isEmpty()) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (isEnglish) "No matching emoji" else "ایموجی یافت نشد",
                                        color = mutedText,
                                        fontSize = 13.sp
                                    )
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    filtered.chunked(9).forEach { row ->
                                        EmojiGridRow(row) { emoji ->
                                            recordRecent(emoji)
                                            onInsertText(emoji)
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (selectedCategoryIdx == 0) {
                                    item(key = "hdr_recents") {
                                        Text(
                                            text = if (isEnglish) "RECENTS" else "اخیر",
                                            color = mutedText,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.8.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                        )
                                    }
                                    items(recents.chunked(9)) { row ->
                                        EmojiGridRow(row) { emoji ->
                                            recordRecent(emoji)
                                            onInsertText(emoji)
                                        }
                                    }
                                }

                                val catsToShow = if (selectedCategoryIdx == 0) {
                                    ExpressiveEmojiCategories
                                } else {
                                    listOf(ExpressiveEmojiCategories[(selectedCategoryIdx - 1).coerceIn(0, ExpressiveEmojiCategories.lastIndex)])
                                }

                                catsToShow.forEach { cat ->
                                    item(key = "hdr_${cat.id}") {
                                        Text(
                                            text = if (isEnglish) cat.titleEn else cat.titleFa,
                                            color = mutedText,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.8.sp,
                                            modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 4.dp)
                                        )
                                    }
                                    items(cat.items.map { it.char }.chunked(9)) { row ->
                                        EmojiGridRow(row) { emoji ->
                                            recordRecent(emoji)
                                            onInsertText(emoji)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        val query = searchQuery.trim()
                        val list = remember(query) {
                            if (query.isEmpty()) OfflineStickers
                            else OfflineStickers.filter {
                                it.labelFa.contains(query, true) || it.labelEn.contains(query, true)
                            }
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(list.chunked(3)) { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    row.forEach { st ->
                                        val label = if (isEnglish) st.labelEn else st.labelFa
                                        Surface(
                                            color = if (isDarkTheme) Color(st.tintHex) else Color.White,
                                            shape = RoundedCornerShape(18.dp),
                                            border = BorderStroke(
                                                0.7.dp,
                                                if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { onInsertText("$label ${st.emoji}") }
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(text = st.emoji, fontSize = 28.sp)
                                                Text(
                                                    text = label,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isDarkTheme) Color(0xFFF3ECE6) else Color(0xFF111827),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }

                    2 -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(OfflineKaomojis.chunked(2)) { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    row.forEach { kao ->
                                        Surface(
                                            color = if (isDarkTheme) Color(0xFF28211C) else Color.White,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { onInsertText(kao) }
                                        ) {
                                            Text(
                                                text = kao,
                                                fontSize = 14.sp,
                                                color = if (isDarkTheme) Color(0xFFF3ECE6) else Color(0xFF111827),
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
                                            )
                                        }
                                    }
                                    if (row.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    else -> {
                        val replies = if (isEnglish) OfflineQuickRepliesEn else OfflineQuickRepliesFa
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(replies) { reply ->
                                Surface(
                                    color = if (isDarkTheme) Color(0xFF28211C) else Color.White,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onInsertText(reply) }
                                ) {
                                    Text(
                                        text = reply,
                                        fontSize = 14.sp,
                                        color = if (isDarkTheme) Color(0xFFF3ECE6) else Color(0xFF111827),
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Bottom category bar + Backspace button matching 6.jpg
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(panelBg)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val catIcons = listOf(Icons.Outlined.AccessTime) + ExpressiveEmojiCategories.map { it.icon }
                    catIcons.forEachIndexed { idx, icon ->
                        val active = selectedTopTab == 0 && selectedCategoryIdx == idx
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (active) activeCatBg else Color.Transparent)
                                .clickable {
                                    selectedTopTab = 0
                                    selectedCategoryIdx = idx
                                    searchQuery = ""
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (active) activeCatTint else inactiveCatTint,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onBackspace,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Backspace,
                        contentDescription = if (isEnglish) "Backspace" else "پاک کردن",
                        tint = inactiveCatTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmojiGridRow(
    emojis: List<String>,
    onPick: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        emojis.forEach { emoji ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onPick(emoji) }
                    .padding(vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = emoji,
                    fontSize = 24.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
        repeat(9 - emojis.size) {
            Spacer(Modifier.weight(1f))
        }
    }
}


@Composable
fun OutgoingSeenStatusReveal(
    visible: Boolean,
    status: Int,
    type: Int,
    timeText: String,
    isDarkTheme: Boolean,
    isEnglish: Boolean,
    modifier: Modifier = Modifier
) {
    val isDelivered = status == Telephony.Sms.STATUS_COMPLETE
    val isFailed = status == Telephony.Sms.STATUS_FAILED || type == Telephony.Sms.MESSAGE_TYPE_FAILED

    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(
            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
        ) + fadeIn(tween(170)),
        exit = shrinkVertically(tween(140)) + fadeOut(tween(110)),
        modifier = modifier
    ) {
        val mutedColor = if (isDarkTheme) Color(0xFFA1A1AA) else Color(0xFF6B7280)
        val statusLabel = when {
            isFailed -> if (isEnglish) "Failed" else "ناموفق"
            isDelivered -> if (isEnglish) "Delivered" else "تحویل شد"
            else -> if (isEnglish) "Sent" else "ارسال شد"
        }
        val labelColor = when {
            isFailed -> Color(0xFFEF4444)
            isDelivered -> Color(0xFF10B981)
            else -> mutedColor
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(top = 3.dp, end = 6.dp, start = 6.dp, bottom = 2.dp)
        ) {
            Text(
                text = "$statusLabel · $timeText",
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = labelColor.copy(alpha = 0.85f),
                maxLines = 1
            )
            SeenMicroTick(
                isDelivered = isDelivered,
                isFailed = isFailed,
                isDarkTheme = isDarkTheme
            )
        }
    }
}

@Composable
fun SeenMicroTick(
    isDelivered: Boolean,
    isFailed: Boolean,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier.size(width = 15.dp, height = 10.dp)
) {
    var revealedOnce by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        revealedOnce = true
    }

    val firstProgress by animateFloatAsState(
        targetValue = if (revealedOnce) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "seen_first_tick"
    )
    val secondProgress by animateFloatAsState(
        targetValue = if (revealedOnce && isDelivered && !isFailed) 1f else 0f,
        animationSpec = tween(durationMillis = 320, delayMillis = 90, easing = FastOutSlowInEasing),
        label = "seen_second_tick"
    )
    val tickColor by animateColorAsState(
        targetValue = when {
            isFailed -> Color(0xFFEF4444)
            isDelivered -> Color(0xFF10B981)
            isDarkTheme -> Color(0xFFA1A1AA)
            else -> Color(0xFF52525B)
        },
        animationSpec = tween(durationMillis = 260),
        label = "seen_tick_color"
    )
    val popScale by animateFloatAsState(
        targetValue = if (revealedOnce && isDelivered && !isFailed) 1.0f else 0.92f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
        label = "seen_pop_scale"
    )

    Canvas(
        modifier = modifier.graphicsLayer {
            scaleX = popScale
            scaleY = popScale
        }
    ) {
        val stroke = Stroke(
            width = 1.35.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        val w = size.width
        val h = size.height

        if (isFailed) {
            drawLine(
                color = tickColor,
                start = androidx.compose.ui.geometry.Offset(w * 0.25f, h * 0.2f),
                end = androidx.compose.ui.geometry.Offset(w * 0.75f, h * 0.8f),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round
            )
            drawLine(
                color = tickColor,
                start = androidx.compose.ui.geometry.Offset(w * 0.75f, h * 0.2f),
                end = androidx.compose.ui.geometry.Offset(w * 0.25f, h * 0.8f),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round
            )
            return@Canvas
        }

        val shiftX = if (isDelivered) 0f else w * 0.14f
        val tick1Full = Path().apply {
            moveTo(w * 0.06f + shiftX, h * 0.56f)
            lineTo(w * 0.28f + shiftX, h * 0.84f)
            lineTo(w * 0.64f + shiftX, h * 0.18f)
        }
        val m1 = PathMeasure().apply { setPath(tick1Full, false) }
        val tick1Anim = Path()
        m1.getSegment(0f, m1.length * firstProgress, tick1Anim, true)
        drawPath(path = tick1Anim, color = tickColor, style = stroke)

        if (secondProgress > 0.01f) {
            val tick2Full = Path().apply {
                moveTo(w * 0.36f, h * 0.56f)
                lineTo(w * 0.57f, h * 0.84f)
                lineTo(w * 0.94f, h * 0.18f)
            }
            val m2 = PathMeasure().apply { setPath(tick2Full, false) }
            val tick2Anim = Path()
            m2.getSegment(0f, m2.length * secondProgress, tick2Anim, true)
            drawPath(path = tick2Anim, color = tickColor, style = stroke)
        }
    }
}
