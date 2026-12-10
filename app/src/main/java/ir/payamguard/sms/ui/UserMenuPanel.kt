package ir.payamguard.sms.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class UserMenuActionItem(
    val icon: ImageVector,
    val label: String,
    val badge: String? = null,
    val onClick: () -> Unit
)

/**
 * Floating UserMenu popover anchored to the Profile icon in the top bar.
 * Modeled after the compact identity card + clean action rows + inline sliding Theme switch.
 * Theme changes keep the menu open; navigation items close the menu immediately.
 */
@Composable
fun UserMenuPanel(
    visible: Boolean,
    title: String,
    subtitle: String,
    badgeLabel: String,
    items: List<UserMenuActionItem>,
    themeMode: String,
    isEnglish: Boolean,
    onThemeChange: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    if (visible) {
        BackHandler(enabled = true) { onDismiss() }
    }

    val cardBg = if (isDark) Color(0xFF18181B) else Color.White
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)
    val textPrimary = if (isDark) Color(0xFFF4F4F5) else Color(0xFF111827)
    val textSecondary = if (isDark) Color(0xFFA1A1AA) else Color(0xFF6B7280)
    val iconMuted = if (isDark) Color(0xFFD4D4D8) else Color(0xFF4B5563)
    val pillBg = if (isDark) Color(0xFF27272A) else Color(0xFFF3F4F6)
    val pillBorder = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)

    Box(modifier = Modifier.fillMaxSize()) {
        // Subtle scrim to dismiss on outside tap
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(120))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (isDark) 0.36f else 0.16f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        // Floating UserMenu popover growing cleanly out of the Profile trigger
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(150)) + scaleIn(
                initialScale = 0.94f,
                transformOrigin = TransformOrigin(if (isRtl) 0.90f else 0.10f, 0f),
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 480f
                )
            ),
            exit = fadeOut(tween(110)) + scaleOut(
                targetScale = 0.96f,
                transformOrigin = TransformOrigin(if (isRtl) 0.90f else 0.10f, 0f),
                animationSpec = tween(110)
            ),
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(top = 62.dp, start = 14.dp, end = 14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cardBg,
                border = BorderStroke(0.8.dp, cardBorder),
                shadowElevation = if (isDark) 18.dp else 12.dp,
                modifier = Modifier
                    .width(290.dp)
                    .heightIn(max = 540.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    // Compact Identity Header with signature gradient orb + plan/offline pill
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color(0xFF6366F1),
                                            Color(0xFF34D399),
                                            Color(0xFFEA580C)
                                        )
                                    )
                                )
                                .border(0.6.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Text(
                                    text = title,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (badgeLabel.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(pillBg)
                                            .border(0.6.dp, pillBorder, RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = badgeLabel,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = textSecondary
                                        )
                                    }
                                }
                            }
                            Text(
                                text = subtitle,
                                fontSize = 12.5.sp,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    HorizontalDivider(thickness = 0.7.dp, color = dividerColor)

                    // Menu Destinations
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        items.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onDismiss()
                                        item.onClick()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = iconMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = item.label,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!item.badge.isNullOrBlank() && item.badge != "0") {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(pillBg)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = item.badge,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(thickness = 0.7.dp, color = dividerColor)

                    // Inline Segmented Theme Switch (keeps menu open on change)
                    val selectedIndex = when (themeMode) {
                        "LIGHT" -> 0
                        "DARK", "AMOLED" -> 1
                        else -> 2
                    }
                    val segWidth = 34.dp
                    val segPad = 3.dp
                    val thumbOffset by animateDpAsState(
                        targetValue = segWidth * selectedIndex,
                        animationSpec = spring(
                            dampingRatio = 0.78f,
                            stiffness = 520f
                        ),
                        label = "user_menu_theme_thumb"
                    )
                    val trackBg = if (isDark) Color(0xFF27272A) else Color(0xFFF3F4F6)
                    val thumbBg = if (isDark) Color(0xFF3F3F46) else Color.White
                    val thumbBorder = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Contrast,
                            contentDescription = null,
                            tint = iconMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = if (isEnglish) "Theme" else "تم",
                            fontSize = 14.sp,
                            color = textPrimary,
                            modifier = Modifier.weight(1f)
                        )

                        // 3-segment sliding switch: Light / Dark / System
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(trackBg)
                                .padding(segPad)
                                .height(30.dp)
                                .width(segWidth * 3)
                        ) {
                            // Sliding thumb (Modifier.offset is RTL-aware and matches Row order)
                            Box(
                                modifier = Modifier
                                    .offset(x = thumbOffset)
                                    .width(segWidth)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(thumbBg)
                                    .border(0.6.dp, thumbBorder, RoundedCornerShape(7.dp))
                            )
                            Row(modifier = Modifier.fillMaxSize()) {
                                val themeOptions = listOf(
                                    Triple("LIGHT", Icons.Default.LightMode, if (isEnglish) "Light" else "روشن"),
                                    Triple("DARK", Icons.Default.DarkMode, if (isEnglish) "Dark" else "تاریک"),
                                    Triple("SYSTEM", Icons.Default.DesktopWindows, if (isEnglish) "System" else "سیستم")
                                )
                                themeOptions.forEachIndexed { idx, (modeValue, iconVec, desc) ->
                                    val active = idx == selectedIndex
                                    Box(
                                        modifier = Modifier
                                            .width(segWidth)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(7.dp))
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) { onThemeChange(modeValue) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = iconVec,
                                            contentDescription = desc,
                                            tint = if (active) textPrimary else textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
