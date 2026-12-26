package ir.payamguard.sms.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Telephony
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import android.app.Activity
import android.speech.RecognizerIntent
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.TextRange
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.core.content.ContextCompat
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import ir.payamguard.sms.sms.DeviceContact
import ir.payamguard.sms.sms.DeviceContactsHelper
import ir.payamguard.sms.sms.FloatingSmsOverlayService
import kotlinx.coroutines.delay
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.payamguard.sms.data.AppSettings
import ir.payamguard.sms.data.BackupPreviewInfo
import ir.payamguard.sms.data.BankCardStore
import ir.payamguard.sms.data.OfflineBackupManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import ir.payamguard.sms.data.ContactPreferenceEntity
import ir.payamguard.sms.data.FilterRuleEntity
import ir.payamguard.sms.data.QuarantinedMessageEntity
import ir.payamguard.sms.domain.CalibratedDateFormatter
import ir.payamguard.sms.domain.LinkParser
import ir.payamguard.sms.domain.OtpExtractor
import ir.payamguard.sms.domain.OfflineSmsAgent
import ir.payamguard.sms.domain.SpamFilterEngine
import ir.payamguard.sms.sms.ConversationSummary
import ir.payamguard.sms.sms.DeviceSmsHelper
import ir.payamguard.sms.sms.NotificationHelper
import ir.payamguard.sms.sms.SmsItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class HomeSubView {
    LIST, ARCHIVE, STARRED, QUARANTINE, RULES, STATS, CARDS, BULK_SMS, SCHEDULED, CLEANER, SETTINGS, ABOUT
}

