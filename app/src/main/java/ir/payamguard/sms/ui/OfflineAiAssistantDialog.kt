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
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val isEnglish = settings.language == "en"
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    var inputText by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }
    var showQuickCommands by remember { mutableStateOf(false) }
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

    fun launchVoiceInput() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, settings.voiceTypingLanguage)
                putExtra(
                    RecognizerIntent.EXTRA_PROMPT,
                    if (isEnglish) "Speak your command..." else "دستور خود را بگویید..."
                )
            }
            voiceLauncher.launch(intent)
        } catch (_: Exception) {
            Toast.makeText(
                context,
                if (isEnglish) "System voice input is unavailable" else "تایپ صوتی سیستم در دسترس نیست",
                Toast.LENGTH_SHORT
            ).show()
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

    // Minimalist Obsidian palette matching reference design
    val canvasBg = if (isDark) Color(0xFF0B0B0D) else Color(0xFFFFFFFF)
    val surfaceBg = if (isDark) Color(0xFF151517) else Color(0xFFF3F4F6)
    val surfaceElevated = if (isDark) Color(0xFF1E1E22) else Color(0xFFE5E7EB)
    val borderSubtle = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
    val textPrimary = if (isDark) Color(0xFFF4F4F6) else Color(0xFF111827)
    val textSecondary = if (isDark) Color(0xFF8E8E93) else Color(0xFF6B7280)
    val accentBlue = Color(0xFF0A84FF)

    val latestUserTitle = remember(messages, isEnglish, pendingScheduledCount) {
        messages.lastOrNull { it.isUser }?.text?.trim()?.takeIf { it.isNotBlank() }
            ?: if (pendingScheduledCount > 0) {
                if (isEnglish) "AI Assistant • $pendingScheduledCount scheduled" else "دستیار هوشمند • $pendingScheduledCount زمان‌بندی"
            } else {
                if (isEnglish) "AI Assistant" else "دستیار هوشمند"
            }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = canvasBg,
            contentColor = textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                // Minimalist Top Bar (Back/Close • Centered Truncated Title • Spinner + New Chat)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isEnglish) "Close" else "بستن",
                            tint = textPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Text(
                        text = latestUserTitle,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isThinking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = textPrimary,
                                trackColor = textPrimary.copy(alpha = 0.14f)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable {
                                    viewModel.clearAgentChat()
                                    showQuickCommands = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = if (isEnglish) "New chat" else "گفتگوی جدید",
                                tint = textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Editorial Chat Stream
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn() + slideInVertically { it / 6 }
                        ) {
                            MinimalAgentMessageItem(
                                msg = msg,
                                isDark = isDark,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                surfaceBg = surfaceBg,
                                borderSubtle = borderSubtle,
                                accentBlue = accentBlue,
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 1.8.dp,
                                    color = textSecondary
                                )
                                Text(
                                    text = if (isEnglish) "Thinking..." else "در حال پردازش...",
                                    fontSize = 14.sp,
                                    color = textSecondary
                                )
                            }
                        }
                    }
                }

                // Collapsible Quick Commands Tray (toggled via the leading '+' button)
                AnimatedVisibility(
                    visible = showQuickCommands,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .padding(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            tabLabels.forEachIndexed { idx, label ->
                                val selected = idx == selectedTab
                                Surface(
                                    onClick = { selectedTab = idx },
                                    shape = CircleShape,
                                    color = if (selected) accentBlue else surfaceBg,
                                    border = if (!selected) BorderStroke(0.7.dp, borderSubtle) else null
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) Color.White else textSecondary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(chipsForTab) { chip ->
                                Surface(
                                    onClick = {
                                        viewModel.sendAgentCommand(chip)
                                        showQuickCommands = false
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    color = surfaceBg,
                                    border = BorderStroke(0.7.dp, borderSubtle)
                                ) {
                                    Text(
                                        text = chip,
                                        fontSize = 13.sp,
                                        color = textPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Floating Pill Input Bar (exact match to reference)
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = if (isDark) Color(0xFF111113) else Color(0xFFF3F4F6),
                    border = BorderStroke(0.9.dp, borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Leading '+' button toggles quick command suggestions
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(surfaceElevated)
                                .clickable { showQuickCommands = !showQuickCommands },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (showQuickCommands) Icons.Default.Close else Icons.Default.Add,
                                contentDescription = if (isEnglish) "Quick commands" else "دستورات سریع",
                                tint = textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Clean borderless input field
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (inputText.isEmpty()) {
                                Text(
                                    text = if (isEnglish) "Type or tap mic to talk" else "بنویس یا با میکروفون بگو...",
                                    fontSize = 15.5.sp,
                                    color = textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                maxLines = 4,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = textPrimary,
                                    fontSize = 15.5.sp
                                ),
                                cursorBrush = SolidColor(accentBlue),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        if (inputText.isNotBlank()) {
                                            viewModel.sendAgentCommand(inputText)
                                            inputText = ""
                                            showQuickCommands = false
                                        }
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Trailing vibrant blue circle button (Send when text, Voice when empty, Stop square when thinking)
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(accentBlue)
                                .clickable {
                                    when {
                                        isThinking -> { /* busy */ }
                                        inputText.isNotBlank() -> {
                                            viewModel.sendAgentCommand(inputText)
                                            inputText = ""
                                            showQuickCommands = false
                                        }
                                        else -> launchVoiceInput()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                isThinking -> {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(Color.White)
                                    )
                                }
                                inputText.isNotBlank() -> {
                                    Icon(
                                        imageVector = Icons.Default.ArrowUpward,
                                        contentDescription = if (isEnglish) "Send" else "ارسال",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                else -> {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = if (isEnglish) "Voice command" else "فرمان صوتی",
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
    }
}

@Composable
private fun MinimalAgentMessageItem(
    msg: AgentChatMessage,
    isDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    surfaceBg: Color,
    borderSubtle: Color,
    accentBlue: Color,
    onCopyText: (String, String) -> Unit,
    onSelectReplyDraft: (String) -> Unit,
    onFollowUpClick: (String) -> Unit,
    onConfirmAction: (OfflineSmsAgent.AgentActionRequest) -> Unit,
    onDismissAction: () -> Unit,
    onOpenHit: (OfflineSmsAgent.AgentSearchHit) -> Unit
) {
    if (msg.isUser) {
        // User message: soft dark/light pill aligned to physical Right (matching reference)
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = AbsoluteAlignment.CenterRight
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = surfaceBg,
                border = BorderStroke(0.6.dp, borderSubtle),
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Text(
                    text = msg.text,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = textPrimary,
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp)
                )
            }
        }
        return
    }

    // AI Assistant reply: clean, full-width editorial prose directly on canvas + sleek cards
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = msg.text,
            fontSize = 15.5.sp,
            lineHeight = 24.sp,
            color = textPrimary.copy(alpha = 0.92f)
        )

        // Visual Bank Financial Summary Card
        msg.bankSummary?.let { bank ->
            BankFinancialVisualCard(
                summary = bank,
                surfaceBg = surfaceBg,
                borderSubtle = borderSubtle,
                textPrimary = textPrimary
            )
        }

        // One-Tap OTP Vault Cards
        if (msg.otpHits.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                msg.otpHits.forEach { otp ->
                    Surface(
                        onClick = { onCopyText(otp.code, "OTP") },
                        shape = RoundedCornerShape(16.dp),
                        color = surfaceBg,
                        border = BorderStroke(0.7.dp, borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(accentBlue.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Key,
                                    contentDescription = null,
                                    tint = accentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = otp.code,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        color = accentBlue
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = otp.relativeTime,
                                        fontSize = 11.5.sp,
                                        color = textSecondary
                                    )
                                }
                                Text(
                                    text = "${otp.senderName} • ${otp.preview}",
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = textSecondary
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Default.ContentCopy,
                                contentDescription = "کپی",
                                tint = accentBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Smart Reply Draft Cards
        if (msg.replyDrafts.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                msg.replyDrafts.forEach { (tone, draftBody) ->
                    Surface(
                        onClick = { onSelectReplyDraft(draftBody) },
                        shape = RoundedCornerShape(16.dp),
                        color = surfaceBg,
                        border = BorderStroke(0.7.dp, borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(
                                text = tone,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentBlue
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = draftBody,
                                fontSize = 13.5.sp,
                                color = textPrimary.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }
        }

        // Search / Unread / Security Hit Cards
        if (msg.searchHits.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                msg.searchHits.take(6).forEach { hit ->
                    Surface(
                        onClick = { onOpenHit(hit) },
                        shape = RoundedCornerShape(16.dp),
                        color = surfaceBg,
                        border = BorderStroke(0.7.dp, borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = hit.displayName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accentBlue
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = hit.body,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    color = textSecondary
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = null,
                                tint = textSecondary,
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
            val isDestructive = action is OfflineSmsAgent.AgentActionRequest.DeleteThreadConfirm ||
                action is OfflineSmsAgent.AgentActionRequest.DeleteMessagesConfirm ||
                action is OfflineSmsAgent.AgentActionRequest.ClearQuarantineConfirm
            val actionAccent = if (isDestructive) Color(0xFFFF453A) else accentBlue

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = surfaceBg,
                border = BorderStroke(0.8.dp, actionAccent.copy(alpha = 0.40f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp)) {
                    when (action) {
                        is OfflineSmsAgent.AgentActionRequest.SendSmsConfirm -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Sms, null, modifier = Modifier.size(16.dp), tint = actionAccent)
                                Spacer(Modifier.width(6.dp))
                                Text("گیرنده: ${action.displayName}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = textPrimary)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("متن: «${action.body}»", fontSize = 13.sp, color = textSecondary)
                        }

                        is OfflineSmsAgent.AgentActionRequest.ScheduleSmsConfirm -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Schedule, null, modifier = Modifier.size(16.dp), tint = actionAccent)
                                Spacer(Modifier.width(6.dp))
                                Text("${action.displayName} • ${action.humanTimeLabel}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = textPrimary)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("متن: «${action.body}»", fontSize = 13.sp, color = textSecondary)
                        }

                        is OfflineSmsAgent.AgentActionRequest.DeleteThreadConfirm -> {
                            Text(
                                "حذف گفتگوی «${action.displayName}»",
                                fontWeight = FontWeight.Bold,
                                color = actionAccent,
                                fontSize = 14.sp
                            )
                        }

                        is OfflineSmsAgent.AgentActionRequest.DeleteMessagesConfirm -> {
                            Text(
                                "حذف ${action.count} پیام (${action.keyword})",
                                fontWeight = FontWeight.Bold,
                                color = actionAccent,
                                fontSize = 14.sp
                            )
                        }

                        OfflineSmsAgent.AgentActionRequest.ClearQuarantineConfirm -> {
                            Text(
                                "پاک‌سازی کامل پیام‌های قرنطینه",
                                fontWeight = FontWeight.Bold,
                                color = actionAccent,
                                fontSize = 14.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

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
                            fontSize = 13.sp,
                            color = textSecondary
                        )
                    }
                }
            }
        }

        // Dynamic Contextual Follow-Up Chips
        if (msg.suggestedFollowUps.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                msg.suggestedFollowUps.forEach { follow ->
                    Surface(
                        onClick = { onFollowUpClick(follow) },
                        shape = CircleShape,
                        color = surfaceBg,
                        border = BorderStroke(0.7.dp, borderSubtle)
                    ) {
                        Text(
                            text = follow,
                            fontSize = 12.5.sp,
                            color = if (isDark) Color(0xFFD1D1D6) else Color(0xFF374151),
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BankFinancialVisualCard(
    summary: OfflineSmsAgent.BankSummary,
    surfaceBg: Color,
    borderSubtle: Color,
    textPrimary: Color
) {
    val depositColor = Color(0xFF34D399)
    val withdrawColor = Color(0xFFF87171)
    val totalFlow = (summary.totalDepositToman + summary.totalWithdrawToman).coerceAtLeast(1L)
    val depositRatio = (summary.totalDepositToman.toFloat() / totalFlow.toFloat()).coerceIn(0.04f, 0.96f)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = surfaceBg,
        border = BorderStroke(0.7.dp, borderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Deposit vs Withdraw Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = depositColor.copy(alpha = 0.12f)
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ArrowDownward, null, tint = depositColor, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "واریزی (${summary.depositCount})",
                                fontSize = 11.5.sp,
                                color = depositColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            OfflineSmsAgent.formatToman(summary.totalDepositToman),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = withdrawColor.copy(alpha = 0.12f)
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ArrowUpward, null, tint = withdrawColor, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "برداشت (${summary.withdrawCount})",
                                fontSize = 11.5.sp,
                                color = withdrawColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            OfflineSmsAgent.formatToman(summary.totalWithdrawToman),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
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
                        .height(6.dp)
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
                        tint = Color(0xFF0A84FF),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "آخرین مانده: ${OfflineSmsAgent.formatToman(bal)}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )
                }
            }

            // Per-bank breakdown
            if (summary.bankBreakdown.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    summary.bankBreakdown.forEach { b ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.04f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    b.bankName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (b.depositToman > 0) {
                                    Text(
                                        "+${OfflineSmsAgent.formatToman(b.depositToman)}",
                                        fontSize = 12.sp,
                                        color = depositColor
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                if (b.withdrawToman > 0) {
                                    Text(
                                        "-${OfflineSmsAgent.formatToman(b.withdrawToman)}",
                                        fontSize = 12.sp,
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
