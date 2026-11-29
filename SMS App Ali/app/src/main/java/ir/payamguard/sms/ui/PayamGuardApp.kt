package ir.payamguard.sms.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Telephony
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.payamguard.sms.data.FilterRuleEntity
import ir.payamguard.sms.data.QuarantinedMessageEntity
import ir.payamguard.sms.domain.LinkParser
import ir.payamguard.sms.domain.OtpExtractor
import ir.payamguard.sms.domain.SpamFilterEngine
import ir.payamguard.sms.sms.ConversationSummary
import ir.payamguard.sms.sms.NotificationHelper
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayamGuardApp(
    viewModel: PayamGuardViewModel,
    initialAddress: String? = null,
    initialName: String? = null,
    onRequestDefaultSms: () -> Unit,
    onRequestPermissions: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val isDefaultSms by viewModel.isDefaultSms.collectAsState()
    val conversations by viewModel.conversations.collectAsState()
    val quarantined by viewModel.quarantined.collectAsState()
    val rules by viewModel.rules.collectAsState()
    val contactPrefs by viewModel.contactPrefs.collectAsState()

    val strings = remember(settings.language) { stringsFor(settings.language) }
    val layoutDir = if (settings.language == "en") LayoutDirection.Ltr else LayoutDirection.Rtl
    val appTitle = settings.customAppTitle.ifBlank { strings.defaultAppName }

    var selectedTab by remember { mutableIntStateOf(0) }
    var activeAddress by remember { mutableStateOf(initialAddress) }
    var activeDisplayName by remember { mutableStateOf(initialName ?: initialAddress ?: "") }
    var showNewMessageDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialAddress) {
        if (initialAddress != null) viewModel.loadConversation(initialAddress)
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        PayamGuardTheme(settings = settings) {
            val iconSize = LocalIconSize.current

            if (activeAddress != null) {
                val norm = SpamFilterEngine.normalizePhone(activeAddress!!)
                val cPref = contactPrefs.firstOrNull { it.normalizedAddress == norm }
                ConversationScreen(
                    address = activeAddress!!,
                    displayName = activeDisplayName,
                    isPinned = cPref?.isPinned == true,
                    isBubbleEnabled = cPref?.bubbleEnabled == true,
                    isMuted = cPref?.isMuted == true,
                    viewModel = viewModel,
                    strings = strings,
                    onBack = {
                        activeAddress = null
                        viewModel.refreshAll()
                    }
                )
            } else {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(iconSize)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(appTitle, fontWeight = FontWeight.Bold)
                                }
                            },
                            actions = {
                                IconButton(onClick = { viewModel.refreshAll() }) {
                                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(iconSize))
                                }
                            }
                        )
                    },
                    floatingActionButton = {
                        if (selectedTab == 0) {
                            FloatingActionButton(onClick = { showNewMessageDialog = true }) {
                                Icon(Icons.Default.Edit, null, modifier = Modifier.size(iconSize))
                            }
                        }
                    },
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                icon = { Icon(Icons.Default.Inbox, null, Modifier.size(iconSize)) },
                                label = { Text(strings.tabInbox, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = {
                                    BadgedBox(badge = {
                                        if (quarantined.isNotEmpty()) {
                                            Badge { Text("${quarantined.size}") }
                                        }
                                    }) {
                                        Icon(Icons.Default.Block, null, Modifier.size(iconSize))
                                    }
                                },
                                label = { Text(strings.tabQuarantine, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                icon = { Icon(Icons.Default.Rule, null, Modifier.size(iconSize)) },
                                label = { Text(strings.tabRules, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 3,
                                onClick = { selectedTab = 3 },
                                icon = { Icon(Icons.Default.Settings, null, Modifier.size(iconSize)) },
                                label = { Text(strings.tabSettings, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                ) { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        if (!isDefaultSms) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            strings.notDefaultTitle,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            strings.notDefaultSubtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Button(onClick = onRequestDefaultSms) { Text(strings.setNow) }
                                }
                            }
                        }

                        when (selectedTab) {
                            0 -> InboxTab(
                                conversations = conversations,
                                viewModel = viewModel,
                                strings = strings,
                                onOpen = {
                                    activeAddress = it.address
                                    activeDisplayName = it.displayName
                                    viewModel.loadConversation(it.address)
                                },
                                onRequestPermissions = onRequestPermissions
                            )
                            1 -> QuarantineTab(
                                items = quarantined,
                                strings = strings,
                                onRestore = { viewModel.restoreFromQuarantine(it) },
                                onDelete = { viewModel.deleteQuarantined(it) },
                                onClearAll = { viewModel.clearQuarantine() }
                            )
                            2 -> RulesTab(
                                rules = rules,
                                strings = strings,
                                onAdd = { type, pattern -> viewModel.addRule(type, pattern) },
                                onDelete = { viewModel.deleteRule(it) }
                            )
                            3 -> SettingsTab(
                                viewModel = viewModel,
                                strings = strings,
                                onRequestDefaultSms = onRequestDefaultSms
                            )
                        }
                    }
                }

                if (showNewMessageDialog) {
                    NewMessageDialog(
                        strings = strings,
                        onDismiss = { showNewMessageDialog = false },
                        onSend = { num, msg ->
                            viewModel.sendSms(num, msg)
                            showNewMessageDialog = false
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InboxTab(
    conversations: List<ConversationSummary>,
    viewModel: PayamGuardViewModel,
    strings: AppStrings,
    onOpen: (ConversationSummary) -> Unit,
    onRequestPermissions: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val iconSize = LocalIconSize.current
    var searchQuery by remember { mutableStateOf("") }

    val filtered = remember(conversations, searchQuery) {
        if (searchQuery.isBlank()) conversations
        else conversations.filter {
            it.displayName.contains(searchQuery, ignoreCase = true) ||
                it.address.contains(searchQuery, ignoreCase = true) ||
                it.lastMessage.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(strings.searchPlaceholder) },
            leadingIcon = { Icon(Icons.Default.Search, null, Modifier.size(iconSize)) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, null, Modifier.size(iconSize))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )

        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Inbox, null, modifier = Modifier.size(56.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(strings.noMessages)
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = onRequestPermissions) { Text(strings.checkPermissions) }
                }
            }
            return
        }

        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered, key = { it.normalizedAddress }) { item ->
                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        val action = when (value) {
                            SwipeToDismissBoxValue.StartToEnd -> settings.swipeRightAction
                            SwipeToDismissBoxValue.EndToStart -> settings.swipeLeftAction
                            SwipeToDismissBoxValue.Settled -> "NONE"
                        }
                        when (action) {
                            "PIN" -> {
                                viewModel.togglePin(item.address)
                                Toast.makeText(context, strings.pinToggled, Toast.LENGTH_SHORT).show()
                            }
                            "BLOCK" -> {
                                viewModel.blockSender(item.address)
                                Toast.makeText(context, strings.senderBlocked, Toast.LENGTH_SHORT).show()
                            }
                            "MARK_READ" -> viewModel.markThreadRead(item.threadId)
                        }
                        false
                    }
                )

                SwipeToDismissBox(
                    state = dismissState,
                    enableDismissFromStartToEnd = settings.swipeRightAction != "NONE",
                    enableDismissFromEndToStart = settings.swipeLeftAction != "NONE",
                    backgroundContent = {
                        val dir = dismissState.dismissDirection
                        val action = if (dir == SwipeToDismissBoxValue.StartToEnd) settings.swipeRightAction else settings.swipeLeftAction
                        val bgColor = when (action) {
                            "BLOCK" -> MaterialTheme.colorScheme.error.copy(alpha = 0.25f)
                            "PIN" -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                            "MARK_READ" -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)
                            else -> Color.Transparent
                        }
                        val actionIcon = when (action) {
                            "BLOCK" -> Icons.Default.Block
                            "PIN" -> Icons.Default.PushPin
                            "MARK_READ" -> Icons.Default.MarkEmailRead
                            else -> null
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(bgColor, RoundedCornerShape(14.dp))
                                .padding(horizontal = 20.dp),
                            contentAlignment = if (dir == SwipeToDismissBoxValue.StartToEnd)
                                Alignment.CenterStart else Alignment.CenterEnd
                        ) {
                            if (actionIcon != null) Icon(actionIcon, null, modifier = Modifier.size(iconSize))
                        }
                    }
                ) {
                    val otp = remember(item.lastMessage) { OtpExtractor.extractOtp(item.lastMessage) }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpen(item) },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    if (item.isPinned) {
                                        Icon(Icons.Default.PushPin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    if (item.bubbleEnabled) {
                                        Icon(Icons.Default.ChatBubbleOutline, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(item.displayName, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(formatTime(item.timestamp), style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (settings.inboxPrivacyBlurPreview) strings.hiddenMessagePreview else item.lastMessage,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (otp != null && !settings.inboxPrivacyBlurPreview) {
                                Spacer(Modifier.height(8.dp))
                                AssistChip(
                                    onClick = { copyToClipboard(context, otp) },
                                    label = { Text("${strings.copyOtpPrefix}$otp") },
                                    leadingIcon = { Icon(Icons.Default.ContentCopy, null, Modifier.size(16.dp)) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(
    address: String,
    displayName: String,
    isPinned: Boolean,
    isBubbleEnabled: Boolean,
    isMuted: Boolean,
    viewModel: PayamGuardViewModel,
    strings: AppStrings,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val messages by viewModel.activeMessages.collectAsState()
    val iconSize = LocalIconSize.current
    var inputText by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (displayName != address) Text(address, style = MaterialTheme.typography.labelSmall)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(iconSize))
                    }
                },
                actions = {
                    IconButton(onClick = {
                        viewModel.toggleContactBubble(address) { enabled ->
                            Toast.makeText(context, if (enabled) strings.bubbleContactOn else strings.bubbleContactOff, Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(
                            if (isBubbleEnabled) Icons.Default.ChatBubble else Icons.Default.ChatBubbleOutline,
                            null,
                            tint = if (isBubbleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(iconSize)
                        )
                    }
                    IconButton(onClick = {
                        viewModel.togglePin(address)
                        Toast.makeText(context, strings.pinToggled, Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(
                            Icons.Default.PushPin,
                            null,
                            tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(iconSize)
                        )
                    }
                    IconButton(onClick = {
                        viewModel.toggleContactMute(address) { muted ->
                            Toast.makeText(context, if (muted) strings.mutedOn else strings.mutedOff, Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(
                            if (isMuted) Icons.Default.NotificationsOff else Icons.Default.NotificationsNone,
                            null,
                            modifier = Modifier.size(iconSize)
                        )
                    }
                    IconButton(onClick = {
                        viewModel.blockSender(address)
                        Toast.makeText(context, strings.senderBlocked, Toast.LENGTH_SHORT).show()
                        onBack()
                    }) {
                        Icon(Icons.Default.Block, null, modifier = Modifier.size(iconSize))
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isSent = msg.type == Telephony.Sms.MESSAGE_TYPE_SENT
                    val otp = remember(msg.body) { OtpExtractor.extractOtp(msg.body) }
                    val linkPreview = remember(msg.body, settings.safeLinkPreviewEnabled) {
                        if (settings.safeLinkPreviewEnabled) LinkParser.extractFirstLink(msg.body) else null
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = if (isSent) Alignment.CenterStart else Alignment.CenterEnd
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                            ),
                            shape = RoundedCornerShape(settings.bubbleCornerDp.dp),
                            modifier = Modifier.widthIn(max = 310.dp)
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(msg.body)
                                if (linkPreview != null) {
                                    Spacer(Modifier.height(8.dp))
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(Modifier.padding(10.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    if (linkPreview.isShortenedOrSuspicious) Icons.Default.Warning else Icons.Default.Link,
                                                    null,
                                                    tint = if (linkPreview.isShortenedOrSuspicious) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(linkPreview.domain, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            if (linkPreview.isShortenedOrSuspicious) {
                                                Text(strings.suspiciousLinkWarning, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(
                                                    onClick = {
                                                        try {
                                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(linkPreview.fullUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                                        } catch (_: Exception) {}
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                ) { Text(strings.openLink, style = MaterialTheme.typography.labelMedium) }
                                                TextButton(
                                                    onClick = { copyToClipboard(context, linkPreview.fullUrl) },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                ) { Text(strings.copyLink, style = MaterialTheme.typography.labelMedium) }
                                            }
                                        }
                                    }
                                }
                                if (otp != null) {
                                    Spacer(Modifier.height(6.dp))
                                    AssistChip(
                                        onClick = { copyToClipboard(context, otp) },
                                        label = { Text("${strings.copyOtpPrefix}$otp") },
                                        leadingIcon = { Icon(Icons.Default.ContentCopy, null, Modifier.size(16.dp)) }
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(formatTime(msg.date), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text(strings.messageInputHint) },
                    modifier = Modifier.weight(1f),
                    maxLines = 4
                )
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = {
                    val txt = inputText.trim()
                    if (txt.isNotEmpty()) {
                        viewModel.sendSms(address, txt) { ok -> if (ok) inputText = "" }
                    }
                }) {
                    Icon(Icons.AutoMirrored.Filled.Send, strings.send, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(iconSize))
                }
            }
        }
    }
}

@Composable
private fun QuarantineTab(
    items: List<QuarantinedMessageEntity>,
    strings: AppStrings,
    onRestore: (QuarantinedMessageEntity) -> Unit,
    onDelete: (QuarantinedMessageEntity) -> Unit,
    onClearAll: () -> Unit
) {
    if (items.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.VerifiedUser, null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(8.dp))
                Text(strings.quarantineEmpty)
            }
        }
        return
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${items.size}${strings.blockedCountSuffix}", fontWeight = FontWeight.Bold)
            TextButton(onClick = onClearAll) { Text(strings.clearAll) }
        }
        LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items, key = { it.id }) { item ->
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(item.address, fontWeight = FontWeight.Bold)
                            Text("${strings.spamScorePrefix}${item.score}%", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                        }
                        Text(item.reason, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.height(6.dp))
                        Text(item.body)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onRestore(item) }) { Text(strings.trustWhitelist) }
                            TextButton(onClick = { onDelete(item) }) { Text(strings.delete, color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RulesTab(
    rules: List<FilterRuleEntity>,
    strings: AppStrings,
    onAdd: (String, String) -> Unit,
    onDelete: (FilterRuleEntity) -> Unit
) {
    var selectedType by remember { mutableStateOf("BLOCK_KEYWORD") }
    var patternText by remember { mutableStateOf("") }
    val iconSize = LocalIconSize.current

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(selected = selectedType == "BLOCK_KEYWORD", onClick = { selectedType = "BLOCK_KEYWORD" }, label = { Text(strings.blockKeyword) })
            FilterChip(selected = selectedType == "BLOCK_SENDER", onClick = { selectedType = "BLOCK_SENDER" }, label = { Text(strings.blockSender) })
            FilterChip(selected = selectedType == "ALLOW_SENDER", onClick = { selectedType = "ALLOW_SENDER" }, label = { Text(strings.allowSender) })
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = patternText,
                onValueChange = { patternText = it },
                placeholder = {
                    Text(when (selectedType) {
                        "BLOCK_KEYWORD" -> strings.ruleKeywordHint
                        "BLOCK_SENDER" -> strings.ruleSenderHint
                        else -> strings.ruleAllowHint
                    })
                },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = {
                if (patternText.isNotBlank()) {
                    onAdd(selectedType, patternText)
                    patternText = ""
                }
            }) { Text(strings.add) }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(rules, key = { it.id }) { rule ->
                val label = when (rule.type) {
                    "BLOCK_KEYWORD" -> strings.blockKeyword
                    "BLOCK_SENDER" -> strings.blockSender
                    else -> strings.allowSender
                }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(rule.pattern, fontWeight = FontWeight.Bold)
                            Text(label, style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { onDelete(rule) }) {
                            Icon(Icons.Default.Delete, strings.delete, modifier = Modifier.size(iconSize))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTab(
    viewModel: PayamGuardViewModel,
    strings: AppStrings,
    onRequestDefaultSms: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    var customTitleInput by remember(settings.customAppTitle) { mutableStateOf(settings.customAppTitle) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(strings.sectionFilter)
        SettingSwitchRow(strings.smartFilterTitle, strings.smartFilterSub, settings.smartFilterEnabled) { v ->
            viewModel.updateSettings { it.copy(smartFilterEnabled = v) }
        }
        SettingSwitchRow(strings.adPrefixTitle, strings.adPrefixSub, settings.blockAdPrefixes) { v ->
            viewModel.updateSettings { it.copy(blockAdPrefixes = v) }
        }
        SettingSwitchRow(strings.protectContactsTitle, strings.protectContactsSub, settings.protectContacts) { v ->
            viewModel.updateSettings { it.copy(protectContacts = v) }
        }
        SettingSwitchRow(strings.protectOtpTitle, strings.protectOtpSub, settings.protectOtpAndBank) { v ->
            viewModel.updateSettings { it.copy(protectOtpAndBank = v) }
        }

        HorizontalDivider()
        SectionHeader(strings.sectionAppearance)

        ChipSelectorRow(strings.languageTitle, listOf("fa" to "فارسی", "en" to "English"), settings.language) { v ->
            viewModel.updateSettings { it.copy(language = v) }
        }
        ChipSelectorRow(
            strings.themeTitle,
            listOf(
                "DARK" to if (settings.language == "en") "Dark" else "تاریک",
                "AMOLED" to "AMOLED",
                "LIGHT" to if (settings.language == "en") "Light" else "روشن",
                "SYSTEM" to if (settings.language == "en") "System" else "سیستم"
            ),
            settings.themeMode
        ) { v -> viewModel.updateSettings { it.copy(themeMode = v) } }

        ChipSelectorRow(
            strings.accentTitle,
            listOf(
                "EMERALD" to if (settings.language == "en") "Emerald" else "زمردی",
                "OCEAN" to if (settings.language == "en") "Ocean" else "اقیانوسی",
                "VIOLET" to if (settings.language == "en") "Violet" else "بنفش",
                "AMBER" to if (settings.language == "en") "Amber" else "کهربایی",
                "ROSE" to if (settings.language == "en") "Rose" else "یاقوتی"
            ),
            settings.accentColor
        ) { v -> viewModel.updateSettings { it.copy(accentColor = v) } }

        ChipSelectorRow(
            strings.fontFamilyTitle,
            listOf(
                "DEFAULT" to if (settings.language == "en") "Default" else "پیش‌فرض",
                "SANS" to if (settings.language == "en") "Modern Sans" else "مدرن",
                "SERIF" to if (settings.language == "en") "Classic Serif" else "کلاسیک",
                "MONO" to if (settings.language == "en") "Monospace" else "ماشین‌تحریر"
            ),
            settings.fontFamily
        ) { v -> viewModel.updateSettings { it.copy(fontFamily = v) } }

        SliderSettingRow("${strings.fontScaleTitle}: ${(settings.fontScale * 100).roundToInt()}%", settings.fontScale, 0.85f..1.35f) { v ->
            viewModel.updateSettings { it.copy(fontScale = v) }
        }
        SliderSettingRow("${strings.iconSizeTitle}: ${settings.iconSizeDp.roundToInt()}dp", settings.iconSizeDp, 20f..30f) { v ->
            viewModel.updateSettings { it.copy(iconSizeDp = v) }
        }
        SliderSettingRow("${strings.bubbleCornerTitle}: ${settings.bubbleCornerDp.roundToInt()}dp", settings.bubbleCornerDp, 6f..24f) { v ->
            viewModel.updateSettings { it.copy(bubbleCornerDp = v) }
        }

        HorizontalDivider()
        SectionHeader(strings.sectionNotifications)
        SettingSwitchRow(strings.notifEnabledTitle, "", settings.notificationsEnabled) { v ->
            viewModel.updateSettings { it.copy(notificationsEnabled = v) }
        }
        SettingSwitchRow(strings.notifSoundTitle, "", settings.notificationSound) { v ->
            viewModel.updateSettings { it.copy(notificationSound = v) }
        }
        SettingSwitchRow(strings.notifVibrateTitle, "", settings.notificationVibrate) { v ->
            viewModel.updateSettings { it.copy(notificationVibrate = v) }
        }
        SettingSwitchRow(strings.notifHideBodyTitle, "", settings.notificationPrivacyHideBody) { v ->
            viewModel.updateSettings { it.copy(notificationPrivacyHideBody = v) }
        }
        SettingSwitchRow(strings.notifOtpTitle, "", settings.notificationShowOtpAction) { v ->
            viewModel.updateSettings { it.copy(notificationShowOtpAction = v) }
        }
        ChipSelectorRow(
            strings.bubblesModeTitle,
            listOf(
                "SELECTED" to if (settings.language == "en") "Selected Contacts" else "مخاطبین انتخابی",
                "ALL" to if (settings.language == "en") "All" else "همه",
                "NONE" to if (settings.language == "en") "Off" else "خاموش"
            ),
            settings.bubblesMode
        ) { v -> viewModel.updateSettings { it.copy(bubblesMode = v) } }

        OutlinedButton(onClick = { NotificationHelper.openSystemNotificationSettings(context) }, modifier = Modifier.fillMaxWidth()) {
            Text(strings.openSystemNotifBtn)
        }

        HorizontalDivider()
        SectionHeader(strings.sectionGestures)
        val swipeOptions = listOf(
            "PIN" to if (settings.language == "en") "Pin" else "سنجاق",
            "BLOCK" to if (settings.language == "en") "Block" else "مسدودسازی",
            "MARK_READ" to if (settings.language == "en") "Mark Read" else "خوانده‌شده",
            "NONE" to if (settings.language == "en") "Off" else "خاموش"
        )
        ChipSelectorRow(strings.swipeRightTitle, swipeOptions, settings.swipeRightAction) { v ->
            viewModel.updateSettings { it.copy(swipeRightAction = v) }
        }
        ChipSelectorRow(strings.swipeLeftTitle, swipeOptions, settings.swipeLeftAction) { v ->
            viewModel.updateSettings { it.copy(swipeLeftAction = v) }
        }
        SettingSwitchRow(strings.safeLinkPreviewTitle, strings.safeLinkPreviewSub, settings.safeLinkPreviewEnabled) { v ->
            viewModel.updateSettings { it.copy(safeLinkPreviewEnabled = v) }
        }
        SettingSwitchRow(strings.inboxPrivacyTitle, strings.inboxPrivacySub, settings.inboxPrivacyBlurPreview) { v ->
            viewModel.updateSettings { it.copy(inboxPrivacyBlurPreview = v) }
        }

        HorizontalDivider()
        SectionHeader(strings.sectionIdentity)
        OutlinedTextField(
            value = customTitleInput,
            onValueChange = {
                customTitleInput = it
                viewModel.updateSettings { s -> s.copy(customAppTitle = it) }
            },
            label = { Text(strings.customTitleLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(6.dp))
        OutlinedButton(onClick = onRequestDefaultSms, modifier = Modifier.fillMaxWidth()) {
            Text(strings.setDefaultSmsBtn)
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
            Text(strings.offlineSecurityBanner, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun ChipSelectorRow(title: String, options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (value, label) ->
                FilterChip(selected = selected == value, onClick = { onSelect(value) }, label = { Text(label) })
            }
        }
    }
}

@Composable
private fun SliderSettingRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text(title, fontWeight = FontWeight.SemiBold)
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun SettingSwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun NewMessageDialog(strings: AppStrings, onDismiss: () -> Unit, onSend: (String, String) -> Unit) {
    var phone by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.newMessageTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.recipientLabel) }, singleLine = true)
                OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text(strings.bodyLabel) }, minLines = 3)
            }
        },
        confirmButton = {
            Button(onClick = { if (phone.isNotBlank() && body.isNotBlank()) onSend(phone.trim(), body.trim()) }) { Text(strings.send) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("PayamGuard", text))
    Toast.makeText(context, "کپی شد: $text", Toast.LENGTH_SHORT).show()
}

private fun formatTime(timestamp: Long): String {
    val sdf = SimpleDateFormat("HH:mm - MM/dd", Locale.getDefault())
    return sdf.format(Date(timestamp))
}
