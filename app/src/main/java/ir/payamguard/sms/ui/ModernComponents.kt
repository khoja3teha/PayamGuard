package ir.payamguard.sms.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import ir.payamguard.sms.sms.ConversationSummary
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
                .offset { IntOffset(effectiveOffset.roundToInt(), 0) }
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
    suggestions: List<CommandActionItem>,
    settingsCommands: List<CommandActionItem>,
    strings: AppStrings,
    onOpenConversation: (ConversationSummary) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    val matchedConvs = remember(query, conversations) {
        if (query.isBlank()) conversations.take(3)
        else conversations.filter {
            it.displayName.contains(query, ignoreCase = true) ||
                it.address.contains(query, ignoreCase = true) ||
                it.lastMessage.contains(query, ignoreCase = true)
        }.take(6)
    }
    val matchedSuggestions = remember(query, suggestions) {
        if (query.isBlank()) suggestions
        else suggestions.filter {
            it.label.contains(query, ignoreCase = true) || it.keywords.contains(query, ignoreCase = true)
        }
    }
    val matchedSettings = remember(query, settingsCommands) {
        if (query.isBlank()) settingsCommands
        else settingsCommands.filter {
            it.label.contains(query, ignoreCase = true) || it.keywords.contains(query, ignoreCase = true)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)),
            tonalElevation = 8.dp,
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 540.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Spotlight search header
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
                                text = strings.cmdSearchHint,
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
                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = "ESC",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))

                if (matchedConvs.isEmpty() && matchedSuggestions.isEmpty() && matchedSettings.isEmpty()) {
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
                                    ContactAvatarCircle(conv.displayName, conv.avatarBitmap, size = 32.dp)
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

                        if (matchedSuggestions.isNotEmpty()) {
                            item { CommandGroupHeader(strings.cmdSuggestionsHeader) }
                            items(matchedSuggestions, key = { "cmd_s_${it.label}" }) { cmd ->
                                CommandPaletteRow(cmd) {
                                    onDismiss()
                                    cmd.onSelect()
                                }
                            }
                        }

                        if (matchedSettings.isNotEmpty()) {
                            item { CommandGroupHeader(strings.cmdSettingsHeader) }
                            items(matchedSettings, key = { "cmd_st_${it.label}" }) { cmd ->
                                CommandPaletteRow(cmd) {
                                    onDismiss()
                                    cmd.onSelect()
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
