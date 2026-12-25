package ir.payamguard.sms.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.ThumbDownOffAlt
import androidx.compose.material.icons.filled.ThumbUpOffAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    var drawerOpen by remember { mutableStateOf(false) }
    var drawerSearch by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    BackHandler(enabled = true) {
        if (drawerOpen) drawerOpen = false
        else onDismiss()
    }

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
                "آواتار بامزه رو فعال کن",
                "حالت ماشین تحریر رو روشن کن",
                "مرتب‌سازی رو بذار روی مخاطبین گوشی اول",
                "آیکون تب رو خطی کن",
                "احساس خودکار آواتار رو روشن کن",
                "تم رو امولد کن"
            )
            4 -> listOf(
                "صندوقم چقدر شلوغه؟",
                "رمزهای پویای قدیمی رو پاک کن",
                "سطل زباله چقدر پیام داره؟",
                "حذف خودکار رمز پویا رو روشن کن",
                "همه رو خوانده شده کن",
                "قرنطینه رو خالی کن"
            )
            else -> listOf(
                "صندوقم چقدر شلوغه؟",
                "آخرین رمز پویا چی بود؟",
                "امروز چقدر پول واریز و برداشت شده؟",
                "حال آواتارم چطوره؟",
                "برو به پیام گروهی",
                "برو به پیامک زمان‌بندی‌شده",
                "راهنما"
            )
        }
    }

    val userHistoryPrompts = remember(messages) {
        messages.filter { it.isUser }.map { it.text.trim() }.filter { it.isNotBlank() }.distinct().reversed()
    }
    val hasUserConversation = userHistoryPrompts.isNotEmpty()
    val activeOrbState = remember(userHistoryPrompts, isThinking) {
        val last = userHistoryPrompts.firstOrNull()?.lowercase().orEmpty()
        when {
            !isThinking -> ThinkingOrbState.BREATHING
            last.contains("بانک") || last.contains("واریز") || last.contains("برداشت") || last.contains("آمار") || last.contains("گزارش") -> ThinkingOrbState.SOLVING
            last.contains("رمز") || last.contains("پویا") || last.contains("جستجو") || last.contains("پیدا") || last.contains("خوانده") -> ThinkingOrbState.SEARCHING
            last.contains("پاسخ") || last.contains("بنویس") || last.contains("متن") || last.contains("پیام") -> ThinkingOrbState.COMPOSING
            last.contains("پاک") || last.contains("حذف") || last.contains("تنظیم") || last.contains("تم") -> ThinkingOrbState.WORKING
            else -> ThinkingOrbState.WEAVING
        }
    }
    val thinkingStatusLabel = remember(activeOrbState, isEnglish) {
        when (activeOrbState) {
            ThinkingOrbState.SEARCHING -> if (isEnglish) "Searching messages..." else "در حال جستجو در پیام‌ها..."
            ThinkingOrbState.SOLVING -> if (isEnglish) "Analyzing..." else "در حال تحلیل و محاسبه..."
            ThinkingOrbState.COMPOSING -> if (isEnglish) "Composing..." else "در حال نگارش پاسخ..."
            ThinkingOrbState.WORKING -> if (isEnglish) "Working..." else "در حال انجام درخواست..."
            else -> if (isEnglish) "Thinking..." else "در حال فکر کردن..."
        }
    }

    LaunchedEffect(messages.size, isThinking) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))
        }
    }

    // Halo Obsidian Palette
    val canvasBg = if (isDark) Color(0xFF0A0A0C) else Color(0xFFFFFFFF)
    val drawerBg = if (isDark) Color(0xFF0F0F12) else Color(0xFFF6F7F9)
    val surfaceBg = if (isDark) Color(0xFF151518) else Color(0xFFF3F4F6)
    val surfaceElevated = if (isDark) Color(0xFF1E1E23) else Color(0xFFE5E7EB)
    val borderSubtle = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)
    val textPrimary = if (isDark) Color(0xFFF4F4F6) else Color(0xFF111827)
    val textSecondary = if (isDark) Color(0xFF8E8E93) else Color(0xFF6B7280)
    val accentBlue = Color(0xFF0A84FF)

    val latestUserTitle = remember(userHistoryPrompts, isEnglish, pendingScheduledCount) {
        userHistoryPrompts.firstOrNull()
            ?: if (pendingScheduledCount > 0) {
                if (isEnglish) "Halo • $pendingScheduledCount scheduled" else "دستیار هوشمند • $pendingScheduledCount زمان‌بندی"
            } else {
                if (isEnglish) "Amessages AI" else "دستیار هوشمند"
            }
    }

    val drawerWidth = 282.dp
    val mainSlideOffset by animateDpAsState(
        targetValue = if (drawerOpen) drawerWidth else 0.dp,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
        label = "halo_drawer_slide"
    )

    // Full-screen overlay inside main Activity window (fixes bottom navigation bar & IME insets cleanly!)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(drawerBg)
    ) {
        // 1. Halo Side Drawer (revealed behind / pushing the chat pane smoothly, matching video 00:09)
        Column(
            modifier = Modifier
                .width(drawerWidth)
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            // Search chats pill
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = surfaceBg,
                border = BorderStroke(0.7.dp, borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (drawerSearch.isEmpty()) {
                            Text(
                                text = if (isEnglish) "Search commands" else "جستجوی دستورات",
                                fontSize = 14.sp,
                                color = textSecondary,
                                maxLines = 1
                            )
                        }
                        BasicTextField(
                            value = drawerSearch,
                            onValueChange = { drawerSearch = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = textPrimary,
                                fontSize = 14.sp
                            ),
                            cursorBrush = SolidColor(accentBlue),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Primary Halo Mode Shortcuts
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                HaloDrawerNavRow(
                    icon = Icons.Default.Edit,
                    label = if (isEnglish) "New chat" else "گفتگوی جدید",
                    textPrimary = textPrimary,
                    iconTint = textPrimary
                ) {
                    viewModel.clearAgentChat()
                    drawerOpen = false
                }
                HaloDrawerNavRow(
                    icon = Icons.Default.AccountBalance,
                    label = if (isEnglish) "Bank report" else "گزارش بانکی امروز",
                    textPrimary = textPrimary,
                    iconTint = textPrimary
                ) {
                    drawerOpen = false
                    viewModel.sendAgentCommand("امروز چقدر پول واریز و برداشت شده؟")
                }
                HaloDrawerNavRow(
                    icon = Icons.Default.Shield,
                    label = if (isEnglish) "Security & OTP" else "امنیت و آخرین رمز پویا",
                    textPrimary = textPrimary,
                    iconTint = textPrimary
                ) {
                    drawerOpen = false
                    viewModel.sendAgentCommand("آخرین رمز پویا چی بود؟")
                }
                HaloDrawerNavRow(
                    icon = Icons.Default.CleaningServices,
                    label = if (isEnglish) "Smart cleanup" else "پاک‌سازی رمزهای قدیمی",
                    textPrimary = textPrimary,
                    iconTint = textPrimary
                ) {
                    drawerOpen = false
                    viewModel.sendAgentCommand("رمزهای پویای قدیمی رو پاک کن")
                }
                HaloDrawerNavRow(
                    icon = Icons.Default.GraphicEq,
                    label = if (isEnglish) "Voice command" else "فرمان صوتی",
                    textPrimary = textPrimary,
                    iconTint = textPrimary
                ) {
                    drawerOpen = false
                    launchVoiceInput()
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(thickness = 0.6.dp, color = borderSubtle)
                Spacer(Modifier.height(12.dp))

                // Today's Prompts / Quick History
                val filteredHistory = remember(userHistoryPrompts, drawerSearch) {
                    val base = if (userHistoryPrompts.isNotEmpty()) userHistoryPrompts else listOf(
                        "آخرین رمز پویا چی بود؟",
                        "خلاصه پیام‌های خوانده‌نشده",
                        "گزارش امنیتی",
                        "آمار اسپم‌ها"
                    )
                    if (drawerSearch.isBlank()) base else base.filter { it.contains(drawerSearch, ignoreCase = true) }
                }

                Text(
                    text = if (userHistoryPrompts.isNotEmpty()) {
                        if (isEnglish) "Today" else "امروز"
                    } else {
                        if (isEnglish) "Suggested" else "پیشنهادها"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = textSecondary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )

                filteredHistory.forEachIndexed { idx, prompt ->
                    val isLatest = idx == 0 && userHistoryPrompts.isNotEmpty()
                    Surface(
                        onClick = {
                            drawerOpen = false
                            viewModel.sendAgentCommand(prompt)
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isLatest) surfaceElevated else Color.Transparent,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = prompt,
                            fontSize = 14.sp,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(thickness = 0.6.dp, color = borderSubtle)
            Spacer(Modifier.height(10.dp))

            // Drawer Footer (Mini Halo Orb + Offline status + Exit pill button)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThinkingOrb(state = ThinkingOrbState.BREATHING, size = 34.dp, dark = isDark, paused = false)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Amessages AI",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = if (isEnglish) "100% Offline" else "۱۰۰٪ آفلاین",
                        fontSize = 11.5.sp,
                        color = textSecondary,
                        maxLines = 1
                    )
                }
                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = accentBlue
                ) {
                    Text(
                        text = if (isEnglish) "Inbox" else "بازگشت",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // 2. Main Chat Pane (slides gently when drawer opens, with proper edge-to-edge padding!)
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = mainSlideOffset),
            color = canvasBg,
            contentColor = textPrimary,
            shadowElevation = if (drawerOpen) 16.dp else 0.dp
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    // Minimalist Halo Top Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Two-line Halo drawer button
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { drawerOpen = !drawerOpen },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(18.dp)
                                        .height(1.8.dp)
                                        .clip(CircleShape)
                                        .background(textPrimary)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(12.dp)
                                        .height(1.8.dp)
                                        .clip(CircleShape)
                                        .background(textPrimary)
                                )
                            }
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
                                .padding(horizontal = 8.dp)
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isThinking) {
                                ThinkingOrb(
                                    state = activeOrbState,
                                    size = 20.dp,
                                    speed = 1.15f,
                                    dark = isDark,
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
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
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable { onDismiss() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = if (isEnglish) "Close" else "بستن",
                                    tint = textSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }

                    // Body: Halo Glowing Orb Welcome Hero (when no user prompt yet) OR Chat Stream
                    if (!hasUserConversation) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Spacer(Modifier.height(12.dp))
                            ThinkingOrb(state = ThinkingOrbState.BREATHING, size = 152.dp, speed = 0.85f, dark = isDark)
                            Spacer(Modifier.height(26.dp))
                            Text(
                                text = if (isEnglish) "Ask anything." else "هر چیزی بپرس.",
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (isEnglish) {
                                    "100% offline SMS assistant for bank reports, OTP codes, smart cleanup & settings."
                                } else {
                                    "دستیار ۱۰۰٪ آفلاین برای گزارش بانکی، استخراج رمز پویا، خلاصه پیام‌ها و تنظیمات هوشمند."
                                },
                                fontSize = 14.sp,
                                lineHeight = 22.sp,
                                color = textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(24.dp))
                            // Sleek quick-start suggestion pills
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    "آخرین رمز پویا چی بود؟",
                                    "امروز چقدر پول واریز و برداشت شده؟",
                                    "خلاصه پیام‌های خوانده‌نشده",
                                    "گزارش امنیتی"
                                ).chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        pair.forEach { suggestion ->
                                            Surface(
                                                onClick = { viewModel.sendAgentCommand(suggestion) },
                                                shape = RoundedCornerShape(16.dp),
                                                color = surfaceBg,
                                                border = BorderStroke(0.7.dp, borderSubtle),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(
                                                    text = suggestion,
                                                    fontSize = 13.sp,
                                                    color = textPrimary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                AnimatedVisibility(
                                    visible = true,
                                    enter = fadeIn(tween(220)) + slideInVertically { it / 8 }
                                ) {
                                    HaloAgentMessageItem(
                                        msg = msg,
                                        isDark = isDark,
                                        isEnglish = isEnglish,
                                        textPrimary = textPrimary,
                                        textSecondary = textSecondary,
                                        surfaceBg = surfaceBg,
                                        borderSubtle = borderSubtle,
                                        accentBlue = accentBlue,
                                        onCopyText = { textToCopy, label ->
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText(label, textToCopy))
                                            Toast.makeText(
                                                context,
                                                if (isEnglish) "Copied" else "کپی شد",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        onRegenerate = {
                                            userHistoryPrompts.firstOrNull()?.let { lastPrompt ->
                                                viewModel.sendAgentCommand(lastPrompt)
                                            }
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
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    ) {
                                        ThinkingOrb(
                                            state = activeOrbState,
                                            size = 24.dp,
                                            speed = 1.15f,
                                            dark = isDark
                                        )
                                        HaloThinkingText(
                                            label = thinkingStatusLabel,
                                            color = textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Collapsible Quick Commands Tray (toggled via '+')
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
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

                    // Bottom Floating Pill Input Bar (always cleanly above navigation bar & keyboard)
                    Surface(
                        shape = RoundedCornerShape(30.dp),
                        color = if (isDark) Color(0xFF121215) else Color(0xFFF3F4F6),
                        border = BorderStroke(0.9.dp, borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .padding(top = 6.dp, bottom = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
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

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (inputText.isEmpty()) {
                                    Text(
                                        text = if (isEnglish) "Type or hold to talk" else "بنویس یا با صدا بگو...",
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

                            // Trailing Halo Blue Circle (Waveform Voice / Up Arrow Send / Stop Square)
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
                                            imageVector = Icons.Default.GraphicEq,
                                            contentDescription = if (isEnglish) "Voice" else "فرمان صوتی",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Scrim over main chat pane when drawer is open (tap to close drawer)
                if (drawerOpen) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.42f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { drawerOpen = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun HaloGlowingOrb(
    size: Dp,
    animated: Boolean
) {
    val angle = if (animated) {
        val infinite = rememberInfiniteTransition(label = "halo_orb")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "halo_orb_angle"
        ).value
    } else 25f

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)

            // Outer ambient blue halo glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0A84FF).copy(alpha = 0.34f),
                        Color(0xFF0A84FF).copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = r * 1.18f
                ),
                radius = r * 1.18f,
                center = center
            )

            // Deep sapphire sphere base
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF2563EB),
                        Color(0xFF0D2E6E),
                        Color(0xFF071330)
                    ),
                    center = Offset(center.x - r * 0.22f, center.y - r * 0.25f),
                    radius = r * 1.15f
                ),
                radius = r * 0.90f,
                center = center
            )

            // Rotating luminous atmospheric wave band (matching Halo orb in video 00:00)
            rotate(degrees = angle, pivot = center) {
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF38BDF8).copy(alpha = 0.85f),
                            Color(0xFFE0F2FE).copy(alpha = 0.95f),
                            Color(0xFF1D4ED8).copy(alpha = 0.45f),
                            Color.Transparent
                        ),
                        start = Offset(center.x - r * 0.85f, center.y - r * 0.65f),
                        end = Offset(center.x + r * 0.85f, center.y + r * 0.55f)
                    ),
                    radius = r * 0.88f,
                    center = center
                )
            }

            // Crisp specular top highlight
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = Offset(center.x - r * 0.28f, center.y - r * 0.32f),
                    radius = r * 0.58f
                ),
                radius = r * 0.88f,
                center = center
            )
        }
    }
}

@Composable
private fun HaloThinkingText(label: String, color: Color) {
    val infinite = rememberInfiniteTransition(label = "halo_thinking")
    val pulse by infinite.animateFloat(
        initialValue = 0.42f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_thinking_alpha"
    )
    Text(
        text = label,
        fontSize = 15.sp,
        color = color,
        modifier = Modifier.alpha(pulse)
    )
}

@Composable
private fun HaloDrawerNavRow(
    icon: ImageVector,
    label: String,
    textPrimary: Color,
    iconTint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HaloAgentMessageItem(
    msg: AgentChatMessage,
    isDark: Boolean,
    isEnglish: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    surfaceBg: Color,
    borderSubtle: Color,
    accentBlue: Color,
    onCopyText: (String, String) -> Unit,
    onRegenerate: () -> Unit,
    onSelectReplyDraft: (String) -> Unit,
    onFollowUpClick: (String) -> Unit,
    onConfirmAction: (OfflineSmsAgent.AgentActionRequest) -> Unit,
    onDismissAction: () -> Unit,
    onOpenHit: (OfflineSmsAgent.AgentSearchHit) -> Unit
) {
    if (msg.isUser) {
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

    var feedbackVote by remember(msg.id) { mutableIntStateOf(0) } // 1 = up, -1 = down

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = msg.text,
            fontSize = 15.5.sp,
            lineHeight = 24.5.sp,
            color = textPrimary.copy(alpha = 0.93f)
        )

        // Visual Bank Financial Summary Card (with Halo Ready header bar)
        msg.bankSummary?.let { bank ->
            BankFinancialVisualCard(
                summary = bank,
                isEnglish = isEnglish,
                surfaceBg = surfaceBg,
                borderSubtle = borderSubtle,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                onCopySummary = {
                    onCopyText(msg.text, "BankSummary")
                }
            )
        }

        // One-Tap OTP Vault Cards
        if (msg.otpHits.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isDark) Color(0xFF111114) else surfaceBg,
                border = BorderStroke(0.7.dp, borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Key, null, tint = textSecondary, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isEnglish) "OTP Vault" else "خزانه رمز پویا",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Check, null, tint = Color(0xFF34D399), modifier = Modifier.size(13.dp))
                            Text(
                                text = if (isEnglish) "Ready" else "آماده",
                                fontSize = 11.5.sp,
                                color = Color(0xFF34D399),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    HorizontalDivider(thickness = 0.6.dp, color = borderSubtle)
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        msg.otpHits.forEach { otp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(surfaceBg)
                                    .clickable { onCopyText(otp.code, "OTP") }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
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
                                Icon(
                                    Icons.Default.ContentCopy,
                                    contentDescription = "کپی",
                                    tint = accentBlue,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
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
                action is OfflineSmsAgent.AgentActionRequest.ClearQuarantineConfirm ||
                action is OfflineSmsAgent.AgentActionRequest.EmptyTrashConfirm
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

                        is OfflineSmsAgent.AgentActionRequest.EmptyTrashConfirm -> {
                            Text(
                                "تخلیه دائمی ${action.count} پیام از سطل زباله",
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

        // Halo Action Toolbar under AI reply (Copy • Regenerate • Thumbs Up • Thumbs Down)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(top = 2.dp)
        ) {
            Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = if (isEnglish) "Copy" else "کپی",
                tint = textSecondary,
                modifier = Modifier
                    .size(16.dp)
                    .clickable { onCopyText(msg.text, "AIResponse") }
            )
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = if (isEnglish) "Retry" else "تلاش مجدد",
                tint = textSecondary,
                modifier = Modifier
                    .size(17.dp)
                    .clickable { onRegenerate() }
            )
            Icon(
                imageVector = Icons.Default.ThumbUpOffAlt,
                contentDescription = "Like",
                tint = if (feedbackVote == 1) accentBlue else textSecondary,
                modifier = Modifier
                    .size(16.dp)
                    .clickable { feedbackVote = if (feedbackVote == 1) 0 else 1 }
            )
            Icon(
                imageVector = Icons.Default.ThumbDownOffAlt,
                contentDescription = "Dislike",
                tint = if (feedbackVote == -1) Color(0xFFFF453A) else textSecondary,
                modifier = Modifier
                    .size(16.dp)
                    .clickable { feedbackVote = if (feedbackVote == -1) 0 else -1 }
            )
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
    isEnglish: Boolean,
    surfaceBg: Color,
    borderSubtle: Color,
    textPrimary: Color,
    textSecondary: Color,
    onCopySummary: () -> Unit
) {
    val depositColor = Color(0xFF34D399)
    val withdrawColor = Color(0xFFF87171)
    val totalFlow = (summary.totalDepositToman + summary.totalWithdrawToman).coerceAtLeast(1L)
    val depositRatio = (summary.totalDepositToman.toFloat() / totalFlow.toFloat()).coerceIn(0.04f, 0.96f)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = surfaceBg,
        border = BorderStroke(0.7.dp, borderSubtle)
    ) {
        Column {
            // Halo-style structured card header with green "Ready" badge + Copy icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.AccountBalance, null, tint = textSecondary, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isEnglish) "Bank Summary" else "گزارش مالی بانکی",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Check, null, tint = depositColor, modifier = Modifier.size(13.dp))
                    Text(
                        text = if (isEnglish) "Ready" else "آماده",
                        fontSize = 11.5.sp,
                        color = depositColor,
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(Modifier.width(10.dp))
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy",
                    tint = textSecondary,
                    modifier = Modifier
                        .size(15.dp)
                        .clickable(onClick = onCopySummary)
                )
            }
            HorizontalDivider(thickness = 0.6.dp, color = borderSubtle)

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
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
                        shape = RoundedCornerShape(12.dp),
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
}
