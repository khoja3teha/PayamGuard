package ir.payamguard.sms.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.draw.alpha
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tonality
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.scale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.payamguard.sms.data.AppSettings
import ir.payamguard.sms.domain.AvatarAutoMoodEngine

/* ══ Beui-style Settings UI Kit ═════════════════════════════════════════════
   Minimal, high-contrast grouped cards, monochrome icon badges, crisp
   hairline dividers, search bar, identity header card, and animated iOS/Beui
   blue pill switches. Supports both dark (#09090B) and light (#F3F4F6) modes. */

object BeuiSettingsTokens {
    @Composable
    fun isDark(): Boolean = LocalAppPaletteTokens.current.isDark

    @Composable
    fun canvasBg(): Color = LocalAppPaletteTokens.current.canvasBg

    @Composable
    fun cardBg(): Color = LocalAppPaletteTokens.current.cardBg

    @Composable
    fun cardBorder(): Color = LocalAppPaletteTokens.current.cardBorder

    @Composable
    fun dividerColor(): Color = LocalAppPaletteTokens.current.dividerColor

    @Composable
    fun iconBadgeBg(): Color = LocalAppPaletteTokens.current.chipBg

    @Composable
    fun iconTint(): Color = LocalAppPaletteTokens.current.primaryInk.copy(alpha = 0.82f)

    @Composable
    fun primaryInk(): Color = LocalAppPaletteTokens.current.primaryInk

    @Composable
    fun secondaryInk(): Color = LocalAppPaletteTokens.current.secondaryInk

    @Composable
    fun chevronTint(): Color = LocalAppPaletteTokens.current.chevronTint

    @Composable
    fun activeAccent(): Color = LocalAppPaletteTokens.current.accent

    val activeBlue: Color = Color(0xFF0A84FF)
}

@Composable
fun BeuiSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = BeuiSettingsTokens.isDark()
    val haptic = LocalHapticFeedback.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) BeuiSettingsTokens.activeAccent() else if (isDark) Color(0xFF2C2C30) else Color(0xFFD1D5DB),
        animationSpec = tween(200),
        label = "beui_switch_track"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "beui_switch_thumb"
    )

    Box(
        modifier = modifier
            .size(width = 48.dp, height = 28.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(22.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
fun BeuiSettingsSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val cardBg = BeuiSettingsTokens.cardBg()
    val border = BeuiSettingsTokens.cardBorder()
    val primary = BeuiSettingsTokens.primaryInk()
    val secondary = BeuiSettingsTokens.secondaryInk()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(0.8.dp, border, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = secondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    color = secondary,
                    fontSize = 14.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = primary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Normal
                ),
                cursorBrush = SolidColor(BeuiSettingsTokens.activeAccent()),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            IconButton(
                onClick = { onQueryChange("") },
                modifier = Modifier.size(26.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    tint = secondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun BeuiIdentityCard(
    title: String,
    badge: String,
    subtitle: String,
    onClick: () -> Unit,
    avatarSettings: AppSettings? = null,
    autoMood: AvatarAutoMoodEngine.AutoMoodResult? = null,
    fallbackInitial: String? = null
) {
    val isDark = BeuiSettingsTokens.isDark()
    val cardBg = BeuiSettingsTokens.cardBg()
    val border = BeuiSettingsTokens.cardBorder()
    val primary = BeuiSettingsTokens.primaryInk()
    val secondary = BeuiSettingsTokens.secondaryInk()
    val badgeBg = if (isDark) Color(0xFFF4F4F5) else Color(0xFF111827)
    val badgeInk = if (isDark) Color(0xFF09090B) else Color(0xFFFFFFFF)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardBg)
            .border(0.8.dp, border, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (avatarSettings != null && avatarSettings.profileAvatarEnabled) {
            ProfileAvatarBadge(
                settings = avatarSettings,
                fallbackInitial = fallbackInitial,
                size = 46.dp,
                enabledForSlot = true,
                autoMood = autoMood
            )
        } else {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(LocalAppPaletteTokens.current.accent, LocalAppPaletteTokens.current.accentSecondary)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    color = primary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(badgeBg)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badge,
                        color = badgeInk,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = secondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = BeuiSettingsTokens.chevronTint(),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun BeuiSettingsSectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title.uppercase(),
        color = BeuiSettingsTokens.secondaryInk(),
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.9.sp,
        modifier = modifier.padding(start = 6.dp, top = 16.dp, bottom = 7.dp)
    )
}

@Composable
fun BeuiSettingsGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BeuiSettingsTokens.cardBg())
            .border(0.8.dp, BeuiSettingsTokens.cardBorder(), RoundedCornerShape(16.dp)),
        content = content
    )
}

@Composable
fun BeuiRowDivider(indented: Boolean = true) {
    HorizontalDivider(
        modifier = Modifier.padding(start = if (indented) 58.dp else 16.dp),
        thickness = 0.6.dp,
        color = BeuiSettingsTokens.dividerColor()
    )
}

@Composable
fun BeuiToggleRow(
    icon: ImageVector? = null,
    title: String,
    subtitle: String = "",
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(BeuiSettingsTokens.iconBadgeBg()),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = BeuiSettingsTokens.iconTint(),
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = BeuiSettingsTokens.primaryInk(),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = BeuiSettingsTokens.secondaryInk(),
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        BeuiSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun BeuiNavRow(
    icon: ImageVector,
    title: String,
    valueText: String = "",
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(BeuiSettingsTokens.iconBadgeBg()),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = BeuiSettingsTokens.iconTint(),
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            color = BeuiSettingsTokens.primaryInk(),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (valueText.isNotBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = valueText,
                color = BeuiSettingsTokens.secondaryInk(),
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = BeuiSettingsTokens.chevronTint(),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun BeuiSliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    val isDark = BeuiSettingsTokens.isDark()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            color = BeuiSettingsTokens.primaryInk(),
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium
        )
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = BeuiSettingsTokens.activeAccent(),
                inactiveTrackColor = if (isDark) Color(0xFF2C2C30) else Color(0xFFE5E7EB)
            )
        )
    }
}

