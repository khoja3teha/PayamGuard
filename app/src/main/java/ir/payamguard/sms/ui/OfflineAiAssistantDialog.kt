package ir.payamguard.sms.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.payamguard.sms.domain.OfflineSmsAgent

@Composable
fun OfflineAiAssistantDialog(
    viewModel: PayamGuardViewModel,
    botAvatarType: String,
    onDismiss: () -> Unit,
    onOpenConversation: (address: String, displayName: String) -> Unit,
    onNavigateScreen: (OfflineSmsAgent.NavigationTarget) -> Unit = {}
) {
    val messages by viewModel.agentMessages.collectAsState()
    val scheduled by viewModel.scheduledSms.collectAsState()
    val isThinking by viewModel.isAgentThinking.collectAsState()
    val navTarget by viewModel.agentNavTarget.collectAsState()
    val pendingScheduledCount = remember(scheduled) { scheduled.count { it.status == "PENDING" } }

    var inputText by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    LaunchedEffect(navTarget) {
        val target = navTarget
        if (target != null) {
            viewModel.consumeAgentNavigation()
            onNavigateScreen(target)
            onDismiss()
        }
    }

    val tabLabels = remember { listOf("همه", "بانکی", "تنظیمات", "پاک‌سازی") }
    val chipsForTab = remember(selectedTab) {
        when (selectedTab) {
            1 -> listOf(
                "امروز چقدر پول واریز و برداشت شده؟",
                "گزارش بانکی این هفته",
                "گزارش بانکی دیروز",
                "محافظت بانکی رو روشن کن"
            )
            2 -> listOf(
                "تم رو دارک کن",
                "تم رو لایت کن",
                "رنگ اپ رو سبز کن",
                "ضداسپم رو بذار روی قلعه",
                "تار کردن حریم خصوصی رو روشن کن"
            )
            3 -> listOf(
                "پیامای حاوی لغو۱۱ رو حذف کن",
                "همه رو خوانده شده کن",
                "برو به قرنطینه",
                "قرنطینه رو خالی کن"
            )
            else -> listOf(
                "امروز چقدر پول واریز و برداشت شده؟",
                "آمار اسپم‌ها",
                "پیامای حاوی لغو۱۱ رو حذف کن",
                "تم رو امولد کن",
                "لیست زمان‌بندی",
                "راهنما"
            )
        }
    }

    LaunchedEffect(messages.size, isThinking) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 14.dp)
                .imePadding()
                .clip(RoundedCornerShape(30.dp))
                .border(
                    width = 1.2.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.55f),
                            Color.White.copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.35f)
                        )
                    ),
                    shape = RoundedCornerShape(30.dp)
                )
        ) {
            // Animated Liquid Mesh Background behind the glass layers
            LiquidAmbientMeshBackground(modifier = Modifier.fillMaxSize())

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
            ) {
                // Liquid Glass Header Bar
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    tintAlpha = 0.42f,
                    highlightAlpha = 0.58f,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassSurface(
                            shape = CircleShape,
                            tint = MaterialTheme.colorScheme.primary,
                            tintAlpha = 0.22f,
                            highlightAlpha = 0.65f,
                            contentPadding = PaddingValues(3.dp)
                        ) {
                            BotAvatarCanvas(type = botAvatarType, size = 40.dp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "دستیار هوشمند پیام‌گارد",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(3.dp))
                            LiquidGlassBadge(
                                text = if (pendingScheduledCount > 0) {
                                    "۱۰۰٪ آفلاین • $pendingScheduledCount زمان‌بندی"
                                } else {
                                    "۱۰۰٪ آفلاین • بدون اینترنت"
                                }
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        LiquidGlassSurface(
                            modifier = Modifier
                                .size(38.dp)
                                .clickable { viewModel.clearAgentChat() },
                            shape = CircleShape,
                            tintAlpha = 0.35f
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.DeleteSweep,
                                    contentDescription = "شروع مجدد گفتگو",
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        LiquidGlassSurface(
                            modifier = Modifier
                                .size(38.dp)
                                .clickable { onDismiss() },
                            shape = CircleShape,
                            tintAlpha = 0.35f
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "بستن",
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Liquid Glass Segmented Tabs + Quick Chips
                LiquidGlassTabs(
                    options = tabLabels,
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it }
                )

                LazyRow(
                    contentPadding = PaddingValues(vertical = 8.dp, horizontal = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(chipsForTab) { chip ->
                        LiquidGlassChip(
                            text = chip,
                            onClick = { viewModel.sendAgentCommand(chip) }
                        )
                    }
                }

                // Chat Stream
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 6.dp, horizontal = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn() + slideInVertically { it / 4 }
                        ) {
                            LiquidAgentMessageBubble(
                                msg = msg,
                                onConfirmAction = { action ->
                                    viewModel.confirmAgentAction(msg.id, action)
                                },
                                onDismissAction = {
                                    viewModel.dismissAgentAction(msg.id)
                                },
                                onOpenHit = { hit ->
                                    onOpenConversation(hit.address, hit.displayName)
                                    onDismiss()
                                }
                            )
                        }
                    }

                    if (isThinking) {
                        item(key = "thinking_indicator") {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                LiquidThinkingPill()
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Liquid Glass Floating Input Dock
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    tintAlpha = 0.48f,
                    highlightAlpha = 0.60f,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            modifier = Modifier.weight(1f),
                            placeholder = {
                                Text(
                                    "به دستیار پیام‌گارد بگو...",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f)
                                )
                            },
                            maxLines = 3,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (inputText.isNotBlank()) {
                                        viewModel.sendAgentCommand(inputText)
                                        inputText = ""
                                    }
                                }
                            )
                        )
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.tertiary
                                        )
                                    )
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                                .clickable {
                                    if (inputText.isNotBlank()) {
                                        viewModel.sendAgentCommand(inputText)
                                        inputText = ""
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "ارسال",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidAgentMessageBubble(
    msg: AgentChatMessage,
    onConfirmAction: (OfflineSmsAgent.AgentActionRequest) -> Unit,
    onDismissAction: () -> Unit,
    onOpenHit: (OfflineSmsAgent.AgentSearchHit) -> Unit
) {
    val alignment = if (msg.isUser) Alignment.CenterEnd else Alignment.CenterStart
    val bubbleTint = if (msg.isUser) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val tintAlpha = if (msg.isUser) 0.34f else 0.48f
    val bubbleShape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = if (msg.isUser) 20.dp else 6.dp,
        bottomEnd = if (msg.isUser) 6.dp else 20.dp
    )

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = alignment) {
        LiquidGlassSurface(
            modifier = Modifier.widthIn(max = 330.dp),
            shape = bubbleShape,
            tint = bubbleTint,
            tintAlpha = tintAlpha,
            highlightAlpha = if (msg.isUser) 0.58f else 0.45f,
            contentPadding = PaddingValues(13.dp)
        ) {
            Column {
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Search Hit Cards
                if (msg.searchHits.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        msg.searchHits.take(6).forEach { hit ->
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenHit(hit) },
                                shape = RoundedCornerShape(16.dp),
                                tint = MaterialTheme.colorScheme.surface,
                                tintAlpha = 0.55f,
                                highlightAlpha = 0.50f,
                                contentPadding = PaddingValues(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = hit.displayName,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = hit.body,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Liquid Glass Slide-to-Confirm Card
                val action = msg.pendingAction
                if (action != null && !msg.actionResolved) {
                    Spacer(Modifier.height(10.dp))
                    val isDestructive = action is OfflineSmsAgent.AgentActionRequest.DeleteThreadConfirm ||
                        action is OfflineSmsAgent.AgentActionRequest.DeleteMessagesConfirm ||
                        action is OfflineSmsAgent.AgentActionRequest.ClearQuarantineConfirm
                    val actionAccent = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        tint = actionAccent,
                        tintAlpha = 0.14f,
                        highlightAlpha = 0.55f,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column {
                            when (action) {
                                is OfflineSmsAgent.AgentActionRequest.SendSmsConfirm -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Sms, null, modifier = Modifier.size(16.dp), tint = actionAccent)
                                        Spacer(Modifier.width(6.dp))
                                        Text("گیرنده: ${action.displayName}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text("متن: «${action.body}»", style = MaterialTheme.typography.bodySmall)
                                }

                                is OfflineSmsAgent.AgentActionRequest.ScheduleSmsConfirm -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Schedule, null, modifier = Modifier.size(16.dp), tint = actionAccent)
                                        Spacer(Modifier.width(6.dp))
                                        Text("${action.displayName} • ${action.humanTimeLabel}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text("متن: «${action.body}»", style = MaterialTheme.typography.bodySmall)
                                }

                                is OfflineSmsAgent.AgentActionRequest.DeleteThreadConfirm -> {
                                    Text(
                                        "حذف گفتگوی «${action.displayName}»",
                                        fontWeight = FontWeight.Bold,
                                        color = actionAccent,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }

                                is OfflineSmsAgent.AgentActionRequest.DeleteMessagesConfirm -> {
                                    Text(
                                        "حذف ${action.count} پیام حاوی «${action.keyword}»",
                                        fontWeight = FontWeight.Bold,
                                        color = actionAccent,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }

                                OfflineSmsAgent.AgentActionRequest.ClearQuarantineConfirm -> {
                                    Text(
                                        "پاک‌سازی کامل پیام‌های قرنطینه",
                                        fontWeight = FontWeight.Bold,
                                        color = actionAccent,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            LiquidSlideToConfirm(
                                label = if (isDestructive) "بکش یا بزن برای حذف" else "بکش یا بزن برای تایید",
                                accentColor = actionAccent,
                                onConfirm = { onConfirmAction(action) }
                            )

                            Spacer(Modifier.height(6.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .clickable { onDismissAction() }
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "لغو",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
