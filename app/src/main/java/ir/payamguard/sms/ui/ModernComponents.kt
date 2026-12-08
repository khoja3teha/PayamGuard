package ir.payamguard.sms.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import ir.payamguard.sms.sms.SmsAnalyticsStats
import java.util.Locale
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import ir.payamguard.sms.domain.SpamFilterEngine
import ir.payamguard.sms.sms.ConversationSummary
import ir.payamguard.sms.sms.DeviceContact
import ir.payamguard.sms.sms.DeviceContactsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 1. Redesigned SwipeableConversationRow (V2.1):
 * - Zero conflict with LazyColumn vertical scrolling (yields immediately if vertical delta dominates)
 * - Requires deliberate horizontal pull (~128dp / 3+ cm) to trigger
 * - Smooth 1:1 tracking under finger + spring snap-back
 * - Clean action pill revealed in the empty space behind the sliding row
 */
@Composable
fun SwipeableConversationRow(
    key: Any,
    enabledRight: Boolean,
    enabledLeft: Boolean,
    rightAction: String,
    leftAction: String,
    strings: AppStrings,
    onTriggerRight: () -> Unit,
    onTriggerLeft: () -> Unit,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val slopPx = remember(density) { with(density) { 22.dp.toPx() } }
    val triggerPx = remember(density) { with(density) { 128.dp.toPx() } }
    val maxDragPx = remember(density) { with(density) { 156.dp.toPx() } }

    var isDragging by remember(key) { mutableStateOf(false) }
    var rawOffset by remember(key) { mutableFloatStateOf(0f) }

    val animatedOffset by animateFloatAsState(
        targetValue = if (isDragging) rawOffset else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "swipe_row_offset"
    )
    val effectiveOffset = if (isDragging) rawOffset else animatedOffset

    fun actionMeta(action: String): Triple<ImageVector?, String, Color> = when (action) {
        "ARCHIVE" -> Triple(Icons.Default.Archive, strings.archiveAction, Color(0xFF0EA5E9))
        "BLOCK" -> Triple(Icons.Default.Block, strings.blockSender, Color(0xFFEF4444))
        "PIN" -> Triple(Icons.Default.PushPin, "سنجاق", Color(0xFFF59E0B))
        "MARK_READ" -> Triple(Icons.Default.MarkEmailRead, "خوانده‌شده", Color(0xFF10B981))
        else -> Triple(null, "", Color.Transparent)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(key, enabledRight, enabledLeft, rightAction, leftAction) {
                if (!enabledRight && !enabledLeft) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalDx = 0f
                    var totalDy = 0f
                    var lockedHorizontal = false
                    var abortedVertical = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (lockedHorizontal) {
                                val finalX = rawOffset
                                if (finalX >= triggerPx && enabledRight) {
                                    onTriggerRight()
                                } else if (finalX <= -triggerPx && enabledLeft) {
                                    onTriggerLeft()
                                }
                                isDragging = false
                                rawOffset = 0f
                            }
                            break
                        }

                        val delta = change.positionChange()
                        totalDx += delta.x
                        totalDy += delta.y

                        if (!lockedHorizontal && !abortedVertical) {
                            if (abs(totalDy) > slopPx * 0.75f && abs(totalDy) > abs(totalDx)) {
                                // User is scrolling vertically -> yield completely
                                abortedVertical = true
                                break
                            }
                            if (abs(totalDx) > slopPx && abs(totalDx) > abs(totalDy) * 2.1f) {
                                val tryingRight = totalDx > 0f
                                if ((tryingRight && enabledRight) || (!tryingRight && enabledLeft)) {
                                    lockedHorizontal = true
                                    isDragging = true
                                } else {
                                    abortedVertical = true
                                    break
                                }
                            }
                        }

                        if (lockedHorizontal) {
                            change.consume()
                            val next = (rawOffset + delta.x).coerceIn(
                                if (enabledLeft) -maxDragPx else 0f,
                                if (enabledRight) maxDragPx else 0f
                            )
                            rawOffset = next
                        }
                    }

                    if (isDragging) {
                        isDragging = false
                        rawOffset = 0f
                    }
                }
            }
    ) {
        val progress = (abs(effectiveOffset) / triggerPx).coerceIn(0f, 1f)
        if (abs(effectiveOffset) > 2f) {
            val isRight = effectiveOffset > 0f
            val (icon, label, tint) = actionMeta(if (isRight) rightAction else leftAction)
            val ready = progress >= 0.98f

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(tint.copy(alpha = (0.08f + 0.28f * progress).coerceIn(0f, 0.36f)))
                    .padding(horizontal = 20.dp),
                contentAlignment = if (isRight) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight
            ) {
                if (icon != null) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = if (ready) tint else tint.copy(alpha = 0.28f),
                        border = BorderStroke(
                            width = if (ready) 1.5.dp else 1.dp,
                            color = if (ready) Color.White.copy(alpha = 0.85f) else tint.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier
                            .alpha(progress.coerceIn(0.15f, 1f))
                            .scale(0.82f + 0.20f * progress)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(icon, null, tint = Color.White, modifier = Modifier.size(19.dp))
                            Text(
                                text = label,
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .absoluteOffset { IntOffset(effectiveOffset.roundToInt(), 0) }
        ) {
            content()
        }
    }
}

/**
 * 2. Spotlight / VS Code Command Palette Trigger & Modal (cmdk style)
 */
@Composable
fun CommandPaletteTrigger(
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
        modifier = modifier.height(40.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Search,
                contentDescription = placeholder,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f))
            ) {
                Text(
                    text = "⌘K",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

data class CommandActionItem(
    val icon: ImageVector,
    val label: String,
    val shortcut: String = "",
    val keywords: String = "",
    val onSelect: () -> Unit
)

@Composable
fun CommandPaletteDialog(
    conversations: List<ConversationSummary>,
    suggestions: List<CommandActionItem> = emptyList(),
    settingsCommands: List<CommandActionItem> = emptyList(),
    strings: AppStrings,
    onOpenConversation: (ConversationSummary) -> Unit,
    onOpenContact: (phone: String, name: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var allContacts by remember { mutableStateOf<List<DeviceContact>>(emptyList()) }

    LaunchedEffect(Unit) {
        allContacts = withContext(Dispatchers.IO) {
            DeviceContactsHelper.loadAllContacts(context)
        }
    }

    val normQuery = remember(query) { SpamFilterEngine.normalizeForAntiSpam(query) }

    val matchedConvs = remember(normQuery, conversations) {
        if (normQuery.isBlank()) conversations.take(6)
        else conversations.filter {
            SpamFilterEngine.normalizeForAntiSpam(it.displayName).contains(normQuery) ||
                SpamFilterEngine.normalizePhone(it.address).contains(normQuery, ignoreCase = true) ||
                SpamFilterEngine.normalizeForAntiSpam(it.lastMessage).contains(normQuery)
        }.take(12)
    }

    val matchedContacts = remember(normQuery, allContacts, matchedConvs) {
        val convPhones = matchedConvs.map { SpamFilterEngine.normalizePhone(it.address) }.toSet()
        val source = if (normQuery.isBlank()) {
            allContacts.take(8)
        } else {
            allContacts.filter {
                SpamFilterEngine.normalizeForAntiSpam(it.name).contains(normQuery) ||
                    SpamFilterEngine.normalizePhone(it.phone).contains(normQuery, ignoreCase = true)
            }.take(15)
        }
        source.filter { SpamFilterEngine.normalizePhone(it.phone) !in convPhones }
    }

    val directNumberCandidate = remember(query) {
        val digits = query.trim().filter { it.isDigit() || it == '+' }
        if (digits.length >= 4 && query.trim().all { it.isDigit() || it == '+' || it == ' ' || it == '-' }) {
            digits
        } else null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(26.dp),
            tint = MaterialTheme.colorScheme.surfaceVariant,
            tintAlpha = 0.62f,
            highlightAlpha = 0.60f,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Search,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = "جستجو در پیام‌ها و مخاطبین...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { query = "" },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))

                if (matchedConvs.isEmpty() && matchedContacts.isEmpty() && directNumberCandidate == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.cmdNoResults,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (directNumberCandidate != null) {
                            item(key = "direct_num") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onDismiss()
                                            onOpenContact(directNumberCandidate, directNumberCandidate)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Sms,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "پیام جدید به $directNumberCandidate",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        if (matchedConvs.isNotEmpty()) {
                            item { CommandGroupHeader(strings.cmdConversationsHeader) }
                            items(matchedConvs, key = { "cmd_c_${it.normalizedAddress}" }) { conv ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onDismiss()
                                            onOpenConversation(conv)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ContactAvatarCircle(conv.displayName, conv.avatarBitmap, size = 34.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            conv.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            conv.lastMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        if (matchedContacts.isNotEmpty()) {
                            item {
                                CommandGroupHeader(
                                    if (strings.tabInbox == "Inbox") "Contacts" else "مخاطبین"
                                )
                            }
                            items(matchedContacts, key = { "cmd_ct_${it.phone}" }) { ct ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onDismiss()
                                            onOpenContact(ct.phone, ct.name)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ContactAvatarCircle(ct.name, null, size = 34.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            ct.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            ct.phone,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                                            maxLines = 1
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

@Composable
private fun CommandGroupHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.48f),
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

@Composable
private fun CommandPaletteRow(item: CommandActionItem, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            item.icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (item.shortcut.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            ) {
                Text(
                    text = item.shortcut,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

/**
 * 3. Shadcn-style Message Context Menu Dialog (V2.1):
 * - Dashed border message preview container at top
 * - Main items: Copy, Forward, Select More with icons & shortcuts
 * - Nested expandable "Share" submenu: Messages, Copy text, Email / Share App
 * - Live Checkbox items: Starred toggle + Show Message Details toggle
 * - Destructive Delete item in red at bottom
 */
@Composable
fun MessageContextMenuDialog(
    senderTitle: String,
    messagePreview: String,
    isStarred: Boolean,
    detailsSummary: String,
    strings: AppStrings,
    onCopy: () -> Unit,
    onForward: () -> Unit,
    onSelectMore: () -> Unit,
    onShareExternal: () -> Unit,
    onToggleStar: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var shareExpanded by remember { mutableStateOf(false) }
    var showDetailsChecked by remember { mutableStateOf(false) }
    var starredChecked by remember(isStarred) { mutableStateOf(isStarred) }
    val dashColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)),
            tonalElevation = 8.dp,
            shadowElevation = 16.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Dashed border container showing message snippet
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .drawBehind {
                            drawRoundRect(
                                color = dashColor,
                                cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                                style = Stroke(
                                    width = 1.2.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                )
                            )
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Column {
                        Text(
                            text = senderTitle,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = messagePreview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                ContextMenuRow(Icons.Default.ContentCopy, strings.copyAction, "⌘C") { onCopy() }
                ContextMenuRow(Icons.AutoMirrored.Filled.Forward, strings.forwardAction, "⌘F") { onForward() }
                ContextMenuRow(Icons.Default.DoneAll, strings.selectMoreAction, "⌘M") { onSelectMore() }

                // Nested "Share" submenu
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { shareExpanded = !shareExpanded }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Share,
                        null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(strings.shareSubmenuLabel, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Icon(
                        if (shareExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.ChevronRight,
                        null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                AnimatedVisibility(
                    visible = shareExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(4.dp)) {
                            ContextMenuRow(Icons.Default.Email, strings.shareEmailLabel, "") { onShareExternal() }
                            ContextMenuRow(Icons.Default.Link, strings.shareCopyLinkLabel, "") { onCopy() }
                            ContextMenuRow(Icons.Default.ChatBubbleOutline, strings.shareMessagesLabel, "") { onForward() }
                        }
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                )

                // Checkbox item 1: Star message
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            starredChecked = !starredChecked
                            onToggleStar()
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (starredChecked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                        null,
                        tint = if (starredChecked) Color(0xFFFBBF24) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(strings.starAction, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                }

                // Checkbox item 2: Show Message Details
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showDetailsChecked = !showDetailsChecked }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (showDetailsChecked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                        null,
                        tint = if (showDetailsChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(strings.showDetailsCheckbox, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                }

                AnimatedVisibility(visible = showDetailsChecked) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = detailsSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                )

                // Destructive Delete item
                ContextMenuRow(
                    icon = Icons.Default.DeleteOutline,
                    label = strings.delete,
                    shortcut = "⌫",
                    destructive = true
                ) { onDelete() }
            }
        }
    }
}

@Composable
private fun ContextMenuRow(
    icon: ImageVector,
    label: String,
    shortcut: String,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val contentColor = if (destructive) MaterialTheme.colorScheme.error
    else MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = contentColor.copy(alpha = if (destructive) 1f else 0.8f), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (destructive) FontWeight.SemiBold else FontWeight.Normal,
            color = contentColor,
            modifier = Modifier.weight(1f)
        )
        if (shortcut.isNotBlank()) {
            Text(
                text = shortcut,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = contentColor.copy(alpha = 0.5f)
            )
        }
    }
}

/**
 * 4. Figma-grade Settings Panel Components (V2.1)
 */
@Composable
fun FigmaSettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 6.dp, top = 6.dp, bottom = 2.dp)
    )
}

@Composable
fun FigmaToggleCardRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconTint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
fun FigmaCategoryCardRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    badgeValue: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconTint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(14.dp))
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (badgeValue.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = badgeValue,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            Icon(
                Icons.Default.ChevronRight,
                null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun FigmaSettingsCardGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)),
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}


// ============================================================================
// V2.3 Components:
// 1. SlideOverMenuPanel (right-side slide-over sheet)
// 2. SelectedContactHoverCard (expanded profile card on selection)
// 3. FeatureCardGridSelector (2x2 feature card grid for Settings sub-menus)
// 4. SmsStatsDashboardScreen (2s ease-out cubic animated counters + Replay)
// ============================================================================

data class SlideOverMenuItem(
    val icon: ImageVector,
    val iconTint: Color,
    val label: String,
    val badge: String = "",
    val onClick: () -> Unit
)

@Composable
fun SlideOverMenuPanel(
    visible: Boolean,
    title: String,
    description: String,
    items: List<SlideOverMenuItem>,
    footerButtonText: String,
    fromRight: Boolean = true,
    onDismiss: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.56f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(
                initialOffsetX = { fullWidth -> if (fromRight) fullWidth else -fullWidth },
                animationSpec = tween(260)
            ) + fadeIn(tween(180)),
            exit = slideOutHorizontally(
                targetOffsetX = { fullWidth -> if (fromRight) fullWidth else -fullWidth },
                animationSpec = tween(220)
            ) + fadeOut(tween(150)),
            modifier = Modifier.align(if (fromRight) AbsoluteAlignment.CenterRight else AbsoluteAlignment.CenterLeft)
        ) {
            Surface(
                shape = if (fromRight) RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)
                else RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
                tonalElevation = 10.dp,
                shadowElevation = 20.dp,
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(min = 280.dp, max = 330.dp)
                    .fillMaxWidth(0.84f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 18.dp)
                ) {
                    // Header with Title, Description & Close button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f)
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                    Spacer(Modifier.height(10.dp))

                    // Menu Items
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items.forEach { item ->
                            Surface(
                                onClick = {
                                    onDismiss()
                                    item.onClick()
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(item.iconTint.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(item.icon, null, tint = item.iconTint, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.badge.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = item.iconTint.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = item.badge,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = item.iconTint,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(footerButtonText, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun SelectedContactHoverCard(
    conv: ConversationSummary,
    lastActivityFormatted: String,
    strings: AppStrings,
    onOpenChat: () -> Unit,
    onCall: () -> Unit,
    onArchive: () -> Unit,
    onBlock: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        tonalElevation = 6.dp,
        shadowElevation = 10.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ContactAvatarCircle(
                    displayName = conv.displayName,
                    avatarBitmap = conv.avatarBitmap,
                    isSelected = false,
                    size = 62.dp
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = conv.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = conv.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${strings.hoverCardLastActive}: $lastActivityFormatted",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                }
                if (conv.unreadCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = "${strings.hoverCardUnreadPrefix}${conv.unreadCount}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Bio / Last message preview snippet
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = conv.lastMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(10.dp)
                )
            }

            // Quick Action Buttons Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onOpenChat,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.ChatBubbleOutline, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.hoverCardOpenChat, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                FilledTonalIconButton(onClick = onCall) {
                    Icon(Icons.Default.Call, strings.callAction, modifier = Modifier.size(18.dp))
                }
                FilledTonalIconButton(onClick = onArchive) {
                    Icon(
                        if (conv.isArchived) Icons.Default.Unarchive else Icons.Default.Archive,
                        strings.archiveAction,
                        modifier = Modifier.size(18.dp)
                    )
                }
                FilledTonalIconButton(
                    onClick = onBlock,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(Icons.Default.Block, strings.blockSender, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

data class FeatureGridOption<T>(
    val value: T,
    val title: String,
    val subtitle: String = "",
    val icon: ImageVector = Icons.Default.Tune,
    val tint: Color = Color.Unspecified
)

/**
 * 2x2 Feature Card Grid Selector for Settings sub-menus & option selection:
 * - Icon in rounded container with primary/custom tint
 * - Title + description
 * - Active/Selected state: border shifts to primary color (2dp) & background shifts softly
 */
@Composable
fun <T> FeatureCardGridSelector(
    title: String,
    options: List<FeatureGridOption<T>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        options.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { opt ->
                    val isSelected = opt.value == selected
                    val iconColor = if (opt.tint != Color.Unspecified) opt.tint else MaterialTheme.colorScheme.primary
                    Surface(
                        onClick = { onSelect(opt.value) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f)
                        else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
                        ),
                        tonalElevation = if (isSelected) 4.dp else 1.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(iconColor.copy(alpha = if (isSelected) 0.24f else 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(opt.icon, null, tint = iconColor, modifier = Modifier.size(19.dp))
                                }
                                if (isSelected) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = opt.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (opt.subtitle.isNotBlank()) {
                                Text(
                                    text = opt.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

private val EaseOutCubic = Easing { t ->
    val f = 1f - t
    1f - f * f * f
}

fun formatCompactNumber(value: Int): String = when {
    value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000f)
    value >= 10_000 -> String.format(Locale.US, "%.1fK", value / 1_000f)
    value >= 1_000 -> String.format(Locale.US, "%.1fK", value / 1_000f)
    else -> value.toString()
}

@Composable
fun AnimatedStatCounterCard(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    targetValue: Int,
    replayTrigger: Int,
    modifier: Modifier = Modifier
) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(targetValue, replayTrigger) {
        anim.snapTo(0f)
        anim.animateTo(
            targetValue = targetValue.toFloat(),
            animationSpec = tween(durationMillis = 2000, easing = EaseOutCubic)
        )
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, iconTint.copy(alpha = 0.28f)),
        tonalElevation = 2.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconTint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(22.dp))
            }
            Text(
                text = formatCompactNumber(anim.value.roundToInt()),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SmsStatsDashboardScreen(
    stats: SmsAnalyticsStats,
    strings: AppStrings,
    onRefresh: () -> Unit
) {
    var replayTrigger by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header banner with Replay button
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = strings.statsScreenTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = strings.aboutOfflineBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                FilledTonalButton(
                    onClick = {
                        onRefresh()
                        replayTrigger++
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Replay, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.statsReplayBtn, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Hero total messages card (full width)
        AnimatedStatCounterCard(
            icon = Icons.Default.Forum,
            iconTint = MaterialTheme.colorScheme.primary,
            label = strings.statTotalMessages,
            targetValue = stats.totalMessages,
            replayTrigger = replayTrigger,
            modifier = Modifier.fillMaxWidth()
        )

        // 2x2 Grid Row 1: Banking & My Contacts
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnimatedStatCounterCard(
                icon = Icons.Default.AccountBalance,
                iconTint = Color(0xFF34D399),
                label = strings.statBankMessages,
                targetValue = stats.bankMessages,
                replayTrigger = replayTrigger,
                modifier = Modifier.weight(1f)
            )
            AnimatedStatCounterCard(
                icon = Icons.Default.People,
                iconTint = Color(0xFF38BDF8),
                label = strings.statContactsMessages,
                targetValue = stats.contactsMessages,
                replayTrigger = replayTrigger,
                modifier = Modifier.weight(1f)
            )
        }

        // 2x2 Grid Row 2: Unknown Senders & Daily Ads
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnimatedStatCounterCard(
                icon = Icons.Default.PersonOff,
                iconTint = Color(0xFFC084FC),
                label = strings.statUnknownMessages,
                targetValue = stats.unknownMessages,
                replayTrigger = replayTrigger,
                modifier = Modifier.weight(1f)
            )
            AnimatedStatCounterCard(
                icon = Icons.Default.Campaign,
                iconTint = Color(0xFFF59E0B),
                label = strings.statDailyAds,
                targetValue = stats.dailyAdsAvg,
                replayTrigger = replayTrigger,
                modifier = Modifier.weight(1f)
            )
        }

        // 2x2 Grid Row 3: Archived & Blocked
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnimatedStatCounterCard(
                icon = Icons.Default.Archive,
                iconTint = Color(0xFF60A5FA),
                label = strings.statArchived,
                targetValue = stats.archivedCount,
                replayTrigger = replayTrigger,
                modifier = Modifier.weight(1f)
            )
            AnimatedStatCounterCard(
                icon = Icons.Default.Block,
                iconTint = Color(0xFFFB7185),
                label = strings.statBlocked,
                targetValue = stats.blockedSendersCount,
                replayTrigger = replayTrigger,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(16.dp))
    }
}


private data class TourStep(
    val icon: ImageVector,
    val tint: Color,
    val badge: String,
    val title: String,
    val description: String
)

/**
 * Figma-grade Interactive App Tour Guide (V1.0.0)
 */
@Composable
fun AppTourDialog(
    language: String,
    borderBeamVariant: String,
    borderBeamStyle: String,
    onDismiss: () -> Unit
) {
    val isEn = language == "en"
    val steps = remember(isEn) {
        if (isEn) listOf(
            TourStep(
                Icons.Default.Shield, Color(0xFF34D399), "1 / 5",
                "100% Offline & Free",
                "Amessages has ZERO Internet permission. Your SMS, banking alerts, and OTP codes never leave your phone."
            ),
            TourStep(
                Icons.Default.Security, Color(0xFFFB7185), "2 / 5",
                "Smart Anti-Spam Shield",
                "Pick Gentle, Balanced, or Fortress protection in Rules. It detects obfuscated Persian/English ads, learns from your blocks, and includes a Live Rule Tester."
            ),
            TourStep(
                Icons.Default.TouchApp, Color(0xFF38BDF8), "3 / 5",
                "Precision Swipes & Profile Card",
                "Swipe left or right (~3 cm) on any chat to Archive or Block without accidental triggers. Long-press a contact to open its quick profile card."
            ),
            TourStep(
                Icons.Default.ZoomIn, Color(0xFFA855F7), "4 / 5",
                "Chat Superpowers",
                "Pinch with two fingers inside any chat to resize text instantly! Tap the mic icon for Voice Typing, or long-press any bubble for the modern Context Menu."
            ),
            TourStep(
                Icons.Default.BarChart, Color(0xFFF59E0B), "5 / 5",
                "Spotlight Search & Live Stats",
                "Tap the search icon (or ⌘K) to jump anywhere fast, and check Counters & Stats in the side menu to see animated analytics of your inbox."
            )
        ) else listOf(
            TourStep(
                Icons.Default.Shield, Color(0xFF34D399), "۱ از ۵",
                "۱۰۰٪ آفلاین، رایگان و امن",
                "Amessages هیچ مجوز اینترنتی ندارد. تمام پیامک‌ها، رمزهای پویا و اطلاعات بانکی شما کاملاً محلی روی گوشی خودتان می‌ماند."
            ),
            TourStep(
                Icons.Default.Security, Color(0xFFFB7185), "۲ از ۵",
                "سپر هوشمند ضداسپم",
                "در بخش قوانین، پروفایل ملایم، متعادل یا دژ مستحکم را انتخاب کن. ترفندهای تبلیغاتی (مثل تـخـفـیـف) را خنثی می‌کند، از مسدودی‌ها یاد می‌گیرد و تست‌کننده زنده دارد."
            ),
            TourStep(
                Icons.Default.TouchApp, Color(0xFF38BDF8), "۳ از ۵",
                "سوایپ دقیق و کارت پروفایل",
                "با کشیدن افقی (حدود ۳ سانت) به چپ یا راست، بدون دست‌خوردن تصادفی، پیام را آرشیو یا مسدود کن. با نگه داشتن روی مخاطب، کارت پروفایل سریع باز می‌شود."
            ),
            TourStep(
                Icons.Default.ZoomIn, Color(0xFFA855F7), "۴ از ۵",
                "امکانات حرفه‌ای صفحه چت",
                "داخل صفحه چت با دو انگشت (زوم این و زوم اوت) اندازه متن را آنی بزرگ و کوچک کن! با آیکون میکروفون تایپ صوتی انجام بده و با لمس طولانی روی پیام، منوی مدرن را ببین."
            ),
            TourStep(
                Icons.Default.BarChart, Color(0xFFF59E0B), "۵ از ۵",
                "جستجوی سریع و شمارنده آمار",
                "با آیکون ذره‌بین (جستجوی ⌘K) به هر پیام یا تنظیمی بپر، و در بخش «شمارنده و آمار» منوی کناری، آمار زنده پیام‌های بانکی، مخاطبین و تبلیغات را ببین."
            )
        )
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    val step = steps[currentIndex]

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BorderBeamBox(
            cornerRadius = 28.dp,
            colorVariant = borderBeamVariant,
            borderStyle = borderBeamStyle,
            innerGlowEnabled = true,
            innerGlowStyle = "AURORA",
            active = true,
            modifier = Modifier.fillMaxWidth(0.90f)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                tonalElevation = 10.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = step.tint.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = step.badge,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = step.tint,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
                        }
                    }

                    // Hero Icon Container
                    Box(
                        modifier = Modifier
                            .size(86.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(step.tint.copy(alpha = 0.16f))
                            .border(1.5.dp, step.tint.copy(alpha = 0.45f), RoundedCornerShape(26.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(step.icon, null, tint = step.tint, modifier = Modifier.size(44.dp))
                    }

                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = step.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    // Step Indicator Dots
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        steps.indices.forEach { i ->
                            val active = i == currentIndex
                            Box(
                                modifier = Modifier
                                    .height(7.dp)
                                    .width(if (active) 24.dp else 7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) step.tint
                                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
                                    )
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    // Navigation Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (currentIndex > 0) {
                            OutlinedButton(
                                onClick = { currentIndex-- },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(if (isEn) "Back" else "قبلی")
                            }
                        } else {
                            TextButton(onClick = onDismiss) {
                                Text(if (isEn) "Skip" else "رد کردن")
                            }
                        }

                        Button(
                            onClick = {
                                if (currentIndex < steps.lastIndex) currentIndex++
                                else onDismiss()
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = if (currentIndex < steps.lastIndex) {
                                    if (isEn) "Next" else "بعدی"
                                } else {
                                    if (isEn) "Get Started" else "شروع کن!"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