@Composable
fun <T> BeuiChipRow(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    val isDark = BeuiSettingsTokens.isDark()
    val unselectedBg = BeuiSettingsTokens.iconBadgeBg()
    val unselectedInk = if (isDark) Color(0xFFD4D4D8) else Color(0xFF374151)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Text(
            text = title,
            color = BeuiSettingsTokens.primaryInk(),
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (key, label) ->
                val isSelected = key == selected
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) BeuiSettingsTokens.activeAccent() else unselectedBg)
                        .clickable { onSelect(key) }
                        .padding(horizontal = 13.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) LocalAppPaletteTokens.current.onAccent else unselectedInk,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
/* ══ Beui Appearance Kit (matching reference video 2.mp4) ═══════════════════ */

fun resolveBeuiAccentColor(key: String): Color = when (key) {
    "OCEAN" -> Color(0xFF0A84FF)
    "EMERALD" -> Color(0xFF34C759)
    "PEACH" -> Color(0xFFF6965E)
    "ROSE" -> Color(0xFFFF6B6B)
    "VIOLET" -> Color(0xFFA855F7)
    "AMBER" -> Color(0xFFF5C542)
    else -> Color(0xFF0A84FF)
}

@Composable
fun BeuiAppearancePreviewCard(
    appTitle: String,
    accentKey: String,
    isEnglish: Boolean,
    bubbleCornerDp: Float,
    smartFilterEnabled: Boolean,
    onToggleSmartFilter: (Boolean) -> Unit
) {
    val isDark = BeuiSettingsTokens.isDark()
    val palTokens = LocalAppPaletteTokens.current
    val outerBg = palTokens.cardBg
    val innerBg = palTokens.chipBg
    val border = BeuiSettingsTokens.cardBorder()
    val primary = BeuiSettingsTokens.primaryInk()
    val secondary = BeuiSettingsTokens.secondaryInk()

    val targetAccent = if (palTokens.isCustomPalette) palTokens.accent else resolveBeuiAccentColor(accentKey)
    val accent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(260),
        label = "beui_preview_accent"
    )
    val onAccent = if (accent.luminance() > 0.62f) Color(0xFF111827) else Color.White

    // 7 animated weekly activity bars that dip & spring back on accent change (like video 2.mp4)
    val baseHeights = remember { listOf(0.32f, 0.44f, 0.36f, 0.92f, 0.62f, 0.46f, 0.54f) }
    val barScales = remember { List(7) { Animatable(1f) } }

    LaunchedEffect(accentKey, palTokens.paletteId) {
        barScales.forEachIndexed { idx, anim ->
            launch {
                delay(idx * 24L)
                anim.animateTo(0.28f, tween(110))
                anim.animateTo(1f, spring(dampingRatio = 0.66f, stiffness = 360f))
            }
        }
    }

    val corner = bubbleCornerDp.coerceIn(10f, 24f).dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(outerBg)
            .border(0.9.dp, border, RoundedCornerShape(22.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top mini header: Avatar + greeting/appTitle + tinted bell icon
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isEnglish) "Good morning" else "صبح بخیر",
                    color = secondary,
                    fontSize = 11.5.sp
                )
                Text(
                    text = appTitle,
                    color = primary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        // Middle animated chart card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(innerBg)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isEnglish) "Messages this week" else "پیام‌های این هفته",
                        color = secondary,
                        fontSize = 11.5.sp
                    )
                    Text(
                        text = if (isEnglish) "128 msgs" else "۱۲۸ پیام",
                        color = primary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "+18%",
                    color = accent,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                baseHeights.forEachIndexed { index, frac ->
                    val isPeak = index == 3
                    val hFrac = (frac * barScales[index].value).coerceIn(0.14f, 1f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(hFrac)
                            .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                            .background(if (isPeak) accent else accent.copy(alpha = 0.24f))
                    )
                }
            }
        }

        // Bottom action row: tinted CTA pill + mini toggle bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(corner.coerceAtMost(16.dp)))
                    .background(accent)
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isEnglish) "New message" else "پیام جدید",
                    color = onAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(innerBg)
                    .clickable { onToggleSmartFilter(!smartFilterEnabled) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isEnglish) "Smart filter" else "فیلتر هوشمند",
                    color = secondary,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                BeuiTintedSwitch(
                    checked = smartFilterEnabled,
                    activeColor = accent,
                    onCheckedChange = onToggleSmartFilter
                )
            }
        }
    }
}

