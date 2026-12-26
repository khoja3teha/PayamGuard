package ir.payamguard.sms.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.payamguard.sms.data.StarredMessageEntity
import ir.payamguard.sms.domain.CalibratedDateFormatter
import ir.payamguard.sms.domain.SpamFilterEngine
import ir.payamguard.sms.sms.ConversationSummary
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

data class MagnifyingDockItem(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val iconPackId: String = "ADAPTIVE_MINIMAL"
)

/**
 * Native Jetpack Compose port of Bencho's "Magnifying dock" (MIT licensed — bencho.dev/licence).
 *
 * Preserves Bencho's core design geometry and rationale:
 * - Distance-based raised-cosine magnification across neighbours (`spread = 2`, `magnify = 1.32f`, `lift = 8.dp`)
 *   so the dock reads as a continuous sheet pushed up from underneath rather than isolated buttons.
 * - Bar-level pointer sweep tracking: sliding a finger along the dock smoothly magnifies the icon
 *   under the finger and commits selection on release over whichever item the finger rests on.
 * - No tile behind the icon: only the glyph scales and lifts while the 3dp active dot stays anchored.
 * - One traveling DockTip pill above the bar that slides smoothly between icons and keeps its word during fade.
 * - Glass pane surface with 142-degree graded lit rim + top inner specular highlight + wide soft drop shadow.
 * - Zero badge counts on dock icons for a pure, uncluttered bar.
 */
