package ir.payamguard.sms.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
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
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val messages by viewModel.agentMessages.collectAsState()
    val scheduled by viewModel.scheduledSms.collectAsState()
    val isThinking by viewModel.isAgentThinking.collectAsState()
    val navTarget by viewModel.agentNavTarget.collectAsState()
    val pendingScheduledCount = remember(scheduled) { scheduled.count { it.status == "PENDING" } }

    var inputText by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                viewModel.sendAgentCommand(spoken)
            }
        }
    }

    LaunchedEffect(navTarget) {
        val target = navTarget
        if (target != null) {
            viewModel.consumeAgentNavigation()
            onNavigateScreen(target)
            onDismiss()
        }
    }

    val tabLabels = remember { listOf("همه", "بانکی", "امنیت و رمز", "تنظیمات", "پاک‌سازی") }
    val chipsForTab = remember(selectedTab) {
        when (selectedTab) {
            1 -> listOf(
                "امروز چقدر پول واریز و برداشت شده؟",
                "گزارش بانکی دیروز",
                "گزارش بانکی این هفته",
                "گزارش بانکی این ماه"
            )
            2 -> listOf(
                "آخرین رمز پویا چی بود؟",
                "گزارش امنیتی",
                "آمار اسپم‌ها",
                "ضداسپم رو بذار روی دژ"
            )
            3 -> listOf(
                "پاپ‌آپ رو روشن کن",
                "تم رو امولد کن",
                "تم رو لایت کن",
                "رنگ اپ رو سبز کن",
                "تار کردن حریم خصوصی رو روشن کن"
            )
            4 -> listOf(
                "رمزهای پویای قدیمی رو پاک کن",
                "پیامای حاوی لغو۱۱ رو حذف کن",
                "همه رو خوانده شده کن",
                "قرنطینه رو خالی کن"
            )
            else -> listOf(
                "آخرین رمز پویا چی بود؟",
                "امروز چقدر پول واریز و برداشت شده؟",
                "خلاصه پیام‌های خوانده‌نشده",
                "گزارش امنیتی",
                "رمزهای پویای قدیمی رو پاک کن",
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
            LiquidAmbientMeshBackground(modifier = Modifier.fillMaxSize())

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
            ) {
                // Header Bar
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
                                text = "دستیار هوشمند Amessages",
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
                                    "۱۰۰٪ آفلاین • موتور هوشمند محلی"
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
                                onCopyText = { textToCopy, label ->
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText(label, textToCopy))
                                    Toast.makeText(context, "کپی شد: $textToCopy", Toast.LENGTH_SHORT).show()
                                },
                                onSelectReplyDraft = { draftBody ->
                                    val phone = msg.replyTargetPhone
                                    if (!phone.isNullOrBlank()) {
                                        viewModel.proposeDraftReplyToSend(
                                            phone = phone,
                                            displayName = msg.replyTargetName ?: phone,
                                            body = draftBody
                                        )
                                    } else {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("ReplyDraft", draftBody))
                                        Toast.makeText(context, "متن آماده کپی شد", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onFollowUpClick = { cmd -> viewModel.sendAgentCommand(cmd) },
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

                // Input Dock with Voice + Send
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
                        LiquidGlassSurface(
                            modifier = Modifier
                                .size(40.dp)
                                .clickable {
                                    try {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, settings.voiceTypingLanguage)
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "دستور خود را بگویید...")
                                        }
                                        voiceLauncher.launch(intent)
                                    } catch (_: Exception) {
                                        Toast.makeText(context, "تایپ صوتی سیستم در دسترس نیست", Toast.LENGTH_SHORT).show()
                                    }
                                },
                            shape = CircleShape,
                            tint = MaterialTheme.colorScheme.secondary,
                            tintAlpha = 0.22f
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Mic,
                                    contentDescription = "فرمان صوتی",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(4.dp))
                        TextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            modifier = Modifier.weight(1f),
                            placeholder = {
                                Text(
                                    "به دستیار هوشمند بگو...",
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
    onCopyText: (String, String) -> Unit,
    onSelectReplyDraft: (String) -> Unit,
    onFollowUpClick: (String) -> Unit,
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
    val tintAlpha = if (msg.isUser) 0.34f else 0.50f
    val bubbleShape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = if (msg.isUser) 20.dp else 6.dp,
        bottomEnd = if (msg.isUser) 6.dp else 20.dp
    )

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = alignment) {
        LiquidGlassSurface(
            modifier = Modifier.widthIn(max = 340.dp),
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

                // Visual Bank Financial Summary Card
                msg.bankSummary?.let { bank ->
                    Spacer(Modifier.height(10.dp))
                    BankFinancialVisualCard(summary = bank)
                }

                // One-Tap OTP Vault Cards
                if (msg.otpHits.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        msg.otpHits.forEach { otp ->
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onCopyText(otp.code, "OTP") },
                                shape = RoundedCornerShape(16.dp),
                                tint = MaterialTheme.colorScheme.primary,
                                tintAlpha = 0.16f,
                                highlightAlpha = 0.55f,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.Key,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = otp.code,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontFamily = FontFamily.Monospace,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = otp.relativeTime,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f)
                                            )
                                        }
                                        Text(
                                            text = "${otp.senderName} • ${otp.preview}",
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f)
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Icon(
                                        Icons.Default.ContentCopy,
                                        contentDescription = "کپی",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Smart Reply Draft Cards
                if (msg.replyDrafts.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        msg.replyDrafts.forEach { (tone, draftBody) ->
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectReplyDraft(draftBody) },
                                shape = RoundedCornerShape(16.dp),
                                tint = MaterialTheme.colorScheme.surface,
                                tintAlpha = 0.58f,
                                highlightAlpha = 0.50f,
                                contentPadding = PaddingValues(10.dp)
                            ) {
                                Column {
                                    Text(
                                        text = tone,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = draftBody,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Search / Unread / Security Hit Cards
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

                // Slide-to-Confirm Card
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
                                        "حذف ${action.count} پیام (${action.keyword})",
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

                // Dynamic Contextual Follow-Up Chips
                if (!msg.isUser && msg.suggestedFollowUps.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        msg.suggestedFollowUps.forEach { follow ->
                            Surface(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onFollowUpClick(follow) },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = follow,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BankFinancialVisualCard(summary: OfflineSmsAgent.BankSummary) {
    val depositColor = Color(0xFF34D399)
    val withdrawColor = Color(0xFFF87171)
    val totalFlow = (summary.totalDepositToman + summary.totalWithdrawToman).coerceAtLeast(1L)
    val depositRatio = (summary.totalDepositToman.toFloat() / totalFlow.toFloat()).coerceIn(0.04f, 0.96f)

    LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        tint = MaterialTheme.colorScheme.surface,
        tintAlpha = 0.65f,
        highlightAlpha = 0.55f,
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Deposit vs Withdraw Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = depositColor.copy(alpha = 0.14f)
                ) {
                    Column(Modifier.padding(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ArrowDownward, null, tint = depositColor, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "واریزی (${summary.depositCount})",
                                style = MaterialTheme.typography.labelSmall,
                                color = depositColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            OfflineSmsAgent.formatToman(summary.totalDepositToman),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = withdrawColor.copy(alpha = 0.14f)
                ) {
                    Column(Modifier.padding(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ArrowUpward, null, tint = withdrawColor, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "برداشت (${summary.withdrawCount})",
                                style = MaterialTheme.typography.labelSmall,
                                color = withdrawColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            OfflineSmsAgent.formatToman(summary.totalWithdrawToman),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Visual Cashflow Ratio Bar
            if (summary.totalDepositToman > 0 || summary.totalWithdrawToman > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(CircleShape)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(depositRatio)
                            .fillMaxHeight()
                            .background(depositColor)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f - depositRatio)
                            .fillMaxHeight()
                            .background(withdrawColor)
                    )
                }
            }

            // Last Balance
            summary.lastBalanceToman?.let { bal ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.AccountBalance,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "آخرین مانده: ${OfflineSmsAgent.formatToman(bal)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Per-bank breakdown
            if (summary.bankBreakdown.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    summary.bankBreakdown.forEach { b ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    b.bankName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                if (b.depositToman > 0) {
                                    Text(
                                        "+${OfflineSmsAgent.formatToman(b.depositToman)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = depositColor
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                if (b.withdrawToman > 0) {
                                    Text(
                                        "-${OfflineSmsAgent.formatToman(b.withdrawToman)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = withdrawColor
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