@Composable
private fun BeuiTintedSwitch(
    checked: Boolean,
    activeColor: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    val isDark = BeuiSettingsTokens.isDark()
    val trackColor by animateColorAsState(
        targetValue = if (checked) activeColor else if (isDark) Color(0xFF2C2C30) else Color(0xFFD1D5DB),
        animationSpec = tween(200),
        label = "beui_tinted_track"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 18.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "beui_tinted_thumb"
    )
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 26.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
fun BeuiThemeSegmentedBar(
    selectedTheme: String,
    accentKey: String,
    isEnglish: Boolean,
    onSelect: (String) -> Unit
) {
    val palTokens = LocalAppPaletteTokens.current
    val trackBg = palTokens.cardBg
    val targetAccent = if (palTokens.isCustomPalette) palTokens.accent else resolveBeuiAccentColor(accentKey)
    val accent by animateColorAsState(targetAccent, tween(220), label = "seg_accent")
    val onAccent = if (accent.luminance() > 0.62f) Color(0xFF111827) else Color.White

    val items = listOf(
        Triple("LIGHT", if (isEnglish) "Light" else "روشن", Icons.Default.LightMode),
        Triple("DARK", if (isEnglish) "Dark" else "تاریک", Icons.Default.DarkMode),
        Triple("AMOLED", "AMOLED", Icons.Default.Tonality),
        Triple("SYSTEM", if (isEnglish) "System" else "سیستم", Icons.Default.PhoneAndroid)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(trackBg)
            .border(0.8.dp, BeuiSettingsTokens.cardBorder(), RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { (key, label, icon) ->
            val selected = selectedTheme == key
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) accent else Color.Transparent)
                    .clickable { onSelect(key) }
                    .padding(vertical = 9.dp, horizontal = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) onAccent else BeuiSettingsTokens.secondaryInk(),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = label,
                    color = if (selected) onAccent else BeuiSettingsTokens.secondaryInk(),
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun BeuiAccentSwatchRow(
    selectedAccent: String,
    onSelect: (String) -> Unit
) {
    val swatches = listOf(
        "OCEAN" to resolveBeuiAccentColor("OCEAN"),
        "EMERALD" to resolveBeuiAccentColor("EMERALD"),
        "PEACH" to resolveBeuiAccentColor("PEACH"),
        "ROSE" to resolveBeuiAccentColor("ROSE"),
        "VIOLET" to resolveBeuiAccentColor("VIOLET"),
        "AMBER" to resolveBeuiAccentColor("AMBER")
    )
    val haptic = LocalHapticFeedback.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        swatches.forEach { (key, color) ->
            val selected = selectedAccent == key
            val scale by animateFloatAsState(
                targetValue = if (selected) 1.08f else 1.0f,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f),
                label = "swatch_scale"
            )
            val checkInk = if (color.luminance() > 0.62f) Color(0xFF111827) else Color.White
            Box(
                modifier = Modifier
                    .scale(scale)
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(color)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(key)
                    },
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = checkInk,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun BeuiAvatarTileGrid(
    selectedAvatar: String,
    accentKey: String,
    onSelect: (String) -> Unit
) {
    val palTokens = LocalAppPaletteTokens.current
    val accent = if (palTokens.isCustomPalette) palTokens.accent else resolveBeuiAccentColor(accentKey)
    val tiles = listOf(
        Triple("CLOVER", "Clover", Pair(Color(0xFF1C1C20), Icons.Default.AutoAwesome)),
        Triple("CAT", "Cat", Pair(Color(0xFFF3F4F6), Icons.Default.Pets)),
        Triple("STAR", "Star", Pair(Color(0xFFF59E56), Icons.Default.Star)),
        Triple("DROID", "Droid", Pair(accent, Icons.Default.SmartToy))
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        tiles.forEach { (key, label, style) ->
            val (tileBg, icon) = style
            val selected = selectedAvatar == key
            val iconInk = if (tileBg.luminance() > 0.62f) Color(0xFF111827) else Color.White

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(BeuiSettingsTokens.cardBg())
                    .border(
                        width = if (selected) 1.5.dp else 0.8.dp,
                        color = if (selected) accent else BeuiSettingsTokens.cardBorder(),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .clickable { onSelect(key) }
                    .padding(vertical = 12.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(tileBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconInk,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 6.dp, y = (-6).dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .border(1.dp, Color.Black.copy(alpha = 0.12f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = Color(0xFF111827),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = label,
                    color = if (selected) BeuiSettingsTokens.primaryInk() else BeuiSettingsTokens.secondaryInk(),
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}
/* ══ Beui Notifications Live Preview Card (matching reference video 3.mp4) ══ */

private data class BeuiNotifPreviewState(
    val id: String,
    val icon: ImageVector,
    val title: String,
    val body: String
)

@Composable
fun BeuiNotificationPreviewCard(
    enabled: Boolean,
    hideBody: Boolean,
    otpAction: Boolean,
    directReply: Boolean,
    popupEnabled: Boolean,
    sound: Boolean,
    vibrate: Boolean,
    filterLabel: String,
    isEnglish: Boolean
) {
    val isDark = BeuiSettingsTokens.isDark()
    val outerBg = if (isDark) Color(0xFF111114) else Color(0xFFFFFFFF)
    val cardBg = if (isDark) Color(0xFF1A1A1F) else Color(0xFFF3F4F6)
    val stackBg = if (isDark) Color(0xFF16161B) else Color(0xFFE5E7EB)
    val pillBg = if (isDark) Color(0xFF1B1B20) else Color(0xFFEFEFF4)
    val border = BeuiSettingsTokens.cardBorder()
    val primary = BeuiSettingsTokens.primaryInk()
    val secondary = BeuiSettingsTokens.secondaryInk()

    val preview = when {
        !enabled -> BeuiNotifPreviewState("PAUSED", Icons.Default.NotificationsOff, "", "")
        hideBody -> BeuiNotifPreviewState(
            "HIDDEN",
            Icons.Default.VisibilityOff,
            if (isEnglish) "Amessages" else "پیام جدید",
            if (isEnglish) "Message content hidden" else "متن پیامک مخفی شده است"
        )
        otpAction -> BeuiNotifPreviewState(
            "OTP",
            Icons.Default.Key,
            if (isEnglish) "Bank Security Code" else "رمز پویا بانکی",
            if (isEnglish) "Code 482910 · Tap to copy" else "رمز ۴۸۲۹۱۰ · لمس برای کپی سریع"
        )
        directReply -> BeuiNotifPreviewState(
            "REPLY",
            Icons.Default.ChatBubbleOutline,
            if (isEnglish) "Sara" else "سارا",
            if (isEnglish) "Sent the final draft, have a look?" else "فایل نهایی رو فرستادم، یه نگاهی میندازی؟"
        )
        popupEnabled -> BeuiNotifPreviewState(
            "POPUP",
            Icons.Default.OpenInNew,
            if (isEnglish) "Floating Quick Reply" else "پاپ‌آپ پاسخ سریع",
            if (isEnglish) "Reply instantly outside the app" else "پاسخ فوری بدون خروج از برنامه فعلی"
        )
        else -> BeuiNotifPreviewState(
            "DEFAULT",
            Icons.Default.Notifications,
            if (isEnglish) "Amessages" else "Amessages",
            if (isEnglish) "New SMS received" else "پیامک جدید دریافت شد"
        )
    }

    val deliverySummary = buildString {
        append(
            when {
                sound && vibrate -> if (isEnglish) "Sound & Vibrate" else "صدا و لرزش"
                sound -> if (isEnglish) "Sound only" else "فقط صدا"
                vibrate -> if (isEnglish) "Vibrate only" else "فقط لرزش"
                else -> if (isEnglish) "Silent" else "بی‌صدا"
            }
        )
        append(" · ")
        append(filterLabel)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(158.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(outerBg)
            .border(0.9.dp, border, RoundedCornerShape(22.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = preview,
            transitionSpec = {
                (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 5 }) togetherWith
                    (fadeOut(tween(170)) + slideOutVertically(tween(170)) { -it / 6 })
            },
            label = "beui_notif_preview"
        ) { state ->
            if (state.id == "PAUSED") {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(pillBg)
                            .border(0.8.dp, border, RoundedCornerShape(14.dp))
                            .padding(horizontal = 18.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsOff,
                            contentDescription = null,
                            tint = secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isEnglish) "Notifications paused" else "اعلان‌ها متوقف هستند",
                            color = secondary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    // Stacked notification cards
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        // Back-most card peek
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.86f)
                                .padding(top = 14.dp)
                                .height(58.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(stackBg.copy(alpha = 0.50f))
                        )
                        // Second card peek
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.93f)
                                .padding(top = 7.dp)
                                .height(60.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(stackBg.copy(alpha = 0.78f))
                        )
                        // Front notification card
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardBg)
                                .border(0.8.dp, border, RoundedCornerShape(16.dp))
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BeuiSettingsTokens.iconBadgeBg()),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = state.icon,
                                    contentDescription = null,
                                    tint = primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(11.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = state.title,
                                        color = primary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (isEnglish) "now" else "الان",
                                        color = secondary,
                                        fontSize = 11.5.sp
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = state.body,
                                    color = secondary,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Bottom status pill matching Quiet hours pill in video 3.mp4
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(pillBg)
                            .border(0.7.dp, border, RoundedCornerShape(999.dp))
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            tint = secondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = deliverySummary,
                            color = secondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}


/**
 * 2-column Color Palette Picker Grid displaying all 20 curated palettes (+ Classic Default).
 * Each card displays a sleek 6-shade pill swatch bar, palette name, and active checkmark ring.
 */
@Composable
fun BeuiColorPaletteGrid(
    selectedPaletteId: String,
    isEnglish: Boolean,
    onSelect: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val palTokens = LocalAppPaletteTokens.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        appColorPalettes.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { pal ->
                    val isSelected = pal.id == selectedPaletteId
                    val highlightColor = if (pal.id == "DEFAULT") {
                        Color(0xFF0A84FF)
                    } else {
                        pal.shades[if (palTokens.isDark) pal.darkAccentIdx else pal.lightAccentIdx]
                    }
                    val cardBorderCol = if (isSelected) highlightColor else BeuiSettingsTokens.cardBorder()

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(BeuiSettingsTokens.cardBg())
                            .border(
                                width = if (isSelected) 1.8.dp else 0.8.dp,
                                color = cardBorderCol,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(pal.id)
                            }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        // 6-shade horizontal capsule strip matching the reference palette cards
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                        ) {
                            pal.shades.forEach { shade ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .background(shade)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pal.nameEn,
                                    color = BeuiSettingsTokens.primaryInk(),
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!isEnglish) {
                                    Text(
                                        text = pal.nameFa,
                                        color = BeuiSettingsTokens.secondaryInk(),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (isSelected) {
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(highlightColor),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = if (highlightColor.luminance() > 0.55f) Color(0xFF111827) else Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