@Composable
fun MagnifyingDock(
    items: List<MagnifyingDockItem>,
    activeKey: String,
    onSelect: (String) -> Unit,
    barOpacity: Float = 0.86f,
    magnify: Float = 1.34f,
    spread: Float = 2f,
    lift: Dp = 10.dp,
    labels: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val density = LocalDensity.current
    val liftPx = with(density) { lift.toPx() }

    // Mapped Bencho design tokens -> Amessages theme tokens
    val palTokens = LocalAppPaletteTokens.current
    val paneBg = palTokens.tabBarBg.copy(alpha = barOpacity.coerceIn(if (isDark) 0.58f else 0.72f, 0.96f))
    val inkColor = palTokens.primaryInk
    val tipBg = if (isDark) Color(0xFFF4F4F5) else Color(0xFF111827)
    val tipText = if (isDark) Color(0xFF111114) else Color.White
    val edgeHi = if (isDark) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.92f)
    val edgeLo = if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.06f)
    val edgeFar = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.11f)
    val specTop = if (isDark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.75f)

    // Item center X positions in physical root screen coordinates (fixes RTL reversal!)
    val itemCentersPx = remember { mutableStateMapOf<Int, Float>() }
    var dockWidthPx by remember { mutableIntStateOf(0) }
    var dockRootLeftPx by remember { mutableStateOf(0f) }
    var hoveredIndex by remember { mutableStateOf<Int?>(null) }
    var lastTipIndex by remember { mutableIntStateOf(0) }

    if (hoveredIndex != null && hoveredIndex != lastTipIndex) {
        lastTipIndex = hoveredIndex!!
    }

    fun nearestIndexForLocalX(localX: Float): Int? {
        if (itemCentersPx.isEmpty()) return null
        val rootX = dockRootLeftPx + localX
        var bestIdx = 0
        var bestDist = Float.POSITIVE_INFINITY
        for (i in items.indices) {
            val cx = itemCentersPx[i] ?: continue
            val d = abs(rootX - cx)
            if (d < bestDist) {
                bestDist = d
                bestIdx = i
            }
        }
        return bestIdx
    }

    val centerIdx = items.size / 2
    val activeAccent = if (palTokens.isCustomPalette) palTokens.accent else if (isDark) Color(0xFFA78BFA) else Color(0xFF7C3AED)
    val centerGradStart = if (palTokens.isCustomPalette) palTokens.accent else Color(0xFF7C3AED)
    val centerGradEnd = if (palTokens.isCustomPalette) palTokens.accentSecondary else Color(0xFF6366F1)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // ── ONE TIP THAT TRAVELS ──────────────────────────────────────────────
        // Single pill above the dock that slides to whichever icon is under the finger
        // and keeps the last word while fading out so leaving the dock does not empty it mid-fade.
        if (labels) {
            val tipItem = items.getOrNull(lastTipIndex.coerceIn(0, items.lastIndex))
            val targetCenterPx = itemCentersPx[lastTipIndex] ?: (dockWidthPx / 2f)
            val animCenterPx by animateFloatAsState(
                targetValue = targetCenterPx,
                animationSpec = tween(durationMillis = 160),
                label = "gdock_tip_x"
            )
            val tipAlpha by animateFloatAsState(
                targetValue = if (hoveredIndex != null && dockWidthPx > 0) 1f else 0f,
                animationSpec = tween(durationMillis = 140),
                label = "gdock_tip_alpha"
            )
            var tipWidthPx by remember { mutableIntStateOf(0) }

            if (tipItem != null && tipAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset {
                            val clampedX = (animCenterPx - tipWidthPx / 2f)
                                .coerceIn(0f, (dockWidthPx - tipWidthPx).coerceAtLeast(0).toFloat())
                            IntOffset(clampedX.roundToInt(), (-42).dp.roundToPx())
                        }
                        .onGloballyPositioned { tipWidthPx = it.size.width }
                        .graphicsLayer { alpha = tipAlpha }
                        .clip(RoundedCornerShape(999.dp))
                        .background(tipBg)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tipItem.label,
                        color = tipText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }

        // ── GLASS DOCK PANE ───────────────────────────────────────────────────
        // Bar reads the pointer, items do not — so sliding a finger across icons
        // continuously updates magnification and chooses the final icon on lift.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    dockWidthPx = coords.size.width
                    dockRootLeftPx = coords.positionInRoot().x
                }
                .shadow(
                    elevation = if (isDark) 22.dp else 16.dp,
                    shape = RoundedCornerShape(34.dp),
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.22f),
                    spotColor = centerGradStart.copy(alpha = if (isDark) 0.30f else 0.22f)
                )
                .clip(RoundedCornerShape(34.dp))
                .background(paneBg)
                .drawWithContent {
                    drawContent()
                    val strokePx = 1.dp.toPx()
                    val cr = CornerRadius(34.dp.toPx(), 34.dp.toPx())
                    // 142-degree graded lit rim (bright at light-facing corner, soft sides, far catch)
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colorStops = arrayOf(
                                0.00f to edgeHi,
                                0.26f to edgeLo,
                                0.62f to edgeLo,
                                1.00f to edgeFar
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(size.width * 0.78f, size.height)
                        ),
                        topLeft = Offset(strokePx / 2f, strokePx / 2f),
                        size = Size(size.width - strokePx, size.height - strokePx),
                        cornerRadius = cr,
                        style = Stroke(width = strokePx)
                    )
                    // Top inner specular highlight line
                    drawLine(
                        color = specTop,
                        start = Offset(24.dp.toPx(), strokePx),
                        end = Offset(size.width - 24.dp.toPx(), strokePx),
                        strokeWidth = 0.8.dp.toPx()
                    )
                }
                .pointerInput(items, activeKey) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startIdx = nearestIndexForLocalX(down.position.x)
                        hoveredIndex = startIdx

                        var lastX = down.position.x
                        var pointerUp = false
                        while (!pointerUp) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            lastX = change.position.x
                            if (change.pressed) {
                                hoveredIndex = nearestIndexForLocalX(lastX)
                                // Consume horizontal sweep so dock owns sideways drag
                                change.consume()
                            } else {
                                pointerUp = true
                                change.consume()
                            }
                        }

                        val chosenIdx = nearestIndexForLocalX(lastX)
                        hoveredIndex = null
                        if (chosenIdx != null && chosenIdx in items.indices) {
                            onSelect(items[chosenIdx].key)
                        }
                    }
                }
                .padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { i, item ->
                val isActive = item.key == activeKey
                val d = if (hoveredIndex == null) 99f else abs(i - hoveredIndex!!).toFloat()
                // Raised cosine over the reach: 1 under pointer, easing smoothly to 0 past spread
                val f = if (d > spread) 0f else ((1.0 + cos(PI * d / (spread + 1.0))) / 2.0).toFloat()
                val targetScale = 1f + (magnify - 1f) * f
                val targetLiftPx = -liftPx * f

                val animScale by animateFloatAsState(
                    targetValue = targetScale,
                    animationSpec = spring(dampingRatio = 0.62f, stiffness = 360f),
                    label = "gdock_scale_$i"
                )
                val animLiftPx by animateFloatAsState(
                    targetValue = targetLiftPx,
                    animationSpec = spring(dampingRatio = 0.62f, stiffness = 360f),
                    label = "gdock_lift_$i"
                )
                val targetOpacity = when {
                    d <= 0.5f -> 1f
                    isActive -> 1f
                    d <= 1.5f -> 0.68f
                    else -> 0.44f
                }
                val animOpacity by animateFloatAsState(
                    targetValue = targetOpacity,
                    animationSpec = tween(durationMillis = 200),
                    label = "gdock_alpha_$i"
                )
                val dotScale by animateFloatAsState(
                    targetValue = if (isActive) 1f else 0.35f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 380f),
                    label = "gdock_dot_scale_$i"
                )
                val dotAlpha by animateFloatAsState(
                    targetValue = if (isActive) 0.72f else 0f,
                    animationSpec = tween(durationMillis = 200),
                    label = "gdock_dot_alpha_$i"
                )

                val isCenter = i == centerIdx
                val itemTint = if (isCenter) Color.White else if (isActive) activeAccent else inkColor.copy(alpha = (animOpacity * 0.72f).coerceIn(0.45f, 1f))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .onGloballyPositioned { coords ->
                            itemCentersPx[i] = coords.positionInRoot().x + coords.size.width / 2f
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .graphicsLayer {
                                scaleX = animScale
                                scaleY = animScale
                                translationY = animLiftPx
                            }
                            .then(
                                if (isCenter) {
                                    Modifier
                                        .shadow(if (isActive) 10.dp else 6.dp, CircleShape, ambientColor = centerGradStart.copy(alpha = 0.50f), spotColor = centerGradStart.copy(alpha = 0.60f))
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(centerGradStart, centerGradEnd)))
                                        .border(if (isActive) 1.4.dp else 0.8.dp, Color.White.copy(alpha = if (isActive) 0.55f else 0.24f), CircleShape)
                                } else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        BeuiTabBarGlyph(
                            item = item,
                            tint = itemTint,
                            isSelected = isActive,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = item.label,
                        color = if (isActive) activeAccent else inkColor.copy(alpha = 0.65f),
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Dedicated Starred Messages view unified with ConversationListScreen's clean visual rhythm:
 * grouped Today/Earlier section headers, full-width rows with ContactAvatarCircle, hairline dividers,
 * compact copy/unstar action pills, and smooth clearance above MagnifyingDock.
 */
@Composable
fun StarredMessagesTabScreen(
    starredMessages: List<StarredMessageEntity>,
    conversations: List<ConversationSummary>,
    calendarType: String,
    jalaliDayOffset: Int,
    language: String,
    onOpenConversation: (address: String, displayName: String) -> Unit,
    onCopyText: (String) -> Unit,
    onUnstar: (String) -> Unit
) {
    val isEn = language == "en"
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val mutedText = if (isDark) Color(0xFF8E8E93) else Color(0xFF6B7280)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.06f)
    val pillBg = if (isDark) Color(0xFF141416) else Color(0xFFF3F4F6)
    val pillBorder = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)

    val convMap = remember(conversations) {
        conversations.associateBy { SpamFilterEngine.normalizePhone(it.address) }
    }

    if (starredMessages.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 48.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(if (isDark) Color(0xFF1A1A1E) else Color(0xFFF3F4F6)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.StarBorder,
                        contentDescription = null,
                        tint = Color(0xFFFFC107),
                        modifier = Modifier.size(32.dp)
                    )
                }
                Text(
                    text = if (isEn) "No starred messages yet" else "هنوز پیام ستاره‌داری ندارید",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isEn) {
                        "Long-press any message in a chat and tap Star to save it here."
                    } else {
                        "روی هر پیامی در صفحه چت لمس طولانی کنید و گزینه ستاره‌دار را بزنید تا اینجا نمایش داده شود."
                    },
                    fontSize = 13.5.sp,
                    color = mutedText,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val startOfTodayMs = remember {
        java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val todayItems = remember(starredMessages) { starredMessages.filter { it.timestamp >= startOfTodayMs } }
    val earlierItems = remember(starredMessages) { starredMessages.filter { it.timestamp < startOfTodayMs } }
    val sections = listOf(
        Triple("star_today", if (isEn) "Today" else "امروز", todayItems),
        Triple("star_earlier", if (isEn) "Earlier" else "قدیمی‌تر", earlierItems)
    ).filter { it.third.isNotEmpty() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 112.dp)
    ) {
        sections.forEach { (secKey, secTitle, secItems) ->
            item(key = secKey) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(top = 14.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = secTitle,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${secItems.size}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = mutedText
                    )
                }
            }

            items(secItems, key = { it.messageKey }) { item ->
                val norm = SpamFilterEngine.normalizePhone(item.address)
                val conv = convMap[norm]
                val resolvedName = conv?.displayName?.takeIf { it.isNotBlank() } ?: item.address
                val dateText = remember(item.timestamp, calendarType, jalaliDayOffset, language) {
                    CalibratedDateFormatter.formatListTimestamp(item.timestamp, calendarType, jalaliDayOffset, language)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenConversation(item.address, resolvedName) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 18.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFFC107))
                        )
                        Spacer(Modifier.width(8.dp))
                        ContactAvatarCircle(
                            displayName = resolvedName,
                            avatarBitmap = conv?.avatarBitmap,
                            size = 50.dp
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = resolvedName,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = dateText,
                                    fontSize = 12.sp,
                                    color = mutedText,
                                    maxLines = 1
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = item.body,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.84f),
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(pillBg)
                                        .border(0.8.dp, pillBorder, RoundedCornerShape(10.dp))
                                        .clickable { onCopyText(item.body) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = null,
                                        tint = mutedText,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (isEn) "Copy" else "کپی",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFFFFC107).copy(alpha = 0.14f))
                                        .border(0.8.dp, Color(0xFFFFC107).copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                        .clickable { onUnstar(item.messageKey) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        tint = Color(0xFFFFC107),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (isEn) "Unstar" else "حذف ستاره",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFFFFC107)
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = dividerColor,
                        modifier = Modifier.padding(start = 68.dp, end = 14.dp)
                    )
                }
            }
        }
    }
}