private enum class SettingsCategory {
    HUB, PROFILE, APPEARANCE, COLOR_PALETTES, TAB_BAR, PLATEN_MODE, WALLPAPER_BUBBLES, VOICE_TYPING, NOTIFICATIONS, CALENDAR, ANTISPAM, GESTURES, IDENTITY, SOUNDS, APP_LOCK, BACKUP_RESTORE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayamGuardApp(
    viewModel: PayamGuardViewModel,
    initialAddress: String? = null,
    initialName: String? = null,
    initialDraftBody: String? = null,
    initialOpenToken: Int = 0,
    onConsumeInitialDraft: () -> Unit = {},
    onConsumeInitialAddress: () -> Unit = {},
    onRequestDefaultSms: () -> Unit,
    onRequestPermissions: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val isDefaultSms by viewModel.isDefaultSms.collectAsState()
    val conversations by viewModel.conversations.collectAsState()
    val archivedConversations by viewModel.archivedConversations.collectAsState()
    val quarantined by viewModel.quarantined.collectAsState()
    val rules by viewModel.rules.collectAsState()
    val contactPrefs by viewModel.contactPrefs.collectAsState()
    val smsStats by viewModel.smsStats.collectAsState()
    val autoMood by viewModel.autoMoodResult.collectAsState()
    val appCtx = LocalContext.current
    var savedCardsCount by remember { mutableIntStateOf(BankCardStore.loadCards(appCtx).size) }
    val learnedTokens by viewModel.learnedTokens.collectAsState()
    val starredMessages by viewModel.starredMessages.collectAsState()
    val scheduledSmsList by viewModel.scheduledSms.collectAsState()
    val trashedSmsList by viewModel.trashedSms.collectAsState()
    val pendingScheduledCount = remember(scheduledSmsList) { scheduledSmsList.count { it.status == "PENDING" } }

    val strings = remember(settings.language) { stringsFor(settings.language) }
    val layoutDir = if (settings.language == "en") LayoutDirection.Ltr else LayoutDirection.Rtl
    val appTitle = settings.customAppTitle.ifBlank { strings.defaultAppName }

    var subView by remember { mutableStateOf(HomeSubView.LIST) }
    var inboxQuickFilter by remember { mutableStateOf("ALL") } // "ALL", "UNREAD", "BANK"
    var settingsCat by remember { mutableStateOf(SettingsCategory.HUB) }
    var activeAddress by remember { mutableStateOf(initialAddress) }
    var activeDisplayName by remember { mutableStateOf(initialName ?: initialAddress ?: "") }
    var draftForwardText by remember { mutableStateOf("") }
    var showNewMessageDialog by remember { mutableStateOf(false) }
    var showAiComingSoonDialog by remember { mutableStateOf(false) }

    var searchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showCommandPalette by remember { mutableStateOf(false) }
    var showSlideMenu by remember { mutableStateOf(false) }
    var showAppTour by remember { mutableStateOf(false) }
    var showWelcomeIntro by remember { mutableStateOf(false) }
    var isDockCollapsedByScroll by remember { mutableStateOf(false) }
    LaunchedEffect(subView, inboxQuickFilter, settings.tabBarAutoCollapseOnScroll) {
        isDockCollapsedByScroll = false
    }
    val dockNestedScrollConnection = remember(settings.tabBarAutoCollapseOnScroll) {
        object : NestedScrollConnection {
            private var accumDeltaY = 0f
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!settings.tabBarAutoCollapseOnScroll) return Offset.Zero
                val dy = available.y
                if (dy < -1f) {
                    if (accumDeltaY > 0f) accumDeltaY = 0f
                    accumDeltaY += dy
                    if (accumDeltaY < -52f && !isDockCollapsedByScroll) {
                        isDockCollapsedByScroll = true
                        accumDeltaY = 0f
                    }
                } else if (dy > 1f) {
                    if (accumDeltaY < 0f) accumDeltaY = 0f
                    accumDeltaY += dy
                    if (accumDeltaY > 34f && isDockCollapsedByScroll) {
                        isDockCollapsedByScroll = false
                        accumDeltaY = 0f
                    }
                }
                return Offset.Zero
            }
        }
    }
    val tourAnchors = remember { mutableStateMapOf<String, Rect>() }
    val selectedAddresses = remember { mutableStateListOf<String>() }
    val isSelectionMode = selectedAddresses.isNotEmpty()

    // Trigger first-launch liquid-ripple Welcome Intro once right after user sets default SMS app
    LaunchedEffect(isDefaultSms, settings.hasSeenWelcomeIntro) {
        if (isDefaultSms && !settings.hasSeenWelcomeIntro) {
            showWelcomeIntro = true
        }
    }

    // Sync offline sound engine config whenever settings update
    LaunchedEffect(settings) {
        SoundEffectsManager.updateConfig(settings)
    }

    // App Lock runtime state & background auto-lock lifecycle observer
    var isAppLocked by remember {
        mutableStateOf(settings.appLockEnabled && settings.appLockPasscodeHash.isNotBlank())
    }
    var passcodeFlowMode by remember { mutableStateOf<PasscodeScreenMode?>(null) }
    var passcodeFlowAction by remember { mutableStateOf("") } // "ENABLE", "CHANGE", "DISABLE"
    var lastBackgroundedAt by remember { mutableLongStateOf(0L) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, settings.appLockEnabled, settings.appLockTimeoutSeconds, settings.appLockPasscodeHash) {
        val observer = LifecycleEventObserver { _, event ->
            if (!settings.appLockEnabled || settings.appLockPasscodeHash.isBlank()) return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    lastBackgroundedAt = System.currentTimeMillis()
                }
                Lifecycle.Event.ON_START -> {
                    if (lastBackgroundedAt > 0L && settings.appLockTimeoutSeconds >= 0) {
                        val elapsedSec = (System.currentTimeMillis() - lastBackgroundedAt) / 1000L
                        if (elapsedSec >= settings.appLockTimeoutSeconds) {
                            isAppLocked = true
                        }
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(initialAddress, initialName, initialDraftBody, initialOpenToken) {
        if (!initialAddress.isNullOrBlank()) {
            activeAddress = initialAddress
            activeDisplayName = initialName?.ifBlank { initialAddress } ?: initialAddress
            if (!initialDraftBody.isNullOrBlank()) {
                draftForwardText = initialDraftBody
                onConsumeInitialDraft()
            }
            viewModel.loadConversation(initialAddress)
            onConsumeInitialAddress()
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        PayamGuardTheme(settings = settings) {
            val iconSize = LocalIconSize.current
            val isAppDarkForMarble = MaterialTheme.colorScheme.surface.luminance() < 0.5f

            GlassMarbleHost(
                enabled = settings.glassMarbleEnabled && !(isAppLocked && settings.appLockEnabled && settings.appLockPasscodeHash.isNotBlank()),
                zoom = settings.glassMarbleZoom,
                marbleSizeDp = settings.glassMarbleSizeDp,
                isDarkTheme = isAppDarkForMarble,
                isEnglish = settings.language == "en",
                soundEnabled = settings.soundEffectsEnabled,
                onCycleZoom = { nextZoom ->
                    viewModel.updateSettings { it.copy(glassMarbleZoom = nextZoom) }
                },
                onDismissMarble = {
                    viewModel.updateSettings { it.copy(glassMarbleEnabled = false) }
                },
                modifier = Modifier.fillMaxSize()
            ) {
            Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = activeAddress,
                transitionSpec = {
                    fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                },
                label = "main_nav"
            ) { currentAddr ->
                if (currentAddr != null) {
                    BackHandler(enabled = true) {
                        activeAddress = null
                        viewModel.clearActiveConversation()
                        viewModel.refreshAll()
                    }
                    val norm = SpamFilterEngine.normalizePhone(currentAddr)
                    val cPref = contactPrefs.firstOrNull { it.normalizedAddress == norm }
                    ConversationScreen(
                        address = currentAddr,
                        displayName = activeDisplayName,
                        pref = cPref,
                        initialDraftText = draftForwardText,
                        onConsumeDraft = { draftForwardText = "" },
                        viewModel = viewModel,
                        strings = strings,
                        onBack = {
                            activeAddress = null
                            viewModel.clearActiveConversation()
                            viewModel.refreshAll()
                        },
                        onOpenCardsManager = {
                            activeAddress = null
                            viewModel.clearActiveConversation()
                            subView = HomeSubView.CARDS
                        },
                        onOpenContactForForward = { targetAddr, targetName, text ->
                            draftForwardText = text
                            activeAddress = targetAddr
                            activeDisplayName = targetName
                            viewModel.loadConversation(targetAddr)
                        }
                    )
                } else {
                    BackHandler(enabled = showSlideMenu || isSelectionMode || searchActive || subView != HomeSubView.LIST) {
                        when {
                            showSlideMenu -> showSlideMenu = false
                            isSelectionMode -> selectedAddresses.clear()
                            searchActive -> {
                                searchActive = false
                                searchQuery = ""
                            }
                            subView == HomeSubView.SETTINGS && settingsCat != SettingsCategory.HUB -> {
                                settingsCat = SettingsCategory.HUB
                            }
                            subView != HomeSubView.LIST -> subView = HomeSubView.LIST
                        }
                    }

                    val palTokensMain = LocalAppPaletteTokens.current
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palTokensMain.canvasBg)
                            .then(if (showAppTour) Modifier.blur(12.dp) else Modifier)
                    ) {
                        if (subView != HomeSubView.LIST && subView != HomeSubView.STARRED && subView != HomeSubView.QUARANTINE && subView != HomeSubView.ARCHIVE) {
                            LiquidAmbientMeshBackground(modifier = Modifier.fillMaxSize())
                        }
                        Scaffold(
                            containerColor = Color.Transparent,
                            contentColor = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.onPreviewKeyEvent { keyEvent ->
                            if (keyEvent.type == KeyEventType.KeyDown &&
                                keyEvent.key == Key.K &&
                                (keyEvent.isMetaPressed || keyEvent.isCtrlPressed)
                            ) {
                                showCommandPalette = !showCommandPalette
                                true
                            } else {
                                false
                            }
                        },
                        topBar = {
                            when {
                                isSelectionMode -> {
                                    TopAppBar(
                                        title = { Text("${selectedAddresses.size}", fontWeight = FontWeight.Bold) },
                                        navigationIcon = {
                                            IconButton(onClick = { selectedAddresses.clear() }) {
                                                Icon(Icons.Default.Close, strings.cancel, modifier = Modifier.size(iconSize))
                                            }
                                        },
                                        actions = {
                                            val inArchiveScreen = subView == HomeSubView.ARCHIVE
                                            if (!inArchiveScreen) {
                                                val allSelectedPinned = selectedAddresses.all { addr ->
                                                    conversations.firstOrNull { it.address == addr }?.isPinned == true
                                                }
                                                IconButton(onClick = {
                                                    val list = selectedAddresses.toList()
                                                    viewModel.setPinnedForAddresses(list, !allSelectedPinned)
                                                    selectedAddresses.clear()
                                                    Toast.makeText(
                                                        context,
                                                        if (!allSelectedPinned) {
                                                            if (settings.language == "en") "Pinned to top" else "به بالای اینباکس سنجاق شد"
                                                        } else {
                                                            if (settings.language == "en") "Unpinned" else "از سنجاق خارج شد"
                                                        },
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }) {
                                                    Icon(
                                                        Icons.Default.PushPin,
                                                        contentDescription = if (allSelectedPinned) "Unpin" else "Pin",
                                                        tint = if (allSelectedPinned) Color(0xFFF59E0B) else LocalContentColor.current,
                                                        modifier = Modifier.size(iconSize)
                                                    )
                                                }
                                            }
                                            IconButton(onClick = {
                                                val list = selectedAddresses.toList()
                                                list.forEach { addr -> viewModel.setArchived(addr, !inArchiveScreen) }
                                                selectedAddresses.clear()
                                                Toast.makeText(
                                                    context,
                                                    if (inArchiveScreen) strings.unarchivedMsgToast else strings.archivedMsgToast,
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }) {
                                                Icon(
                                                    if (inArchiveScreen) Icons.Default.Unarchive else Icons.Default.Archive,
                                                    contentDescription = if (inArchiveScreen) strings.unarchiveAction else strings.archiveAction,
                                                    modifier = Modifier.size(iconSize)
                                                )
                                            }
                                            IconButton(onClick = {
                                                selectedAddresses.toList().forEach { viewModel.blockSender(it) }
                                                selectedAddresses.clear()
                                                Toast.makeText(context, strings.senderBlocked, Toast.LENGTH_SHORT).show()
                                            }) {
                                                Icon(Icons.Default.Block, strings.blockSender, modifier = Modifier.size(iconSize))
                                            }
                                            IconButton(onClick = {
                                                val sourceList = if (inArchiveScreen) archivedConversations else conversations
                                                selectedAddresses.toList().forEach { addr ->
                                                    sourceList.firstOrNull { it.address == addr }?.let {
                                                        viewModel.deleteThread(it.threadId)
                                                    }
                                                }
                                                selectedAddresses.clear()
                                            }) {
                                                Icon(Icons.Default.Delete, strings.delete, modifier = Modifier.size(iconSize))
                                            }
                                        }
                                    )
                                }
                                subView != HomeSubView.LIST -> {
                                    val titleText = when (subView) {
                                        HomeSubView.ARCHIVE -> strings.archiveFolderTitle
                                        HomeSubView.STARRED -> if (settings.language == "en") "Starred Messages" else "پیام‌های ستاره‌دار"
                                        HomeSubView.QUARANTINE -> strings.tabQuarantine
                                        HomeSubView.RULES -> strings.tabRules
                                        HomeSubView.STATS -> strings.statsScreenTitle
                                        HomeSubView.CARDS -> if (settings.language == "en") "My Cards" else "کارت‌های بانکی"
                                        HomeSubView.BULK_SMS -> if (settings.language == "en") "Bulk / Group SMS" else "پیام گروهی"
                                        HomeSubView.SCHEDULED -> if (settings.language == "en") "Scheduled SMS" else "پیامک زمان‌بندی‌شده"
                                        HomeSubView.CLEANER -> if (settings.language == "en") "Smart Cleaner" else "پاک‌سازی هوشمند"
                                        HomeSubView.ABOUT -> strings.aboutTitle
                                        HomeSubView.SETTINGS -> when (settingsCat) {
                                            SettingsCategory.HUB -> strings.tabSettings
                                            SettingsCategory.PROFILE -> if (settings.language == "en") "Profile & Avatar" else "پروفایل و آواتار"
                                            SettingsCategory.APPEARANCE -> strings.sectionAppearance
                                            SettingsCategory.COLOR_PALETTES -> if (settings.language == "en") "Color Palettes" else "پالت‌های رنگی"
                                            SettingsCategory.TAB_BAR -> if (settings.language == "en") "Tab Bar Styles" else "سبک نوار تب پایین"
                                            SettingsCategory.PLATEN_MODE -> if (settings.language == "en") "Platen Type Mode" else "حالت تایپ Platen"
                                            SettingsCategory.WALLPAPER_BUBBLES -> strings.sectionChatBubbleBg
                                            SettingsCategory.VOICE_TYPING -> strings.sectionVoiceTyping
                                            SettingsCategory.NOTIFICATIONS -> strings.sectionNotifications
                                            SettingsCategory.CALENDAR -> strings.sectionCalendar
                                            SettingsCategory.ANTISPAM -> strings.sectionFilter
                                            SettingsCategory.GESTURES -> strings.sectionGestures
                                            SettingsCategory.IDENTITY -> strings.sectionIdentity
                                            SettingsCategory.SOUNDS -> if (settings.language == "en") "Sound Effects" else "افکت‌های صوتی"
                                            SettingsCategory.APP_LOCK -> if (settings.language == "en") "App Lock & Passcode" else "قفل برنامه و رمز عبور"
                                            SettingsCategory.BACKUP_RESTORE -> if (settings.language == "en") "Offline Backup & Restore" else "پشتیبان‌گیری و بازیابی آفلاین"
                                        }
                                        HomeSubView.LIST -> appTitle
                                    }
                                    if (subView == HomeSubView.SETTINGS || subView == HomeSubView.STATS || subView == HomeSubView.CARDS || subView == HomeSubView.BULK_SMS || subView == HomeSubView.SCHEDULED || subView == HomeSubView.CLEANER || subView == HomeSubView.RULES || subView == HomeSubView.ABOUT) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(BeuiSettingsTokens.canvasBg())
                                                .statusBarsPadding()
                                                .padding(start = 6.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(onClick = {
                                                if (settingsCat != SettingsCategory.HUB) {
                                                    settingsCat = SettingsCategory.HUB
                                                } else {
                                                    subView = HomeSubView.LIST
                                                }
                                            }) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.ArrowBack,
                                                    contentDescription = null,
                                                    tint = BeuiSettingsTokens.primaryInk(),
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                            Text(
                                                text = titleText,
                                                color = BeuiSettingsTokens.primaryInk(),
                                                fontSize = if (settingsCat == SettingsCategory.HUB) 26.sp else 20.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    } else {
                                        val isEnHdr = settings.language == "en"
                                        val isDarkHdr = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                                        val palHdr = LocalAppPaletteTokens.current
                                        val chipBg = palHdr.chipBg
                                        val chipBorder = palHdr.cardBorder
                                        val headerSurfaceBg = palHdr.headerBg.copy(alpha = 0.97f)
                                        val headerBottomCurve = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
                                        val itemCount = when (subView) {
                                            HomeSubView.STARRED -> starredMessages.size
                                            HomeSubView.QUARANTINE -> quarantined.size
                                            HomeSubView.ARCHIVE -> archivedConversations.size
                                            else -> 0
                                        }

                                        Surface(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = headerBottomCurve,
                                            color = headerSurfaceBg,
                                            shadowElevation = if (isDarkHdr) 8.dp else 4.dp,
                                            border = BorderStroke(
                                                0.6.dp,
                                                if (isDarkHdr) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.06f)
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .statusBarsPadding()
                                                    .padding(horizontal = 16.dp)
                                                    .padding(top = 12.dp, bottom = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(CircleShape)
                                                        .background(chipBg)
                                                        .border(0.9.dp, chipBorder, CircleShape)
                                                        .clickable {
                                                            SoundEffectsManager.play(appCtx, AmessagesSound.TAP_SOFT)
                                                            subView = HomeSubView.LIST
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onBackground,
                                                        modifier = Modifier.size(21.dp)
                                                    )
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = titleText,
                                                        fontSize = 24.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onBackground,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (itemCount > 0) {
                                                        Text(
                                                            text = if (isEnHdr) "$itemCount items" else "$itemCount مورد",
                                                            fontSize = 12.sp,
                                                            color = if (isDarkHdr) Color(0xFF8E8E93) else Color(0xFF6B7280)
                                                        )
                                                    }
                                                }
                                                if (subView == HomeSubView.ARCHIVE && archivedConversations.isNotEmpty()) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(14.dp))
                                                            .background(chipBg)
                                                            .border(0.9.dp, chipBorder, RoundedCornerShape(14.dp))
                                                            .clickable {
                                                                archivedConversations.forEach { viewModel.setArchived(it.address, false) }
                                                                Toast.makeText(context, strings.unarchivedMsgToast, Toast.LENGTH_SHORT).show()
                                                            }
                                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                                    ) {
                                                        Text(
                                                            text = strings.unarchiveAction,
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onBackground
                                                        )
                                                    }
                                                }
                                                if (subView == HomeSubView.QUARANTINE) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(44.dp)
                                                            .clip(CircleShape)
                                                            .background(chipBg)
                                                            .border(0.9.dp, chipBorder, CircleShape)
                                                            .clickable {
                                                                SoundEffectsManager.play(appCtx, AmessagesSound.TAP_SOFT)
                                                                viewModel.scanInboxForSpam { moved ->
                                                                    val toastMsg = if (isEnHdr) {
                                                                        if (moved > 0) "$moved spam messages moved to quarantine" else "Inbox is clean!"
                                                                    } else {
                                                                        if (moved > 0) "$moved پیام اسپم شناسایی و قرنطینه شد" else "صندوق ورودی پاک است!"
                                                                    }
                                                                    Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                                                                }
                                                            },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.AutoFixHigh,
                                                            contentDescription = if (isEnHdr) "Smart Scan" else "اسکن هوشمند",
                                                            tint = Color(0xFF0A84FF),
                                                            modifier = Modifier.size(21.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                else -> {
                                    val isEn = settings.language == "en"
                                    val isDarkHdr = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                                    val ownerProfileTop = remember { DeviceOwnerProfileLoader.load(appCtx) }
                                    val resolvedOwnerNameTop = settings.profileDisplayName.ifBlank { ownerProfileTop.displayName ?: "" }
                                    val ownerInitial = resolvedOwnerNameTop.trim().firstOrNull()?.uppercaseChar()?.toString()
                                    val headerTitle = if (inboxQuickFilter == "UNREAD") {
                                        if (isEn) "Unread" else "خوانده‌نشده"
                                    } else {
                                        if (isEn) "Messages" else "پیام‌ها"
                                    }
                                    val palHomeHdr = LocalAppPaletteTokens.current
                                    val chipBg = palHomeHdr.chipBg
                                    val chipBorder = palHomeHdr.cardBorder
                                    val headerSurfaceBg = palHomeHdr.headerBg.copy(alpha = 0.97f)
                                    val headerBottomCurve = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)

                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = headerBottomCurve,
                                        color = headerSurfaceBg,
                                        shadowElevation = if (isDarkHdr) 8.dp else 4.dp,
                                        border = BorderStroke(
                                            0.6.dp,
                                            if (isDarkHdr) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.06f)
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .statusBarsPadding()
                                                .padding(horizontal = 16.dp)
                                                .padding(top = 12.dp, bottom = 14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                // آیکون پروفایل ۵۰dp با پشتیبانی از آواتار متحرک آفلاین و تشخیص خودکار احساس
                                                Box(
                                                    modifier = Modifier
                                                        .onGloballyPositioned { tourAnchors["profile_avatar"] = it.boundsInRoot() }
                                                        .clip(CircleShape)
                                                        .clickable {
                                                            SoundEffectsManager.play(appCtx, AmessagesSound.TAP_SOFT)
                                                            showSlideMenu = true
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    ProfileAvatarBadge(
                                                        settings = settings,
                                                        fallbackInitial = ownerInitial,
                                                        size = 50.dp,
                                                        enabledForSlot = settings.profileAvatarShowInHome,
                                                        autoMood = autoMood,
                                                        chipBg = chipBg,
                                                        borderColor = chipBorder,
                                                        iconTint = MaterialTheme.colorScheme.onBackground
                                                    )
                                                }
                                                Text(
                                                    text = headerTitle,
                                                    fontSize = 28.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onBackground,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(44.dp)
                                                            .onGloballyPositioned { tourAnchors["search_btn"] = it.boundsInRoot() }
                                                            .clip(CircleShape)
                                                            .background(chipBg)
                                                            .border(0.9.dp, chipBorder, CircleShape)
                                                            .clickable {
                                                                SoundEffectsManager.play(appCtx, AmessagesSound.TAP_SOFT)
                                                                searchActive = true
                                                            },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Search,
                                                            contentDescription = strings.searchPlaceholder,
                                                            tint = MaterialTheme.colorScheme.onBackground,
                                                            modifier = Modifier.size(22.dp)
                                                        )
                                                    }
                                                    Box(
                                                        modifier = Modifier.onGloballyPositioned { tourAnchors["eye_tracker"] = it.boundsInRoot() }
                                                    ) {
                                                        EyeTrackerIcon(
                                                            size = 44.dp,
                                                            onClick = {
                                                                SoundEffectsManager.play(appCtx, AmessagesSound.TAP_SOFT)
                                                                showAiComingSoonDialog = true
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        bottomBar = {},
                        floatingActionButton = {}
                    ) { padding ->
                        val topContentPadding = if (subView == HomeSubView.LIST && !isSelectionMode) {
                            (padding.calculateTopPadding() - 22.dp).coerceAtLeast(0.dp)
                        } else {
                            padding.calculateTopPadding()
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(dockNestedScrollConnection)
                                .padding(
                                    top = topContentPadding,
                                    bottom = padding.calculateBottomPadding()
                                )
                        ) {


                            AnimatedContent(
                                targetState = subView,
                                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                                label = "subview_nav"
                            ) { targetView ->
                                when (targetView) {
                                    HomeSubView.LIST -> ConversationListScreen(
                                        conversations = conversations,
                                        archivedCount = archivedConversations.size,
                                        searchQuery = if (searchActive) searchQuery else "",
                                        selectedAddresses = selectedAddresses,
                                        viewModel = viewModel,
                                        strings = strings,
                                        quickFilter = inboxQuickFilter,
                                        onOpenArchiveFolder = { subView = HomeSubView.ARCHIVE },
                                        onOpenConversation = { conv ->
                                            activeAddress = conv.address
                                            activeDisplayName = conv.displayName
                                            viewModel.loadConversation(conv.address, conv.threadId)
                                        },
                                        onRequestPermissions = onRequestPermissions
                                    )
                                    HomeSubView.ARCHIVE -> ConversationListScreen(
                                        conversations = archivedConversations,
                                        archivedCount = 0,
                                        searchQuery = "",
                                        selectedAddresses = selectedAddresses,
                                        viewModel = viewModel,
                                        strings = strings,
                                        isArchiveFolder = true,
                                        onOpenArchiveFolder = {},
                                        onOpenConversation = { conv ->
                                            activeAddress = conv.address
                                            activeDisplayName = conv.displayName
                                            viewModel.loadConversation(conv.address, conv.threadId)
                                        },
                                        onRequestPermissions = onRequestPermissions
                                    )
                                    HomeSubView.STARRED -> StarredMessagesTabScreen(
                                        starredMessages = starredMessages,
                                        conversations = conversations,
                                        calendarType = settings.calendarType,
                                        jalaliDayOffset = settings.jalaliDayOffset,
                                        language = settings.language,
                                        onOpenConversation = { addr, name ->
                                            activeAddress = addr
                                            activeDisplayName = name
                                            viewModel.loadConversation(addr)
                                        },
                                        onCopyText = { txt -> copyToClipboard(appCtx, txt) },
                                        onUnstar = { key -> viewModel.unstarMessageByKey(key) }
                                    )
                                    HomeSubView.QUARANTINE -> QuarantineScreen(
                                        items = quarantined,
                                        calendarType = settings.calendarType,
                                        jalaliDayOffset = settings.jalaliDayOffset,
                                        language = settings.language,
                                        strings = strings,
                                        onRestore = { viewModel.restoreFromQuarantine(it) },
                                        onDelete = { viewModel.deleteQuarantined(it) },
                                        onClearAll = { viewModel.clearQuarantine() },
                                        onScanInbox = {
                                            viewModel.scanInboxForSpam { moved ->
                                                val isEnScan = settings.language == "en"
                                                val toastMsg = if (isEnScan) {
                                                    if (moved > 0) "$moved spam messages moved to quarantine" else "Inbox is clean!"
                                                } else {
                                                    if (moved > 0) "$moved پیام اسپم شناسایی و قرنطینه شد" else "صندوق ورودی پاک است!"
                                                }
                                                Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                    HomeSubView.RULES -> SmartRulesCenterScreen(
                                        settings = settings,
                                        rules = rules,
                                        learnedTokens = learnedTokens,
                                        strings = strings,
                                        onUpdateSettings = { viewModel.updateSettings(it) },
                                        onAddRule = { type, pattern, action -> viewModel.addRule(type, pattern, action) },
                                        onDeleteRule = { viewModel.deleteRule(it) },
                                        onClearLearned = { viewModel.clearLearnedTokens() }
                                    )
                                    HomeSubView.SETTINGS -> CategorizedSettingsScreen(
                                        category = settingsCat,
                                        onSelectCategory = { settingsCat = it },
                                        onOpenAbout = { subView = HomeSubView.ABOUT },
                                        viewModel = viewModel,
                                        strings = strings,
                                        onRequestDefaultSms = onRequestDefaultSms,
                                        onStartPasscodeSetup = {
                                            passcodeFlowAction = "ENABLE"
                                            passcodeFlowMode = PasscodeScreenMode.SETUP_NEW
                                        },
                                        onStartPasscodeChange = {
                                            passcodeFlowAction = "CHANGE"
                                            passcodeFlowMode = PasscodeScreenMode.VERIFY_CURRENT
                                        },
                                        onStartPasscodeDisable = {
                                            passcodeFlowAction = "DISABLE"
                                            passcodeFlowMode = PasscodeScreenMode.VERIFY_CURRENT
                                        },
                                        onLockNow = {
                                            if (settings.appLockEnabled && settings.appLockPasscodeHash.isNotBlank()) {
                                                isAppLocked = true
                                            }
                                        },
                                        onReplayWelcomeIntro = {
                                            subView = HomeSubView.LIST
                                            showWelcomeIntro = true
                                        }
                                    )
                                    HomeSubView.STATS -> SmsStatsDashboardScreen(
                                        stats = smsStats,
                                        strings = strings,
                                        onRefresh = { viewModel.refreshAll() }
                                    )
                                    HomeSubView.CARDS -> BankCardsManagementScreen(
                                        isEnglish = settings.language == "en",
                                        onCardsChanged = { savedCardsCount = it }
                                    )
                                    HomeSubView.BULK_SMS -> BulkSmsScreen(
                                        viewModel = viewModel,
                                        conversations = conversations,
                                        settings = settings,
                                        isEnglish = settings.language == "en",
                                        onOpenScheduledQueue = { subView = HomeSubView.SCHEDULED }
                                    )
                                    HomeSubView.SCHEDULED -> ScheduledSmsScreen(
                                        viewModel = viewModel,
                                        conversations = conversations,
                                        settings = settings,
                                        isEnglish = settings.language == "en"
                                    )
                                    HomeSubView.CLEANER -> SmartCleanerScreen(
                                        viewModel = viewModel,
                                        settings = settings,
                                        quarantinedCount = quarantined.size,
                                        isEnglish = settings.language == "en"
                                    )
                                    HomeSubView.ABOUT -> AboutTimelineScreen(strings = strings, isEnglish = settings.language == "en")
                                }
                            }
                        }
                    }

                        // Truly floating translucent tab bar overlay — messages scroll visibly behind it!
                        val showMainTabs = !isSelectionMode && !searchActive &&
                            (subView == HomeSubView.LIST || subView == HomeSubView.STARRED || subView == HomeSubView.QUARANTINE || subView == HomeSubView.ARCHIVE)
                        AnimatedVisibility(
                            visible = showMainTabs,
                            enter = fadeIn() + slideInVertically { it / 2 },
                            exit = fadeOut() + slideOutVertically { it / 2 },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                        ) {
                            val isEn = settings.language == "en"
                            val currentTabId = when {
                                subView == HomeSubView.STARRED -> "STARRED"
                                subView == HomeSubView.QUARANTINE -> "SPAM"
                                subView == HomeSubView.ARCHIVE -> "ARCHIVE"
                                inboxQuickFilter == "UNREAD" -> "UNREAD"
                                else -> "ALL"
                            }
                            Box(
                                modifier = Modifier.onGloballyPositioned { tourAnchors["dock_bar"] = it.boundsInRoot() }
                            ) {
                            val isDarkAppNow = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                            val isDualGlassDock = HomeTabBarStyle.fromId(settings.tabBarStyle) == HomeTabBarStyle.GLASS_DUAL_DOCK
                            AdaptiveHomeTabBar(
                                styleId = settings.tabBarStyle,
                                activeKey = currentTabId,
                                barOpacity = settings.tabBarOpacity,
                                items = buildHomeTabBarItems(settings.tabBarIconPack, isEn),
                                isDarkTheme = isDarkAppNow,
                                isEnglish = isEn,
                                isCollapsed = settings.tabBarAutoCollapseOnScroll && isDockCollapsedByScroll,
                                monochromeGlass = settings.tabBarGlassMonochrome,
                                hasUnreadBadge = conversations.any { it.unreadCount > 0 },
                                composeButtonModifier = Modifier.onGloballyPositioned {
                                    if (isDualGlassDock) tourAnchors["fab_compose"] = it.boundsInRoot()
                                },
                                onNewMessage = {
                                    SoundEffectsManager.play(appCtx, AmessagesSound.TAP_SOFT)
                                    showNewMessageDialog = true
                                },
                                onToggleTheme = {
                                    SoundEffectsManager.play(appCtx, AmessagesSound.TAP_SOFT)
                                    val nextTheme = if (isDarkAppNow) "LIGHT" else "DARK"
                                    viewModel.updateSettings { it.copy(themeMode = nextTheme) }
                                },
                                onSelect = { id ->
                                    SoundEffectsManager.play(appCtx, AmessagesSound.TAP_SOFT)
                                    isDockCollapsedByScroll = false
                                    when (id) {
                                        "ALL" -> {
                                            inboxQuickFilter = "ALL"
                                            subView = HomeSubView.LIST
                                        }
                                        "UNREAD" -> {
                                            inboxQuickFilter = "UNREAD"
                                            subView = HomeSubView.LIST
                                        }
                                        "STARRED" -> subView = HomeSubView.STARRED
                                        "SPAM" -> subView = HomeSubView.QUARANTINE
                                        "ARCHIVE" -> subView = HomeSubView.ARCHIVE
                                    }
                                }
                            )
                            }
                        }
                    }

                    // منوی اکشن مایع (LiquidActionMenu) برای حالت تب‌بارهای تک‌ردیفه
                    val isUsingDualGlassDock = HomeTabBarStyle.fromId(settings.tabBarStyle) == HomeTabBarStyle.GLASS_DUAL_DOCK
                    if (!isUsingDualGlassDock && subView == HomeSubView.LIST && !isSelectionMode && !searchActive) {
                        val isEnFab = settings.language == "en"
                        val liquidActions = remember(isEnFab, pendingScheduledCount, trashedSmsList.size) {
                            listOf(
                                LiquidFabMenuItem(
                                    id = "new_sms",
                                    label = if (isEnFab) "New Message" else "پیام جدید",
                                    subtitle = if (isEnFab) "Start a direct SMS chat" else "ارسال پیامک به مخاطب یا شماره",
                                    icon = Icons.Default.Edit,
                                    tint = Color(0xFF38BDF8),
                                    onSelect = { showNewMessageDialog = true }
                                ),
                                LiquidFabMenuItem(
                                    id = "scheduled_sms",
                                    label = if (isEnFab) "Scheduled SMS" else "پیام زمان‌بندی‌شده",
                                    subtitle = if (isEnFab) "Send automatically at exact time" else "ارسال خودکار در تاریخ و ساعت دقیق",
                                    icon = Icons.Default.ScheduleSend,
                                    tint = Color(0xFFA78BFA),
                                    badge = if (pendingScheduledCount > 0) "$pendingScheduledCount" else null,
                                    onSelect = { subView = HomeSubView.SCHEDULED }
                                ),
                                LiquidFabMenuItem(
                                    id = "bulk_sms",
                                    label = if (isEnFab) "Bulk / Group SMS" else "پیام گروهی",
                                    subtitle = if (isEnFab) "Send to multiple contacts cleanly" else "ارسال هم‌زمان به چند مخاطب",
                                    icon = Icons.Default.Groups,
                                    tint = Color(0xFF34D399),
                                    onSelect = { subView = HomeSubView.BULK_SMS }
                                ),
                                LiquidFabMenuItem(
                                    id = "smart_cleaner",
                                    label = if (isEnFab) "Smart Cleaner" else "پاک‌سازی هوشمند",
                                    subtitle = if (isEnFab) "Clear expired OTPs & ads safely" else "حذف امن رمزهای پویا و تبلیغات",
                                    icon = Icons.Default.CleaningServices,
                                    tint = Color(0xFFFBBF24),
                                    badge = if (trashedSmsList.isNotEmpty()) "${trashedSmsList.size}" else null,
                                    onSelect = { subView = HomeSubView.CLEANER }
                                )
                            )
                        }
                        LiquidActionMenuOverlay(
                            items = liquidActions,
                            triggerModifier = Modifier.onGloballyPositioned {
                                tourAnchors["fab_compose"] = it.boundsInRoot()
                            }
                        )
                    }

                    if (showNewMessageDialog) {
                        NewMessageDialog(
                            strings = strings,
                            isEnglish = settings.language == "en",
                            onDismiss = { showNewMessageDialog = false },
                            onOpenChat = { num, name ->
                                showNewMessageDialog = false
                                activeAddress = num
                                activeDisplayName = name.ifBlank { num }
                                viewModel.loadConversation(num)
                            }
                        )
                    }

                    AnimatedVisibility(
                        visible = showAiComingSoonDialog,
                        enter = fadeIn(tween(200)) + slideInVertically(tween(240)) { it / 14 },
                        exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 14 }
                    ) {
                        OfflineAiAssistantDialog(
                            viewModel = viewModel,
                            botAvatarType = settings.botAvatarType,
                            onDismiss = { showAiComingSoonDialog = false },
                            onOpenConversation = { addr, name ->
                                showAiComingSoonDialog = false
                                activeAddress = addr
                                activeDisplayName = name.ifBlank { addr }
                                viewModel.loadConversation(addr)
                            },
                            onNavigateScreen = { target ->
                                when (target) {
                                    OfflineSmsAgent.NavigationTarget.INBOX -> subView = HomeSubView.LIST
                                    OfflineSmsAgent.NavigationTarget.ARCHIVE -> subView = HomeSubView.ARCHIVE
                                    OfflineSmsAgent.NavigationTarget.QUARANTINE -> subView = HomeSubView.QUARANTINE
                                    OfflineSmsAgent.NavigationTarget.RULES -> subView = HomeSubView.RULES
                                    OfflineSmsAgent.NavigationTarget.STATS -> subView = HomeSubView.STATS
                                    OfflineSmsAgent.NavigationTarget.SETTINGS -> {
                                        settingsCat = SettingsCategory.HUB
                                        subView = HomeSubView.SETTINGS
                                    }
                                    OfflineSmsAgent.NavigationTarget.BULK_SMS -> subView = HomeSubView.BULK_SMS
                                    OfflineSmsAgent.NavigationTarget.SCHEDULED -> subView = HomeSubView.SCHEDULED
                                    OfflineSmsAgent.NavigationTarget.CLEANER -> subView = HomeSubView.CLEANER
                                    OfflineSmsAgent.NavigationTarget.CARDS -> subView = HomeSubView.CARDS
                                    OfflineSmsAgent.NavigationTarget.STARRED -> subView = HomeSubView.STARRED
                                    OfflineSmsAgent.NavigationTarget.PROFILE -> {
                                        settingsCat = SettingsCategory.PROFILE
                                        subView = HomeSubView.SETTINGS
                                    }
                                }
                            }
                        )
                    }

                    if (showCommandPalette) {
                        CommandPaletteDialog(
                            conversations = conversations,
                            strings = strings,
                            onOpenConversation = { conv ->
                                activeAddress = conv.address
                                activeDisplayName = conv.displayName
                                viewModel.loadConversation(conv.address, conv.threadId)
                            },
                            onOpenContact = { phone, name ->
                                activeAddress = phone
                                activeDisplayName = name.ifBlank { phone }
                                viewModel.loadConversation(phone)
                            },
                            onDismiss = { showCommandPalette = false }
                        )
                    }

                    AnimatedVisibility(
                        visible = searchActive,
                        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 14 },
                        exit = fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 14 }
                    ) {
                        DedicatedSearchScreen(
                            conversations = conversations,
                            archivedConversations = archivedConversations,
                            starredMessages = starredMessages,
                            settings = settings,
                            initialQuery = searchQuery,
                            isEnglish = settings.language == "en",
                            strings = strings,
                            onClose = {
                                searchActive = false
                                searchQuery = ""
                            },
                            onOpenConversation = { conv ->
                                searchActive = false
                                searchQuery = ""
                                activeAddress = conv.address
                                activeDisplayName = conv.displayName
                                viewModel.loadConversation(conv.address, conv.threadId)
                            },
                            onOpenContact = { phone, name ->
                                searchActive = false
                                searchQuery = ""
                                activeAddress = phone
                                activeDisplayName = name.ifBlank { phone }
                                viewModel.loadConversation(phone)
                            }
                        )
                    }

                    val ownerProfileMenu = remember { DeviceOwnerProfileLoader.load(appCtx) }
                    val drawerProfileTitle = settings.profileDisplayName.ifBlank { ownerProfileMenu.displayName ?: appTitle }
                    val drawerProfileSubtitle = if (settings.profileAvatarEnabled && settings.profileAvatarAutoMood && autoMood != null) {
                        val curMood = autoMood!!
                        if (settings.language == "en") "Auto · ${curMood.reasonEn}" else "خودکار · ${curMood.reasonFa}"
                    } else {
                        ownerProfileMenu.email ?: strings.slidePanelDesc
                    }
                    UserMenuPanel(
                        visible = showSlideMenu,
                        title = drawerProfileTitle,
                        subtitle = drawerProfileSubtitle,
                        badgeLabel = if (settings.language == "en") "Offline" else "آفلاین",
                        items = listOf(
                            UserMenuActionItem(
                                icon = Icons.Default.BarChart,
                                label = strings.statsMenuTitle,
                                badge = formatCompactNumber(smsStats.totalMessages)
                            ) {
                                viewModel.refreshAll()
                                subView = HomeSubView.STATS
                            },
                            UserMenuActionItem(
                                icon = Icons.Default.Rule,
                                label = strings.tabRules,
                                badge = "${rules.size}"
                            ) {
                                subView = HomeSubView.RULES
                            },
                            UserMenuActionItem(
                                icon = Icons.Default.CreditCard,
                                label = if (settings.language == "en") "My Cards" else "کارت‌های بانکی",
                                badge = if (savedCardsCount > 0) "$savedCardsCount" else null
                            ) {
                                savedCardsCount = BankCardStore.loadCards(appCtx).size
                                subView = HomeSubView.CARDS
                            },
                            UserMenuActionItem(
                                icon = Icons.Default.LensBlur,
                                label = if (settings.language == "en") "Glass Marble Lens" else "تیله شیشه‌ای (ذره‌بین)",
                                badge = if (settings.glassMarbleEnabled) {
                                    if (settings.language == "en") "ON" else "روشن"
                                } else null
                            ) {
                                SoundEffectsManager.play(appCtx, AmessagesSound.TAP_SOFT)
                                viewModel.updateSettings { it.copy(glassMarbleEnabled = !it.glassMarbleEnabled) }
                            },
                            UserMenuActionItem(
                                icon = Icons.Default.Groups,
                                label = if (settings.language == "en") "Bulk / Group SMS" else "پیام گروهی"
                            ) {
                                subView = HomeSubView.BULK_SMS
                            },
                            UserMenuActionItem(
                                icon = Icons.Default.ScheduleSend,
                                label = if (settings.language == "en") "Scheduled SMS" else "پیامک زمان‌بندی‌شده",
                                badge = if (pendingScheduledCount > 0) "$pendingScheduledCount" else null
                            ) {
                                subView = HomeSubView.SCHEDULED
                            },
                            UserMenuActionItem(
                                icon = Icons.Default.CleaningServices,
                                label = if (settings.language == "en") "Smart Cleaner" else "پاک‌سازی هوشمند",
                                badge = if (trashedSmsList.isNotEmpty()) "${trashedSmsList.size}" else null
                            ) {
                                subView = HomeSubView.CLEANER
                            },
                            UserMenuActionItem(
                                icon = Icons.Default.AutoStories,
                                label = strings.appGuideMenuTitle
                            ) {
                                subView = HomeSubView.LIST
                                showAppTour = true
                            },
                            UserMenuActionItem(
                                icon = Icons.Default.Info,
                                label = strings.aboutTitle
                            ) {
                                subView = HomeSubView.ABOUT
                            },
                            UserMenuActionItem(
                                icon = Icons.Default.Backup,
                                label = if (settings.language == "en") "Backup & Restore" else "پشتیبان‌گیری آفلاین"
                            ) {
                                settingsCat = SettingsCategory.BACKUP_RESTORE
                                subView = HomeSubView.SETTINGS
                            },
                            UserMenuActionItem(
                                icon = Icons.Default.Settings,
                                label = strings.tabSettings
                            ) {
                                settingsCat = SettingsCategory.HUB
                                subView = HomeSubView.SETTINGS
                            }
                        ),
                        themeMode = settings.themeMode,
                        isEnglish = settings.language == "en",
                        onThemeChange = { newMode ->
                            viewModel.updateSettings { it.copy(themeMode = newMode) }
                        },
                        onDismiss = { showSlideMenu = false },
                        settings = settings,
                        autoMood = autoMood,
                        onOpenProfileSettings = {
                            settingsCat = SettingsCategory.PROFILE
                            subView = HomeSubView.SETTINGS
                        }
                    )

                    if (showAppTour) {
                        BackHandler(enabled = true) { showAppTour = false }
                        InteractiveSpotlightTourOverlay(
                            isEnglish = settings.language == "en",
                            anchors = tourAnchors,
                            onFinish = { showAppTour = false }
                        )
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isDefaultSms,
                        enter = fadeIn(tween(220)),
                        exit = fadeOut(tween(220))
                    ) {
                        DefaultSmsOnboardingScreen(
                            appTitle = appTitle,
                            isEnglish = settings.language == "en",
                            onRequestDefaultSms = onRequestDefaultSms
                        )
                    }

                    if (showWelcomeIntro && isDefaultSms) {
                        AmessagesWelcomeRippleIntro(
                            appName = appTitle,
                            onFinished = {
                                showWelcomeIntro = false
                                if (!settings.hasSeenWelcomeIntro) {
                                    viewModel.updateSettings { it.copy(hasSeenWelcomeIntro = true) }
                                }
                            }
                        )
                    }
                }
            }

            // Full-screen pass.mp4-inspired App Lock & Passcode Setup Overlay
            if (passcodeFlowMode != null) {
                BackHandler(enabled = true) {
                    passcodeFlowMode = null
                    passcodeFlowAction = ""
                }
                AppLockPasscodeScreen(
                    mode = passcodeFlowMode!!,
                    isEnglish = settings.language == "en",
                    storedHash = settings.appLockPasscodeHash,
                    storedSalt = settings.appLockSalt,
                    biometricEnabled = false,
                    recoveryQuestion = settings.appLockRecoveryQuestion,
                    recoveryAnswerHash = settings.appLockRecoveryAnswerHash,
                    onPasscodeCreated = { newCode ->
                        val salt = settings.appLockSalt.ifBlank { PasscodeCrypto.generateSalt() }
                        val hash = PasscodeCrypto.hashSecret(newCode, salt)
                        viewModel.updateSettings {
                            it.copy(
                                appLockEnabled = true,
                                appLockSalt = salt,
                                appLockPasscodeHash = hash
                            )
                        }
                        passcodeFlowMode = null
                        passcodeFlowAction = ""
                        Toast.makeText(
                            appCtx,
                            if (settings.language == "en") "Passcode saved" else "رمز عبور با موفقیت ثبت شد",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onVerifiedCurrent = {
                        when (passcodeFlowAction) {
                            "CHANGE" -> {
                                passcodeFlowMode = PasscodeScreenMode.SETUP_NEW
                            }
                            "DISABLE" -> {
                                viewModel.updateSettings {
                                    it.copy(
                                        appLockEnabled = false,
                                        appLockPasscodeHash = "",
                                        appLockBiometricEnabled = false
                                    )
                                }
                                isAppLocked = false
                                passcodeFlowMode = null
                                passcodeFlowAction = ""
                                Toast.makeText(
                                    appCtx,
                                    if (settings.language == "en") "App Lock disabled" else "قفل برنامه غیرفعال شد",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            else -> {
                                passcodeFlowMode = null
                                passcodeFlowAction = ""
                            }
                        }
                    },
                    onCancel = {
                        passcodeFlowMode = null
                        passcodeFlowAction = ""
                    }
                )
            } else if (isAppLocked && settings.appLockEnabled && settings.appLockPasscodeHash.isNotBlank()) {
                BackHandler(enabled = true) { /* Prevent back bypass while locked */ }
                AppLockPasscodeScreen(
                    mode = PasscodeScreenMode.UNLOCK,
                    isEnglish = settings.language == "en",
                    storedHash = settings.appLockPasscodeHash,
                    storedSalt = settings.appLockSalt,
                    biometricEnabled = settings.appLockBiometricEnabled,
                    recoveryQuestion = settings.appLockRecoveryQuestion,
                    recoveryAnswerHash = settings.appLockRecoveryAnswerHash,
                    onUnlocked = {
                        isAppLocked = false
                        lastBackgroundedAt = 0L
                    },
                    onRecoveryReset = {
                        viewModel.updateSettings {
                            it.copy(
                                appLockEnabled = false,
                                appLockPasscodeHash = "",
                                appLockBiometricEnabled = false
                            )
                        }
                        isAppLocked = false
                        lastBackgroundedAt = 0L
                        Toast.makeText(
                            appCtx,
                            if (settings.language == "en") "Passcode lock has been reset" else "قفل برنامه حذف شد",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            }
            }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ConversationListScreen(
    conversations: List<ConversationSummary>,
    archivedCount: Int,
    searchQuery: String,
    selectedAddresses: MutableList<String>,
    viewModel: PayamGuardViewModel,
    strings: AppStrings,
    isArchiveFolder: Boolean = false,
    quickFilter: String = "ALL",
    onOpenArchiveFolder: () -> Unit,
    onOpenConversation: (ConversationSummary) -> Unit,
    onRequestPermissions: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val isLoadingConversations by viewModel.isLoadingConversations.collectAsState()
    val iconSize = LocalIconSize.current
    val listState = rememberLazyListState()
    var openSwipeRowKey by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    var archiveRevealed by remember { mutableStateOf(false) }
    var isDraggingPinned by remember { mutableStateOf(false) }
    var dragAccum by remember { mutableFloatStateOf(0f) }

    val unreadConvsCount = remember(conversations) { conversations.count { it.unreadCount > 0 } }
    val pinnedOrderIndexMap = remember(settings.pinnedOrderCsv) {
        settings.pinnedOrderCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .withIndex()
            .associate { it.value to it.index }
    }

    val filtered = remember(conversations, searchQuery, quickFilter, isArchiveFolder) {
        val base = if (isArchiveFolder) conversations else when (quickFilter) {
            "UNREAD" -> conversations.filter { it.unreadCount > 0 }
            "BANK" -> conversations.filter { OtpExtractor.isBankOrOtpMessage(it.lastMessage) }
            else -> conversations
        }
        if (searchQuery.isBlank()) base
        else base.filter {
            it.displayName.contains(searchQuery, ignoreCase = true) ||
                it.address.contains(searchQuery, ignoreCase = true) ||
                it.lastMessage.contains(searchQuery, ignoreCase = true)
        }
    }

    val isScrolledAway by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 2 }
    }

    val isDarkSheet = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (filtered.isEmpty() && !(archiveRevealed && settings.archiveOnTopPull && !isArchiveFolder)) {
            if (isLoadingConversations && !isArchiveFolder && searchQuery.isBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    repeat(6) {
                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(74.dp),
                            shape = RoundedCornerShape(22.dp),
                            tint = MaterialTheme.colorScheme.surfaceVariant,
                            tintAlpha = 0.28f,
                            highlightAlpha = 0.34f,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.42f)
                                            .height(12.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.75f)
                                            .height(10.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                                    )
                                }
                            }
                        }
                    }
                }
                return@Surface
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        if (isArchiveFolder) Icons.Default.Archive else Icons.Default.Inbox,
                        null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(if (isArchiveFolder) strings.archiveEmpty else strings.noMessages)
                    if (!isArchiveFolder && !DeviceSmsHelper.hasReadSmsPermission(context)) {
                        Spacer(Modifier.height(12.dp))
                        LiquidGlassButton(onClick = onRequestPermissions, tinted = true) {
                            Text(strings.checkPermissions, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
            return@Surface
        }

        LazyColumn(
            state = listState,
            userScrollEnabled = !isDraggingPinned,
            contentPadding = PaddingValues(top = if (!isArchiveFolder) 26.dp else 6.dp, bottom = if (HomeTabBarStyle.fromId(settings.tabBarStyle) == HomeTabBarStyle.GLASS_DUAL_DOCK) 136.dp else 108.dp),
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(listState.firstVisibleItemIndex, settings.archiveOnTopPull, isDraggingPinned) {
                    if (!settings.archiveOnTopPull || isArchiveFolder || isDraggingPinned) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val deltaY = event.changes.sumOf { (it.position.y - it.previousPosition.y).toDouble() }.toFloat()
                            if (listState.firstVisibleItemIndex == 0 && deltaY > 6f) {
                                dragAccum += deltaY
                                if (dragAccum > 65f) archiveRevealed = true
                            } else if (deltaY < -10f) {
                                dragAccum = 0f
                            }
                        }
                    }
                }
        ) {
            val focusedConv = if (selectedAddresses.isNotEmpty()) {
                val lastSelectedAddr = selectedAddresses.last()
                filtered.firstOrNull { it.address == lastSelectedAddr }
            } else null

            if (focusedConv != null) {
                item(key = "selected_hover_profile_card") {
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.94f),
                        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.94f)
                    ) {
                        SelectedContactHoverCard(
                            conv = focusedConv,
                            lastActivityFormatted = CalibratedDateFormatter.formatFullDateTime(
                                focusedConv.timestamp,
                                settings.calendarType,
                                settings.jalaliDayOffset,
                                settings.language
                            ),
                            strings = strings,
                            onOpenChat = {
                                selectedAddresses.clear()
                                onOpenConversation(focusedConv)
                            },
                            onCall = {
                                try {
                                    context.startActivity(
                                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:${focusedConv.address}"))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                } catch (_: Exception) {}
                            },
                            onArchive = {
                                val nextArch = !focusedConv.isArchived
                                viewModel.setArchived(focusedConv.address, nextArch)
                                selectedAddresses.remove(focusedConv.address)
                                Toast.makeText(
                                    context,
                                    if (nextArch) strings.archivedMsgToast else strings.unarchivedMsgToast,
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            onBlock = {
                                viewModel.blockSender(focusedConv.address)
                                selectedAddresses.remove(focusedConv.address)
                                Toast.makeText(context, strings.senderBlocked, Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }





            val isEnList = settings.language == "en"
            val startOfTodayMs = run {
                val cal = java.util.Calendar.getInstance()
                cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
                cal.set(java.util.Calendar.MINUTE, 0)
                cal.set(java.util.Calendar.SECOND, 0)
                cal.set(java.util.Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            val activeSortMode = if (isArchiveFolder) "RECENT" else settings.inboxSortOrder
            val pinnedGroup = filtered
                .filter { it.isPinned }
                .sortedWith(
                    compareBy<ConversationSummary> { pinnedOrderIndexMap[it.normalizedAddress] ?: Int.MAX_VALUE }
                        .thenByDescending { it.timestamp }
                )
            val unpinned = filtered.filter { !it.isPinned }

            val sections: List<Triple<String, String, List<ConversationSummary>>> = when (activeSortMode) {
                "CONTACTS_FIRST" -> {
                    val savedContacts = unpinned
                        .filter { c ->
                            DeviceContactsHelper.getCachedName(c.normalizedAddress) != null ||
                                (!c.displayName.equals(c.address, ignoreCase = true) && !c.displayName.all { ch -> ch.isDigit() || ch == '+' || ch == ' ' || ch == '-' })
                        }
                        .sortedByDescending { it.timestamp }
                    val savedSet = savedContacts.map { it.normalizedAddress }.toHashSet()
                    val others = unpinned.filter { it.normalizedAddress !in savedSet }.sortedByDescending { it.timestamp }
                    listOf(
                        Triple("pinned", if (isEnList) "Pinned" else "سنجاق‌شده", pinnedGroup),
                        Triple("contacts", if (isEnList) "Phone Contacts" else "مخاطبین گوشی", savedContacts),
                        Triple("others", if (isEnList) "Other Messages" else "سایر پیام‌ها", others)
                    )
                }
                "UNREAD_FIRST" -> {
                    val unreadGrp = unpinned.filter { it.unreadCount > 0 }.sortedByDescending { it.timestamp }
                    val readGrp = unpinned.filter { it.unreadCount == 0 }.sortedByDescending { it.timestamp }
                    listOf(
                        Triple("pinned", if (isEnList) "Pinned" else "سنجاق‌شده", pinnedGroup),
                        Triple("unread_sort", if (isEnList) "Unread" else "خوانده‌نشده", unreadGrp),
                        Triple("read_sort", if (isEnList) "Read" else "خوانده‌شده", readGrp)
                    )
                }
                "BANK_FIRST" -> {
                    val bankGrp = unpinned.filter { OtpExtractor.isBankOrOtpMessage(it.lastMessage) }.sortedByDescending { it.timestamp }
                    val otherGrp = unpinned.filter { !OtpExtractor.isBankOrOtpMessage(it.lastMessage) }.sortedByDescending { it.timestamp }
                    listOf(
                        Triple("pinned", if (isEnList) "Pinned" else "سنجاق‌شده", pinnedGroup),
                        Triple("bank_sort", if (isEnList) "Banks & OTP" else "بانکی و رمز پویا", bankGrp),
                        Triple("nonbank_sort", if (isEnList) "Other Chats" else "سایر گفتگوها", otherGrp)
                    )
                }
                "NAME_ASC" -> {
                    val alphaGrp = unpinned.sortedBy { it.displayName.lowercase() }
                    listOf(
                        Triple("pinned", if (isEnList) "Pinned" else "سنجاق‌شده", pinnedGroup),
                        Triple("alpha_sort", if (isEnList) "A → Z" else "مرتب بر اساس نام", alphaGrp)
                    )
                }
                else -> {
                    val todayGroup = unpinned.filter { it.timestamp >= startOfTodayMs }.sortedByDescending { it.timestamp }
                    val earlierGroup = unpinned.filter { it.timestamp < startOfTodayMs }.sortedByDescending { it.timestamp }
                    listOf(
                        Triple("pinned", if (isEnList) "Pinned" else "سنجاق‌شده", pinnedGroup),
                        Triple("today", if (isEnList) "Today" else "امروز", todayGroup),
                        Triple("earlier", if (isEnList) "Earlier" else "قدیمی‌تر", earlierGroup)
                    )
                }
            }.filter { it.third.isNotEmpty() }

            if (!isArchiveFolder && activeSortMode != "RECENT") {
                item(key = "active_sort_indicator") {
                    val sortLabel = when (activeSortMode) {
                        "CONTACTS_FIRST" -> if (isEnList) "Sorted: Contacts First" else "ترتیب: مخاطبین گوشی اول"
                        "UNREAD_FIRST" -> if (isEnList) "Sorted: Unread First" else "ترتیب: خوانده‌نشده‌ها اول"
                        "BANK_FIRST" -> if (isEnList) "Sorted: Banks & OTP First" else "ترتیب: پیامک‌های بانکی اول"
                        "NAME_ASC" -> if (isEnList) "Sorted: Name (A–Z)" else "ترتیب: بر اساس نام"
                        else -> ""
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(LocalAppPaletteTokens.current.accent.copy(alpha = 0.14f))
                                .border(0.7.dp, LocalAppPaletteTokens.current.accent.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Sort, null, tint = LocalAppPaletteTokens.current.accent, modifier = Modifier.size(14.dp))
                            Text(sortLabel, color = LocalAppPaletteTokens.current.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = if (isEnList) "Reset" else "حالت پیش‌فرض",
                            color = if (isDarkSheet) Color(0xFF9CA3AF) else Color(0xFF6B7280),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { viewModel.updateSettings { it.copy(inboxSortOrder = "RECENT") } }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            sections.forEach { (secKey, secTitle, secItems) ->
                item(key = "section_hdr_$secKey") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .padding(top = 14.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(secTitle, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Text("${secItems.size}", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = if (isDarkSheet) Color(0xFF8E8E93) else Color(0xFF6B7280))
                        if (secKey == "pinned" && secItems.size >= 2 && selectedAddresses.isEmpty() && !isArchiveFolder) {
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = if (isEnList) "Drag to reorder" else "بکشید برای جابه‌جایی",
                                fontSize = 11.sp,
                                color = if (isDarkSheet) Color(0xFF6B7280) else Color(0xFF9CA3AF)
                            )
                        }
                    }
                }

                if (secKey == "pinned" && !isArchiveFolder) {
                    item(key = "pinned_sortable_group") {
                        SortablePinnedList(
                            items = secItems,
                            itemKey = { it.normalizedAddress },
                            itemLabel = { it.displayName },
                            reorderEnabled = selectedAddresses.isEmpty() && searchQuery.isBlank(),
                            isEnglish = isEnList,
                            onReorderCommit = { orderedNorms -> viewModel.updatePinnedOrder(orderedNorms) },
                            onDraggingChange = { dragging ->
                                isDraggingPinned = dragging
                                if (dragging) openSwipeRowKey = null
                            }
                        ) { item, isDraggingItem, dragHandle ->
                            InboxConversationItemRow(
                                item = item,
                                isSelected = selectedAddresses.contains(item.address),
                                isSelectionActive = selectedAddresses.isNotEmpty(),
                                isDarkSheet = isDarkSheet,
                                isEnList = isEnList,
                                settings = settings,
                                strings = strings,
                                openSwipeRowKey = openSwipeRowKey,
                                onOpenSwipeRowChange = { openSwipeRowKey = it },
                                swipeEnabled = selectedAddresses.isEmpty() && !isDraggingPinned && !isDraggingItem,
                                dragHandle = dragHandle,
                                onToggleSelect = {
                                    if (selectedAddresses.contains(item.address)) selectedAddresses.remove(item.address)
                                    else selectedAddresses.add(item.address)
                                },
                                onLongSelect = { if (!selectedAddresses.contains(item.address)) selectedAddresses.add(item.address) },
                                onOpenConversation = { onOpenConversation(item) },
                                onTogglePin = {
                                    viewModel.togglePin(item.address)
                                    Toast.makeText(context, strings.pinToggled, Toast.LENGTH_SHORT).show()
                                },
                                onToggleArchive = {
                                    val nextArch = !item.isArchived
                                    viewModel.setArchived(item.address, nextArch)
                                    Toast.makeText(context, if (nextArch) strings.archivedMsgToast else strings.unarchivedMsgToast, Toast.LENGTH_SHORT).show()
                                },
                                onMarkRead = { viewModel.markThreadRead(item.threadId) },
                                onDelete = { viewModel.deleteThread(item.threadId) },
                                onBlock = {
                                    viewModel.blockSender(item.address)
                                    Toast.makeText(context, strings.senderBlocked, Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                } else {
                    items(secItems, key = { it.normalizedAddress }) { item ->
                        InboxConversationItemRow(
                            item = item,
                            isSelected = selectedAddresses.contains(item.address),
                            isSelectionActive = selectedAddresses.isNotEmpty(),
                            isDarkSheet = isDarkSheet,
                            isEnList = isEnList,
                            settings = settings,
                            strings = strings,
                            openSwipeRowKey = openSwipeRowKey,
                            onOpenSwipeRowChange = { openSwipeRowKey = it },
                            swipeEnabled = selectedAddresses.isEmpty(),
                            dragHandle = null,
                            onToggleSelect = {
                                if (selectedAddresses.contains(item.address)) selectedAddresses.remove(item.address)
                                else selectedAddresses.add(item.address)
                            },
                            onLongSelect = { if (!selectedAddresses.contains(item.address)) selectedAddresses.add(item.address) },
                            onOpenConversation = { onOpenConversation(item) },
                            onTogglePin = {
                                viewModel.togglePin(item.address)
                                Toast.makeText(context, strings.pinToggled, Toast.LENGTH_SHORT).show()
                            },
                            onToggleArchive = {
                                val nextArch = !item.isArchived
                                viewModel.setArchived(item.address, nextArch)
                                Toast.makeText(context, if (nextArch) strings.archivedMsgToast else strings.unarchivedMsgToast, Toast.LENGTH_SHORT).show()
                            },
                            onMarkRead = { viewModel.markThreadRead(item.threadId) },
                            onDelete = { viewModel.deleteThread(item.threadId) },
                            onBlock = {
                                viewModel.blockSender(item.address)
                                Toast.makeText(context, strings.senderBlocked, Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }
        }

    }
    }
}


@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun InboxConversationItemRow(
    item: ConversationSummary,
    isSelected: Boolean,
    isSelectionActive: Boolean,
    isDarkSheet: Boolean,
    isEnList: Boolean,
    settings: AppSettings,
    strings: AppStrings,
    openSwipeRowKey: String?,
    onOpenSwipeRowChange: (String?) -> Unit,
    swipeEnabled: Boolean,
    dragHandle: (@Composable () -> Unit)? = null,
    onToggleSelect: () -> Unit,
    onLongSelect: () -> Unit,
    onOpenConversation: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleArchive: () -> Unit,
    onMarkRead: () -> Unit,
    onDelete: () -> Unit,
    onBlock: () -> Unit
) {
    val hasUnread = item.unreadCount > 0
    val unreadAccent = LocalAppPaletteTokens.current.accent

    val leadingActions = buildList {
        add(
            SwipeRowAction(
                label = if (item.isPinned) (if (isEnList) "Unpin" else "حذف سنجاق") else (if (isEnList) "Pin" else "سنجاق"),
                icon = Icons.Default.PushPin,
                tone = SwipeActionTone.ACCENT,
                keepRow = true,
                onSelect = onTogglePin
            )
        )
        add(
            SwipeRowAction(
                label = if (item.isArchived) (if (isEnList) "Unarchive" else "خروج آرشیو") else (if (isEnList) "Archive" else "آرشیو"),
                icon = if (item.isArchived) Icons.Default.Unarchive else Icons.Default.Archive,
                tone = SwipeActionTone.NEUTRAL,
                keepRow = false,
                onSelect = onToggleArchive
            )
        )
        if (hasUnread) {
            add(
                SwipeRowAction(
                    label = if (isEnList) "Read" else "خوانده",
                    icon = Icons.Default.MarkEmailRead,
                    tone = SwipeActionTone.NEUTRAL,
                    keepRow = true,
                    onSelect = onMarkRead
                )
            )
        }
    }

    val trailingActions = listOf(
        SwipeRowAction(label = if (isEnList) "Delete" else "حذف", icon = Icons.Default.Delete, tone = SwipeActionTone.DANGER, keepRow = false, onSelect = onDelete),
        SwipeRowAction(label = if (isEnList) "Spam" else "اسپم", icon = Icons.Default.Block, tone = SwipeActionTone.SPAM, keepRow = false, onSelect = onBlock)
    )

    MailSwipeActionsRow(
        rowKey = item.normalizedAddress,
        openRowKey = openSwipeRowKey,
        onOpenRowChange = onOpenSwipeRowChange,
        leading = leadingActions,
        trailing = trailingActions,
        enabled = swipeEnabled,
        fullSwipe = true
    ) {
        val otpSnippet = remember(item.lastMessage) {
            if (settings.inboxPrivacyBlurPreview) null else OtpExtractor.extractOtp(item.lastMessage)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isSelected) unreadAccent.copy(alpha = 0.14f) else Color.Transparent)
                .combinedClickable(
                    onClick = { if (isSelectionActive) onToggleSelect() else onOpenConversation() },
                    onLongClick = onLongSelect
                )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (dragHandle != null) {
                    Box(modifier = Modifier.padding(top = 3.dp, end = 2.dp)) { dragHandle() }
                }
                Box(modifier = Modifier.padding(top = 20.dp).size(8.dp).clip(CircleShape).background(if (hasUnread) unreadAccent else Color.Transparent))
                Spacer(Modifier.width(8.dp))
                ContactAvatarCircle(displayName = item.displayName, avatarBitmap = item.avatarBitmap, isSelected = isSelected, size = 50.dp)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.displayName, fontSize = 17.5.sp,
                            fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        if (item.isPinned) {
                            Icon(Icons.Default.PushPin, null, tint = if (isDarkSheet) Color(0xFF8E8E93) else Color(0xFF6B7280), modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            text = CalibratedDateFormatter.formatListTimestamp(item.timestamp, settings.calendarType, settings.jalaliDayOffset, settings.language),
                            fontSize = 12.sp, fontWeight = if (hasUnread) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (hasUnread) unreadAccent else if (isDarkSheet) Color(0xFF8E8E93) else Color(0xFF6B7280), maxLines = 1
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (settings.inboxPrivacyBlurPreview) strings.hiddenMessagePreview else item.lastMessage,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, lineHeight = 19.sp,
                            color = if (hasUnread) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.84f) else if (isDarkSheet) Color(0xFF8E8E93) else Color(0xFF6B7280),
                            fontWeight = FontWeight.Normal, modifier = Modifier.weight(1f)
                        )
                        if (hasUnread) {
                            Spacer(Modifier.width(8.dp))
                            val unreadColor = when (settings.unreadBadgeColor) {
                                "EMERALD" -> Color(0xFF34D399); "OCEAN" -> Color(0xFF0A84FF); "ROSE" -> Color(0xFFFB7185)
                                "AMBER" -> Color(0xFFFBBF24); "WHITE" -> Color.White; else -> unreadAccent
                            }
                            Box(
                                modifier = Modifier.defaultMinSize(minWidth = 22.dp, minHeight = 20.dp).clip(CircleShape).background(unreadColor).padding(horizontal = 6.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (item.unreadCount > 99) "99+" else "${item.unreadCount}",
                                    color = if (unreadColor.luminance() > 0.55f) Color(0xFF111111) else Color.White,
                                    fontSize = (settings.unreadBadgeSizeSp - 2f).coerceIn(10f, 14f).sp, fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    if (!otpSnippet.isNullOrBlank()) {
                        Spacer(Modifier.height(7.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isDarkSheet) Color(0xFF141416) else Color(0xFFF3F4F6))
                                .border(0.8.dp, if (isDarkSheet) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.VpnKey, null, tint = if (isDarkSheet) Color(0xFF8E8E93) else Color(0xFF6B7280), modifier = Modifier.size(13.dp))
                            Text(if (isEnList) "Code: $otpSnippet" else "کد تایید: $otpSnippet", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f), maxLines = 1)
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = if (isDarkSheet) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.06f), modifier = Modifier.padding(start = 68.dp, end = 14.dp))
        }
    }
}

@Composable
fun ContactAvatarCircle(
    displayName: String,
    avatarBitmap: android.graphics.Bitmap?,
    isSelected: Boolean = false,
    size: androidx.compose.ui.unit.Dp = 46.dp
) {
    val palette = listOf(
        Color(0xFFFF9843), // Warm orange (Google Messages)
        Color(0xFFFDD835), // Sunny yellow
        Color(0xFFFF5C93), // Vibrant pink
        Color(0xFFB366FF), // Soft violet
        Color(0xFF4DD0E1), // Sky cyan
        Color(0xFF66BB6A)  // Fresh green
    )
    val bgColor = if (isSelected) MaterialTheme.colorScheme.primary
    else palette[(displayName.hashCode() and 0x7FFFFFFF) % palette.size]
    val darkIconTint = Color(0xFF1F1B17)
    val isPhoneOrShortCode = displayName.trim().all { it.isDigit() || it == '+' || it == ' ' || it == '-' }
    val firstLetter = if (!isPhoneOrShortCode) displayName.trim().firstOrNull { it.isLetter() }?.toString() else null

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        when {
            isSelected -> {
                Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(size * 0.55f))
            }
            avatarBitmap != null -> {
                Image(
                    bitmap = avatarBitmap.asImageBitmap(),
                    contentDescription = displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            firstLetter != null && displayName.length <= 14 && !displayName.contains("_") && !displayName.all { it.isUpperCase() || !it.isLetter() } -> {
                Text(
                    text = firstLetter,
                    color = darkIconTint,
                    fontWeight = FontWeight.Medium,
                    style = MaterialTheme.typography.titleLarge
                )
            }
            else -> {
                Icon(
                    Icons.Default.Person,
                    contentDescription = displayName,
                    tint = darkIconTint,
                    modifier = Modifier.size(size * 0.62f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ConversationScreen(
    address: String,
    displayName: String,
    pref: ContactPreferenceEntity?,
    initialDraftText: String = "",
    onConsumeDraft: () -> Unit = {},
    viewModel: PayamGuardViewModel,
    strings: AppStrings,
    onBack: () -> Unit,
    onOpenCardsManager: () -> Unit = {},
    onOpenContactForForward: (String, String, String) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val messages by viewModel.activeMessages.collectAsState()
    val conversations by viewModel.conversations.collectAsState()
    val starred by viewModel.starredMessages.collectAsState()
    val iconSize = LocalIconSize.current
    val scope = rememberCoroutineScope()

    var inputField by remember(initialDraftText) {
        mutableStateOf(TextFieldValue(initialDraftText, TextRange(initialDraftText.length)))
    }
    var topMenuExpanded by remember { mutableStateOf(false) }
    var showContactSheet by remember { mutableStateOf(false) }
    var showGroupMembersDialog by remember { mutableStateOf(false) }
    var showChatThemeDialog by remember { mutableStateOf(false) }
    var showCardPickerDialog by remember { mutableStateOf(false) }
    var chatSearchQuery by remember { mutableStateOf("") }
    var showChatSearchBar by remember { mutableStateOf(false) }

    var selectedMessageForMenu by remember { mutableStateOf<SmsItem?>(null) }
    var revealedStatusMsgId by remember(address) { mutableStateOf<Long?>(null) }
    var clickedPhoneNumber by remember { mutableStateOf<String?>(null) }
    var detailMessage by remember { mutableStateOf<SmsItem?>(null) }
    var forwardMessageText by remember { mutableStateOf<String?>(null) }
    val multiSelectedMsgIds = remember { mutableStateListOf<Long>() }

    val displayedMessages = remember(messages, chatSearchQuery) {
        if (chatSearchQuery.isBlank()) messages
        else messages.filter { it.body.contains(chatSearchQuery, ignoreCase = true) }
    }

    val listState = rememberLazyListState()
    var scrolledToLatestOnce by remember(address) { mutableStateOf(false) }
    var lastKnownMsgCount by remember(address) { mutableIntStateOf(0) }
    var forceScrollToBottomNonce by remember(address) { mutableIntStateOf(0) }
    var platenCarriageFraction by remember(address) {
        mutableFloatStateOf(if (settings.language == "en") 0.14f else 0.86f)
    }
    var platenContainerTopWindowY by remember { mutableFloatStateOf(0f) }
    var platenLampOriginWindowY by remember { mutableFloatStateOf(-1f) }
    val lastMsgKey = displayedMessages.lastOrNull()?.let { "${it.id}_${it.date}" }

    LaunchedEffect(lastMsgKey, displayedMessages.size, address) {
        if (displayedMessages.isNotEmpty()) {
            val bottomIndex = displayedMessages.size // bottom anchor spacer item
            val latestIsSent = displayedMessages.lastOrNull()?.type == Telephony.Sms.MESSAGE_TYPE_SENT
            val messageAdded = displayedMessages.size > lastKnownMsgCount
            if (!scrolledToLatestOnce) {
                listState.scrollToItem(bottomIndex)
                delay(60)
                listState.scrollToItem(bottomIndex)
                scrolledToLatestOnce = true
            } else if (messageAdded || latestIsSent) {
                listState.animateScrollToItem(bottomIndex)
                delay(120)
                if (listState.canScrollForward) {
                    listState.scrollToItem(bottomIndex)
                }
            } else {
                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                if (lastVisible >= (displayedMessages.lastIndex - 3).coerceAtLeast(0)) {
                    listState.animateScrollToItem(bottomIndex)
                }
            }
            lastKnownMsgCount = displayedMessages.size
        }
    }

    LaunchedEffect(forceScrollToBottomNonce) {
        if (forceScrollToBottomNonce > 0) {
            if (displayedMessages.isNotEmpty()) {
                listState.animateScrollToItem(displayedMessages.size)
            }
            delay(180)
            if (displayedMessages.isNotEmpty()) {
                listState.scrollToItem(displayedMessages.size)
            }
            delay(300)
            if (displayedMessages.isNotEmpty() && listState.canScrollForward) {
                listState.animateScrollToItem(displayedMessages.size)
            }
        }
    }

    val showJumpToLatest by remember(displayedMessages.size) {
        derivedStateOf {
            displayedMessages.isNotEmpty() && listState.canScrollForward
        }
    }

    val isDarkTheme = when (settings.themeMode) {
        "LIGHT" -> false
        "DARK", "AMOLED" -> true
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }

    val effectiveSentColor = resolveSentBubbleColor(
        if (pref?.chatBubbleColor != null && pref.chatBubbleColor != "DEFAULT") pref.chatBubbleColor
        else settings.sentBubbleColor,
        MaterialTheme.colorScheme.primary
    )
    val effectiveReceivedColor = resolveReceivedBubbleColor(settings.receivedBubbleColor, isDarkTheme)

    val customBgBitmap = remember(settings.chatBgMode, settings.customChatBgUri) {
        if (settings.chatBgMode == "CUSTOM_IMAGE" && settings.customChatBgUri.isNotBlank()) {
            try {
                context.contentResolver.openInputStream(Uri.parse(settings.customChatBgUri))?.use {
                    BitmapFactory.decodeStream(it)
                }
            } catch (_: Exception) { null }
        } else null
    }

    val palChatTokens = LocalAppPaletteTokens.current
    val isPlatenMode = settings.platenTypeMode
    val chatHeaderBg = when {
        isPlatenMode && settings.platenLampOn && isDarkTheme -> Color(0xFF1A1B1E)
        isPlatenMode && settings.platenLampOn -> Color(0xFF26272A)
        isPlatenMode && isDarkTheme -> Color(0xFF35373B)
        isPlatenMode -> Color(0xFFE3DFD6)
        palChatTokens.isCustomPalette -> palChatTokens.canvasBg
        isDarkTheme -> Color(0xFF110D0A)
        else -> Color.White
    }
    val chatBodyBg = chatHeaderBg
    val chatCanvasBg = chatHeaderBg
    val reactionPrefs = remember { context.getSharedPreferences("payamguard_reactions", Context.MODE_PRIVATE) }
    var heartedKeys by remember {
        mutableStateOf(reactionPrefs.getStringSet("hearted_keys", emptySet())?.toSet() ?: emptySet())
    }
    fun toggleHeartReaction(key: String) {
        val updated = if (heartedKeys.contains(key)) heartedKeys - key else heartedKeys + key
        heartedKeys = updated
        reactionPrefs.edit().putStringSet("hearted_keys", updated).apply()
    }

    var showVoiceOverlay by remember { mutableStateOf(false) }
    var isVoiceActive by remember { mutableStateOf(false) }
    var voiceRms by remember { mutableFloatStateOf(0f) }
    var voiceInterim by remember { mutableStateOf("") }
    var voiceAutoCorrect by remember { mutableStateOf(true) }

    fun insertAtCursor(addition: String, autoSpace: Boolean = false) {
        val cur = inputField
        val text = cur.text
        val start = cur.selection.start.coerceIn(0, text.length)
        val end = cur.selection.end.coerceIn(0, text.length)
        val lo = minOf(start, end)
        val hi = maxOf(start, end)
        val needSpace = autoSpace && lo > 0 && !text[lo - 1].isWhitespace()
        val ins = if (needSpace) " $addition" else addition
        val newText = text.substring(0, lo) + ins + text.substring(hi)
        val newCursor = lo + ins.length
        inputField = TextFieldValue(newText, TextRange(newCursor))
    }

    val voiceDialogLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spokenRaw = res.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spokenRaw.isNullOrBlank()) {
                val cleaned = if (voiceAutoCorrect) {
                    VoiceTextCorrector.correct(spokenRaw, settings.voiceTypingLanguage)
                } else {
                    spokenRaw
                }
                if (cleaned.isNotBlank()) {
                    insertAtCursor(cleaned, autoSpace = settings.voiceTypingAutoSpace)
                }
            }
        }
        isVoiceActive = false
        voiceInterim = ""
        voiceRms = 0f
    }

    fun launchSystemVoiceDialog(langTag: String) {
        try {
            val fallbackIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag)
                putExtra(RecognizerIntent.EXTRA_PROMPT, strings.messageInputHint)
            }
            voiceDialogLauncher.launch(fallbackIntent)
        } catch (_: Exception) {
            Toast.makeText(context, "سرویس گفتار به متن روی این گوشی نصب نیست", Toast.LENGTH_SHORT).show()
        }
    }

    val voiceHelper = remember(context, settings.voiceTypingAutoSpace) {
        VoiceTypingHelper(
            context = context,
            onPartial = { p -> voiceInterim = p },
            onFinal = { finalTxt ->
                if (finalTxt.isNotBlank()) {
                    insertAtCursor(finalTxt, autoSpace = settings.voiceTypingAutoSpace)
                }
                voiceInterim = ""
            },
            onRms = { r -> voiceRms = r },
            onError = { err ->
                Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
            },
            onFallbackToDialog = { langTag ->
                launchSystemVoiceDialog(langTag)
            },
            onStateChanged = { listening ->
                isVoiceActive = listening
                if (!listening) {
                    voiceInterim = ""
                    voiceRms = 0f
                }
            }
        )
    }

    LaunchedEffect(voiceAutoCorrect) {
        voiceHelper.autoCorrectEnabled = voiceAutoCorrect
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showVoiceOverlay = true
            voiceHelper.startListening(settings.voiceTypingLanguage)
        } else {
            Toast.makeText(context, "برای تایپ صوتی مجوز میکروفون لازم است", Toast.LENGTH_SHORT).show()
        }
    }

    fun startOrOpenVoiceMode() {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            showVoiceOverlay = true
            voiceHelper.startListening(settings.voiceTypingLanguage)
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun toggleVoicePauseResume() {
        if (isVoiceActive) {
            voiceHelper.stopListening()
        } else {
            voiceHelper.startListening(settings.voiceTypingLanguage)
        }
    }

    fun closeVoiceMode() {
        voiceHelper.stopListening()
        showVoiceOverlay = false
    }

    DisposableEffect(Unit) {
        onDispose { voiceHelper.release() }
    }

    BackHandler(enabled = selectedMessageForMenu != null) {
        selectedMessageForMenu = null
    }
    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .blur(radius = if (selectedMessageForMenu != null || showVoiceOverlay) 16.dp else 0.dp),
        containerColor = chatHeaderBg,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            if (showChatSearchBar) {
                TopAppBar(
                    title = {
                        OutlinedTextField(
                            value = chatSearchQuery,
                            onValueChange = { chatSearchQuery = it },
                            placeholder = { Text(strings.searchPlaceholder) },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            showChatSearchBar = false
                            chatSearchQuery = ""
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(iconSize))
                        }
                    }
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(chatCanvasBg)
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                null,
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { showContactSheet = true }
                        ) {
                            ContactAvatarCircle(displayName = displayName, avatarBitmap = null, size = 38.dp)
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = displayName,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (pref?.groupMembers?.isNotBlank() == true) "+ ${pref.groupMembers}" else address,
                                    fontSize = 12.sp,
                                    color = if (isDarkTheme) Color(0xFF8E8E93) else Color(0xFF6B7280),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = {
                            try {
                                context.startActivity(
                                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:$address"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            } catch (_: Exception) {}
                        }) {
                            Icon(
                                Icons.Default.Call,
                                strings.callAction,
                                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Box {
                            IconButton(onClick = { topMenuExpanded = true }) {
                                Icon(
                                    Icons.Default.MoreVert,
                                    null,
                                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                                    DropdownMenu(expanded = topMenuExpanded, onDismissRequest = { topMenuExpanded = false }) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (pref?.isPinned == true) {
                                            if (settings.language == "en") "Unpin Conversation" else "حذف سنجاق از بالا"
                                        } else {
                                            if (settings.language == "en") "Pin to Top of Inbox" else "سنجاق به بالای اینباکس"
                                        }
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.PushPin,
                                        null,
                                        tint = if (pref?.isPinned == true) Color(0xFFF59E0B) else LocalContentColor.current
                                    )
                                },
                                onClick = {
                                    topMenuExpanded = false
                                    viewModel.togglePin(address)
                                    Toast.makeText(context, strings.pinToggled, Toast.LENGTH_SHORT).show()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.addPeopleAction) },
                                leadingIcon = { Icon(Icons.Default.GroupAdd, null) },
                                onClick = { topMenuExpanded = false; showGroupMembersDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.contactInfoAction) },
                                leadingIcon = { Icon(Icons.Default.Info, null) },
                                onClick = { topMenuExpanded = false; showContactSheet = true }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.searchInChatAction) },
                                leadingIcon = { Icon(Icons.Default.Search, null) },
                                onClick = { topMenuExpanded = false; showChatSearchBar = true }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (settings.language == "en") {
                                            if (settings.platenTypeMode) "Platen Type Mode: ON" else "Platen Type Mode: OFF"
                                        } else {
                                            if (settings.platenTypeMode) "حالت تایپ Platen: فعال" else "حالت تایپ Platen: خاموش"
                                        }
                                    )
                                },
                                leadingIcon = { Icon(Icons.Default.Keyboard, null) },
                                onClick = {
                                    topMenuExpanded = false
                                    val next = !settings.platenTypeMode
                                    viewModel.updateSettings { it.copy(platenTypeMode = next) }
                                    SoundEffectsManager.play(
                                        context,
                                        if (next) AmessagesSound.PLATEN_BELL_DING else AmessagesSound.TOGGLE_OFF
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.chatThemeAction) },
                                leadingIcon = { Icon(Icons.Default.Palette, null) },
                                onClick = { topMenuExpanded = false; showChatThemeDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text(if (pref?.isArchived == true) strings.unarchiveAction else strings.archiveAction) },
                                leadingIcon = { Icon(Icons.Default.Archive, null) },
                                onClick = {
                                    topMenuExpanded = false
                                    viewModel.setArchived(address, pref?.isArchived != true)
                                    onBack()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.blockAndSpamAction) },
                                leadingIcon = { Icon(Icons.Default.Block, null) },
                                onClick = {
                                    topMenuExpanded = false
                                    viewModel.blockSender(address)
                                    onBack()
                                }
                            )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        var showZoomBadge by remember { mutableStateOf(false) }
        val latestChatFontScale by rememberUpdatedState(settings.chatFontScale)
        LaunchedEffect(showZoomBadge, settings.chatFontScale) {
            if (showZoomBadge) {
                delay(1200)
                showZoomBadge = false
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .onGloballyPositioned { coords ->
                    platenContainerTopWindowY = coords.positionInWindow().y
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        var zoomAccum = 1f
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount == 0) break
                            if (pressedCount >= 2) {
                                val zoom = event.calculateZoom()
                                if (zoom != 1f) {
                                    zoomAccum *= zoom
                                    if (kotlin.math.abs(zoomAccum - 1f) > 0.03f) {
                                        val nextScale = (latestChatFontScale * zoomAccum).coerceIn(0.75f, 1.90f)
                                        viewModel.updateSettings { it.copy(chatFontScale = nextScale) }
                                        showZoomBadge = true
                                        zoomAccum = 1f
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                    }
                }
        ) {
            if (isPlatenMode) {
                PlatenPaperBackdrop(
                    isDarkTheme = isDarkTheme,
                    lampOn = settings.platenLampOn,
                    carriageFraction = platenCarriageFraction,
                    lampOriginYPx = if (platenLampOriginWindowY > 0f) {
                        platenLampOriginWindowY - platenContainerTopWindowY
                    } else -1f,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (customBgBitmap != null) {
                Image(
                    bitmap = customBgBitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (settings.chatBgMode != "NONE") {
                ChatPatternBackground(
                    patternKey = settings.chatBgMode,
                    isDark = isDarkTheme,
                    accentColor = MaterialTheme.colorScheme.primary
                )
            }

            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(
                            if (isPlatenMode || customBgBitmap != null || settings.chatBgMode != "NONE") Color.Transparent
                            else chatBodyBg
                        )
                ) {
                if (displayedMessages.isEmpty() && chatSearchQuery.isBlank()) {
                    BeuiEmptyChatState(
                        displayName = displayName,
                        isEnglish = settings.language == "en",
                        onStartMessage = {
                            val greet = if (settings.language == "en") "Hi!" else "سلام!"
                            inputField = TextFieldValue(greet, TextRange(greet.length))
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val isChatEnglish = settings.language == "en"
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = if (displayedMessages.size >= 4) 22.dp else 12.dp,
                            top = 14.dp,
                            bottom = 14.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                    itemsIndexed(displayedMessages, key = { _, it -> it.id }) { index, msg ->
                        val prevMsg = displayedMessages.getOrNull(index - 1)
                        val nextMsg = displayedMessages.getOrNull(index + 1)
                        val prevBucket = prevMsg?.let {
                            CalibratedDateFormatter.dayBucketKey(it.date, settings.calendarType, settings.jalaliDayOffset)
                        }
                        val bucket = CalibratedDateFormatter.dayBucketKey(
                            msg.date, settings.calendarType, settings.jalaliDayOffset
                        )
                        val bigTimeGapPrev = prevMsg == null || kotlin.math.abs(msg.date - prevMsg.date) > 20 * 60 * 1000L
                        val showDateHeader = bucket != prevBucket || bigTimeGapPrev

                        val samePrev = !showDateHeader && prevMsg != null &&
                            prevMsg.type == msg.type &&
                            kotlin.math.abs(msg.date - prevMsg.date) <= 5 * 60 * 1000L
                        val sameNext = nextMsg != null &&
                            nextMsg.type == msg.type &&
                            kotlin.math.abs(nextMsg.date - msg.date) <= 5 * 60 * 1000L &&
                            CalibratedDateFormatter.dayBucketKey(nextMsg.date, settings.calendarType, settings.jalaliDayOffset) == bucket

                        if (showDateHeader) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = if (index == 0) 2.dp else 12.dp, bottom = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = CalibratedDateFormatter.formatFullDateTime(
                                        msg.date, settings.calendarType, settings.jalaliDayOffset, settings.language
                                    ),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isDarkTheme) Color(0xFFA69B92) else Color(0xFF6B7280)
                                )
                            }
                        } else if (!samePrev) {
                            Spacer(Modifier.height(6.dp))
                        }

                        val isSent = msg.type == Telephony.Sms.MESSAGE_TYPE_SENT
                        val otp = remember(msg.body) { OtpExtractor.extractOtp(msg.body) }
                        val bankCopyItems = remember(msg.body, settings.language) {
                            BankCardStore.extractCopyableBankItems(msg.body, settings.language == "en")
                        }
                        val linkPreview = remember(msg.body, settings.safeLinkPreviewEnabled) {
                            if (settings.safeLinkPreviewEnabled) LinkParser.extractFirstLink(msg.body) else null
                        }
                        val msgKey = "${SpamFilterEngine.normalizePhone(address)}_${msg.id}_${msg.date}"
                        val isStarred = starred.any { it.messageKey == msgKey }
                        val isMsgSelected = multiSelectedMsgIds.contains(msg.id)
                        val isRtlLayout = LocalLayoutDirection.current == LayoutDirection.Rtl
                        val isHearted = heartedKeys.contains(msgKey)
                        val r = settings.bubbleCornerDp.dp
                        val bubbleShape = computeGroupedBubbleShape(
                            isSent = isSent,
                            isRtlLayout = isRtlLayout,
                            samePrev = samePrev,
                            sameNext = sameNext,
                            baseRadius = r
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = if (isHearted) 10.dp else 0.dp)
                                .background(
                                    if (isMsgSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    else Color.Transparent
                                ),
                            contentAlignment = if (isSent) AbsoluteAlignment.CenterRight else AbsoluteAlignment.CenterLeft
                        ) {
                            val modernSentBg = when {
                                isPlatenMode && (settings.platenLampOn || isDarkTheme) -> Color(0xFF2D2E33).copy(alpha = 0.90f)
                                isPlatenMode -> Color(0xFFD9D4C9)
                                pref?.chatBubbleColor != null && pref.chatBubbleColor != "DEFAULT" -> effectiveSentColor
                                palChatTokens.isCustomPalette -> palChatTokens.sentBubbleBg
                                settings.sentBubbleColor == "PEACH" -> Color(0xFFFFBE92)
                                else -> effectiveSentColor
                            }
                            val modernRecvBg = when {
                                isPlatenMode && (settings.platenLampOn || isDarkTheme) -> Color(0xFF232428).copy(alpha = 0.84f)
                                isPlatenMode -> Color(0xFFE3DFD6)
                                palChatTokens.isCustomPalette -> palChatTokens.recvBubbleBg
                                isDarkTheme -> Color(0xFF251E19)
                                else -> Color(0xFFF1F5F9)
                            }
                            val finalBubbleBg = if (isSent) modernSentBg else modernRecvBg
                            val finalBubbleTextColor = if (isSent) {
                                if (finalBubbleBg.luminance() > 0.50f) Color(0xFF1A120B) else Color.White
                            } else {
                                if (isDarkTheme) Color(0xFFF3ECE6) else Color(0xFF111111)
                            }
                            Column(
                                horizontalAlignment = if (isSent) AbsoluteAlignment.Right else AbsoluteAlignment.Left,
                                modifier = Modifier.widthIn(max = 310.dp)
                            ) {
                            Box(modifier = Modifier.widthIn(max = 310.dp)) {
                            Surface(
                                color = finalBubbleBg,
                                contentColor = finalBubbleTextColor,
                                shape = bubbleShape,
                                border = if (!isSent && isDarkTheme) BorderStroke(0.5.dp, Color.White.copy(alpha = 0.06f)) else null,
                                modifier = Modifier
                                    .combinedClickable(
                                        onClick = {
                                            if (multiSelectedMsgIds.isNotEmpty()) {
                                                if (isMsgSelected) multiSelectedMsgIds.remove(msg.id)
                                                else multiSelectedMsgIds.add(msg.id)
                                            } else if (isSent) {
                                                revealedStatusMsgId = if (revealedStatusMsgId == msg.id) null else msg.id
                                            }
                                        },
                                        onDoubleClick = { toggleHeartReaction(msgKey) },
                                        onLongClick = { selectedMessageForMenu = msg }
                                    )
                            ) {
                                Column(Modifier.padding(horizontal = 15.dp, vertical = 10.dp)) {
                                    InteractiveSmsBodyText(
                                        body = msg.body,
                                        textColor = finalBubbleTextColor,
                                        fontSize = (16.8f * settings.chatFontScale).sp,
                                        lineHeight = (23.5f * settings.chatFontScale).sp,
                                        isEnglish = settings.language == "en",
                                        onCopyBankValue = { label, value ->
                                            copyToClipboard(context, value)
                                            SoundEffectsManager.play(context, AmessagesSound.STAR_POP)
                                            Toast.makeText(
                                                context,
                                                if (settings.language == "en") "Copied $label: $value" else "$label کپی شد: $value",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        onPhoneClick = { phone ->
                                            SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                            clickedPhoneNumber = phone
                                        }
                                    )

                                    if (linkPreview != null) {
                                        Spacer(Modifier.height(8.dp))
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(Modifier.padding(10.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        if (linkPreview.isShortenedOrSuspicious) Icons.Default.Warning else Icons.Default.Link,
                                                        null,
                                                        tint = if (linkPreview.isShortenedOrSuspicious)
                                                            MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        linkPreview.domain,
                                                        fontWeight = FontWeight.Bold,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (linkPreview.isShortenedOrSuspicious) {
                                                    Text(
                                                        strings.suspiciousLinkWarning,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                                Spacer(Modifier.height(6.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            try {
                                                                context.startActivity(
                                                                    Intent(Intent.ACTION_VIEW, Uri.parse(linkPreview.fullUrl))
                                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                                )
                                                            } catch (_: Exception) {}
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                                    ) { Text(strings.openLink, style = MaterialTheme.typography.labelSmall) }
                                                    TextButton(
                                                        onClick = { copyToClipboard(context, linkPreview.fullUrl) },
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                                    ) { Text(strings.copyLink, style = MaterialTheme.typography.labelSmall) }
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

                                    if (bankCopyItems.isNotEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            bankCopyItems.forEach { item ->
                                                Row(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(
                                                            if (isSent) Color.Black.copy(alpha = 0.22f)
                                                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                                        )
                                                        .clickable {
                                                            copyToClipboard(context, item.rawValue)
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.ContentCopy,
                                                        contentDescription = null,
                                                        tint = if (isSent) Color.White else MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = item.label,
                                                        color = if (isSent) Color.White else MaterialTheme.colorScheme.onSurface,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (isStarred) {
                                        Spacer(Modifier.height(4.dp))
                                        Icon(Icons.Default.Star, null, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = isHearted,
                                    enter = scaleIn(tween(160)) + fadeIn(tween(140)),
                                    exit = scaleOut(tween(140)) + fadeOut(tween(120)),
                                    modifier = Modifier
                                        .align(if (isSent) AbsoluteAlignment.BottomLeft else AbsoluteAlignment.BottomRight)
                                        .offset(x = if (isSent) (if (isRtlLayout) 6.dp else (-6).dp) else (if (isRtlLayout) (-6).dp else 6.dp), y = 10.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isDarkTheme) Color(0xFF141416) else Color.White,
                                        border = BorderStroke(
                                            1.5.dp,
                                            if (isDarkTheme) Color.Black else Color(0xFFE5E7EB)
                                        ),
                                        shadowElevation = 3.dp,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clickable { toggleHeartReaction(msgKey) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Favorite,
                                                contentDescription = "Heart Reaction",
                                                tint = Color(0xFFFF4D6D),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            if (isSent) {
                                val shortTime = remember(msg.date) {
                                    SimpleDateFormat("HH:mm", Locale.US).format(Date(msg.date))
                                }
                                OutgoingSeenStatusReveal(
                                    visible = revealedStatusMsgId == msg.id,
                                    status = msg.status,
                                    type = msg.type,
                                    timeText = shortTime,
                                    isDarkTheme = isDarkTheme,
                                    isEnglish = settings.language == "en"
                                )
                            }
                            }
                        }
                    }
                    item(key = "__chat_bottom_anchor__") {
                        Spacer(Modifier.height(8.dp))
                    }
                }
                    ChatMessageScrollerRail(
                        messages = displayedMessages,
                        listState = listState,
                        contactName = displayName,
                        settings = settings,
                        isDarkTheme = isDarkTheme,
                        isEnglish = isChatEnglish,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                }

                val keyboardController = LocalSoftwareKeyboardController.current
                var showEmojiPicker by remember { mutableStateOf(false) }
                var showPlatenMechKb by remember(address, isPlatenMode, settings.platenMechanicalKeyboard) {
                    mutableStateOf(isPlatenMode && settings.platenMechanicalKeyboard)
                }
                if (isPlatenMode && settings.platenMechanicalKeyboard && showPlatenMechKb) {
                    BackHandler(enabled = true) { showPlatenMechKb = false }
                }

                fun replaceWordAtCursor(replacement: String) {
                    val cur = inputField
                    val text = cur.text
                    val endPos = cur.selection.end.coerceIn(0, text.length)
                    val wordStart = text.lastIndexOfAny(charArrayOf(' ', '\n'), (endPos - 1).coerceAtLeast(0))
                        .let { if (it < 0) 0 else it + 1 }
                    val newText = text.substring(0, wordStart) + replacement + text.substring(endPos)
                    inputField = TextFieldValue(newText, TextRange(wordStart + replacement.length))
                }

                fun deleteBeforeCursor() {
                    val cur = inputField
                    val text = cur.text
                    if (text.isEmpty()) return
                    val start = cur.selection.start.coerceIn(0, text.length)
                    val end = cur.selection.end.coerceIn(0, text.length)
                    val lo = minOf(start, end)
                    val hi = maxOf(start, end)
                    if (lo != hi) {
                        val newText = text.substring(0, lo) + text.substring(hi)
                        inputField = TextFieldValue(newText, TextRange(lo))
                    } else if (lo > 0) {
                        val delCount = if (lo >= 2 && Character.isLowSurrogate(text[lo - 1])) 2 else 1
                        val newPos = (lo - delCount).coerceAtLeast(0)
                        val newText = text.substring(0, newPos) + text.substring(lo)
                        inputField = TextFieldValue(newText, TextRange(newPos))
                    }
                }

                // نوار تایپ Platen Type Mode یا نوار تایپ Expressive
                if (isPlatenMode) {
                    val useMechKb = settings.platenMechanicalKeyboard
                    PlatenTypewriterComposer(
                        inputField = inputField,
                        onInputChange = { inputField = it },
                        hint = strings.messageInputHint,
                        isDarkTheme = isDarkTheme,
                        isEnglish = settings.language == "en",
                        lampOn = settings.platenLampOn,
                        onToggleLamp = {
                            viewModel.updateSettings { it.copy(platenLampOn = !it.platenLampOn) }
                        },
                        showEmojiPicker = showEmojiPicker,
                        isVoiceActive = isVoiceActive,
                        onToggleEmoji = {
                            showEmojiPicker = !showEmojiPicker
                            if (showEmojiPicker) {
                                keyboardController?.hide()
                                showPlatenMechKb = false
                            } else if (useMechKb) {
                                showPlatenMechKb = true
                            }
                        },
                        onOpenCardPicker = {
                            showEmojiPicker = false
                            showCardPickerDialog = true
                        },
                        onToggleVoice = { startOrOpenVoiceMode() },
                        onSend = {
                            val txt = inputField.text.trim()
                            if (txt.isNotEmpty()) {
                                forceScrollToBottomNonce++
                                viewModel.sendSms(address, txt, pref?.groupMembers ?: "") { ok ->
                                    if (ok) {
                                        inputField = TextFieldValue("", TextRange(0))
                                        onConsumeDraft()
                                        forceScrollToBottomNonce++
                                    }
                                }
                            }
                        },
                        suppressSystemKeyboard = useMechKb && showPlatenMechKb,
                        onRequestShowMechanicalKeyboard = {
                            if (useMechKb) {
                                showEmojiPicker = false
                                keyboardController?.hide()
                                showPlatenMechKb = true
                            }
                        },
                        onCarriageFractionChange = { platenCarriageFraction = it },
                        onLampOriginWindowYChange = { platenLampOriginWindowY = it }
                    )

                    AnimatedVisibility(visible = useMechKb && showPlatenMechKb && !showEmojiPicker) {
                        PlatenMechanicalKeyboard(
                            currentText = inputField.text,
                            initialPersian = settings.language != "en",
                            isDarkTheme = isDarkTheme,
                            lampOn = settings.platenLampOn,
                            onInsertText = { insertAtCursor(it) },
                            onReplaceCurrentWord = { replaceWordAtCursor(it) },
                            onBackspace = { deleteBeforeCursor() },
                            onReturn = { insertAtCursor("\n") },
                            onToggleVoice = { startOrOpenVoiceMode() },
                            onHideKeyboard = { showPlatenMechKb = false }
                        )
                    }
                } else {
                    VoiceBeamOverlay(
                        level = voiceRms,
                        active = isVoiceActive,
                        colorVariant = settings.voiceBeamVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ExpressiveChatComposer(
                            inputField = inputField,
                            onInputChange = { inputField = it },
                            hint = strings.messageInputHint,
                            isDarkTheme = isDarkTheme,
                            isEnglish = settings.language == "en",
                            showEmojiPicker = showEmojiPicker,
                            isVoiceActive = isVoiceActive,
                            onToggleEmoji = {
                                showEmojiPicker = !showEmojiPicker
                                if (showEmojiPicker) keyboardController?.hide()
                            },
                            onOpenCardPicker = {
                                showEmojiPicker = false
                                showCardPickerDialog = true
                            },
                            onOpenSearchInChat = {
                                showEmojiPicker = false
                                showChatSearchBar = true
                            },
                            onOpenChatTheme = {
                                showEmojiPicker = false
                                showChatThemeDialog = true
                            },
                            onToggleVoice = { startOrOpenVoiceMode() },
                            onSend = {
                                val txt = inputField.text.trim()
                                if (txt.isNotEmpty()) {
                                    SoundEffectsManager.play(context, AmessagesSound.MESSAGE_SENT)
                                    forceScrollToBottomNonce++
                                    viewModel.sendSms(address, txt, pref?.groupMembers ?: "") { ok ->
                                        if (ok) {
                                            inputField = TextFieldValue("", TextRange(0))
                                            onConsumeDraft()
                                            forceScrollToBottomNonce++
                                        }
                                    }
                                }
                            }
                        )
                    }
                }

                // پنل ایموجی، استیکر، شکلک و پاسخ سریع مطابق تصویر ۶
                AnimatedVisibility(visible = showEmojiPicker) {
                    ExpressiveEmojiStickerPanel(
                        isDarkTheme = isDarkTheme,
                        isEnglish = settings.language == "en",
                        onInsertText = { insertAtCursor(it) },
                        onBackspace = { deleteBeforeCursor() }
                    )
                }
            }

            // نمایشگر آنی درصد بزرگ‌نمایی فونت حین زوم با دو انگشت
            AnimatedVisibility(
                visible = showZoomBadge,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    tonalElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.TextFields, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text(
                            text = "${(settings.chatFontScale * 100).roundToInt()}%",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // دکمه مینیمال و نیمه‌شفاف پرش به آخرین پیام
            AnimatedVisibility(
                visible = showJumpToLatest,
                enter = fadeIn(tween(180)) + scaleIn(tween(180)),
                exit = fadeOut(tween(150)) + scaleOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (isPlatenMode) 204.dp else 78.dp)
            ) {
                Surface(
                    onClick = {
                        if (displayedMessages.isNotEmpty()) {
                            scope.launch { listState.animateScrollToItem(displayedMessages.size) }
                        }
                    },
                    shape = CircleShape,
                    color = if (isDarkTheme) Color(0xFF1C1C1E).copy(alpha = 0.62f) else Color.White.copy(alpha = 0.72f),
                    border = BorderStroke(
                        0.7.dp,
                        if (isDarkTheme) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)
                    ),
                    shadowElevation = 2.dp,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = strings.jumpToLatest,
                            tint = if (isDarkTheme) Color.White.copy(alpha = 0.78f) else Color(0xFF111827).copy(alpha = 0.72f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    if (clickedPhoneNumber != null) {
        PhoneNumberActionDialog(
            phoneNumber = clickedPhoneNumber!!,
            isEnglish = settings.language == "en",
            onSendSms = { phone ->
                onOpenContactForForward(phone, phone, "")
            },
            onCopy = { phone ->
                copyToClipboard(context, phone)
                Toast.makeText(
                    context,
                    if (settings.language == "en") "Copied: $phone" else "کپی شد: $phone",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onDismiss = { clickedPhoneNumber = null }
        )
    }

    val targetMsg = selectedMessageForMenu
    if (targetMsg != null) {
        val isSent = targetMsg.type == Telephony.Sms.MESSAGE_TYPE_SENT
        val targetKey = "${SpamFilterEngine.normalizePhone(address)}_${targetMsg.id}_${targetMsg.date}"
        val targetStarred = starred.any { it.messageKey == targetKey }
        val targetSentBg = if (settings.sentBubbleColor == "PEACH" && (pref?.chatBubbleColor == null || pref.chatBubbleColor == "DEFAULT")) {
            Color(0xFFFFBE92)
        } else {
            effectiveSentColor
        }
        val targetRecvBg = if (isDarkTheme) Color(0xFF251E19) else Color(0xFFF1F5F9)
        val targetBubbleBg = if (isSent) targetSentBg else targetRecvBg
        val targetBubbleText = if (isSent) {
            if (targetBubbleBg.luminance() > 0.50f) Color(0xFF1A120B) else Color.White
        } else {
            if (isDarkTheme) Color(0xFFF3ECE6) else Color(0xFF111111)
        }
        BlurredMessageActionOverlay(
            visible = true,
            messageBody = targetMsg.body,
            isSent = isSent,
            bubbleBg = targetBubbleBg,
            bubbleTextColor = targetBubbleText,
            bubbleShape = RoundedCornerShape(settings.bubbleCornerDp.dp.coerceIn(16.dp, 24.dp)),
            isStarred = targetStarred,
            isDarkTheme = isDarkTheme,
            isEnglish = settings.language == "en",
            currentBubbleColorKey = settings.sentBubbleColor,
            fontScale = settings.chatFontScale,
            strings = strings,
            onForward = {
                selectedMessageForMenu = null
                forwardMessageText = "${strings.forwardedMsgHint}${targetMsg.body}"
            },
            onCopy = {
                selectedMessageForMenu = null
                copyToClipboard(context, targetMsg.body)
            },
            onToggleStar = {
                SoundEffectsManager.play(context, AmessagesSound.STAR_POP)
                viewModel.toggleStarMessage(address, targetMsg)
                Toast.makeText(context, strings.starredMsgToast, Toast.LENGTH_SHORT).show()
                selectedMessageForMenu = null
            },
            onDelete = {
                selectedMessageForMenu = null
                viewModel.deleteMessage(address, targetMsg.id)
            },
            onSelectMore = {
                selectedMessageForMenu = null
                if (!multiSelectedMsgIds.contains(targetMsg.id)) multiSelectedMsgIds.add(targetMsg.id)
            },
            onShare = {
                selectedMessageForMenu = null
                try {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, targetMsg.body)
                    }
                    context.startActivity(
                        Intent.createChooser(shareIntent, strings.shareSubmenuLabel)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } catch (_: Exception) {}
            },
            onChangeGlobalBubbleColor = { newColorKey ->
                viewModel.updateSettings { it.copy(sentBubbleColor = newColorKey) }
                if (pref?.chatBubbleColor != null && pref.chatBubbleColor != "DEFAULT") {
                    viewModel.updateContactBubbleColor(address, "DEFAULT")
                }
                selectedMessageForMenu = null
            },
            onInfo = {
                selectedMessageForMenu = null
                detailMessage = targetMsg
            },
            onDismiss = { selectedMessageForMenu = null }
        )
    }

    VoiceTypingModeOverlay(
        visible = showVoiceOverlay,
        isListening = isVoiceActive,
        rmsLevel = voiceRms,
        interimText = voiceInterim,
        languageTag = settings.voiceTypingLanguage,
        isDarkTheme = isDarkTheme,
        isEnglish = settings.language == "en",
        autoCorrectEnabled = voiceAutoCorrect,
        inputField = inputField,
        inputHint = strings.messageInputHint,
        onInputChange = { inputField = it },
        onToggleAutoCorrect = { voiceAutoCorrect = !voiceAutoCorrect },
        onTogglePauseResume = { toggleVoicePauseResume() },
        onLaunchSystemVoice = {
            voiceHelper.stopListening()
            launchSystemVoiceDialog(settings.voiceTypingLanguage)
        },
        onSend = {
            val txt = inputField.text.trim()
            if (txt.isNotEmpty()) {
                SoundEffectsManager.play(context, AmessagesSound.MESSAGE_SENT)
                viewModel.sendSms(address, txt, pref?.groupMembers ?: "") { ok ->
                    if (ok) {
                        inputField = TextFieldValue("", TextRange(0))
                        onConsumeDraft()
                    }
                }
            }
        },
        onClose = { closeVoiceMode() }
    )
    }

    detailMessage?.let { infoMsg ->
        val isSent = infoMsg.type == Telephony.Sms.MESSAGE_TYPE_SENT
        AlertDialog(
            onDismissRequest = { detailMessage = null },
            title = { Text(strings.messageDetailsTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${strings.senderLabel}: ${if (isSent) address else "$displayName ($address)"}")
                    Text("${strings.statusLabel}: ${if (isSent) strings.sentStatus else strings.receivedStatus}")
                    Text(
                        "${strings.dateLabel}: ${
                            CalibratedDateFormatter.formatFullDateTime(
                                infoMsg.date, settings.calendarType, settings.jalaliDayOffset, settings.language
                            )
                        }"
                    )
                    HorizontalDivider()
                    Text(infoMsg.body)
                }
            },
            confirmButton = { Button(onClick = { detailMessage = null }) { Text(strings.cancel) } }
        )
    }

    forwardMessageText?.let { fwdText ->
        AlertDialog(
            onDismissRequest = { forwardMessageText = null },
            title = { Text(strings.forwardAction) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(conversations) { conv ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    forwardMessageText = null
                                    onOpenContactForForward(conv.address, conv.displayName, fwdText)
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ContactAvatarCircle(conv.displayName, conv.avatarBitmap, size = 36.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(conv.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { forwardMessageText = null }) { Text(strings.cancel) } }
        )
    }

    if (showContactSheet) {
        AlertDialog(
            onDismissRequest = { showContactSheet = false },
            title = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    ContactAvatarCircle(displayName = displayName, avatarBitmap = null, size = 84.dp)
                    Spacer(Modifier.height(10.dp))
                    Text(displayName, fontWeight = FontWeight.Bold)
                    Text(address, style = MaterialTheme.typography.bodySmall)
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FilledTonalIconButton(onClick = {
                                showContactSheet = false
                                try {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$address")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                } catch (_: Exception) {}
                            }) { Icon(Icons.Default.Call, null) }
                            Text(strings.callAction, style = MaterialTheme.typography.labelSmall)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FilledTonalIconButton(onClick = {
                                showContactSheet = false
                                try {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$address")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                } catch (_: Exception) {}
                            }) { Icon(Icons.Default.Videocam, null) }
                            Text(strings.videoAction, style = MaterialTheme.typography.labelSmall)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FilledTonalIconButton(onClick = {
                                showContactSheet = false
                                try {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, android.provider.ContactsContract.Contacts.CONTENT_URI)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                } catch (_: Exception) {}
                            }) { Icon(Icons.Default.Person, null) }
                            Text(strings.contactInfoAction, style = MaterialTheme.typography.labelSmall)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FilledTonalIconButton(onClick = {
                                showContactSheet = false
                                showChatSearchBar = true
                            }) { Icon(Icons.Default.Search, null) }
                            Text(strings.searchInChatAction, style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    HorizontalDivider()

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.notifOnlyContactAction, modifier = Modifier.weight(1f))
                        Switch(
                            checked = pref?.notifOnlyMode == true,
                            onCheckedChange = {
                                viewModel.toggleContactNotifOnly(address) { on ->
                                    Toast.makeText(context, if (on) strings.bubbleContactOn else strings.bubbleContactOff, Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.muteContactAction, modifier = Modifier.weight(1f))
                        Switch(
                            checked = pref?.isMuted == true,
                            onCheckedChange = {
                                viewModel.toggleContactMute(address) { muted ->
                                    Toast.makeText(context, if (muted) strings.mutedOn else strings.mutedOff, Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.bubblesModeTitle, modifier = Modifier.weight(1f))
                        Switch(
                            checked = pref?.bubbleEnabled == true,
                            onCheckedChange = {
                                viewModel.toggleContactBubble(address) { enabled ->
                                    Toast.makeText(context, if (enabled) strings.bubbleContactOn else strings.bubbleContactOff, Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }

                    TextButton(onClick = { showContactSheet = false; showChatThemeDialog = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(strings.chatThemeAction)
                    }
                    TextButton(
                        onClick = {
                            showContactSheet = false
                            viewModel.setArchived(address, pref?.isArchived != true)
                            onBack()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (pref?.isArchived == true) strings.unarchiveAction else strings.archiveAction) }
                    TextButton(
                        onClick = {
                            showContactSheet = false
                            viewModel.blockSender(address)
                            onBack()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(strings.blockAndSpamAction, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = { TextButton(onClick = { showContactSheet = false }) { Text(strings.cancel) } }
        )
    }

    if (showGroupMembersDialog) {
        var membersInput by remember(pref?.groupMembers) { mutableStateOf(pref?.groupMembers ?: "") }
        AlertDialog(
            onDismissRequest = { showGroupMembersDialog = false },
            title = { Text(strings.editGroupMembersTitle, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = membersInput,
                    onValueChange = { membersInput = it },
                    label = { Text(strings.groupMembersLabel) },
                    minLines = 2
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateGroupMembers(address, membersInput)
                    showGroupMembersDialog = false
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showGroupMembersDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showCardPickerDialog) {
        ChatCardPickerDialog(
            isEnglish = settings.language == "en",
            onDismiss = { showCardPickerDialog = false },
            onOpenCardsManager = onOpenCardsManager,
            onExtractToMessage = { extracted ->
                val cur = inputField.text
                val merged = if (cur.isBlank()) extracted else "$cur\n$extracted"
                inputField = TextFieldValue(merged, TextRange(merged.length))
            }
        )
    }

    if (showChatThemeDialog) {
        val bubbleChoices = listOf(
            "DEFAULT" to "پیش‌فرض",
            "PEACH" to "هلویی",
            "EMERALD" to "زمردی",
            "OCEAN" to "اقیانوسی",
            "VIOLET" to "بنفش",
            "ROSE" to "یاقوتی"
        )
        AlertDialog(
            onDismissRequest = { showChatThemeDialog = false },
            title = { Text(strings.chatThemeAction, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    bubbleChoices.forEach { (key, label) ->
                        FilterChip(
                            selected = (pref?.chatBubbleColor ?: "DEFAULT") == key,
                            onClick = {
                                viewModel.updateContactBubbleColor(address, key)
                                showChatThemeDialog = false
                            },
                            label = { Text(label) }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showChatThemeDialog = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun CategorizedSettingsScreen(
    category: SettingsCategory,
    onSelectCategory: (SettingsCategory) -> Unit,
    onOpenAbout: () -> Unit,
    viewModel: PayamGuardViewModel,
    strings: AppStrings,
    onRequestDefaultSms: () -> Unit,
    onStartPasscodeSetup: () -> Unit = {},
    onStartPasscodeChange: () -> Unit = {},
    onStartPasscodeDisable: () -> Unit = {},
    onLockNow: () -> Unit = {},
    onReplayWelcomeIntro: () -> Unit = {}
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val autoMood by viewModel.autoMoodResult.collectAsState()
    val isDefaultSms by viewModel.isDefaultSms.collectAsState()
    val isEn = settings.language == "en"
    val isDark = when (settings.themeMode) {
        "LIGHT" -> false
        "DARK", "AMOLED" -> true
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    var searchQuery by remember { mutableStateOf("") }
    var showLanguageDialog by remember { mutableStateOf(false) }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}
            viewModel.updateSettings {
                it.copy(chatBgMode = "CUSTOM_IMAGE", customChatBgUri = uri.toString())
            }
        }
    }

    val themeDisplay = when (settings.themeMode) {
        "DARK" -> if (isEn) "Dark" else "تاریک"
        "AMOLED" -> "AMOLED"
        "LIGHT" -> if (isEn) "Light" else "روشن"
        else -> if (isEn) "System" else "سیستم"
    }
    val languageDisplay = if (isEn) "English" else "فارسی"
    val calendarDisplay = if (settings.calendarType == "JALALI") {
        if (isEn) "Jalali" else "شمسی"
    } else {
        if (isEn) "Gregorian" else "میلادی"
    }
    val appDisplayName = settings.customAppTitle.ifBlank { strings.defaultAppName }

    AnimatedContent(
        targetState = category,
        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
        label = "settings_cat"
    ) { cat ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BeuiSettingsTokens.canvasBg())
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .navigationBarsPadding()
        ) {
            when (cat) {
                SettingsCategory.HUB -> {
                    // Search bar
                    BeuiSettingsSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = if (isEn) "Search settings" else "جستجو در تنظیمات"
                    )

                    val q = searchQuery.trim().lowercase()
                    fun matches(vararg terms: String): Boolean =
                        q.isEmpty() || terms.any { it.lowercase().contains(q) }

                    val settingsOwnerProfile = remember { DeviceOwnerProfileLoader.load(context) }
                    val resolvedProfileName = settings.profileDisplayName.ifBlank { settingsOwnerProfile.displayName ?: appDisplayName }
                    val activeVisiChar = VisiCharacter.fromId(settings.profileAvatarCharacter)
                    val activeVisiFeeling = resolveEffectiveVisiFeeling(settings, autoMood)
                    if (q.isEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        BeuiIdentityCard(
                            title = resolvedProfileName,
                            badge = if (isEn) "Offline" else "آفلاین",
                            subtitle = when {
                                settings.profileAvatarEnabled && settings.profileAvatarAutoMood && autoMood != null -> {
                                    val m = autoMood!!
                                    if (isEn) "Auto Mood · ${m.reasonEn}" else "حالت خودکار · ${m.reasonFa}"
                                }
                                settings.profileAvatarEnabled -> {
                                    if (isEn) "Avatar: ${activeVisiChar.titleEn} · ${activeVisiFeeling.titleEn}"
                                    else "آواتار: ${activeVisiChar.titleFa} · ${activeVisiFeeling.titleFa}"
                                }
                                else -> {
                                    if (isEn) "100% Offline · Tap to customize profile"
                                    else "کاملاً آفلاین · برای تنظیم پروفایل لمس کنید"
                                }
                            },
                            onClick = { onSelectCategory(SettingsCategory.PROFILE) },
                            avatarSettings = settings,
                            autoMood = autoMood,
                            fallbackInitial = resolvedProfileName.trim().firstOrNull()?.uppercaseChar()?.toString()
                        )
                    }

                    // SECTION 1: GENERAL
                    val showProfileRow = matches("profile", "avatar", "visi", "mood", "auto", "sprout", "sentinel", "پروفایل", "آواتار", "کاراکتر", "احساس", "خودکار")
                    val showNotifToggle = matches("notifications", "اعلان", "نوتیفیکیشن", strings.notifEnabledTitle)
                    val showAppearance = matches("appearance", "theme", "font", "color", "accent", "ظاهر", "تم", "فونت", "رنگ", strings.sectionAppearance)
                    val showColorPalettes = matches("palette", "color", "theme", "glacier", "cherry", "mint", "gold", "teal", "violet", "پالت", "رنگ", "تم")
                    val showTabBarStyle = matches("tab", "bar", "dock", "flip", "glow", "particle", "string", "seesaw", "slot", "reel", "تب", "نوار", "داک", "انیمیشن")
                    val activeColorPalette = findColorPalette(settings.colorPalette)
                    val showLanguage = matches("language", "english", "persian", "زبان", "فارسی", "انگلیسی", strings.languageTitle)
                    val showWallpaper = matches("wallpaper", "bubble", "background", "chat", "پس‌زمینه", "حباب", "گفتگو", strings.sectionChatBubbleBg)
                    val showCalendar = matches("calendar", "date", "jalali", "gregorian", "تقویم", "تاریخ", "شمسی", "میلادی", strings.sectionCalendar)
                    val activeTabStyle = HomeTabBarStyle.fromId(settings.tabBarStyle)

                    if (showProfileRow || showNotifToggle || showAppearance || showColorPalettes || showTabBarStyle || showLanguage || showWallpaper || showCalendar) {
                        BeuiSettingsSectionHeader(if (isEn) "General" else "عمومی")
                        BeuiSettingsGroup {
                            var first = true
                            if (showProfileRow) {
                                first = false
                                BeuiNavRow(
                                    icon = Icons.Default.Person,
                                    title = if (isEn) "Profile & Animated Avatar" else "تنظیمات پروفایل و آواتار متحرک",
                                    valueText = when {
                                        !settings.profileAvatarEnabled -> if (isEn) "Off" else "خاموش"
                                        settings.profileAvatarAutoMood -> if (isEn) "Auto" else "خودکار"
                                        else -> if (isEn) activeVisiChar.titleEn else activeVisiChar.titleFa
                                    },
                                    onClick = {
                                        SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                        onSelectCategory(SettingsCategory.PROFILE)
                                    }
                                )
                            }
                            if (showNotifToggle) {
                                if (!first) BeuiRowDivider()
                                first = false
                                BeuiToggleRow(
                                    icon = Icons.Default.Notifications,
                                    title = strings.notifEnabledTitle,
                                    checked = settings.notificationsEnabled,
                                    onCheckedChange = { enabled ->
                                        viewModel.updateSettings { it.copy(notificationsEnabled = enabled) }
                                    }
                                )
                            }
                            if (showAppearance) {
                                if (!first) BeuiRowDivider()
                                first = false
                                BeuiNavRow(
                                    icon = Icons.Default.DarkMode,
                                    title = strings.sectionAppearance,
                                    valueText = themeDisplay,
                                    onClick = { onSelectCategory(SettingsCategory.APPEARANCE) }
                                )
                            }
                            if (showColorPalettes) {
                                if (!first) BeuiRowDivider()
                                first = false
                                BeuiNavRow(
                                    icon = Icons.Default.Palette,
                                    title = if (isEn) "Color Palettes (20 Themes)" else "پالت‌های رنگی (۲۰ تم)",
                                    valueText = if (isEn) activeColorPalette.nameEn else activeColorPalette.nameFa,
                                    onClick = {
                                        SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                        onSelectCategory(SettingsCategory.COLOR_PALETTES)
                                    }
                                )
                            }
                            if (showTabBarStyle) {
                                if (!first) BeuiRowDivider()
                                first = false
                                BeuiNavRow(
                                    icon = Icons.Default.ViewCarousel,
                                    title = if (isEn) "Tab Bar Styles" else "سبک نوار تب پایین",
                                    valueText = if (isEn) activeTabStyle.titleEn else activeTabStyle.titleFa,
                                    onClick = {
                                        SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                        onSelectCategory(SettingsCategory.TAB_BAR)
                                    }
                                )
                            }
                            if (showLanguage) {
                                if (!first) BeuiRowDivider()
                                first = false
                                BeuiNavRow(
                                    icon = Icons.Default.Language,
                                    title = strings.languageTitle,
                                    valueText = languageDisplay,
                                    onClick = { showLanguageDialog = true }
                                )
                            }
                            if (showWallpaper) {
                                if (!first) BeuiRowDivider()
                                first = false
                                BeuiNavRow(
                                    icon = Icons.Default.Wallpaper,
                                    title = strings.sectionChatBubbleBg,
                                    valueText = settings.chatBgMode,
                                    onClick = { onSelectCategory(SettingsCategory.WALLPAPER_BUBBLES) }
                                )
                            }
                            if (showCalendar) {
                                if (!first) BeuiRowDivider()
                                BeuiNavRow(
                                    icon = Icons.Default.CalendarMonth,
                                    title = strings.sectionCalendar,
                                    valueText = calendarDisplay,
                                    onClick = { onSelectCategory(SettingsCategory.CALENDAR) }
                                )
                            }
                        }
                    }

                    // SECTION 2: PRIVACY & SECURITY
                    val showAppLock = matches("lock", "passcode", "password", "pin", "biometric", "fingerprint", "قفل", "رمز", "پسورد", "اثر انگشت")
                    val showPrivate = matches("private", "privacy", "blur", "lock", "حریم خصوصی", "مخفی", strings.privateModeLabel)
                    val showSmartFilter = matches("spam", "filter", "smart", "ضداسپم", "فیلتر", "هوشمند", strings.autoSyncFilterLabel)
                    val showAntiSpamNav = matches("anti-spam", "shield", "otp", "bank", "ضداسپم", "محافظت", "امنیت", strings.sectionFilter)
                    val showNotifNav = matches("popup", "bubbles", "sound", "vibrate", "پاپ‌آپ", "اعلان", "صدا", "حباب", strings.sectionNotifications)

                    if (showAppLock || showPrivate || showSmartFilter || showAntiSpamNav || showNotifNav) {
                        BeuiSettingsSectionHeader(if (isEn) "Privacy & Security" else "حریم خصوصی و امنیت")
                        BeuiSettingsGroup {
                            var first = true
                            if (showAppLock) {
                                first = false
                                BeuiNavRow(
                                    icon = Icons.Default.Pin,
                                    title = if (isEn) "App Lock & Passcode" else "قفل برنامه و رمز عبور",
                                    valueText = if (settings.appLockEnabled) (if (isEn) "On" else "فعال") else (if (isEn) "Off" else "خاموش"),
                                    onClick = {
                                        SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                        onSelectCategory(SettingsCategory.APP_LOCK)
                                    }
                                )
                            }
                            if (showPrivate) {
                                if (!first) BeuiRowDivider()
                                first = false
                                BeuiToggleRow(
                                    icon = Icons.Default.Lock,
                                    title = strings.privateModeLabel,
                                    checked = settings.inboxPrivacyBlurPreview,
                                    onCheckedChange = { priv ->
                                        viewModel.updateSettings {
                                            it.copy(
                                                inboxPrivacyBlurPreview = priv,
                                                notificationPrivacyHideBody = priv
                                            )
                                        }
                                    }
                                )
                            }
                            if (showSmartFilter) {
                                if (!first) BeuiRowDivider()
                                first = false
                                BeuiToggleRow(
                                    icon = Icons.Default.AutoAwesome,
                                    title = strings.autoSyncFilterLabel,
                                    checked = settings.smartFilterEnabled,
                                    onCheckedChange = { smart ->
                                        viewModel.updateSettings { it.copy(smartFilterEnabled = smart) }
                                    }
                                )
                            }
                            if (showAntiSpamNav) {
                                if (!first) BeuiRowDivider()
                                first = false
                                BeuiNavRow(
                                    icon = Icons.Default.Shield,
                                    title = strings.sectionFilter,
                                    valueText = if (settings.smartFilterEnabled) (if (isEn) "On" else "فعال") else (if (isEn) "Off" else "خاموش"),
                                    onClick = { onSelectCategory(SettingsCategory.ANTISPAM) }
                                )
                            }
                            if (showNotifNav) {
                                if (!first) BeuiRowDivider()
                                BeuiNavRow(
                                    icon = Icons.Default.NotificationsActive,
                                    title = strings.sectionNotifications,
                                    valueText = settings.bubblesMode,
                                    onClick = { onSelectCategory(SettingsCategory.NOTIFICATIONS) }
                                )
                            }
                        }
                    }

                    // SECTION 3: EXPERIENCE
                    val showPlaten = matches("platen", "type", "typewriter", "lamp", "light", "پلاتن", "ماشین تحریر", "تایپ", "چراغ")
                    val showDarkToggle = matches("dark", "mode", "تاریک", "حالت شب", strings.darkModeLabel)
                    val showSounds = matches("sound", "audio", "effect", "click", "volume", "صدا", "صوتی", "افکت", "کلیک")
                    val showVoice = matches("voice", "mic", "glow", "beam", "orb", "صوتی", "میکروفون", "نور", strings.sectionVoiceTyping)
                    val showGestures = matches("gesture", "swipe", "archive", "ژست", "سوایپ", "آرشیو", strings.sectionGestures)

                    if (showPlaten || showDarkToggle || showSounds || showVoice || showGestures) {
                        BeuiSettingsSectionHeader(if (isEn) "Experience" else "امکانات و تجربه")
                        BeuiSettingsGroup {
                            var first = true
                            if (showPlaten) {
                                first = false
                                BeuiNavRow(
                                    icon = Icons.Default.Keyboard,
                                    title = if (isEn) "Platen Type Mode" else "حالت تایپ Platen (ماشین تحریر)",
                                    valueText = if (settings.platenTypeMode) (if (isEn) "On" else "فعال") else (if (isEn) "Off" else "خاموش"),
                                    onClick = {
                                        SoundEffectsManager.play(context, AmessagesSound.PLATEN_KEY_CLICK)
                                        onSelectCategory(SettingsCategory.PLATEN_MODE)
                                    }
                                )
                            }
                            if (showDarkToggle) {
                                if (!first) BeuiRowDivider()
                                first = false
                                BeuiToggleRow(
                                    icon = Icons.Default.Contrast,
                                    title = strings.darkModeLabel,
                                    checked = isDark,
                                    onCheckedChange = { dark ->
                                        viewModel.updateSettings { it.copy(themeMode = if (dark) "DARK" else "LIGHT") }
                                    }
                                )
                            }
                            if (showSounds) {
                                if (!first) BeuiRowDivider()
                                first = false
                                BeuiNavRow(
                                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                                    title = if (isEn) "Sound Effects" else "افکت‌های صوتی",
                                    valueText = if (settings.soundEffectsEnabled) "${(settings.soundEffectsVolume * 100).roundToInt()}%" else (if (isEn) "Off" else "خاموش"),
                                    onClick = {
                                        SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                        onSelectCategory(SettingsCategory.SOUNDS)
                                    }
                                )
                            }
                            if (showVoice) {
                                if (!first) BeuiRowDivider()
                                first = false
                                BeuiNavRow(
                                    icon = Icons.Default.Mic,
                                    title = strings.sectionVoiceTyping,
                                    valueText = settings.voiceTypingLanguage,
                                    onClick = { onSelectCategory(SettingsCategory.VOICE_TYPING) }
                                )
                            }
                            if (showGestures) {
                                if (!first) BeuiRowDivider()
                                BeuiNavRow(
                                    icon = Icons.Default.TouchApp,
                                    title = strings.sectionGestures,
                                    valueText = "${settings.swipeRightAction}/${settings.swipeLeftAction}",
                                    onClick = { onSelectCategory(SettingsCategory.GESTURES) }
                                )
                            }
                        }
                    }

                    // SECTION 4: BACKUP, SUPPORT & SYSTEM
                    val showBackup = matches("backup", "restore", "export", "import", "offline", "پشتیبان", "بکاپ", "بازیابی", "آفلاین")
                    val showIdentity = matches("identity", "title", "default", "sms", "نام برنامه", "پیش‌فرض", strings.sectionIdentity)
                    val showAbout = matches("about", "version", "info", "درباره", "نسخه", strings.aboutTitle)

                    if (showBackup || showIdentity || showAbout) {
                        BeuiSettingsSectionHeader(if (isEn) "Backup & System" else "پشتیبان‌گیری و سیستم")
                        BeuiSettingsGroup {
                            var first = true
                            if (showBackup) {
                                first = false
                                BeuiNavRow(
                                    icon = Icons.Default.Backup,
                                    title = if (isEn) "Offline Backup & Restore" else "پشتیبان‌گیری و بازیابی آفلاین",
                                    valueText = ".ambak",
                                    onClick = {
                                        SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                        onSelectCategory(SettingsCategory.BACKUP_RESTORE)
                                    }
                                )
                            }
                            if (showIdentity) {
                                if (!first) BeuiRowDivider()
                                first = false
                                BeuiNavRow(
                                    icon = Icons.Default.Tune,
                                    title = strings.sectionIdentity,
                                    valueText = appDisplayName,
                                    onClick = { onSelectCategory(SettingsCategory.IDENTITY) }
                                )
                            }
                            if (showAbout) {
                                if (!first) BeuiRowDivider()
                                BeuiNavRow(
                                    icon = Icons.Default.Info,
                                    title = strings.aboutTitle,
                                    onClick = onOpenAbout
                                )
                            }
                        }
                    }

                    // Footer action + version matching reference video bottom
                    Spacer(Modifier.height(22.dp))
                    if (!isDefaultSms) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onRequestDefaultSms() }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sms,
                                contentDescription = null,
                                tint = Color(0xFFEF4444),
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = strings.setDefaultSmsBtn,
                                color = Color(0xFFEF4444),
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    Text(
                        text = if (isEn) "Version 2.0.9" else "نسخه ۲.۰.۹",
                        color = BeuiSettingsTokens.secondaryInk(),
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 24.dp)
                    )
                }

                SettingsCategory.PROFILE -> {
                    val ownerProf = remember { DeviceOwnerProfileLoader.load(context) }
                    var profileNameInput by remember(settings.profileDisplayName) { mutableStateOf(settings.profileDisplayName) }
                    val currentChar = VisiCharacter.fromId(settings.profileAvatarCharacter)
                    val effectiveFeeling = resolveEffectiveVisiFeeling(settings, autoMood)
                    val effectiveActivity = resolveEffectiveVisiActivity(settings, autoMood)
                    val currentColor = VisiColor.fromId(settings.profileAvatarColor)
                    val effectiveName = settings.profileDisplayName.ifBlank { ownerProf.displayName ?: appDisplayName }

                    Text(
                        text = if (isEn) {
                            "100% offline animated profile avatar. Customize character & color, let Auto Mood read your recent chats & bank alerts locally, or turn it off anytime."
                        } else {
                            "آواتار متحرک و کاملاً آفلاین برای پروفایل شما؛ می‌توانید کاراکتر و رنگ آن را انتخاب کنید، تشخیص خودکار احساس از روی چت‌ها و پیامک‌های بانکی را روشن کنید یا هر زمان خواستید خاموشش کنید."
                        },
                        color = BeuiSettingsTokens.secondaryInk(),
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(start = 2.dp, bottom = 14.dp)
                    )

                    ProfileAvatarStudioStage(
                        settings = settings,
                        autoMood = autoMood,
                        displayName = effectiveName,
                        isEnglish = isEn,
                        onSelectCharacter = { ch -> viewModel.updateSettings { it.copy(profileAvatarCharacter = ch.id) } }
                    )

                    BeuiSettingsSectionHeader(if (isEn) "Profile Display" else "نمایش پروفایل")
                    BeuiSettingsGroup {
                        BeuiToggleRow(
                            icon = Icons.Default.AutoAwesome,
                            title = if (isEn) "Enable Animated Avatar" else "فعال‌سازی آواتار متحرک پروفایل",
                            subtitle = if (isEn) "Turn off to use the classic initial/icon profile circle" else "با خاموش کردن، دایره پروفایل به حالت کلاسیک (حرف اول یا آیکون) برمی‌گردد",
                            checked = settings.profileAvatarEnabled
                        ) { enabled ->
                            viewModel.updateSettings { it.copy(profileAvatarEnabled = enabled) }
                            SoundEffectsManager.play(context, if (enabled) AmessagesSound.TOGGLE_ON else AmessagesSound.TOGGLE_OFF)
                        }
                        if (settings.profileAvatarEnabled) {
                            BeuiRowDivider()
                            BeuiToggleRow(
                                icon = Icons.Default.Home,
                                title = if (isEn) "Show in Home Header" else "نمایش در هدر صفحه اصلی",
                                checked = settings.profileAvatarShowInHome
                            ) { v -> viewModel.updateSettings { it.copy(profileAvatarShowInHome = v) } }
                            BeuiRowDivider()
                            BeuiToggleRow(
                                icon = Icons.Default.Menu,
                                title = if (isEn) "Show in Slide-out Menu" else "نمایش در منوی کشویی",
                                checked = settings.profileAvatarShowInDrawer
                            ) { v -> viewModel.updateSettings { it.copy(profileAvatarShowInDrawer = v) } }
                        }
                        BeuiRowDivider(indented = false)
                        Column(modifier = Modifier.padding(14.dp)) {
                            OutlinedTextField(
                                value = profileNameInput,
                                onValueChange = {
                                    profileNameInput = it
                                    viewModel.updateSettings { s -> s.copy(profileDisplayName = it) }
                                },
                                label = { Text(if (isEn) "Offline Profile Name" else "نام نمایشی پروفایل (آفلاین)") },
                                placeholder = { Text(ownerProf.displayName ?: appDisplayName) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    if (settings.profileAvatarEnabled) {
                        BeuiSettingsSectionHeader(if (isEn) "Smart Auto Mood (100% Offline)" else "تشخیص خودکار احساس (کاملاً آفلاین)")
                        BeuiSettingsGroup {
                            BeuiToggleRow(
                                icon = Icons.Default.AutoFixHigh,
                                title = if (isEn) "Auto Mood from Recent SMS" else "انتخاب خودکار احساس و فعالیت",
                                subtitle = if (isEn) "Locally reads recent chats & bank SMS (ignoring spam) to adapt avatar mood" else "خواندن آفلاین آخرین پیام‌ها و پیامک‌های بانکی (بدون اسپم) برای تغییر خودکار حس آواتار",
                                checked = settings.profileAvatarAutoMood
                            ) { autoOn ->
                                viewModel.updateSettings { it.copy(profileAvatarAutoMood = autoOn) }
                                SoundEffectsManager.play(context, if (autoOn) AmessagesSound.STAR_POP else AmessagesSound.TOGGLE_OFF)
                            }
                            if (settings.profileAvatarAutoMood) {
                                BeuiRowDivider()
                                BeuiToggleRow(
                                    icon = Icons.Default.AccountBalance,
                                    title = if (isEn) "Include Bank Transactions" else "تحلیل پیامک‌های بانکی",
                                    subtitle = if (isEn) "Salary & deposits -> Delighted · Heavy bills/withdrawals -> Startled" else "واریز و حقوق ← ذوق‌زده · برداشت سنگین یا قسط ← متعجب/خسته · رمز پویا ← کار",
                                    checked = settings.profileAvatarAutoMoodFromBank
                                ) { v -> viewModel.updateSettings { it.copy(profileAvatarAutoMoodFromBank = v) } }
                                BeuiRowDivider()
                                BeuiToggleRow(
                                    icon = Icons.Default.ChatBubbleOutline,
                                    title = if (isEn) "Include Personal Chats" else "تحلیل چت‌ها و گفتگوهای اخیر",
                                    subtitle = if (isEn) "Detects warm, happy, curious, tired, or tense tones & emojis" else "تشخیص لحن صمیمی، شاد، کنجکاو، خسته یا پرتنش از روی متن و ایموجی‌ها",
                                    checked = settings.profileAvatarAutoMoodFromChat
                                ) { v -> viewModel.updateSettings { it.copy(profileAvatarAutoMoodFromChat = v) } }
                                BeuiRowDivider()
                                BeuiNavRow(
                                    icon = Icons.Default.Refresh,
                                    title = if (isEn) "Analyze Inbox Now" else "تحلیل مجدد پیام‌های اخیر",
                                    valueText = autoMood?.let { m -> if (isEn) m.reasonEn else m.reasonFa } ?: (if (isEn) "Tap to scan" else "لمس برای بررسی"),
                                    onClick = {
                                        SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                        viewModel.refreshAutoMoodNow()
                                        Toast.makeText(context, if (isEn) "Auto mood updated offline" else "احساس آواتار به‌صورت آفلاین بروزرسانی شد", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        }

                        BeuiSettingsSectionHeader(if (isEn) "Character (7 Types)" else "نوع کاراکتر (۷ مدل)")
                        ProfileCharacterPickerGrid(
                            selectedCharacter = currentChar, feeling = effectiveFeeling, activity = effectiveActivity,
                            color = currentColor, isEnglish = isEn,
                            onSelect = { ch -> viewModel.updateSettings { it.copy(profileAvatarCharacter = ch.id) } }
                        )

                        BeuiSettingsSectionHeader(
                            if (settings.profileAvatarAutoMood) {
                                if (isEn) "Feeling (Auto Active · Tap to Override)" else "حالت و احساس (خودکار فعال · لمس برای انتخاب دستی)"
                            } else {
                                if (isEn) "Feeling / Expression (11 Moods)" else "حالت و احساس (۱۱ حالت)"
                            }
                        )
                        BeuiSettingsGroup {
                            BeuiChipRow(
                                title = if (isEn) "Choose Expression" else "انتخاب حالت چهره و واکنش",
                                options = VisiFeeling.entries.map { f -> f.id to (if (isEn) f.titleEn else f.titleFa) },
                                selected = effectiveFeeling.id
                            ) { fid ->
                                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                viewModel.updateSettings { it.copy(profileAvatarAutoMood = false, profileAvatarFeeling = fid) }
                            }
                        }

                        BeuiSettingsSectionHeader(
                            if (settings.profileAvatarAutoMood) {
                                if (isEn) "Activity (Auto Active · Tap to Override)" else "فعالیت و حرکت (خودکار فعال · لمس برای انتخاب دستی)"
                            } else {
                                if (isEn) "Activity / Motion (5 Modes)" else "فعالیت و حرکت (۵ حالت)"
                            }
                        )
                        BeuiSettingsGroup {
                            BeuiChipRow(
                                title = if (isEn) "Animation Behavior" else "رفتار و انیمیشن آواتار",
                                options = VisiActivity.entries.map { a -> a.id to (if (isEn) a.titleEn else a.titleFa) },
                                selected = effectiveActivity.id
                            ) { aid ->
                                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                viewModel.updateSettings { it.copy(profileAvatarAutoMood = false, profileAvatarActivity = aid) }
                            }
                        }

                        BeuiSettingsSectionHeader(if (isEn) "Avatar Glow Color (10 Colors)" else "رنگ و درخشش آواتار (۱۰ رنگ)")
                        ProfileColorSwatchStrip(
                            selectedColor = currentColor,
                            onSelect = { vc -> viewModel.updateSettings { it.copy(profileAvatarColor = vc.id) } }
                        )
                    }

                    Spacer(Modifier.height(24.dp))
                }

                SettingsCategory.APPEARANCE -> {
                    // Subtitle matching "Make it yours. Changes apply right away." in video 2.mp4
                    Text(
                        text = if (isEn) "Make it yours. Changes apply right away."
                        else "برنامه را به سلیقه خود بسازید. تغییرات همان لحظه اعمال می‌شوند.",
                        color = BeuiSettingsTokens.secondaryInk(),
                        fontSize = 13.5.sp,
                        modifier = Modifier.padding(start = 2.dp, bottom = 14.dp)
                    )

                    // Live interactive preview card with animated accent bars
                    BeuiAppearancePreviewCard(
                        appTitle = appDisplayName,
                        accentKey = settings.accentColor,
                        isEnglish = isEn,
                        bubbleCornerDp = settings.bubbleCornerDp,
                        smartFilterEnabled = settings.smartFilterEnabled,
                        onToggleSmartFilter = { v -> viewModel.updateSettings { it.copy(smartFilterEnabled = v) } }
                    )

                    // THEME segmented bar
                    BeuiSettingsSectionHeader(if (isEn) "Theme" else "تم برنامه")
                    BeuiThemeSegmentedBar(
                        selectedTheme = settings.themeMode,
                        accentKey = settings.accentColor,
                        isEnglish = isEn,
                        onSelect = { v -> viewModel.updateSettings { it.copy(themeMode = v) } }
                    )

                    // COLOR PALETTES (20 curated palettes + Default)
                    BeuiSettingsSectionHeader(if (isEn) "Color Palettes (20 Themes)" else "پالت‌های رنگی رابط کاربری")
                    BeuiColorPaletteGrid(
                        selectedPaletteId = settings.colorPalette,
                        isEnglish = isEn,
                        onSelect = { pid ->
                            SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                            viewModel.updateSettings { it.copy(colorPalette = pid) }
                        }
                    )

                    // Classic ACCENT circular swatches (used in Classic Default palette)
                    if (settings.colorPalette == "DEFAULT") {
                        BeuiSettingsSectionHeader(if (isEn) "Classic Accent" else "رنگ اصلی (حالت کلاسیک)")
                        BeuiAccentSwatchRow(
                            selectedAccent = settings.accentColor,
                            onSelect = { v -> viewModel.updateSettings { it.copy(accentColor = v) } }
                        )
                    }

                    // ASSISTANT AVATAR rounded-square tiles (matching APP ICON grid in video 2.mp4)
                    BeuiSettingsSectionHeader(strings.botAvatarTypeTitle)
                    BeuiAvatarTileGrid(
                        selectedAvatar = settings.botAvatarType,
                        accentKey = settings.accentColor,
                        onSelect = { v -> viewModel.updateSettings { it.copy(botAvatarType = v) } }
                    )

                    // Language & Fonts
                    BeuiSettingsSectionHeader(if (isEn) "Language & Fonts" else "زبان و فونت‌ها")
                    BeuiSettingsGroup {
                        BeuiNavRow(
                            icon = Icons.Default.Language,
                            title = strings.languageTitle,
                            valueText = if (settings.language == "en") "English" else "فارسی",
                            onClick = { showLanguageDialog = true }
                        )
                        BeuiRowDivider(indented = false)
                        Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            FontDropdownSettingRow(
                                title = strings.fontFamilyTitle,
                                selectedFontId = settings.fontFamily,
                                isEnglish = isEn,
                                onSelect = { v -> viewModel.updateSettings { it.copy(fontFamily = v) } }
                            )
                        }
                        BeuiRowDivider(indented = false)
                        BeuiLiquidStringSliderRow(
                            title = strings.fontScaleTitle,
                            value = settings.fontScale,
                            range = 0.85f..1.35f,
                            valueLabel = { "${(it * 100f).roundToInt()}" },
                            onChange = { v ->
                                viewModel.updateSettings { it.copy(fontScale = v) }
                            }
                        )
                    }

                    // Inbox Sorting Order
                    BeuiSettingsSectionHeader(if (isEn) "Inbox Sorting" else "مرتب‌سازی صفحه اول (اینباکس)")
                    BeuiSettingsGroup {
                        BeuiChipRow(
                            title = if (isEn) "Default Conversation Order (Pinned Always Stay First)" else "ترتیب نمایش گفتگوها (سنجاق‌شده‌ها همیشه اول می‌مانند)",
                            options = listOf(
                                "RECENT" to (if (isEn) "Newest (Default)" else "جدیدترین (پیش‌فرض)"),
                                "CONTACTS_FIRST" to (if (isEn) "Contacts First" else "مخاطبین گوشی اول"),
                                "UNREAD_FIRST" to (if (isEn) "Unread First" else "خوانده‌نشده‌ها اول"),
                                "BANK_FIRST" to (if (isEn) "Banks & OTP First" else "بانکی و رمز پویا اول"),
                                "NAME_ASC" to (if (isEn) "Name (A–Z)" else "بر اساس نام")
                            ),
                            selected = settings.inboxSortOrder
                        ) { sortMode ->
                            SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                            viewModel.updateSettings { it.copy(inboxSortOrder = sortMode) }
                        }
                    }

                    // Layout & Unread Badge
                    BeuiSettingsSectionHeader(if (isEn) "Layout & Badges" else "چیدمان و نشان خوانده‌نشده")
                    BeuiSettingsGroup {
                        val currentTabStyleObj = HomeTabBarStyle.fromId(settings.tabBarStyle)
                        BeuiNavRow(
                            icon = Icons.Default.ViewCarousel,
                            title = if (isEn) "Tab Bar Animation Style" else "سبک و انیمیشن نوار تب پایین",
                            valueText = if (isEn) currentTabStyleObj.titleEn else currentTabStyleObj.titleFa,
                            onClick = { onSelectCategory(SettingsCategory.TAB_BAR) }
                        )
                        BeuiRowDivider(indented = false)
                        BeuiSliderRow(
                            if (isEn) "Tab Bar Opacity: ${(settings.tabBarOpacity * 100).roundToInt()}%"
                            else "شفافیت نوار تب پایین: ${(settings.tabBarOpacity * 100).roundToInt()}%",
                            settings.tabBarOpacity,
                            0.25f..1.0f
                        ) { v -> viewModel.updateSettings { it.copy(tabBarOpacity = v) } }
                        BeuiRowDivider(indented = false)
                        BeuiSliderRow("${strings.iconSizeTitle}: ${settings.iconSizeDp.roundToInt()}dp", settings.iconSizeDp, 20f..30f) { v ->
                            viewModel.updateSettings { it.copy(iconSizeDp = v) }
                        }
                        BeuiRowDivider(indented = false)
                        BeuiSliderRow("${strings.bubbleCornerTitle}: ${settings.bubbleCornerDp.roundToInt()}dp", settings.bubbleCornerDp, 6f..26f) { v ->
                            viewModel.updateSettings { it.copy(bubbleCornerDp = v) }
                        }
                        BeuiRowDivider(indented = false)
                        BeuiToggleRow(
                            title = strings.showInboxCardTitle,
                            subtitle = strings.showInboxCardSub,
                            checked = settings.showInboxCardBorder,
                            onCheckedChange = { v -> viewModel.updateSettings { it.copy(showInboxCardBorder = v) } }
                        )
                        BeuiRowDivider(indented = false)
                        BeuiSliderRow("${strings.unreadSizeTitle}: ${settings.unreadBadgeSizeSp.roundToInt()}sp", settings.unreadBadgeSizeSp, 11f..22f) { v ->
                            viewModel.updateSettings { it.copy(unreadBadgeSizeSp = v) }
                        }
                        BeuiRowDivider(indented = false)
                        BeuiChipRow(
                            strings.unreadColorTitle,
                            listOf(
                                "PRIMARY" to if (isEn) "Theme" else "رنگ تم",
                                "EMERALD" to if (isEn) "Green" else "سبز",
                                "OCEAN" to if (isEn) "Blue" else "آبی",
                                "ROSE" to if (isEn) "Rose" else "قرمز",
                                "AMBER" to if (isEn) "Gold" else "طلایی",
                                "WHITE" to if (isEn) "White" else "سفید"
                            ),
                            settings.unreadBadgeColor
                        ) { v -> viewModel.updateSettings { it.copy(unreadBadgeColor = v) } }
                    }

                    // Global Glass Marble Magnifier (usable on every screen)
                    BeuiSettingsSectionHeader(if (isEn) "Glass Marble Lens (Everywhere)" else "تیله شیشه‌ای ذره‌بین (قابل استفاده در همه‌جا)")
                    BeuiSettingsGroup {
                        BeuiToggleRow(
                            icon = Icons.Default.LensBlur,
                            title = if (isEn) "Enable Glass Marble" else "فعال‌سازی تیله شیشه‌ای",
                            subtitle = if (isEn) "Roll a liquid-glass magnifier over any screen; double-tap to change zoom or drop at bottom to hide"
                            else "ذره‌بین شیشه‌ای متحرک روی تمام صفحات؛ دوبار لمس برای تغییر بزرگ‌نمایی یا رها کردن در پایین برای بستن",
                            checked = settings.glassMarbleEnabled
                        ) { v -> viewModel.updateSettings { it.copy(glassMarbleEnabled = v) } }
                        if (settings.glassMarbleEnabled) {
                            BeuiRowDivider(indented = false)
                            BeuiSliderRow(
                                if (isEn) "Magnification: ${String.format(Locale.US, "%.2f×", settings.glassMarbleZoom)}"
                                else "بزرگ‌نمایی عدسی: ${String.format(Locale.US, "%.2f×", settings.glassMarbleZoom)}",
                                settings.glassMarbleZoom,
                                1.25f..2.35f
                            ) { v -> viewModel.updateSettings { it.copy(glassMarbleZoom = v) } }
                            BeuiRowDivider(indented = false)
                            BeuiSliderRow(
                                if (isEn) "Marble Size: ${settings.glassMarbleSizeDp.roundToInt()}dp"
                                else "اندازه تیله شیشه‌ای: ${settings.glassMarbleSizeDp.roundToInt()}dp",
                                settings.glassMarbleSizeDp,
                                84f..148f
                            ) { v -> viewModel.updateSettings { it.copy(glassMarbleSizeDp = v) } }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }

                SettingsCategory.COLOR_PALETTES -> {
                    Text(
                        text = if (isEn) "Pick a color palette to restyle the entire app UI. Works seamlessly with both Light and Dark modes."
                        else "با انتخاب هر پالت، کل رنگ‌بندی رابط کاربری در حالت تاریک و روشن به‌صورت هماهنگ تغییر می‌کند.",
                        color = BeuiSettingsTokens.secondaryInk(),
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(start = 2.dp, bottom = 14.dp)
                    )

                    BeuiAppearancePreviewCard(
                        appTitle = appDisplayName,
                        accentKey = settings.accentColor,
                        isEnglish = isEn,
                        bubbleCornerDp = settings.bubbleCornerDp,
                        smartFilterEnabled = settings.smartFilterEnabled,
                        onToggleSmartFilter = { v -> viewModel.updateSettings { it.copy(smartFilterEnabled = v) } }
                    )

                    BeuiSettingsSectionHeader(if (isEn) "Mode (Light / Dark)" else "حالت نمایش (روشن / تاریک)")
                    BeuiThemeSegmentedBar(
                        selectedTheme = settings.themeMode,
                        accentKey = settings.accentColor,
                        isEnglish = isEn,
                        onSelect = { v -> viewModel.updateSettings { it.copy(themeMode = v) } }
                    )

                    BeuiSettingsSectionHeader(if (isEn) "Color Palettes" else "پالت‌های رنگی (۲۰ پالت)")
                    BeuiColorPaletteGrid(
                        selectedPaletteId = settings.colorPalette,
                        isEnglish = isEn,
                        onSelect = { pid ->
                            SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                            viewModel.updateSettings { it.copy(colorPalette = pid) }
                        }
                    )

                    Spacer(Modifier.height(24.dp))
                }

                SettingsCategory.TAB_BAR -> {
                    var previewActiveKey by remember { mutableStateOf("ALL") }
                    var previewDark by remember(isDark) { mutableStateOf(isDark) }
                    var previewCollapsed by remember { mutableStateOf(false) }
                    val previewItems = remember(isEn, settings.tabBarIconPack) {
                        buildHomeTabBarItems(settings.tabBarIconPack, isEn)
                    }
                    val currentStyle = HomeTabBarStyle.fromId(settings.tabBarStyle)

                    Text(
                        text = if (isEn) "Tap the tabs below to preview each animation live on your bar."
                        else "روی آیکون‌های پیش‌نمایش بزنید تا انیمیشن هر سبک را زنده ببینید.",
                        color = BeuiSettingsTokens.secondaryInk(),
                        fontSize = 13.5.sp,
                        modifier = Modifier.padding(start = 2.dp, bottom = 12.dp)
                    )

                    // Interactive Live Preview Stage
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = if (previewDark) Color(0xFF0E1019) else Color(0xFFEFF2F8),
                        border = BorderStroke(0.9.dp, BeuiSettingsTokens.cardBorder()),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp, bottom = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isEn) "LIVE PREVIEW" else "پیش‌نمایش زنده",
                                    color = BeuiSettingsTokens.secondaryInk(),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.8.sp
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color(0xFF0A84FF).copy(alpha = 0.16f))
                                        .padding(horizontal = 10.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = if (isEn) currentStyle.titleEn else "${currentStyle.titleFa} · ${currentStyle.titleEn}",
                                        color = Color(0xFF38BDF8),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            AdaptiveHomeTabBar(
                                styleId = settings.tabBarStyle,
                                items = previewItems,
                                activeKey = previewActiveKey,
                                barOpacity = settings.tabBarOpacity,
                                isDarkTheme = previewDark,
                                isEnglish = isEn,
                                isCollapsed = previewCollapsed,
                                monochromeGlass = settings.tabBarGlassMonochrome,
                                hasUnreadBadge = true,
                                onNewMessage = {
                                    SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                    previewCollapsed = !previewCollapsed
                                },
                                onToggleTheme = {
                                    SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                    previewDark = !previewDark
                                },
                                onSelect = { k ->
                                    SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                    previewActiveKey = k
                                }
                            )
                        }
                    }

                    BeuiSettingsSectionHeader(if (isEn) "Choose Tab Bar Style" else "انتخاب سبک نوار تب پایین")

                    BeuiSettingsGroup {
                        HomeTabBarStyle.entries.forEachIndexed { idx, styleOption ->
                            val isSelected = settings.tabBarStyle == styleOption.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (isSelected) Color(0xFF0A84FF).copy(alpha = 0.10f)
                                        else Color.Transparent
                                    )
                                    .clickable {
                                        SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                        viewModel.updateSettings { it.copy(tabBarStyle = styleOption.id) }
                                        // Advance preview tab automatically so user sees the animation immediately
                                        val nextIdx = (previewItems.indexOfFirst { it.key == previewActiveKey } + 1) % previewItems.size
                                        previewActiveKey = previewItems[nextIdx].key
                                    }
                                    .padding(horizontal = 14.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isSelected) Color(0xFF0A84FF)
                                            else BeuiSettingsTokens.iconBadgeBg()
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        color = if (isSelected) Color.White else BeuiSettingsTokens.primaryInk(),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (isEn) styleOption.titleEn else styleOption.titleFa,
                                            color = BeuiSettingsTokens.primaryInk(),
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (!isEn) {
                                            Text(
                                                text = styleOption.titleEn,
                                                color = BeuiSettingsTokens.secondaryInk(),
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = if (isEn) styleOption.descEn else styleOption.descFa,
                                        color = BeuiSettingsTokens.secondaryInk(),
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF0A84FF)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                            if (idx < HomeTabBarStyle.entries.lastIndex) {
                                BeuiRowDivider()
                            }
                        }
                    }

                    BeuiSettingsSectionHeader(if (isEn) "beUI Tab Bar Icon Styles (9 Packs)" else "کتابخانه آیکون‌های نوار تب (۹ استایل beUI)")
                    BeuiSettingsGroup {
                        HomeTabBarIconPack.entries.forEachIndexed { idx, packOption ->
                            val isPackSelected = HomeTabBarIconPack.fromId(settings.tabBarIconPack) == packOption
                            val packPreviewIcons = remember(packOption.id, isEn) {
                                buildHomeTabBarItems(packOption.id, isEn)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (isPackSelected) LocalAppPaletteTokens.current.accent.copy(alpha = 0.10f)
                                        else Color.Transparent
                                    )
                                    .clickable {
                                        SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                        viewModel.updateSettings { it.copy(tabBarIconPack = packOption.id) }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = if (isEn) packOption.titleEn else packOption.titleFa,
                                            color = BeuiSettingsTokens.primaryInk(),
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (!isEn) {
                                            Text(text = packOption.titleEn, color = BeuiSettingsTokens.secondaryInk(), fontSize = 11.sp)
                                        }
                                    }
                                    Text(
                                        text = if (isEn) packOption.descEn else packOption.descFa,
                                        color = BeuiSettingsTokens.secondaryInk(),
                                        fontSize = 11.5.sp,
                                        lineHeight = 16.sp
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        packPreviewIcons.forEach { tabItem ->
                                            BeuiTabBarGlyph(
                                                item = tabItem,
                                                tint = if (isPackSelected) LocalAppPaletteTokens.current.accent else BeuiSettingsTokens.primaryInk().copy(alpha = 0.80f),
                                                isSelected = isPackSelected,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                                if (isPackSelected) {
                                    Box(
                                        modifier = Modifier.size(24.dp).clip(CircleShape).background(LocalAppPaletteTokens.current.accent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Check, null, tint = LocalAppPaletteTokens.current.onAccent, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                            if (idx < HomeTabBarIconPack.entries.lastIndex) BeuiRowDivider()
                        }
                    }

                    if (HomeTabBarStyle.fromId(settings.tabBarStyle) == HomeTabBarStyle.GLASS_DUAL_DOCK) {
                        BeuiSettingsSectionHeader(if (isEn) "Glass Dual Dock Behavior" else "تنظیمات داک شیشه‌ای دوردیفه")
                        BeuiSettingsGroup {
                            BeuiToggleRow(
                                icon = Icons.Default.UnfoldLess,
                                title = if (isEn) "Smart Collapse on Scroll" else "جمع‌شدن هوشمند حین اسکرول",
                                subtitle = if (isEn) "Hide bottom action row while scrolling down to show more messages" else "ردیف پیام جدید و سوییچ تم هنگام اسکرول به پایین نرم جمع می‌شود تا فضای بیشتری باز شود",
                                checked = settings.tabBarAutoCollapseOnScroll
                            ) { v -> viewModel.updateSettings { it.copy(tabBarAutoCollapseOnScroll = v) } }
                            BeuiRowDivider()
                            BeuiToggleRow(
                                icon = Icons.Default.Contrast,
                                title = if (isEn) "Monochrome Glass Pill" else "کپسول مونوکروم (سیاه / سفید خالص)",
                                subtitle = if (isEn) "High-contrast black/white capsule; turn off to use your app color palette" else "استایل مشکی/سفید شیشه‌ای؛ در صورت خاموش بودن از رنگ پالت برنامه استفاده می‌شود",
                                checked = settings.tabBarGlassMonochrome
                            ) { v -> viewModel.updateSettings { it.copy(tabBarGlassMonochrome = v) } }
                        }
                    }

                    BeuiSettingsSectionHeader(if (isEn) "Opacity" else "شفافیت نوار تب")
                    BeuiSettingsGroup {
                        BeuiSliderRow(
                            if (isEn) "Tab Bar Opacity: ${(settings.tabBarOpacity * 100).roundToInt()}%"
                            else "شفافیت نوار تب پایین: ${(settings.tabBarOpacity * 100).roundToInt()}%",
                            settings.tabBarOpacity,
                            0.25f..1.0f
                        ) { v -> viewModel.updateSettings { it.copy(tabBarOpacity = v) } }
                    }
                    Spacer(Modifier.height(24.dp))
                }

                SettingsCategory.PLATEN_MODE -> {
                    Text(
                        text = if (isEn) {
                            "Transform your chat screen into a tactile mechanical typewriter with a sliding reading lamp and crisp keystroke clicks."
                        } else {
                            "صفحه چت را به یک ماشین تحریر مکانیکی با چراغ مطالعه متحرک روی ارابه و صدای واقعی کلیدها و زنگ ارسال تبدیل کنید."
                        },
                        color = BeuiSettingsTokens.secondaryInk(),
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(start = 2.dp, bottom = 14.dp)
                    )

                    PlatenLivePreviewStage(
                        isDarkTheme = isDark,
                        isEnglish = isEn,
                        lampOn = settings.platenLampOn,
                        onToggleLamp = {
                            viewModel.updateSettings { it.copy(platenLampOn = !it.platenLampOn) }
                        },
                        showMechanicalKeyboard = settings.platenMechanicalKeyboard
                    )

                    BeuiSettingsSectionHeader(if (isEn) "Platen Controls" else "تنظیمات Platen Type Mode")
                    BeuiSettingsGroup {
                        BeuiToggleRow(
                            icon = Icons.Default.Keyboard,
                            title = if (isEn) "Enable Platen Type Mode" else "فعال‌سازی Platen Type Mode",
                            subtitle = if (isEn) "Use the mechanical typewriter deck in all conversations" else "استفاده از حالت ماشین تحریر و چراغ مطالعه در صفحه گفتگوها",
                            checked = settings.platenTypeMode
                        ) { enabled ->
                            viewModel.updateSettings { it.copy(platenTypeMode = enabled) }
                            SoundEffectsManager.play(
                                context,
                                if (enabled) AmessagesSound.PLATEN_BELL_DING else AmessagesSound.TOGGLE_OFF,
                                forcePreview = true
                            )
                        }
                        BeuiRowDivider()
                        BeuiToggleRow(
                            icon = Icons.Default.Lightbulb,
                            title = if (isEn) "Carriage Reading Lamp" else "چراغ مطالعه روی ارابه",
                            subtitle = if (isEn) "Warm spotlight cone illuminating your active typing line" else "نور گرم موضعی برای روشن کردن خط تایپ در تاریکی",
                            checked = settings.platenLampOn
                        ) { on ->
                            viewModel.updateSettings { it.copy(platenLampOn = on) }
                            SoundEffectsManager.play(context, AmessagesSound.PLATEN_LAMP_SWITCH, forcePreview = true)
                        }
                        BeuiRowDivider()
                        BeuiToggleRow(
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            title = if (isEn) "Mechanical Typewriter Sounds" else "صدای مکانیکی کلیدها و زنگ ارسال",
                            subtitle = if (isEn) "Offline key clacks, spacebar thump, lamp click & bell ding" else "صدای آفلاین کلیدهای ماشین تحریر، سوییچ چراغ و زنگ ارسال",
                            checked = settings.platenSoundsEnabled
                        ) { on ->
                            viewModel.updateSettings { it.copy(platenSoundsEnabled = on) }
                            if (on) SoundEffectsManager.play(context, AmessagesSound.PLATEN_KEY_CLICK, forcePreview = true)
                        }
                        BeuiRowDivider()
                        BeuiToggleRow(
                            icon = Icons.Default.KeyboardAlt,
                            title = if (isEn) "Vintage Mechanical Keyboard" else "کیبورد مکانیکی کلاسیک ماشین تحریر",
                            subtitle = if (isEn) "Round chrome-rimmed keys with moving typebar hammers (FA & EN)" else "کلیدهای دایره‌ای فلزی با چکش‌های متحرک، کلید پاک‌کن قرمز و پشتیبانی فارسی و انگلیسی",
                            checked = settings.platenMechanicalKeyboard
                        ) { on ->
                            viewModel.updateSettings { it.copy(platenMechanicalKeyboard = on) }
                            SoundEffectsManager.play(
                                context,
                                if (on) AmessagesSound.PLATEN_KEY_CLICK else AmessagesSound.TOGGLE_OFF,
                                forcePreview = true
                            )
                        }
                    }

                    Spacer(Modifier.height(24.dp))
                }

                SettingsCategory.WALLPAPER_BUBBLES -> {
                    BeuiSettingsSectionHeader(strings.chatBgModeTitle)
                    BeuiSettingsGroup {
                        val patterns = listOf(
                            "GEOMETRIC" to if (isEn) "Persian Lattice" else "اسلیمی هندسی",
                            "DOODLE" to if (isEn) "Chat Doodle" else "طرح گفتگو",
                            "AURORA" to if (isEn) "Aurora 2026" else "شفق مدرن",
                            "TOPO" to if (isEn) "Waves" else "امواج توپو",
                            "GRID" to if (isEn) "Minimal Dots" else "نقطه‌ای مینیمال",
                            "NONE" to if (isEn) "Plain Solid" else "ساده"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            patterns.forEach { (key, label) ->
                                val selected = settings.chatBgMode == key
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(100.dp)
                                        .clickable { viewModel.updateSettings { it.copy(chatBgMode = key) } }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 100.dp, height = 126.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) BeuiSettingsTokens.activeBlue else BeuiSettingsTokens.cardBorder(),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                    ) {
                                        ChatPatternBackground(
                                            patternKey = key,
                                            isDark = isDark,
                                            accentColor = MaterialTheme.colorScheme.primary
                                        )
                                        if (selected) {
                                            Icon(
                                                Icons.Default.CheckCircle,
                                                null,
                                                tint = BeuiSettingsTokens.activeBlue,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(6.dp)
                                                    .size(20.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        label,
                                        color = BeuiSettingsTokens.primaryInk(),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        BeuiRowDivider(indented = false)
                        BeuiNavRow(
                            icon = Icons.Default.Image,
                            title = strings.pickFromGallery,
                            onClick = { galleryPicker.launch(arrayOf("image/*")) }
                        )
                    }

                    BeuiSettingsSectionHeader(if (isEn) "Message Bubbles" else "رنگ حباب‌های گفتگو")
                    BeuiSettingsGroup {
                        val bubbleColorOpts = listOf(
                            "PEACH" to if (isEn) "Peach" else "هلویی",
                            "EMERALD" to if (isEn) "Emerald" else "زمردی",
                            "OCEAN" to if (isEn) "Ocean" else "اقیانوسی",
                            "VIOLET" to if (isEn) "Violet" else "بنفش",
                            "ROSE" to if (isEn) "Rose" else "یاقوتی"
                        )
                        BeuiChipRow(strings.sentBubbleColorTitle, bubbleColorOpts, settings.sentBubbleColor) { v ->
                            viewModel.updateSettings { it.copy(sentBubbleColor = v) }
                        }
                        BeuiRowDivider(indented = false)
                        BeuiChipRow(
                            strings.receivedBubbleColorTitle,
                            listOf(
                                "DARK_SURFACE" to if (isEn) "Default" else "پیش‌فرض",
                                "SLATE" to if (isEn) "Slate" else "سرمه‌ای تیره",
                                "WARM_GRAY" to if (isEn) "Warm" else "خاکستری گرم"
                            ),
                            settings.receivedBubbleColor
                        ) { v -> viewModel.updateSettings { it.copy(receivedBubbleColor = v) } }
                    }
                    Spacer(Modifier.height(24.dp))
                }

                SettingsCategory.VOICE_TYPING -> {
                    BeuiSettingsSectionHeader(if (isEn) "Voice Typing" else "تایپ صوتی")
                    BeuiSettingsGroup {
                        BeuiChipRow(
                            strings.voiceLangTitle,
                            listOf(
                                "fa-IR" to "فارسی (ایران)",
                                "en-US" to "English (US)",
                                "ar-SA" to "العربية",
                                "tr-TR" to "Türkçe",
                                "de-DE" to "Deutsch",
                                "fr-FR" to "Français"
                            ),
                            settings.voiceTypingLanguage
                        ) { v -> viewModel.updateSettings { it.copy(voiceTypingLanguage = v) } }
                        BeuiRowDivider(indented = false)
                        BeuiToggleRow(title = strings.voiceAutoSpaceTitle, checked = settings.voiceTypingAutoSpace) { v ->
                            viewModel.updateSettings { it.copy(voiceTypingAutoSpace = v) }
                        }
                        BeuiRowDivider(indented = false)
                        BeuiToggleRow(title = strings.voiceOrbTitle, checked = settings.voiceOrbEnabled) { v ->
                            viewModel.updateSettings { it.copy(voiceOrbEnabled = v) }
                        }
                        BeuiRowDivider(indented = false)
                        BeuiChipRow(
                            strings.voiceRingStyleTitle,
                            listOf(
                                "RIBBON_RING" to "Ribbon Ring",
                                "MONO_GLOBE" to "Mono Globe",
                                "EMOTION_SPECTRUM" to "Emotion Spectrum",
                                "SONAR_ORB" to "Sonar Orb"
                            ),
                            settings.voiceRingStyle
                        ) { v -> viewModel.updateSettings { it.copy(voiceRingStyle = v) } }
                        BeuiRowDivider(indented = false)
                        BeuiChipRow(
                            strings.voiceBeamColorTitle,
                            listOf(
                                "COLORFUL" to "Colorful",
                                "OCEAN" to "Ocean",
                                "SUNSET" to "Sunset",
                                "FOREST" to "Forest",
                                "CANDY" to "Candy",
                                "ICE" to "Ice",
                                "GOLD" to "Gold",
                                "MONO" to "Mono"
                            ),
                            settings.voiceBeamVariant
                        ) { v -> viewModel.updateSettings { it.copy(voiceBeamVariant = v) } }
                        BeuiRowDivider(indented = false)
                        BeuiToggleRow(title = strings.voicePositionTitle, checked = settings.voicePositionEnabled) { v ->
                            viewModel.updateSettings { it.copy(voicePositionEnabled = v) }
                        }
                    }

                    BeuiSettingsSectionHeader(if (isEn) "Border Beam & Inner Glow" else "افکت‌های نوری و درخشش")
                    BeuiSettingsGroup {
                        BeuiToggleRow(title = strings.borderBeamTitle, checked = settings.borderBeamEnabled) { v ->
                            viewModel.updateSettings { it.copy(borderBeamEnabled = v) }
                        }
                        BeuiRowDivider(indented = false)
                        BeuiChipRow(
                            strings.borderBeamStyleTitle,
                            listOf(
                                "SWEEP" to if (isEn) "Sweep" else "چرخشی",
                                "DUAL" to if (isEn) "Dual Beam" else "دوبل",
                                "PULSE" to if (isEn) "Pulse" else "تپشی",
                                "DASHED" to if (isEn) "Dashed" else "خط‌چین متحرک",
                                "RAINBOW_FLOW" to if (isEn) "Flow" else "جریان پیوسته"
                            ),
                            settings.borderBeamStyle
                        ) { v -> viewModel.updateSettings { it.copy(borderBeamStyle = v) } }
                        BeuiRowDivider(indented = false)
                        BeuiChipRow(
                            strings.borderBeamVariantTitle,
                            listOf(
                                "COLORFUL" to if (isEn) "Colorful" else "رنگارنگ",
                                "OCEAN" to if (isEn) "Ocean" else "اقیانوسی",
                                "SUNSET" to if (isEn) "Sunset" else "غروب",
                                "MONO" to if (isEn) "Mono" else "تک‌رنگ"
                            ),
                            settings.borderBeamVariant
                        ) { v -> viewModel.updateSettings { it.copy(borderBeamVariant = v) } }
                        BeuiRowDivider(indented = false)
                        BeuiToggleRow(title = strings.innerGlowTitle, checked = settings.innerGlowEnabled) { v ->
                            viewModel.updateSettings { it.copy(innerGlowEnabled = v) }
                        }
                        BeuiRowDivider(indented = false)
                        BeuiChipRow(
                            strings.innerGlowStyleTitle,
                            listOf(
                                "AURORA" to if (isEn) "Aurora" else "شفق",
                                "SHIMMER" to if (isEn) "Shimmer" else "درخشش مورب",
                                "WAVE" to if (isEn) "Wave" else "موج مایع",
                                "PARTICLES" to if (isEn) "Particles" else "ذرات نوری",
                                "NONE" to if (isEn) "Off" else "خاموش"
                            ),
                            settings.innerGlowStyle
                        ) { v -> viewModel.updateSettings { it.copy(innerGlowStyle = v) } }
                    }
                    Spacer(Modifier.height(24.dp))
                }

                SettingsCategory.NOTIFICATIONS -> {
                    var showOverlayNoticeDialog by remember { mutableStateOf(false) }
                    val hasOverlayPerm = remember(settings.popupOnIncomingSms, settings.popupStyle, showOverlayNoticeDialog) {
                        NotificationHelper.canDrawOverlays(context)
                    }
                    val activeKindsCount = listOf(
                        settings.notificationDirectReplyEnabled,
                        settings.notificationShowOtpAction,
                        settings.notificationSound,
                        settings.notificationVibrate,
                        settings.popupOnIncomingSms
                    ).count { it }

                    val filterDisplay = when (settings.notifFilterMode) {
                        "BANK_ONLY" -> if (isEn) "Banks & OTP" else "بانک‌ها و رمز پویا"
                        "SELECTED_CONTACTS" -> if (isEn) "Selected" else "مخاطبین انتخابی"
                        "NONE" -> if (isEn) "Muted" else "خاموش"
                        else -> if (isEn) "All" else "همه"
                    }

                    // Dynamic live subtitle matching "4 kinds on..." / "Everything's paused for now." in video 3.mp4
                    Text(
                        text = if (!settings.notificationsEnabled) {
                            if (isEn) "Everything's paused for now." else "همه اعلان‌ها فعلاً متوقف شده‌اند."
                        } else {
                            if (isEn) "$activeKindsCount active · Filter: $filterDisplay"
                            else "$activeKindsCount قابلیت فعال · فیلتر: $filterDisplay"
                        },
                        color = BeuiSettingsTokens.secondaryInk(),
                        fontSize = 13.5.sp,
                        modifier = Modifier.padding(start = 2.dp, bottom = 14.dp)
                    )

                    // Live stacked notification preview card
                    BeuiNotificationPreviewCard(
                        enabled = settings.notificationsEnabled,
                        hideBody = settings.notificationPrivacyHideBody,
                        otpAction = settings.notificationShowOtpAction,
                        directReply = settings.notificationDirectReplyEnabled,
                        popupEnabled = settings.popupOnIncomingSms,
                        sound = settings.notificationSound,
                        vibrate = settings.notificationVibrate,
                        filterLabel = filterDisplay,
                        isEnglish = isEn
                    )

                    Spacer(Modifier.height(14.dp))

                    // Standalone master switch card ("Allow notifications")
                    BeuiSettingsGroup {
                        BeuiToggleRow(
                            title = if (isEn) "Allow notifications" else "اجازه نمایش اعلان‌ها",
                            checked = settings.notificationsEnabled,
                            onCheckedChange = { v -> viewModel.updateSettings { it.copy(notificationsEnabled = v) } }
                        )
                    }

                    // Dim all lower groups smoothly when notifications are paused (matching video 3.mp4)
                    val controlsAlpha by animateFloatAsState(
                        targetValue = if (settings.notificationsEnabled) 1f else 0.42f,
                        animationSpec = tween(220),
                        label = "notif_controls_alpha"
                    )

                    Column(modifier = Modifier.alpha(controlsAlpha)) {
                        BeuiSettingsSectionHeader(if (isEn) "What you hear about" else "نوار اعلان و محتوا")
                        BeuiSettingsGroup {
                            BeuiToggleRow(
                                icon = Icons.AutoMirrored.Filled.Reply,
                                title = if (isEn) "Direct Reply" else "پاسخ مستقیم در نوار اعلان",
                                subtitle = if (isEn) "Reply directly from the notification bar" else "ارسال پاسخ بدون باز کردن برنامه",
                                checked = settings.notificationDirectReplyEnabled
                            ) { v -> viewModel.updateSettings { it.copy(notificationDirectReplyEnabled = v) } }
                            BeuiRowDivider()
                            BeuiToggleRow(
                                icon = Icons.Default.Key,
                                title = strings.notifOtpTitle,
                                subtitle = if (isEn) "One-tap copy for verification codes" else "دکمه کپی فوری رمزهای پویا و تایید",
                                checked = settings.notificationShowOtpAction
                            ) { v -> viewModel.updateSettings { it.copy(notificationShowOtpAction = v) } }
                            BeuiRowDivider()
                            BeuiToggleRow(
                                icon = Icons.Default.VisibilityOff,
                                title = strings.notifHideBodyTitle,
                                subtitle = if (isEn) "Keep message text private on screen" else "مخفی کردن متن پیام در اعلان‌ها",
                                checked = settings.notificationPrivacyHideBody
                            ) { v -> viewModel.updateSettings { it.copy(notificationPrivacyHideBody = v) } }
                            BeuiRowDivider()
                            BeuiToggleRow(
                                icon = Icons.AutoMirrored.Filled.VolumeUp,
                                title = strings.notifSoundTitle,
                                subtitle = if (isEn) "Play alert tone on incoming SMS" else "پخش صدای هشدار هنگام دریافت پیامک",
                                checked = settings.notificationSound
                            ) { v -> viewModel.updateSettings { it.copy(notificationSound = v) } }
                            BeuiRowDivider()
                            BeuiToggleRow(
                                icon = Icons.Default.Vibration,
                                title = strings.notifVibrateTitle,
                                subtitle = if (isEn) "Vibrate device on new messages" else "لرزش گوشی هنگام دریافت پیامک جدید",
                                checked = settings.notificationVibrate
                            ) { v -> viewModel.updateSettings { it.copy(notificationVibrate = v) } }
                        }

                        BeuiSettingsSectionHeader(if (isEn) "Lock Screen Notifications" else "نوتیفیکیشن روی صفحه قفل")
                        BeuiSettingsGroup {
                            BeuiChipRow(
                                title = if (isEn) "Lock Screen Display Mode" else "حالت نمایش روی صفحه قفل",
                                options = listOf(
                                    "FULL" to (if (isEn) "Full Message" else "نمایش کامل"),
                                    "SENDER_ONLY" to (if (isEn) "Sender Only" else "فقط نام مخاطب"),
                                    "MINIMAL" to (if (isEn) "New Msg Only" else "فقط پیام جدید"),
                                    "HIDDEN" to (if (isEn) "Disabled" else "غیرفعال")
                                ),
                                selected = settings.lockScreenNotifMode
                            ) { mode ->
                                viewModel.updateSettings { it.copy(lockScreenNotifMode = mode) }
                            }
                            BeuiRowDivider(indented = false)
                            Text(
                                text = when (settings.lockScreenNotifMode) {
                                    "SENDER_ONLY" -> if (isEn) "Shows contact name on lock screen; message body stays hidden until unlocked. Supports native swipe & expand."
                                    else "روی صفحه قفل فقط نام فرستنده نمایش داده می‌شود و متن پیام مخفی می‌ماند (قابل گسترش و سوایپ)."
                                    "MINIMAL" -> if (isEn) "Only notifies that a new message arrived without showing sender or content on lock screen."
                                    else "روی صفحه قفل فقط اطلاع می‌دهد یک پیام جدید رسیده است (بدون نام مخاطب و متن)."
                                    "HIDDEN" -> if (isEn) "Completely hides notifications while the screen is locked."
                                    else "نمایش نوتیفیکیشن روی صفحه قفل به‌طور کامل غیرفعال می‌شود."
                                    else -> if (isEn) "Shows sender, message & quick actions on lock screen with native expand & swipe to dismiss."
                                    else "نمایش کامل پیام همراه با قابلیت گسترش، پاسخ سریع و حذف با سوایپ به چپ و راست روی صفحه قفل."
                                },
                                color = BeuiSettingsTokens.secondaryInk(),
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }

                        val activeAlertMode = NotificationHelper.resolveEffectivePopupMode(settings)
                        val isOverlayMode = activeAlertMode == "MASCOT_ISLAND" || activeAlertMode == "CLASSIC"

                        BeuiSettingsSectionHeader(if (isEn) "Outside-App Alert & Popup Style" else "نحوه نمایش پیام جدید خارج از برنامه")
                        BeuiSettingsGroup {
                            BeuiChipRow(
                                title = if (isEn) "Choose One Alert Mode (No Overlap)" else "انتخاب حالت نمایش (بدون تداخل)",
                                options = listOf(
                                    "SYSTEM_BANNER" to (if (isEn) "System Banner" else "بنر استاندارد سیستم"),
                                    "MASCOT_ISLAND" to (if (isEn) "Cute Mascot" else "آواتار بامزه (جزیره)"),
                                    "CLASSIC" to (if (isEn) "Classic Popup" else "پاپ‌آپ کلاسیک / شناور"),
                                    "SHADE_ONLY" to (if (isEn) "Shade Only" else "فقط در نوار اعلان")
                                ),
                                selected = activeAlertMode
                            ) { mode ->
                                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                val wantsOverlay = mode == "MASCOT_ISLAND" || mode == "CLASSIC"
                                val switchingToOverlay = wantsOverlay && mode != activeAlertMode
                                viewModel.updateSettings {
                                    it.copy(
                                        popupStyle = mode,
                                        popupOnIncomingSms = wantsOverlay
                                    )
                                }
                                if (switchingToOverlay || (wantsOverlay && !NotificationHelper.canDrawOverlays(context))) {
                                    showOverlayNoticeDialog = true
                                }
                            }
                            BeuiRowDivider(indented = false)
                            Text(
                                text = when (activeAlertMode) {
                                    "MASCOT_ISLAND" -> if (isEn) {
                                        "Waves from your selfie camera without duplicate system banners. Tap to reply (watches you type & jumps on send), hold & drag a message into its open mouth to eat & delete it, or poke it repeatedly!"
                                    } else {
                                        "اطراف دوربین سلفی دست تکان می‌دهد (بدون بنر مزاحم سیستم). با لمس باز می‌شود، موقع تایپ نگاهت می‌کند و با ارسال می‌پرد؛ اگر پیام را نگه داری و بکشی توی دهنش، دهنش باز می‌شود و آن را می‌خورد و حذف می‌کند! با چند ضربه پشت‌سرهم هم عصبانی و گیج می‌شود."
                                    }
                                    "CLASSIC" -> if (isEn) {
                                        "Shows the classic floating quick-reply card or draggable bubble without duplicate system banners."
                                    } else {
                                        "کارت پاسخ سریع کلاسیک یا آیکون شناور دایره‌ای بدون تداخل با بنر سیستم نمایش داده می‌شود."
                                    }
                                    "SHADE_ONLY" -> if (isEn) {
                                        "No floating banner or popup — new messages stay quietly in the top notification shade."
                                    } else {
                                        "بدون هیچ پاپ‌آپ یا بنر شناوری؛ پیام‌های جدید فقط در نوار اعلان بالای گوشی قرار می‌گیرند."
                                    }
                                    else -> if (isEn) {
                                        "Uses Android / HyperOS native floating banner at the top of the screen with Mark as Read & Reply."
                                    } else {
                                        "از بنر استاندارد بالای صفحه خود گوشی (Floating notification) همراه با دکمه پاسخ و خوانده شد استفاده می‌کند."
                                    }
                                },
                                color = BeuiSettingsTokens.secondaryInk(),
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )

                            if (activeAlertMode == "MASCOT_ISLAND") {
                                BeuiRowDivider(indented = false)
                                BeuiChipRow(
                                    title = if (isEn) "Mascot Position" else "محل ظاهر شدن آواتار",
                                    options = listOf(
                                        "TOP_CENTER" to (if (isEn) "Selfie Camera" else "اطراف دوربین سلفی"),
                                        "TOP_RIGHT" to (if (isEn) "Top Right" else "بالا راست"),
                                        "TOP_LEFT" to (if (isEn) "Top Left" else "بالا چپ"),
                                        "FLOATING" to (if (isEn) "Floating Drag" else "شناور (قابل جابه‌جایی)")
                                    ),
                                    selected = settings.popupMascotPosition
                                ) { pos ->
                                    SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                    viewModel.updateSettings { it.copy(popupMascotPosition = pos) }
                                }
                            } else if (activeAlertMode == "CLASSIC") {
                                BeuiRowDivider()
                                BeuiToggleRow(
                                    icon = Icons.Default.ChatBubbleOutline,
                                    title = if (isEn) "Start as Floating Icon" else "شروع با آیکون شناور (دایره‌ای)",
                                    subtitle = if (isEn) "Show a draggable floating icon first; tap to expand & reply" else "ابتدا آیکون شناور نمایش داده شود و با لمس آن پنجره پاسخ باز شود",
                                    checked = settings.floatingBubbleIconEnabled
                                ) { v -> viewModel.updateSettings { it.copy(floatingBubbleIconEnabled = v) } }
                            }

                            if (isOverlayMode) {
                                BeuiRowDivider()
                                BeuiNavRow(
                                    icon = if (hasOverlayPerm) Icons.Default.CheckCircle else Icons.Default.Layers,
                                    title = if (hasOverlayPerm) {
                                        if (isEn) "Display Over Apps: Granted" else "مجوز نمایش روی برنامه‌ها: فعال"
                                    } else {
                                        if (isEn) "Grant Display Over Apps" else "فعال‌سازی مجوز نمایش روی برنامه‌ها"
                                    },
                                    onClick = { NotificationHelper.openOverlayPermissionSettings(context) }
                                )
                                BeuiRowDivider()
                                BeuiNavRow(
                                    icon = Icons.Default.PlayArrow,
                                    title = if (activeAlertMode == "MASCOT_ISLAND") {
                                        if (isEn) "Test Cute Mascot Island" else "تست آواتار بامزه (جزیره هوشمند)"
                                    } else {
                                        if (isEn) "Test Classic Floating Popup" else "تست پاپ‌آپ کلاسیک و آیکون شناور"
                                    },
                                    onClick = {
                                        if (NotificationHelper.canDrawOverlays(context)) {
                                            if (activeAlertMode == "MASCOT_ISLAND") {
                                                FloatingSmsOverlayService.showDemoStack(
                                                    context = context,
                                                    popupStyle = activeAlertMode,
                                                    mascotPosition = settings.popupMascotPosition
                                                )
                                            } else {
                                                FloatingSmsOverlayService.show(
                                                    context = context,
                                                    address = "Amessages",
                                                    displayName = if (isEn) "Amessages Test" else "تست Amessages",
                                                    body = if (isEn) "Tap here to reply without leaving your current app! Code: 48291" else "می‌توانید همین‌جا پاسخ دهید یا آن را به آیکون شناور تبدیل کنید! کد: 48291",
                                                    startAsBubble = settings.floatingBubbleIconEnabled,
                                                    popupStyle = activeAlertMode,
                                                    mascotPosition = settings.popupMascotPosition
                                                )
                                            }
                                        } else {
                                            Toast.makeText(
                                                context,
                                                if (isEn) "Please enable Display Over Other Apps first" else "ابتدا مجوز نمایش روی برنامه‌ها را فعال کنید",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            NotificationHelper.openOverlayPermissionSettings(context)
                                        }
                                    }
                                )
                                BeuiRowDivider()
                                BeuiNavRow(
                                    icon = Icons.Default.Info,
                                    title = if (isEn) "About \"Displaying Over Apps\" Notice" else "راهنمای اعلان سیستمی «نمایش روی برنامه‌ها»",
                                    valueText = if (isEn) "Guide" else "راهنما",
                                    onClick = {
                                        SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                        showOverlayNoticeDialog = true
                                    }
                                )
                            }
                        }

                        if (showOverlayNoticeDialog) {
                            OverlaySystemNoticeDialog(
                                isEnglish = isEn,
                                isMascotMode = activeAlertMode == "MASCOT_ISLAND",
                                hasOverlayPermission = hasOverlayPerm,
                                onOpenOverlayPermission = {
                                    showOverlayNoticeDialog = false
                                    NotificationHelper.openOverlayPermissionSettings(context)
                                },
                                onDismiss = { showOverlayNoticeDialog = false }
                            )
                        }

                        BeuiSettingsSectionHeader(if (isEn) "Deliver by" else "فیلتر و نحوه تحویل")
                        BeuiSettingsGroup {
                            BeuiChipRow(
                                strings.notifFilterModeTitle,
                                listOf(
                                    "ALL" to if (isEn) "All" else "همه",
                                    "BANK_ONLY" to if (isEn) "Banks & OTP Only" else "فقط بانک‌ها و رمز پویا",
                                    "SELECTED_CONTACTS" to if (isEn) "Selected Only" else "مخاطبین انتخابی",
                                    "NONE" to if (isEn) "Off" else "خاموش"
                                ),
                                settings.notifFilterMode
                            ) { v -> viewModel.updateSettings { it.copy(notifFilterMode = v) } }
                            BeuiRowDivider(indented = false)
                            BeuiChipRow(
                                strings.bubblesModeTitle,
                                listOf(
                                    "SELECTED" to if (isEn) "Selected Contacts" else "مخاطبین انتخابی",
                                    "ALL" to if (isEn) "All" else "همه",
                                    "NONE" to if (isEn) "Off" else "خاموش"
                                ),
                                settings.bubblesMode
                            ) { v -> viewModel.updateSettings { it.copy(bubblesMode = v) } }
                            BeuiRowDivider(indented = false)
                            BeuiNavRow(
                                icon = Icons.Default.Notifications,
                                title = strings.openSystemNotifBtn,
                                onClick = { NotificationHelper.openSystemNotificationSettings(context) }
                            )
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }

                SettingsCategory.CALENDAR -> {
                    BeuiSettingsSectionHeader(if (isEn) "Calendar System" else "سیستم تقویم و تاریخ")
                    BeuiSettingsGroup {
                        BeuiChipRow(
                            strings.calendarTypeTitle,
                            listOf(
                                "JALALI" to if (isEn) "Solar (Jalali)" else "شمسی",
                                "GREGORIAN" to if (isEn) "Gregorian" else "میلادی"
                            ),
                            settings.calendarType
                        ) { v -> viewModel.updateSettings { it.copy(calendarType = v) } }
                        BeuiRowDivider(indented = false)
                        BeuiChipRow(
                            "${strings.jalaliOffsetTitle} (${settings.jalaliDayOffset})",
                            listOf(-2 to "-2", -1 to "-1", 0 to "0", 1 to "+1", 2 to "+2"),
                            settings.jalaliDayOffset
                        ) { off -> viewModel.updateSettings { it.copy(jalaliDayOffset = off) } }
                    }
                    Spacer(Modifier.height(24.dp))
                }

                SettingsCategory.ANTISPAM -> {
                    BeuiSettingsSectionHeader(if (isEn) "Protection & Smart Filter" else "محافظت و فیلتر هوشمند")
                    BeuiSettingsGroup {
                        BeuiToggleRow(
                            icon = Icons.Default.Shield,
                            title = strings.smartFilterTitle,
                            subtitle = strings.smartFilterSub,
                            checked = settings.smartFilterEnabled
                        ) { v -> viewModel.updateSettings { it.copy(smartFilterEnabled = v) } }
                        BeuiRowDivider()
                        BeuiToggleRow(
                            icon = Icons.Default.Block,
                            title = strings.adPrefixTitle,
                            subtitle = strings.adPrefixSub,
                            checked = settings.blockAdPrefixes
                        ) { v -> viewModel.updateSettings { it.copy(blockAdPrefixes = v) } }
                        BeuiRowDivider()
                        BeuiToggleRow(
                            icon = Icons.Default.Person,
                            title = strings.protectContactsTitle,
                            subtitle = strings.protectContactsSub,
                            checked = settings.protectContacts
                        ) { v -> viewModel.updateSettings { it.copy(protectContacts = v) } }
                        BeuiRowDivider()
                        BeuiToggleRow(
                            icon = Icons.Default.Key,
                            title = strings.protectOtpTitle,
                            subtitle = strings.protectOtpSub,
                            checked = settings.protectOtpAndBank
                        ) { v -> viewModel.updateSettings { it.copy(protectOtpAndBank = v) } }
                    }
                    Spacer(Modifier.height(24.dp))
                }

                SettingsCategory.GESTURES -> {
                    val swipeOptions = listOf(
                        "ARCHIVE" to if (isEn) "Archive" else "آرشیو",
                        "PIN" to if (isEn) "Pin" else "سنجاق",
                        "BLOCK" to if (isEn) "Block" else "مسدودسازی",
                        "MARK_READ" to if (isEn) "Mark Read" else "خوانده‌شده",
                        "NONE" to if (isEn) "Off" else "خاموش"
                    )
                    BeuiSettingsSectionHeader(if (isEn) "Swipe Actions" else "ژست‌های کشیدن")
                    BeuiSettingsGroup {
                        BeuiChipRow(strings.swipeRightTitle, swipeOptions, settings.swipeRightAction) { v ->
                            viewModel.updateSettings { it.copy(swipeRightAction = v) }
                        }
                        BeuiRowDivider(indented = false)
                        BeuiChipRow(strings.swipeLeftTitle, swipeOptions, settings.swipeLeftAction) { v ->
                            viewModel.updateSettings { it.copy(swipeLeftAction = v) }
                        }
                    }

                    BeuiSettingsSectionHeader(if (isEn) "Inbox Interactions" else "تعاملات صندوق ورودی")
                    BeuiSettingsGroup {
                        BeuiToggleRow(
                            title = strings.archiveTopPullTitle,
                            subtitle = strings.archiveTopPullSub,
                            checked = settings.archiveOnTopPull
                        ) { v -> viewModel.updateSettings { it.copy(archiveOnTopPull = v) } }
                        BeuiRowDivider(indented = false)
                        BeuiToggleRow(
                            title = strings.safeLinkPreviewTitle,
                            subtitle = strings.safeLinkPreviewSub,
                            checked = settings.safeLinkPreviewEnabled
                        ) { v -> viewModel.updateSettings { it.copy(safeLinkPreviewEnabled = v) } }
                        BeuiRowDivider(indented = false)
                        BeuiToggleRow(
                            title = strings.inboxPrivacyTitle,
                            subtitle = strings.inboxPrivacySub,
                            checked = settings.inboxPrivacyBlurPreview
                        ) { v -> viewModel.updateSettings { it.copy(inboxPrivacyBlurPreview = v) } }
                    }
                    Spacer(Modifier.height(24.dp))
                }

                SettingsCategory.IDENTITY -> {
                    var customTitleInput by remember(settings.customAppTitle) { mutableStateOf(settings.customAppTitle) }
                    BeuiSettingsSectionHeader(if (isEn) "App Identity" else "هویت برنامه")
                    BeuiSettingsGroup {
                        Column(modifier = Modifier.padding(14.dp)) {
                            OutlinedTextField(
                                value = customTitleInput,
                                onValueChange = {
                                    customTitleInput = it
                                    viewModel.updateSettings { s -> s.copy(customAppTitle = it) }
                                },
                                label = { Text(strings.customTitleLabel) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        BeuiRowDivider(indented = false)
                        BeuiNavRow(
                            icon = Icons.Default.Sms,
                            title = strings.setDefaultSmsBtn,
                            valueText = if (isDefaultSms) (if (isEn) "Active" else "فعال") else (if (isEn) "Not set" else "تنظیم نشده"),
                            onClick = onRequestDefaultSms
                        )
                        BeuiRowDivider()
                        BeuiNavRow(
                            icon = Icons.Default.PlayArrow,
                            title = if (isEn) "Preview Welcome Intro" else "بازپخش صفحه خوش‌آمدگویی (ورودی موج‌دار)",
                            valueText = if (isEn) "Replay" else "نمایش",
                            onClick = {
                                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                onReplayWelcomeIntro()
                            }
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    BeuiSettingsGroup {
                        Text(
                            text = strings.offlineSecurityBanner,
                            color = BeuiSettingsTokens.secondaryInk(),
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                }

                SettingsCategory.SOUNDS -> {
                    BeuiSettingsSectionHeader(if (isEn) "Audio Feedback" else "بازخورد صوتی رابط کاربری")
                    BeuiSettingsGroup {
                        BeuiToggleRow(
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            title = if (isEn) "Enable Sound Effects" else "فعال‌سازی افکت‌های صوتی",
                            subtitle = if (isEn) "Subtle offline tactile sounds across the app" else "صداهای نرم و آفلاین هنگام کار با برنامه",
                            checked = settings.soundEffectsEnabled
                        ) { enabled ->
                            viewModel.updateSettings { it.copy(soundEffectsEnabled = enabled) }
                            if (enabled) SoundEffectsManager.play(context, AmessagesSound.TOGGLE_ON, forcePreview = true)
                        }
                        BeuiRowDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isEn) "Sound Volume" else "میزان بلندی افکت‌ها",
                                    color = BeuiSettingsTokens.primaryInk(),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${(settings.soundEffectsVolume * 100).roundToInt()}%",
                                    color = BeuiSettingsTokens.secondaryInk(),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            BeuiWaveSlider(
                                value = settings.soundEffectsVolume,
                                onValueChange = { vol ->
                                    viewModel.updateSettings { it.copy(soundEffectsVolume = vol) }
                                },
                                onValueChangeFinished = {
                                    SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT, forcePreview = true)
                                },
                                valueRange = 0.1f..1.0f,
                                enabled = settings.soundEffectsEnabled,
                                soundEnabled = settings.soundEffectsEnabled
                            )
                        }
                        BeuiRowDivider()
                        BeuiToggleRow(
                            icon = Icons.AutoMirrored.Filled.Send,
                            title = if (isEn) "Send & Receive Sounds" else "صدای ارسال و دریافت پیامک",
                            checked = settings.soundSendReceiveEnabled
                        ) { v ->
                            viewModel.updateSettings { it.copy(soundSendReceiveEnabled = v) }
                            SoundEffectsManager.play(context, if (v) AmessagesSound.MESSAGE_SENT else AmessagesSound.TOGGLE_OFF)
                        }
                        BeuiRowDivider()
                        BeuiToggleRow(
                            icon = Icons.Default.TouchApp,
                            title = if (isEn) "Navigation & Keypad Clicks" else "صدای لمس دکمه‌ها و صفحه‌کلید رمز",
                            checked = settings.soundUiClicksEnabled
                        ) { v ->
                            viewModel.updateSettings { it.copy(soundUiClicksEnabled = v) }
                            SoundEffectsManager.play(context, if (v) AmessagesSound.KEYPAD_TAP else AmessagesSound.TOGGLE_OFF)
                        }
                        BeuiRowDivider()
                        BeuiToggleRow(
                            icon = Icons.Default.DoNotDisturbOn,
                            title = if (isEn) "Mute in Silent / Vibrate Mode" else "سکوت خودکار در حالت بی‌صدا / ویبره",
                            checked = settings.soundRespectSilentMode
                        ) { v ->
                            viewModel.updateSettings { it.copy(soundRespectSilentMode = v) }
                        }
                    }

                    BeuiSettingsSectionHeader(if (isEn) "Preview Sounds" else "پیش‌نمایش افکت‌ها")
                    BeuiSettingsGroup {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                Triple(AmessagesSound.MESSAGE_SENT, if (isEn) "Send" else "ارسال", Color(0xFF6366F1)),
                                Triple(AmessagesSound.MESSAGE_RECEIVED, if (isEn) "Receive" else "دریافت", Color(0xFF10B981)),
                                Triple(AmessagesSound.STAR_POP, if (isEn) "Star" else "ستاره", Color(0xFFF59E0B)),
                                Triple(AmessagesSound.UNLOCK_SUCCESS, if (isEn) "Unlock" else "بازگشایی", Color(0xFF38BDF8))
                            ).forEach { (snd, label, tint) ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = tint.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            SoundEffectsManager.play(context, snd, forcePreview = true)
                                        }
                                ) {
                                    Text(
                                        text = label,
                                        color = tint,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }

                SettingsCategory.APP_LOCK -> {
                    val hasBiometricHw = remember { PasscodeCrypto.isBiometricHardwareAvailable(context) }
                    var recQuestionInput by remember(settings.appLockRecoveryQuestion) {
                        mutableStateOf(settings.appLockRecoveryQuestion)
                    }
                    var recAnswerInput by remember { mutableStateOf("") }

                    BeuiSettingsSectionHeader(if (isEn) "Passcode Protection" else "محافظت با رمز عبور")
                    BeuiSettingsGroup {
                        BeuiToggleRow(
                            icon = Icons.Default.Lock,
                            title = if (isEn) "Enable App Lock" else "فعال‌سازی قفل ورود به برنامه",
                            subtitle = if (isEn) "Require a 4-digit passcode to open Amessages" else "درخواست رمز ۴ رقمی هنگام باز کردن برنامه",
                            checked = settings.appLockEnabled
                        ) { wantEnable ->
                            if (wantEnable) {
                                onStartPasscodeSetup()
                            } else {
                                onStartPasscodeDisable()
                            }
                        }
                        if (settings.appLockEnabled) {
                            BeuiRowDivider()
                            BeuiNavRow(
                                icon = Icons.Default.Key,
                                title = if (isEn) "Change Passcode" else "تغییر رمز عبور",
                                valueText = "••••",
                                onClick = onStartPasscodeChange
                            )
                            BeuiRowDivider()
                            BeuiToggleRow(
                                icon = Icons.Default.Fingerprint,
                                title = if (isEn) "Unlock with Biometrics" else "بازگشایی با اثر انگشت / چهره",
                                subtitle = if (hasBiometricHw) {
                                    if (isEn) "Use device fingerprint or face unlock" else "استفاده از سنسور بیومتریک گوشی"
                                } else {
                                    if (isEn) "Not supported on this device" else "در این دستگاه پشتیبانی نمی‌شود"
                                },
                                checked = settings.appLockBiometricEnabled && hasBiometricHw
                            ) { bio ->
                                if (hasBiometricHw) {
                                    viewModel.updateSettings { it.copy(appLockBiometricEnabled = bio) }
                                    SoundEffectsManager.play(context, if (bio) AmessagesSound.TOGGLE_ON else AmessagesSound.TOGGLE_OFF)
                                }
                            }
                        }
                    }

                    if (settings.appLockEnabled) {
                        BeuiSettingsSectionHeader(if (isEn) "Auto-Lock Timer" else "زمان قفل خودکار")
                        BeuiSettingsGroup {
                            val timeoutOptions = listOf(
                                0 to (if (isEn) "Immediately" else "فوراً"),
                                30 to (if (isEn) "30 sec" else "۳۰ ثانیه"),
                                60 to (if (isEn) "1 min" else "۱ دقیقه"),
                                300 to (if (isEn) "5 min" else "۵ دقیقه"),
                                -1 to (if (isEn) "On restart" else "فقط با اجرای مجدد")
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                timeoutOptions.forEach { (sec, label) ->
                                    val selected = settings.appLockTimeoutSeconds == sec
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (selected) BeuiSettingsTokens.activeBlue else BeuiSettingsTokens.canvasBg(),
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) BeuiSettingsTokens.activeBlue else BeuiSettingsTokens.secondaryInk().copy(alpha = 0.25f)
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable {
                                                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                                viewModel.updateSettings { it.copy(appLockTimeoutSeconds = sec) }
                                            }
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (selected) Color.White else BeuiSettingsTokens.primaryInk(),
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }

                        BeuiSettingsSectionHeader(if (isEn) "Offline Recovery Question" else "سوال امنیتی بازیابی آفلاین")
                        BeuiSettingsGroup {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = if (isEn)
                                        "Used if you tap 'Forgot passcode?' on the lock screen."
                                    else
                                        "در صورت فراموشی رمز، برای بازیابی کاملاً آفلاین استفاده می‌شود.",
                                    color = BeuiSettingsTokens.secondaryInk(),
                                    fontSize = 12.5.sp
                                )
                                OutlinedTextField(
                                    value = recQuestionInput,
                                    onValueChange = { recQuestionInput = it },
                                    label = { Text(if (isEn) "Security Question" else "سوال امنیتی (مثلاً نام اولین مدرسه)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = recAnswerInput,
                                    onValueChange = { recAnswerInput = it },
                                    label = { Text(if (isEn) "Recovery Answer" else "پاسخ امنیتی") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = onLockNow) {
                                        Icon(Icons.Default.Lock, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isEn) "Test Lock Screen" else "تست صفحه قفل")
                                    }
                                    Button(
                                        onClick = {
                                            if (recQuestionInput.isNotBlank() && recAnswerInput.isNotBlank()) {
                                                val salt = settings.appLockSalt.ifBlank { PasscodeCrypto.generateSalt() }
                                                val ansHash = PasscodeCrypto.hashSecret(recAnswerInput, salt)
                                                viewModel.updateSettings {
                                                    it.copy(
                                                        appLockSalt = salt,
                                                        appLockRecoveryQuestion = recQuestionInput.trim(),
                                                        appLockRecoveryAnswerHash = ansHash
                                                    )
                                                }
                                                recAnswerInput = ""
                                                SoundEffectsManager.play(context, AmessagesSound.UNLOCK_SUCCESS)
                                                Toast.makeText(
                                                    context,
                                                    if (isEn) "Recovery question saved" else "سوال امنیتی ذخیره شد",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(if (isEn) "Save Recovery" else "ذخیره بازیابی")
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }

                SettingsCategory.BACKUP_RESTORE -> {
                    val backupState by viewModel.backupState.collectAsState()
                    var includeMessages by remember { mutableStateOf(true) }
                    var includeSettings by remember { mutableStateOf(true) }
                    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
                    var pendingPreview by remember { mutableStateOf<BackupPreviewInfo?>(null) }

                    val createBackupLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
                    ) { uri ->
                        if (uri != null) {
                            viewModel.exportOfflineBackup(
                                uri = uri,
                                includeMessages = includeMessages,
                                includeSettings = includeSettings
                            )
                        }
                    }

                    val openBackupLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.OpenDocument()
                    ) { uri ->
                        if (uri != null) {
                            pendingRestoreUri = uri
                            viewModel.inspectOfflineBackup(uri) { preview ->
                                pendingPreview = preview
                            }
                        }
                    }

                    BeuiSettingsGroup {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF0A84FF).copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Backup,
                                        contentDescription = null,
                                        tint = Color(0xFF0A84FF),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isEn) "100% Offline Local Backup" else "پشتیبان‌گیری ۱۰۰٪ آفلاین و محلی",
                                        color = BeuiSettingsTokens.primaryInk(),
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isEn) "No cloud or account needed · Portable .ambak file"
                                        else "بدون نیاز به اینترنت یا حساب کاربری · فایل فشرده .ambak",
                                        color = BeuiSettingsTokens.secondaryInk(),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            Text(
                                text = if (isEn) {
                                    "Save all your SMS messages, settings, anti-spam rules, quarantined & starred messages, and bank cards to a single offline file to restore on a new version or another phone."
                                } else {
                                    "تمام پیامک‌ها، تنظیمات، قوانین ضداسپم، پیام‌های ستاره‌دار و قرنطینه و کارت‌های بانکی را در یک فایل آفلاین ذخیره کنید تا روی نسخه جدید یا گوشی دیگر بدون افت داده بازیابی کنید."
                                },
                                color = BeuiSettingsTokens.secondaryInk(),
                                fontSize = 13.sp,
                                lineHeight = 19.5.sp
                            )
                        }
                    }

                    BeuiSettingsSectionHeader(if (isEn) "What to Include" else "محتوای نسخه پشتیبان")
                    BeuiSettingsGroup {
                        BeuiToggleRow(
                            icon = Icons.Default.Sms,
                            title = if (isEn) "SMS Messages" else "کل پیامک‌ها (صندوق ورودی و ارسالی)",
                            subtitle = if (isEn) "Export/Restore all messages with automatic duplicate prevention"
                            else "پشتیبان‌گیری و بازیابی هوشمند بدون تکراری شدن پیام‌ها",
                            checked = includeMessages
                        ) { includeMessages = it }
                        BeuiRowDivider()
                        BeuiToggleRow(
                            icon = Icons.Default.Tune,
                            title = if (isEn) "Settings, Rules, Starred & Cards" else "تنظیمات، قوانین، ستاره‌دارها، قرنطینه و کارت‌ها",
                            subtitle = if (isEn) "Theme, preferences, anti-spam memory, starred & bank vault"
                            else "تم، رنگ‌ها، قوانین و حافظه ضداسپم، پیام‌های ستاره‌دار و کارت‌های بانکی",
                            checked = includeSettings
                        ) { includeSettings = it }
                    }

                    if (!isDefaultSms) {
                        Spacer(Modifier.height(12.dp))
                        BeuiSettingsGroup {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onRequestDefaultSms() }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Warning, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(20.dp))
                                Text(
                                    text = if (isEn) "To restore SMS messages onto this device, set Amessages as your Default SMS app first."
                                    else "برای بازیابی پیامک‌ها روی گوشی جدید، ابتدا Amessages را پیام‌رسان پیش‌فرض کنید.",
                                    color = BeuiSettingsTokens.primaryInk(),
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    val showProgressCard = backupState.isBusy || backupState.isCompleted || !backupState.lastMessage.isNullOrBlank()
                    val progressState = when {
                        backupState.isError -> FabricProgressState.ERROR
                        backupState.isCompleted && !backupState.isBusy -> FabricProgressState.DONE
                        else -> FabricProgressState.ACTIVE
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showProgressCard,
                        enter = fadeIn(tween(200)) + expandVertically(),
                        exit = fadeOut(tween(160)) + shrinkVertically()
                    ) {
                        val accentCol = when (progressState) {
                            FabricProgressState.DONE -> Color(0xFF10B981)
                            FabricProgressState.ERROR -> Color(0xFFEF4444)
                            else -> LocalAppPaletteTokens.current.accent
                        }
                        val headerText = when {
                            backupState.operation == "RESTORE" && backupState.isBusy ->
                                if (isEn) "Restoring Offline Backup" else "در حال بازیابی نسخه پشتیبان"
                            backupState.operation == "INSPECT" && backupState.isBusy ->
                                if (isEn) "Inspecting Backup File" else "در حال بررسی فایل پشتیبان"
                            backupState.isBusy ->
                                if (isEn) "Creating Offline Backup" else "در حال تهیه فایل پشتیبان"
                            backupState.isError ->
                                if (isEn) "Operation Failed" else "عملیات با خطا مواجه شد"
                            backupState.operation == "RESTORE" ->
                                if (isEn) "Restore Complete" else "بازیابی با موفقیت تکمیل شد"
                            else ->
                                if (isEn) "Backup Complete" else "فایل پشتیبان آماده شد"
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = BeuiSettingsTokens.cardBg(),
                            border = BorderStroke(0.9.dp, accentCol.copy(alpha = if (backupState.isBusy) 0.42f else 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    FabricDitherProgressRing(
                                        value = backupState.progress,
                                        indeterminate = backupState.indeterminate,
                                        state = progressState,
                                        size = 64.dp,
                                        strokeWidth = 5.5.dp,
                                        label = headerText
                                    ) {
                                        when {
                                            progressState == FabricProgressState.DONE -> {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = Color(0xFF10B981),
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                            progressState == FabricProgressState.ERROR -> {
                                                Icon(
                                                    imageVector = Icons.Default.ErrorOutline,
                                                    contentDescription = null,
                                                    tint = Color(0xFFEF4444),
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                            backupState.indeterminate -> {
                                                Text(
                                                    text = "•••",
                                                    color = accentCol,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            else -> {
                                                Text(
                                                    text = "${backupState.progress.roundToInt()}%",
                                                    color = BeuiSettingsTokens.primaryInk(),
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = headerText,
                                            color = BeuiSettingsTokens.primaryInk(),
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (backupState.stageLabel.isNotBlank()) {
                                            Text(
                                                text = backupState.stageLabel,
                                                color = BeuiSettingsTokens.secondaryInk(),
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        FabricDitherProgress(
                                            value = backupState.progress,
                                            indeterminate = backupState.indeterminate,
                                            state = progressState,
                                            size = FabricProgressSize.LG,
                                            label = headerText,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }

                                if (backupState.operation != "INSPECT") {
                                    FabricDitherProgressSteps(
                                        value = backupState.currentStep,
                                        steps = backupState.totalSteps,
                                        state = progressState,
                                        isActiveStepRunning = backupState.isBusy,
                                        label = headerText
                                    )
                                }

                                if (!backupState.lastMessage.isNullOrBlank() && !backupState.isBusy) {
                                    Text(
                                        text = backupState.lastMessage!!,
                                        color = BeuiSettingsTokens.primaryInk().copy(alpha = 0.88f),
                                        fontSize = 12.5.sp,
                                        lineHeight = 18.5.sp
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.clearBackupStatus()
                            createBackupLauncher.launch(OfflineBackupManager.suggestedBackupFileName())
                        },
                        enabled = !backupState.isBusy && (includeMessages || includeSettings),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0A84FF),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        if (backupState.isBusy && backupState.operation == "EXPORT") {
                            FabricDitherProgressRing(
                                value = backupState.progress,
                                indeterminate = backupState.indeterminate,
                                state = FabricProgressState.ACTIVE,
                                size = 22.dp,
                                strokeWidth = 2.8.dp
                            )
                            Spacer(Modifier.width(10.dp))
                        } else {
                            Icon(Icons.Default.SaveAlt, null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = if (backupState.isBusy && backupState.operation == "EXPORT") {
                                if (isEn) "Backing up… ${backupState.progress.roundToInt()}%" else "در حال پشتیبان‌گیری… ${backupState.progress.roundToInt()}٪"
                            } else {
                                if (isEn) "Create Offline Backup (.ambak)" else "تهیه فایل پشتیبان آفلاین (.ambak)"
                            },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            viewModel.clearBackupStatus()
                            openBackupLauncher.launch(arrayOf("*/*"))
                        },
                        enabled = !backupState.isBusy && (includeMessages || includeSettings),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color(0xFF0A84FF).copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        if (backupState.isBusy && (backupState.operation == "RESTORE" || backupState.operation == "INSPECT")) {
                            FabricDitherProgressRing(
                                value = backupState.progress,
                                indeterminate = backupState.indeterminate,
                                state = FabricProgressState.ACTIVE,
                                size = 20.dp,
                                strokeWidth = 2.6.dp
                            )
                            Spacer(Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Default.Restore, null, tint = Color(0xFF0A84FF), modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = if (backupState.isBusy && backupState.operation == "RESTORE") {
                                if (isEn) "Restoring… ${backupState.progress.roundToInt()}%" else "در حال بازیابی… ${backupState.progress.roundToInt()}٪"
                            } else {
                                if (isEn) "Restore from Backup File" else "بازیابی از فایل پشتیبان"
                            },
                            color = Color(0xFF0A84FF),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                    }

                    val preview = pendingPreview
                    val targetUri = pendingRestoreUri
                    if (preview != null && targetUri != null) {
                        AlertDialog(
                            onDismissRequest = {
                                pendingPreview = null
                                pendingRestoreUri = null
                            },
                            containerColor = BeuiSettingsTokens.cardBg(),
                            title = {
                                Text(
                                    text = if (preview.valid) {
                                        if (isEn) "Restore Offline Backup?" else "بازیابی فایل پشتیبان"
                                    } else {
                                        if (isEn) "Invalid Backup File" else "فایل نامعتبر"
                                    },
                                    color = BeuiSettingsTokens.primaryInk(),
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            text = {
                                if (!preview.valid) {
                                    Text(
                                        text = preview.errorMessage ?: if (isEn) "Not a valid Amessages backup file." else "این فایل نسخه پشتیبان معتبر Amessages نیست.",
                                        color = Color(0xFFEF4444)
                                    )
                                } else {
                                    val dateStr = if (preview.createdAt > 0L) {
                                        CalibratedDateFormatter.formatFullDateTime(
                                            preview.createdAt, settings.calendarType, settings.jalaliDayOffset, settings.language
                                        )
                                    } else "-"
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = if (isEn) "Backup Date: $dateStr" else "تاریخ بکاپ: $dateStr",
                                            color = BeuiSettingsTokens.secondaryInk(),
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = if (isEn) {
                                                "• Messages: ${preview.smsCount}\n• Rules: ${preview.rulesCount}\n• Starred: ${preview.starredCount}\n• Quarantined: ${preview.quarantinedCount}\n• Bank Cards: ${preview.cardsCount}"
                                            } else {
                                                "• پیامک‌ها: ${preview.smsCount}\n• قوانین ضداسپم: ${preview.rulesCount}\n• ستاره‌دارها: ${preview.starredCount}\n• قرنطینه: ${preview.quarantinedCount}\n• کارت‌های بانکی: ${preview.cardsCount}"
                                            },
                                            color = BeuiSettingsTokens.primaryInk(),
                                            fontSize = 13.5.sp,
                                            lineHeight = 21.sp
                                        )
                                        Text(
                                            text = if (isEn) "Duplicate messages are skipped automatically." else "پیام‌های تکراری به‌صورت خودکار نادیده گرفته می‌شوند.",
                                            color = Color(0xFF10B981),
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            },
                            confirmButton = {
                                if (preview.valid) {
                                    Button(
                                        onClick = {
                                            val uriCopy = targetUri
                                            pendingPreview = null
                                            pendingRestoreUri = null
                                            viewModel.restoreOfflineBackup(
                                                uri = uriCopy,
                                                restoreMessages = includeMessages,
                                                restoreSettings = includeSettings
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0A84FF), contentColor = Color.White)
                                    ) {
                                        Text(if (isEn) "Restore Now" else "شروع بازیابی")
                                    }
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = {
                                    pendingPreview = null
                                    pendingRestoreUri = null
                                }) {
                                    Text(strings.cancel, color = BeuiSettingsTokens.secondaryInk())
                                }
                            }
                        )
                    }

                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }

    if (showLanguageDialog) {
        GlobeLanguagePickerDialog(
            currentLanguage = settings.language,
            title = strings.languageTitle,
            isEnglish = isEn,
            soundEnabled = settings.soundEffectsEnabled,
            onDismiss = { showLanguageDialog = false },
            onConfirmLanguage = { code ->
                viewModel.updateSettings { it.copy(language = code) }
                showLanguageDialog = false
            }
        )
    }
}

@Composable
private fun SettingsHubCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.Default.ChevronRight,
                null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
            )
        }
    }
}

@Composable
private fun AboutAppScreen(strings: AppStrings) {
    val context = LocalContext.current
    fun openUrl(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {}
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.linearGradient(
                        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Shield, null, tint = Color.White, modifier = Modifier.size(46.dp))
        }

        Text(strings.defaultAppName, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
        Text(
            strings.aboutVersionLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        ) {
            Text(
                strings.aboutOfflineBadge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    strings.aboutCreatorLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
                Text(
                    strings.aboutCreatorName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
            }
        }

        Text(
            strings.aboutDesc,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f)
        )

        Spacer(Modifier.height(2.dp))
        Text(
            text = strings.aboutContactHeader,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth()
        )

        FigmaCategoryCardRow(
            icon = Icons.Default.Email,
            iconTint = Color(0xFF38BDF8),
            title = "Email (Support)",
            badgeValue = "khoja3teh@gmail.com"
        ) { openUrl("mailto:khoja3teh@gmail.com") }

        FigmaCategoryCardRow(
            icon = Icons.Default.PhotoCamera,
            iconTint = Color(0xFFE1306C),
            title = "Instagram",
            badgeValue = "@Khoja3teh"
        ) { openUrl("https://instagram.com/Khoja3teh") }

        FigmaCategoryCardRow(
            icon = Icons.AutoMirrored.Filled.Send,
            iconTint = Color(0xFF229ED9),
            title = "Telegram",
            badgeValue = "t.me/khoja3teh"
        ) { openUrl("https://t.me/khoja3teh") }

        FigmaCategoryCardRow(
            icon = Icons.Default.Code,
            iconTint = Color(0xFF34D399),
            title = "GitHub (Open Source)",
            badgeValue = "khoja3teha/PayamGuard"
        ) { openUrl("https://github.com/khoja3teha/PayamGuard") }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun MenuActionItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label)
    }
}

@Composable
private fun QuarantineScreen(
    items: List<QuarantinedMessageEntity>,
    calendarType: String,
    jalaliDayOffset: Int,
    language: String,
    strings: AppStrings,
    onRestore: (QuarantinedMessageEntity) -> Unit,
    onDelete: (QuarantinedMessageEntity) -> Unit,
    onClearAll: () -> Unit,
    onScanInbox: () -> Unit
) {
    val isEn = language == "en"
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val mutedText = if (isDark) Color(0xFF8E8E93) else Color(0xFF6B7280)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.06f)
    val pillBg = if (isDark) Color(0xFF141416) else Color(0xFFF3F4F6)
    val pillBorder = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)

    if (items.isEmpty()) {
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
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = Color(0xFF10B981),
                        modifier = Modifier.size(32.dp)
                    )
                }
                Text(
                    text = strings.quarantineEmpty,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isEn) {
                        "Blocked senders and spam messages detected by the smart shield appear here."
                    } else {
                        "فرستنده‌های مسدودشده و پیامک‌های مزاحم شناسایی‌شده توسط سپر هوشمند اینجا قرار می‌گیرند."
                    },
                    fontSize = 13.5.sp,
                    color = mutedText,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onScanInbox,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFF0A84FF).copy(alpha = 0.55f))
                ) {
                    Icon(Icons.Default.AutoFixHigh, null, tint = Color(0xFF0A84FF), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isEn) "Smart Scan Inbox" else "اسکن هوشمند صندوق ورودی",
                        color = Color(0xFF0A84FF),
                        fontWeight = FontWeight.SemiBold
                    )
                }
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
    val todayItems = remember(items) { items.filter { it.timestamp >= startOfTodayMs } }
    val earlierItems = remember(items) { items.filter { it.timestamp < startOfTodayMs } }
    val sections = listOf(
        Triple("q_today", if (isEn) "Today" else "امروز", todayItems),
        Triple("q_earlier", if (isEn) "Earlier" else "قدیمی‌تر", earlierItems)
    ).filter { it.third.isNotEmpty() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 112.dp)
    ) {
        item(key = "q_toolbar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${items.size}${strings.blockedCountSuffix}",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = mutedText
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0A84FF).copy(alpha = 0.14f))
                            .border(0.8.dp, Color(0xFF0A84FF).copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .clickable(onClick = onScanInbox)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.AutoFixHigh, null, tint = Color(0xFF0A84FF), modifier = Modifier.size(14.dp))
                        Text(
                            text = if (isEn) "Scan" else "اسکن صندوق",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0A84FF)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFEF4444).copy(alpha = 0.13f))
                            .border(0.8.dp, Color(0xFFEF4444).copy(alpha = 0.32f), RoundedCornerShape(10.dp))
                            .clickable(onClick = onClearAll)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.clearAll,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFEF4444)
                        )
                    }
                }
            }
        }

        sections.forEach { (secKey, secTitle, secItems) ->
            item(key = secKey) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(top = 12.dp, bottom = 6.dp),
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

            items(secItems, key = { it.id }) { item ->
                val dateText = remember(item.timestamp, calendarType, jalaliDayOffset, language) {
                    CalibratedDateFormatter.formatListTimestamp(item.timestamp, calendarType, jalaliDayOffset, language)
                }
                Column(modifier = Modifier.fillMaxWidth()) {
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
                                .background(Color(0xFFEF4444))
                        )
                        Spacer(Modifier.width(8.dp))
                        ContactAvatarCircle(
                            displayName = item.address,
                            avatarBitmap = null,
                            size = 50.dp
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.address,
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
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "${item.reason} · ${item.score}%",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFFB7185),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
                                        .background(Color(0xFF10B981).copy(alpha = 0.14f))
                                        .border(0.8.dp, Color(0xFF10B981).copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                        .clickable { onRestore(item) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.VerifiedUser,
                                        contentDescription = null,
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = strings.trustWhitelist,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF10B981)
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(pillBg)
                                        .border(0.8.dp, pillBorder, RoundedCornerShape(10.dp))
                                        .clickable { onDelete(item) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = strings.delete,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFFEF4444)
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

@Composable
private fun RulesScreen(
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
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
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
private fun <T> ChipSelectorRow(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val gridOptions = options.map { (value, label) ->
        val key = value.toString().uppercase()
        val (icon, tint) = when {
            key == "DARK" || key == "AMOLED" -> Icons.Default.DarkMode to Color(0xFFA855F7)
            key == "LIGHT" -> Icons.Default.LightMode to Color(0xFFF59E0B)
            key == "SYSTEM" -> Icons.Default.SettingsBrightness to Color(0xFF38BDF8)
            key == "PEACH" -> Icons.Default.ColorLens to Color(0xFFF6B889)
            key == "EMERALD" || key == "FOREST" -> Icons.Default.ColorLens to Color(0xFF34D399)
            key == "OCEAN" || key == "ICE" -> Icons.Default.ColorLens to Color(0xFF38BDF8)
            key == "VIOLET" || key == "CANDY" -> Icons.Default.ColorLens to Color(0xFFC084FC)
            key == "AMBER" || key == "GOLD" -> Icons.Default.ColorLens to Color(0xFFFBBF24)
            key == "ROSE" || key == "SUNSET" -> Icons.Default.ColorLens to Color(0xFFFB7185)
            key == "COLORFUL" || key == "RAINBOW_FLOW" -> Icons.Default.AutoAwesome to Color(0xFFF472B6)
            key == "MONO" || key == "WHITE" -> Icons.Default.Contrast to Color(0xFFE2E8F0)
            key == "FA" || key == "EN" || key.contains("-") -> Icons.Default.Translate to Color(0xFF38BDF8)
            key == "SANS" || key == "SERIF" || key == "DEFAULT" -> Icons.Default.FontDownload to Color(0xFFC084FC)
            key == "ARCHIVE" -> Icons.Default.Archive to Color(0xFF38BDF8)
            key == "BLOCK" -> Icons.Default.Block to Color(0xFFFB7185)
            key == "PIN" -> Icons.Default.PushPin to Color(0xFFF59E0B)
            key == "MARK_READ" -> Icons.Default.MarkEmailRead to Color(0xFF34D399)
            key == "JALALI" || key == "GREGORIAN" -> Icons.Default.CalendarMonth to Color(0xFF34D399)
            key == "RIBBON_RING" || key == "MONO_GLOBE" || key == "EMOTION_SPECTRUM" || key == "SONAR_ORB" -> Icons.Default.GraphicEq to Color(0xFF38BDF8)
            key == "SWEEP" || key == "DUAL" || key == "PULSE" || key == "DASHED" -> Icons.Default.Bolt to Color(0xFFFBBF24)
            key == "AURORA" || key == "SHIMMER" || key == "WAVE" || key == "PARTICLES" -> Icons.Default.AutoFixHigh to Color(0xFFC084FC)
            key == "CLOVER" || key == "CAT" || key == "STAR" || key == "DROID" -> Icons.Default.SmartToy to Color(0xFF22C55E)
            key == "NONE" -> Icons.Default.DoNotDisturbOn to Color(0xFF94A3B8)
            else -> Icons.Default.Tune to Color.Unspecified
        }
        FeatureGridOption(
            value = value,
            title = label,
            icon = icon,
            tint = tint
        )
    }
    FeatureCardGridSelector(
        title = title,
        options = gridOptions,
        selected = selected,
        onSelect = onSelect
    )
}

@Composable
private fun SliderSettingRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        tint = MaterialTheme.colorScheme.surfaceVariant,
        tintAlpha = 0.38f,
        highlightAlpha = 0.50f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
            LiquidGlassSlider(value = value, onValueChange = onChange, valueRange = range)
        }
    }
}

@Composable
private fun SettingSwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    FigmaToggleCardRow(
        icon = if (checked) Icons.Default.Bolt else Icons.Default.ToggleOff,
        iconTint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
        title = title,
        subtitle = subtitle,
        checked = checked,
        onCheckedChange = onCheckedChange
    )
}

@Composable
private fun NewMessageDialog(
    strings: AppStrings,
    isEnglish: Boolean,
    onDismiss: () -> Unit,
    onOpenChat: (String, String) -> Unit
) {
    val context = LocalContext.current
    val pal = LocalAppPaletteTokens.current
    var query by remember { mutableStateOf("") }
    var allContacts by remember { mutableStateOf<List<DeviceContact>>(emptyList()) }
    var isLoadingContacts by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        allContacts = withContext(Dispatchers.IO) {
            try {
                DeviceContactsHelper.loadAllContacts(context)
            } catch (_: Exception) {
                emptyList()
            }
        }
        isLoadingContacts = false
    }

    val filteredContacts = remember(query, allContacts) {
        val q = query.trim()
        if (q.isEmpty()) allContacts
        else {
            val qDigits = q.filter { it.isDigit() || it == '+' }
            allContacts.filter { c ->
                c.name.contains(q, ignoreCase = true) ||
                    c.phone.contains(q, ignoreCase = true) ||
                    (qDigits.isNotEmpty() && c.phone.filter { it.isDigit() || it == '+' }.contains(qDigits))
            }
        }
    }

    val cleanQuery = query.trim()
    val looksLikeDirectNumber = cleanQuery.isNotEmpty() && cleanQuery.count { it.isDigit() } >= 3 && !cleanQuery.any { it.isLetter() }

    fun submitQuery() {
        if (cleanQuery.isEmpty()) return
        val matched = filteredContacts.firstOrNull()
        if (matched != null && cleanQuery.any { it.isLetter() }) {
            onOpenChat(matched.phone, matched.name)
        } else {
            onOpenChat(cleanQuery, cleanQuery)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = pal.cardBg,
            border = BorderStroke(0.9.dp, pal.cardBorder),
            shadowElevation = if (pal.isDark) 20.dp else 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(pal.accent.copy(alpha = if (pal.isDark) 0.18f else 0.13f))
                            .border(0.7.dp, pal.accent.copy(alpha = 0.30f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = pal.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.newMessageTitle,
                            color = pal.primaryInk,
                            fontSize = 17.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                isLoadingContacts -> if (isEnglish) "Loading contacts..." else "در حال بارگذاری مخاطبین..."
                                cleanQuery.isNotEmpty() -> if (isEnglish) "${filteredContacts.size} matching" else "${filteredContacts.size} مورد یافت شد"
                                else -> if (isEnglish) "${allContacts.size} contacts" else "${allContacts.size} مخاطب"
                            },
                            color = pal.secondaryInk,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(pal.chipBg)
                            .border(0.7.dp, pal.cardBorder, CircleShape)
                            .clickable {
                                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.cancel,
                            tint = pal.secondaryInk,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = pal.chipBg,
                    border = BorderStroke(
                        width = if (cleanQuery.isNotEmpty()) 1.1.dp else 0.8.dp,
                        color = if (cleanQuery.isNotEmpty()) pal.accent.copy(alpha = 0.55f) else pal.cardBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = if (cleanQuery.isNotEmpty()) pal.accent else pal.secondaryInk,
                            modifier = Modifier.size(19.dp)
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (query.isEmpty()) {
                                Text(
                                    text = strings.searchContactsHint,
                                    color = pal.secondaryInk,
                                    fontSize = 14.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = pal.primaryInk,
                                    fontSize = 14.5.sp
                                ),
                                cursorBrush = SolidColor(pal.accent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                keyboardActions = KeyboardActions(onGo = { submitQuery() }),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (query.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(pal.primaryInk.copy(alpha = 0.10f))
                                    .clickable { query = "" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = null,
                                    tint = pal.primaryInk,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                if (looksLikeDirectNumber) {
                    Surface(
                        onClick = {
                            SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                            onOpenChat(cleanQuery, cleanQuery)
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = pal.accent.copy(alpha = if (pal.isDark) 0.16f else 0.11f),
                        border = BorderStroke(0.9.dp, pal.accent.copy(alpha = 0.42f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 13.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(11.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(pal.accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = null,
                                    tint = pal.onAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isEnglish) "Send to number" else "شروع گفتگو با این شماره",
                                    color = pal.accent,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = cleanQuery,
                                    color = pal.primaryInk,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = pal.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = pal.canvasBg.copy(alpha = if (pal.isDark) 0.55f else 0.72f),
                    border = BorderStroke(0.7.dp, pal.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    when {
                        isLoadingContacts -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = pal.accent,
                                    strokeWidth = 2.2.dp,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        filteredContacts.isEmpty() -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 26.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PersonSearch,
                                    contentDescription = null,
                                    tint = pal.secondaryInk.copy(alpha = 0.65f),
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = if (isEnglish) "No matching contacts" else "مخاطبی با این مشخصات پیدا نشد",
                                    color = pal.secondaryInk,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                if (cleanQuery.isNotEmpty()) {
                                    Text(
                                        text = if (isEnglish) "Tap Next to message \"$cleanQuery\" directly"
                                        else "برای ارسال مستقیم به «$cleanQuery» دکمه بعدی را بزنید",
                                        color = pal.secondaryInk.copy(alpha = 0.75f),
                                        fontSize = 11.5.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 300.dp),
                                contentPadding = PaddingValues(vertical = 4.dp)
                            ) {
                                itemsIndexed(filteredContacts, key = { idx, c -> "${c.phone}_$idx" }) { idx, contact ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                                onOpenChat(contact.phone, contact.name)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        ContactAvatarCircle(
                                            displayName = contact.name,
                                            avatarBitmap = null,
                                            size = 42.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            HighlightedMatchText(
                                                text = contact.name,
                                                query = cleanQuery,
                                                color = pal.primaryInk,
                                                fontSize = 14.8.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            HighlightedMatchText(
                                                text = contact.phone,
                                                query = cleanQuery,
                                                color = pal.secondaryInk,
                                                fontSize = 12.5.sp
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = null,
                                            tint = pal.chevronTint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    if (idx < filteredContacts.lastIndex) {
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = pal.dividerColor,
                                            modifier = Modifier.padding(start = 66.dp, end = 12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = {
                            SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                            onDismiss()
                        }
                    ) {
                        Text(
                            text = strings.cancel,
                            color = pal.secondaryInk,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                            submitQuery()
                        },
                        enabled = cleanQuery.isNotEmpty(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = pal.accent,
                            contentColor = pal.onAccent,
                            disabledContainerColor = pal.chipBg,
                            disabledContentColor = pal.secondaryInk.copy(alpha = 0.55f)
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = strings.nextAction,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("PayamGuard", text))
    Toast.makeText(context, "کپی شد: $text", Toast.LENGTH_SHORT).show()
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FontDropdownSettingRow(
    title: String,
    selectedFontId: String,
    isEnglish: Boolean,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedOption = remember(selectedFontId) {
        appFontOptions.firstOrNull { it.id == selectedFontId } ?: appFontOptions.first()
    }
    val selectedLabel = if (isEnglish) selectedOption.titleEn else selectedOption.titleFa

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded }
        ) {
            OutlinedTextField(
                value = selectedLabel,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.heightIn(max = 320.dp)
            ) {
                appFontOptions.forEach { opt ->
                    val label = if (isEnglish) opt.titleEn else opt.titleFa
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = label,
                                fontFamily = resolveFontFamily(opt.id),
                                fontWeight = if (opt.id == selectedFontId) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            onSelect(opt.id)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}


private enum class SearchFilterCategory {
    UNREAD, KNOWN, UNKNOWN, STARRED, IMAGES, VIDEOS, PLACES, LINKS
}

private data class SearchCategoryCardSpec(
    val category: SearchFilterCategory,
    val labelEn: String,
    val labelFa: String,
    val icon: ImageVector
)

private data class SearchConversationMatch(
    val conversation: ConversationSummary,
    val snippet: String,
    val timestamp: Long,
    val isFromYou: Boolean
)

private fun groupedCardShape(index: Int, total: Int): RoundedCornerShape {
    val outer = 20.dp
    val inner = 4.dp
    return when {
        total <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == total - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

@Composable
private fun HighlightedMatchText(
    text: String,
    query: String,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    fontWeight: FontWeight = FontWeight.Normal,
    maxLines: Int = 1,
    modifier: Modifier = Modifier
) {
    val q = query.trim()
    if (q.isEmpty()) {
        Text(
            text = text,
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
        return
    }
    val pal = LocalAppPaletteTokens.current
    val highlightBg = pal.accent.copy(alpha = if (pal.isDark) 0.30f else 0.22f)
    val highlightFg = if (pal.isDark) Color.White else pal.primaryInk
    val annotated = remember(text, q, highlightBg, highlightFg) {
        buildAnnotatedString {
            val lowerText = text.lowercase()
            val lowerQ = q.lowercase()
            var startIndex = 0
            while (startIndex < text.length) {
                val matchIdx = lowerText.indexOf(lowerQ, startIndex)
                if (matchIdx < 0) {
                    append(text.substring(startIndex))
                    break
                }
                if (matchIdx > startIndex) {
                    append(text.substring(startIndex, matchIdx))
                }
                withStyle(
                    SpanStyle(
                        background = highlightBg,
                        color = highlightFg,
                        fontWeight = FontWeight.SemiBold
                    )
                ) {
                    append(text.substring(matchIdx, matchIdx + q.length))
                }
                startIndex = matchIdx + q.length
            }
        }
    }
    Text(
        text = annotated,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
private fun DedicatedSearchScreen(
    conversations: List<ConversationSummary>,
    archivedConversations: List<ConversationSummary>,
    starredMessages: List<ir.payamguard.sms.data.StarredMessageEntity>,
    settings: ir.payamguard.sms.data.AppSettings,
    initialQuery: String,
    isEnglish: Boolean,
    strings: AppStrings,
    onClose: () -> Unit,
    onOpenConversation: (ConversationSummary) -> Unit,
    onOpenContact: (phone: String, displayName: String) -> Unit
) {
    BackHandler(enabled = true) { onClose() }

    val context = LocalContext.current
    val pal = LocalAppPaletteTokens.current
    val isDark = pal.isDark
    val screenBg = pal.canvasBg
    val pillBg = pal.chipBg
    val cardBg = pal.cardBg
    val cardBorderCol = pal.cardBorder
    val cardSelectedBg = pal.accent.copy(alpha = if (isDark) 0.20f else 0.14f)
    val iconAccent = pal.accent
    val textPrimary = pal.primaryInk
    val textSecondary = pal.secondaryInk

    var query by remember { mutableStateOf(initialQuery) }
    var selectedCategory by remember { mutableStateOf<SearchFilterCategory?>(null) }
    var expandAllConversations by remember { mutableStateOf(false) }
    var expandAllContacts by remember { mutableStateOf(false) }

    // Load all device contacts asynchronously so contacts never messaged before also appear
    var deviceContacts by remember { mutableStateOf<List<DeviceContact>>(emptyList()) }
    LaunchedEffect(Unit) {
        deviceContacts = withContext(Dispatchers.IO) {
            try {
                DeviceContactsHelper.loadAllContacts(context)
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    val allConversations = remember(conversations, archivedConversations) {
        (conversations + archivedConversations).distinctBy { it.normalizedAddress }.sortedByDescending { it.timestamp }
    }
    val convByNorm = remember(allConversations) {
        allConversations.associateBy { it.normalizedAddress }
    }
    val starredAddresses = remember(starredMessages) {
        starredMessages.map { it.messageKey.substringBefore("_") }.toSet()
    }

    // Deep SMS body search across ALL messages on device (not just lastMessage)
    var bodyMatchMap by remember { mutableStateOf<Map<String, Triple<String, Long, Boolean>>>(emptyMap()) }
    LaunchedEffect(query) {
        expandAllConversations = false
        expandAllContacts = false
        val q = query.trim()
        if (q.isEmpty()) {
            bodyMatchMap = emptyMap()
            return@LaunchedEffect
        }
        delay(120)
        bodyMatchMap = withContext(Dispatchers.IO) {
            if (!DeviceSmsHelper.hasReadSmsPermission(context)) return@withContext emptyMap()
            val found = LinkedHashMap<String, Triple<String, Long, Boolean>>()
            try {
                val projection = arrayOf(
                    Telephony.Sms.ADDRESS,
                    Telephony.Sms.BODY,
                    Telephony.Sms.DATE,
                    Telephony.Sms.TYPE
                )
                context.contentResolver.query(
                    Telephony.Sms.CONTENT_URI,
                    projection,
                    "${Telephony.Sms.BODY} LIKE ?",
                    arrayOf("%$q%"),
                    "${Telephony.Sms.DATE} DESC"
                )?.use { cursor ->
                    val addrIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                    val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                    val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
                    val typeIdx = cursor.getColumnIndex(Telephony.Sms.TYPE)
                    while (cursor.moveToNext() && found.size < 60) {
                        val addr = if (addrIdx >= 0) cursor.getString(addrIdx).orEmpty() else ""
                        if (addr.isBlank()) continue
                        val norm = SpamFilterEngine.normalizePhone(addr)
                        if (!found.containsKey(norm)) {
                            val body = if (bodyIdx >= 0) cursor.getString(bodyIdx).orEmpty() else ""
                            val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L
                            val isSent = if (typeIdx >= 0) cursor.getInt(typeIdx) == Telephony.Sms.MESSAGE_TYPE_SENT else false
                            found[norm] = Triple(body, date, isSent)
                        }
                    }
                }
            } catch (_: Exception) {}
            found
        }
    }

    val categories = remember {
        listOf(
            SearchCategoryCardSpec(SearchFilterCategory.UNREAD, "Unread", "خوانده‌نشده", Icons.Default.MarkChatUnread),
            SearchCategoryCardSpec(SearchFilterCategory.KNOWN, "Known", "مخاطبین", Icons.Default.AccountCircle),
            SearchCategoryCardSpec(SearchFilterCategory.UNKNOWN, "Unknown", "ناشناس", Icons.Default.PersonOff),
            SearchCategoryCardSpec(SearchFilterCategory.STARRED, "Starred", "ستاره‌دار", Icons.Default.StarOutline),
            SearchCategoryCardSpec(SearchFilterCategory.IMAGES, "Images", "تصاویر", Icons.Default.Image),
            SearchCategoryCardSpec(SearchFilterCategory.VIDEOS, "Videos", "ویدیوها", Icons.Default.Movie),
            SearchCategoryCardSpec(SearchFilterCategory.PLACES, "Places", "مکان‌ها", Icons.Default.LocationOn),
            SearchCategoryCardSpec(SearchFilterCategory.LINKS, "Links", "لینک‌ها", Icons.Default.Link)
        )
    }

    fun isKnownContact(conv: ConversationSummary): Boolean {
        val name = conv.displayName.trim()
        if (name.isBlank() || name == conv.address.trim()) return false
        return name.any { it.isLetter() }
    }

    // Matching conversations (name, phone, lastMessage, OR deep body search across all SMS)
    val conversationMatches = remember(allConversations, convByNorm, query, selectedCategory, starredAddresses, bodyMatchMap) {
        val q = query.trim().lowercase()
        val results = mutableListOf<SearchConversationMatch>()
        allConversations.forEach { conv ->
            val bodyLower = conv.lastMessage.lowercase()
            val matchesCat = when (selectedCategory) {
                null -> true
                SearchFilterCategory.UNREAD -> conv.unreadCount > 0
                SearchFilterCategory.KNOWN -> isKnownContact(conv)
                SearchFilterCategory.UNKNOWN -> !isKnownContact(conv)
                SearchFilterCategory.STARRED -> starredAddresses.contains(conv.normalizedAddress)
                SearchFilterCategory.IMAGES -> bodyLower.contains("image") || bodyLower.contains("photo") || bodyLower.contains("jpg") || bodyLower.contains("png") || bodyLower.contains("عکس") || bodyLower.contains("تصویر")
                SearchFilterCategory.VIDEOS -> bodyLower.contains("video") || bodyLower.contains("mp4") || bodyLower.contains("ویدیو") || bodyLower.contains("فیلم") || bodyLower.contains("کلیپ")
                SearchFilterCategory.PLACES -> bodyLower.contains("maps.google") || bodyLower.contains("goo.gl/maps") || bodyLower.contains("neshan") || bodyLower.contains("balad") || bodyLower.contains("location") || bodyLower.contains("آدرس") || bodyLower.contains("لوکیشن") || bodyLower.contains("مکان")
                SearchFilterCategory.LINKS -> LinkParser.extractFirstLink(conv.lastMessage) != null || bodyLower.contains("http") || bodyLower.contains("www.") || bodyLower.contains(".ir") || bodyLower.contains(".com")
            }
            if (!matchesCat) return@forEach

            if (q.isBlank()) {
                results.add(SearchConversationMatch(conv, conv.lastMessage, conv.timestamp, false))
            } else {
                val deepHit = bodyMatchMap[conv.normalizedAddress]
                val nameOrAddrHit = conv.displayName.lowercase().contains(q) || conv.address.lowercase().contains(q)
                val lastBodyHit = bodyLower.contains(q)
                when {
                    deepHit != null && !nameOrAddrHit -> {
                        results.add(SearchConversationMatch(conv, deepHit.first, deepHit.second.takeIf { it > 0L } ?: conv.timestamp, deepHit.third))
                    }
                    nameOrAddrHit || lastBodyHit || deepHit != null -> {
                        val snippet = if (deepHit != null && !lastBodyHit) deepHit.first else conv.lastMessage
                        val ts = if (deepHit != null && !lastBodyHit && deepHit.second > 0L) deepHit.second else conv.timestamp
                        val fromYou = if (deepHit != null && !lastBodyHit) deepHit.third else false
                        results.add(SearchConversationMatch(conv, snippet, ts, fromYou))
                    }
                }
            }
        }
        results
    }

    // Matching phone contacts (includes contacts never messaged before!)
    val contactMatches = remember(deviceContacts, query) {
        val q = query.trim().lowercase()
        val qDigits = q.filter { it.isDigit() || it == '+' }
        if (q.isEmpty()) emptyList()
        else deviceContacts.filter { c ->
            c.name.lowercase().contains(q) ||
                c.phone.lowercase().contains(q) ||
                (qDigits.isNotEmpty() && c.phone.filter { it.isDigit() || it == '+' }.contains(qDigits))
        }
    }

    val isTypingSearch = query.isNotBlank()
    val showCategoryResults = !isTypingSearch && selectedCategory != null

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = screenBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Top Pill Search Bar with Back arrow & Clear X
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = pillBg,
                border = BorderStroke(
                    width = if (query.isNotEmpty()) 1.1.dp else 0.85.dp,
                    color = if (query.isNotEmpty()) iconAccent.copy(alpha = 0.55f) else cardBorderCol
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.cancel,
                            tint = textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (query.isEmpty()) {
                            Text(
                                text = if (isEnglish) "Search messages & contacts" else "جستجو در پیام‌ها و مخاطبین",
                                color = textSecondary,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = textPrimary,
                                fontSize = 16.sp
                            ),
                            cursorBrush = SolidColor(iconAccent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = strings.cancel,
                                tint = textPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Mode 1: Typing live search -> Grouped "Conversations" + "Contacts" (matching reference screenshot)
            if (isTypingSearch) {
                if (conversationMatches.isEmpty() && contactMatches.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isEnglish) "No matching messages or contacts" else "پیام یا مخاطبی یافت نشد",
                            color = textSecondary,
                            fontSize = 14.5.sp
                        )
                    }
                } else {
                    val shownConvs = if (expandAllConversations) conversationMatches else conversationMatches.take(3)
                    val shownContacts = if (expandAllContacts) contactMatches else contactMatches.take(3)

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        // Section 1: Conversations
                        if (conversationMatches.isNotEmpty()) {
                            item(key = "hdr_conversations") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isEnglish) "Conversations" else "گفتگوها",
                                        color = textPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (conversationMatches.size > 3) {
                                        Text(
                                            text = if (expandAllConversations) {
                                                if (isEnglish) "Show less" else "کمتر"
                                            } else {
                                                if (isEnglish) "See all" else "مشاهده همه"
                                            },
                                            color = iconAccent,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { expandAllConversations = !expandAllConversations }
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            items(shownConvs.size, key = { idx -> "conv_${shownConvs[idx].conversation.normalizedAddress}" }) { idx ->
                                val match = shownConvs[idx]
                                val conv = match.conversation
                                val cardShape = groupedCardShape(idx, shownConvs.size)
                                val dateStr = CalibratedDateFormatter.formatListTimestamp(
                                    match.timestamp,
                                    settings.calendarType,
                                    settings.jalaliDayOffset,
                                    settings.language
                                )
                                val snippetDisplay = if (match.isFromYou) {
                                    (if (isEnglish) "You: " else "شما: ") + match.snippet
                                } else {
                                    match.snippet
                                }

                                Surface(
                                    onClick = { onOpenConversation(conv) },
                                    shape = cardShape,
                                    color = cardBg,
                                    border = BorderStroke(0.65.dp, cardBorderCol),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        ContactAvatarCircle(
                                            displayName = conv.displayName,
                                            avatarBitmap = conv.avatarBitmap,
                                            size = 44.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                HighlightedMatchText(
                                                    text = conv.displayName,
                                                    query = query,
                                                    color = textPrimary,
                                                    fontSize = 15.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = dateStr,
                                                    color = textSecondary,
                                                    fontSize = 12.5.sp,
                                                    maxLines = 1
                                                )
                                            }
                                            Spacer(Modifier.height(3.dp))
                                            HighlightedMatchText(
                                                text = snippetDisplay,
                                                query = query,
                                                color = textSecondary,
                                                fontSize = 13.5.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Section 2: Contacts (including people never messaged before)
                        if (contactMatches.isNotEmpty()) {
                            item(key = "hdr_contacts") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp)
                                        .padding(top = if (conversationMatches.isNotEmpty()) 18.dp else 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isEnglish) "Contacts" else "مخاطبین",
                                        color = textPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (contactMatches.size > 3) {
                                        Text(
                                            text = if (expandAllContacts) {
                                                if (isEnglish) "Show less" else "کمتر"
                                            } else {
                                                if (isEnglish) "See all" else "مشاهده همه"
                                            },
                                            color = iconAccent,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { expandAllContacts = !expandAllContacts }
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            items(shownContacts.size, key = { idx -> "contact_${shownContacts[idx].phone}_$idx" }) { idx ->
                                val contact = shownContacts[idx]
                                val cardShape = groupedCardShape(idx, shownContacts.size)

                                Surface(
                                    onClick = { onOpenContact(contact.phone, contact.name) },
                                    shape = cardShape,
                                    color = cardBg,
                                    border = BorderStroke(0.65.dp, cardBorderCol),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        ContactAvatarCircle(
                                            displayName = contact.name,
                                            avatarBitmap = null,
                                            size = 44.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            HighlightedMatchText(
                                                text = contact.name,
                                                query = query,
                                                color = textPrimary,
                                                fontSize = 15.5.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Spacer(Modifier.height(3.dp))
                                            HighlightedMatchText(
                                                text = contact.phone,
                                                query = query,
                                                color = textSecondary,
                                                fontSize = 13.5.sp
                                            )
                                        }
                                        Text(
                                            text = if (isEnglish) "Mobile" else "موبایل",
                                            color = textSecondary,
                                            fontSize = 12.5.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Mode 2: Empty query -> 8-card Category Filter Grid
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    categories.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { spec ->
                                val isSelected = selectedCategory == spec.category
                                Surface(
                                    onClick = {
                                        selectedCategory = if (isSelected) null else spec.category
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (isSelected) cardSelectedBg else cardBg,
                                    border = if (isSelected) {
                                        BorderStroke(1.2.dp, iconAccent.copy(alpha = 0.78f))
                                    } else {
                                        BorderStroke(0.8.dp, cardBorderCol)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(58.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = spec.icon,
                                            contentDescription = null,
                                            tint = iconAccent,
                                            modifier = Modifier.size(21.dp)
                                        )
                                        Text(
                                            text = if (isEnglish) spec.labelEn else spec.labelFa,
                                            color = textPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (showCategoryResults) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = if (isEnglish) "${conversationMatches.size} result(s)" else "${conversationMatches.size} نتیجه",
                        color = textSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                    if (conversationMatches.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isEnglish) "No matching messages" else "پیامی با این مشخصات یافت نشد",
                                color = textSecondary,
                                fontSize = 14.sp
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)
                        ) {
                            items(conversationMatches.size, key = { idx -> "cat_${conversationMatches[idx].conversation.normalizedAddress}" }) { idx ->
                                val match = conversationMatches[idx]
                                val conv = match.conversation
                                Surface(
                                    onClick = { onOpenConversation(conv) },
                                    shape = groupedCardShape(idx, conversationMatches.size),
                                    color = cardBg,
                                    border = BorderStroke(0.65.dp, cardBorderCol),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        ContactAvatarCircle(
                                            displayName = conv.displayName,
                                            avatarBitmap = conv.avatarBitmap,
                                            size = 42.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = conv.displayName,
                                                color = textPrimary,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = match.snippet,
                                                color = textSecondary,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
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
}
@Composable
private fun DefaultSmsOnboardingScreen(
    appTitle: String,
    isEnglish: Boolean,
    onRequestDefaultSms: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val bgColor = if (isDark) Color(0xFF141210) else Color(0xFFFAFAFC)
    val headerBg = if (isDark) Color(0xFF1E1B18) else Color(0xFFF3F4F6)
    val titleColor = if (isDark) Color(0xFFF4F4F6) else Color(0xFF111827)
    val promptColor = if (isDark) Color(0xFFD6D3D1) else Color(0xFF374151)

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {},
        color = bgColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            // Top bar matching the clean Messages default-app onboarding header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg)
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = appTitle,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Centered interactive Bencho Particles hero + prompt + Bencho SlideToConfirm
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                ParticlesHero(
                    size = 276.dp,
                    reach = 82f,
                    force = 62f
                )

                Spacer(Modifier.height(28.dp))

                Text(
                    text = if (isEnglish) {
                        "To use $appTitle, make it your default SMS app"
                    } else {
                        "برای استفاده از $appTitle، آن را به عنوان پیام‌رسان پیش‌فرض تنظیم کنید"
                    },
                    fontSize = 15.5.sp,
                    lineHeight = 23.sp,
                    fontWeight = FontWeight.Normal,
                    color = promptColor,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(28.dp))

                BenchoSlideToConfirm(
                    label = if (isEnglish) "Slide to set default SMS" else "برای پیش‌فرض شدن بکشید",
                    confirmedLabel = if (isEnglish) "Opening system prompt..." else "در حال تنظیم...",
                    onConfirm = onRequestDefaultSms,
                    width = 296.dp,
                    height = 56.dp
                )
            }
        }
    }
}


@Composable
private fun OverlaySystemNoticeDialog(
    isEnglish: Boolean,
    isMascotMode: Boolean,
    hasOverlayPermission: Boolean,
    onOpenOverlayPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = BeuiSettingsTokens.isDark()
    val cardBg = if (isDark) Color(0xFF14161D) else Color.White
    val previewBg = if (isDark) Color(0xFF1E212B) else Color(0xFFF3F4F6)
    val primaryInk = BeuiSettingsTokens.primaryInk()
    val secondaryInk = BeuiSettingsTokens.secondaryInk()
    val accentCol = BeuiSettingsTokens.activeAccent()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cardBg,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accentCol.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Layers,
                    contentDescription = null,
                    tint = accentCol,
                    modifier = Modifier.size(22.dp)
                )
            }
        },
        title = {
            Text(
                text = if (isEnglish) {
                    if (isMascotMode) "About Cute Mascot Overlay" else "About Floating Popup Overlay"
                } else {
                    if (isMascotMode) "نکته مهم درباره پاپ‌آپ آواتار بامزه" else "نکته مهم درباره پاپ‌آپ شناور"
                },
                color = primaryInk,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(previewBg)
                        .border(0.8.dp, BeuiSettingsTokens.cardBorder(), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Android System · now",
                        color = secondaryInk,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Amessages is displaying over other apps",
                        color = primaryInk,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text(
                    text = if (isEnglish) {
                        "Because this mode draws over other apps, Android may briefly show the system notice above while the popup is visible (it disappears automatically once closed)."
                    } else {
                        "چون این حالت روی برنامه‌های دیگر نمایش داده می‌شود، ممکن است سیستم‌عامل اندروید هنگام ظاهر شدن پاپ‌آپ، اعلان بالا را موقتاً نشان دهد (با بسته شدن پاپ‌آپ خودش حذف می‌شود)."
                    },
                    color = secondaryInk,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp
                )

                Text(
                    text = if (isEnglish) {
                        "To hide or silence it:\n1. Long-press that Android System notification for 2 seconds.\n2. Tap More / Settings and turn its switch off (or set to Silent / Minimize if locked)."
                    } else {
                        "برای مخفی یا بی‌صدا کردن این اعلان:\n۱. وقتی اعلان بالا ظاهر شد، ۲ ثانیه انگشتتان را روی آن نگه دارید.\n۲. وارد More / Settings شوید و کلید آن را خاموش کنید (اگر کلیدش قفل بود روی Silent یا Minimize بگذارید)."
                    },
                    color = primaryInk.copy(alpha = 0.90f),
                    fontSize = 12.5.sp,
                    lineHeight = 20.sp
                )
            }
        },
        confirmButton = {
            if (!hasOverlayPermission) {
                Button(
                    onClick = onOpenOverlayPermission,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentCol)
                ) {
                    Text(
                        text = if (isEnglish) "Grant Permission" else "فعال‌سازی مجوز",
                        color = LocalAppPaletteTokens.current.onAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentCol)
                ) {
                    Text(
                        text = if (isEnglish) "Got it" else "متوجه شدم",
                        color = LocalAppPaletteTokens.current.onAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        dismissButton = {
            if (!hasOverlayPermission) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = if (isEnglish) "Later" else "بعداً",
                        color = secondaryInk
                    )
                }
            }
        }
    )
}
