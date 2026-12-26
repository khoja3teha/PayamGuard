package ir.payamguard.sms.ui

import android.app.Application
import android.net.Uri
import ir.payamguard.sms.data.BackupExportResult
import ir.payamguard.sms.data.BackupPreviewInfo
import ir.payamguard.sms.data.BackupRestoreResult
import ir.payamguard.sms.data.OfflineBackupManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.payamguard.sms.AppStateTracker
import ir.payamguard.sms.SmsEventBus
import ir.payamguard.sms.data.AppSettings
import ir.payamguard.sms.data.ContactPreferenceEntity
import ir.payamguard.sms.data.FilterRuleEntity
import ir.payamguard.sms.data.LearnedTokenEntity
import ir.payamguard.sms.data.PayamGuardDatabase
import ir.payamguard.sms.data.QuarantinedMessageEntity
import ir.payamguard.sms.data.ScheduledSmsEntity
import ir.payamguard.sms.data.TrashedSmsEntity
import ir.payamguard.sms.data.SettingsPrefs
import ir.payamguard.sms.data.StarredMessageEntity
import ir.payamguard.sms.domain.OfflineSmsAgent
import ir.payamguard.sms.domain.OtpExtractor
import ir.payamguard.sms.domain.AvatarAutoMoodEngine
import ir.payamguard.sms.domain.SmartCleanerEngine
import ir.payamguard.sms.domain.SpamFilterEngine
import ir.payamguard.sms.sms.ConversationSummary
import ir.payamguard.sms.sms.DeviceContactsHelper
import ir.payamguard.sms.sms.DeviceSmsHelper
import ir.payamguard.sms.sms.NotificationHelper
import ir.payamguard.sms.sms.ScheduledSmsScheduler
import ir.payamguard.sms.sms.SmsAnalyticsStats
import ir.payamguard.sms.sms.SmsItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar

data class AgentChatMessage(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val searchHits: List<OfflineSmsAgent.AgentSearchHit> = emptyList(),
    val otpHits: List<OfflineSmsAgent.OtpHit> = emptyList(),
    val bankSummary: OfflineSmsAgent.BankSummary? = null,
    val replyDrafts: List<Pair<String, String>> = emptyList(),
    val replyTargetPhone: String? = null,
    val replyTargetName: String? = null,
    val suggestedFollowUps: List<String> = emptyList(),
    val pendingAction: OfflineSmsAgent.AgentActionRequest? = null,
    val actionResolved: Boolean = false
)

data class BackupUiState(
    val isBusy: Boolean = false,
    val operation: String = "IDLE",
    val progress: Float = 0f,
    val indeterminate: Boolean = false,
    val currentStep: Int = 0,
    val totalSteps: Int = 4,
    val stageLabel: String = "",
    val isCompleted: Boolean = false,
    val lastMessage: String? = null,
    val isError: Boolean = false
)

class PayamGuardViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext
    private val db = PayamGuardDatabase.getInstance(context)
    private val ruleDao = db.filterRuleDao()
    private val quarantineDao = db.quarantinedMessageDao()
    private val contactPrefDao = db.contactPreferenceDao()
    private val starredDao = db.starredMessageDao()
    private val learnedTokenDao = db.learnedTokenDao()
    private val scheduledSmsDao = db.scheduledSmsDao()
    private val trashedSmsDao = db.trashedSmsDao()
    private val settingsPrefs = SettingsPrefs(context)

    val rules: StateFlow<List<FilterRuleEntity>> = ruleDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val quarantined: StateFlow<List<QuarantinedMessageEntity>> = quarantineDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val contactPrefs: StateFlow<List<ContactPreferenceEntity>> = contactPrefDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val starredMessages: StateFlow<List<StarredMessageEntity>> = starredDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val learnedTokens: StateFlow<List<LearnedTokenEntity>> = learnedTokenDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scheduledSms: StateFlow<List<ScheduledSmsEntity>> = scheduledSmsDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashedSms: StateFlow<List<TrashedSmsEntity>> = trashedSmsDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _cleanerReport = MutableStateFlow<SmartCleanerEngine.CleanerScanReport?>(null)
    val cleanerReport: StateFlow<SmartCleanerEngine.CleanerScanReport?> = _cleanerReport.asStateFlow()

    private val _isScanningCleaner = MutableStateFlow(false)
    val isScanningCleaner: StateFlow<Boolean> = _isScanningCleaner.asStateFlow()

    @Volatile
    private var lastAutoCleanRunMs: Long = 0L

    private val _conversations = MutableStateFlow<List<ConversationSummary>>(emptyList())
    val conversations: StateFlow<List<ConversationSummary>> = _conversations.asStateFlow()

    private val _isLoadingConversations = MutableStateFlow(DeviceSmsHelper.hasReadSmsPermission(context))
    val isLoadingConversations: StateFlow<Boolean> = _isLoadingConversations.asStateFlow()

    private var refreshJob: Job? = null

    private val _archivedConversations = MutableStateFlow<List<ConversationSummary>>(emptyList())
    val archivedConversations: StateFlow<List<ConversationSummary>> = _archivedConversations.asStateFlow()

    private val _activeMessages = MutableStateFlow<List<SmsItem>>(emptyList())
    val activeMessages: StateFlow<List<SmsItem>> = _activeMessages.asStateFlow()

    private val _settings = MutableStateFlow(settingsPrefs.load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _isDefaultSms = MutableStateFlow(DeviceSmsHelper.isDefaultSmsApp(context))
    val isDefaultSms: StateFlow<Boolean> = _isDefaultSms.asStateFlow()

    private val _smsStats = MutableStateFlow(SmsAnalyticsStats())
    val smsStats: StateFlow<SmsAnalyticsStats> = _smsStats.asStateFlow()

    private val _autoMoodResult = MutableStateFlow<AvatarAutoMoodEngine.AutoMoodResult?>(null)
    val autoMoodResult: StateFlow<AvatarAutoMoodEngine.AutoMoodResult?> = _autoMoodResult.asStateFlow()

    private val _backupState = MutableStateFlow(BackupUiState())
    val backupState: StateFlow<BackupUiState> = _backupState.asStateFlow()

    private var currentActiveAddress: String? = null

    private val _agentMessages = MutableStateFlow(
        listOf(
            AgentChatMessage(
                isUser = false,
                text = "سلام! من دستیار هوشمند و کاملاً آفلاین Amessages هستم.\n" +
                    "بدون دسترسی به اینترنت می‌تونم گزارش دقیق بانکی، استخراج رمز پویا، اسکن و پاک‌سازی هوشمند پیام‌های اضافی (با سطل زباله قابل بازگردانی)، بررسی مود آواتار، زمان‌بندی پیامک و کنترل تمام تنظیمات جدید (آواتار بامزه، Platen، مرتب‌سازی اینباکس و تب بار) رو برات انجام بدم.",
                suggestedFollowUps = listOf(
                    "آخرین رمز پویا چی بود؟",
                    "امروز چقدر واریز و برداشت شده؟",
                    "صندوقم چقدر شلوغه؟",
                    "حال آواتارم چطوره؟"
                )
            )
        )
    )
    val agentMessages: StateFlow<List<AgentChatMessage>> = _agentMessages.asStateFlow()

    private val _isAgentThinking = MutableStateFlow(false)
    val isAgentThinking: StateFlow<Boolean> = _isAgentThinking.asStateFlow()

    private val _agentNavTarget = MutableStateFlow<OfflineSmsAgent.NavigationTarget?>(null)
    val agentNavTarget: StateFlow<OfflineSmsAgent.NavigationTarget?> = _agentNavTarget.asStateFlow()

    private var agentMemory = OfflineSmsAgent.ConversationMemory()
    private var agentJob: Job? = null

    fun stopAgentCommand() {
        val job = agentJob
        if (job != null && job.isActive) {
            job.cancel()
            agentJob = null
            _isAgentThinking.value = false
            _agentMessages.value = _agentMessages.value + AgentChatMessage(
                isUser = false,
                text = "پاسخ‌دهی متوقف شد."
            )
        }
    }

    fun consumeAgentNavigation() {
        _agentNavTarget.value = null
    }

    init {
        // Start loading SMS conversations immediately on ViewModel creation
        refreshAll()
        viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                processDueScheduledSms()
                delay(15_000L)
            }
        }
        // Live refresh whenever an SMS arrives or is replied to from Notification / Popup
        viewModelScope.launch(Dispatchers.IO) {
            SmsEventBus.events.collect { ev ->
                val active = currentActiveAddress
                if (!active.isNullOrBlank()) {
                    if (ev.address == null ||
                        SpamFilterEngine.normalizePhone(ev.address).equals(
                            SpamFilterEngine.normalizePhone(active),
                            ignoreCase = true
                        )
                    ) {
                        _activeMessages.value = DeviceSmsHelper.loadMessagesForAddress(context, active)
                    }
                }
                refreshAll()
            }
        }
    }

    private suspend fun processDueScheduledSms() {
        val sent = ScheduledSmsScheduler.processDueScheduledSms(context)
        val now = System.currentTimeMillis()
        if (now - lastAutoCleanRunMs >= 30L * 60_000L) {
            lastAutoCleanRunMs = now
            val cleaned = runAutoCleanInternal()
            if (sent > 0 || cleaned > 0) refreshAll()
        } else if (sent > 0) {
            refreshAll()
        }
    }

    private suspend fun runAutoCleanInternal(): Int {
        val s = _settings.value
        val now = System.currentTimeMillis()
        var totalAffected = 0
        try {
            totalAffected += trashedSmsDao.deleteExpired(now)
            if (s.autoCleanQuarantineDays > 0) {
                val qCutoff = now - s.autoCleanQuarantineDays * 86_400_000L
                totalAffected += quarantineDao.deleteOlderThan(qCutoff)
            }
            if (s.autoCleanOtpEnabled && DeviceSmsHelper.isDefaultSmsApp(context) && DeviceSmsHelper.hasReadSmsPermission(context)) {
                DeviceContactsHelper.preloadContactDirectory(context)
                val allMsgs = DeviceSmsHelper.loadAllMessagesForCleaning(context, limit = 1200)
                val starKeys = starredDao.getAll().map { it.messageKey }.toHashSet()
                val pinnedAddrs = contactPrefDao.getAll().filter { it.isPinned }.map { it.normalizedAddress }.toHashSet()
                val report = SmartCleanerEngine.scan(
                    allMessages = allMsgs,
                    starredKeys = starKeys,
                    pinnedNormalizedAddresses = pinnedAddrs,
                    safeGuards = SmartCleanerEngine.SafeGuards(
                        protectStarred = true,
                        protectPinned = true,
                        protectBankTransactions = true,
                        protectSavedContacts = s.cleanerProtectContacts
                    ),
                    otpExpiryHours = s.autoCleanOtpHours,
                    nowMillis = now
                )
                if (report.expiredOtps.isNotEmpty()) {
                    val expiresAt = now + s.trashRetentionDays.coerceAtLeast(1) * 86_400_000L
                    val toTrash = mutableListOf<TrashedSmsEntity>()
                    for (cand in report.expiredOtps) {
                        if (DeviceSmsHelper.deleteMessageById(context, cand.sms.id)) {
                            toTrash.add(
                                TrashedSmsEntity(
                                    originalSmsId = cand.sms.id,
                                    address = cand.sms.address,
                                    displayName = cand.displayName,
                                    body = cand.sms.body,
                                    originalDate = cand.sms.date,
                                    smsType = cand.sms.type,
                                    read = cand.sms.read,
                                    categoryTag = "OTP",
                                    deletedAt = now,
                                    expiresAt = expiresAt
                                )
                            )
                            totalAffected++
                        }
                    }
                    if (toTrash.isNotEmpty()) trashedSmsDao.insertAll(toTrash)
                }
            }
        } catch (_: Throwable) {}
        return totalAffected
    }

    fun runAutoCleanNow(onDone: (Int) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            lastAutoCleanRunMs = System.currentTimeMillis()
            val cleaned = runAutoCleanInternal()
            if (cleaned > 0) refreshAll()
            launch(Dispatchers.Main) { onDone(cleaned) }
        }
    }

    fun scanForSmartCleaner(
        otpExpiryHours: Int = _settings.value.autoCleanOtpHours,
        oldDaysThreshold: Int = 90,
        customKeyword: String = ""
    ) {
        if (!DeviceSmsHelper.hasReadSmsPermission(context)) {
            _cleanerReport.value = SmartCleanerEngine.CleanerScanReport()
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _isScanningCleaner.value = true
            try {
                DeviceContactsHelper.preloadContactDirectory(context)
                val allMsgs = DeviceSmsHelper.loadAllMessagesForCleaning(context, limit = 4000)
                val starKeys = starredDao.getAll().map { it.messageKey }.toHashSet()
                val pinnedAddrs = contactPrefDao.getAll().filter { it.isPinned }.map { it.normalizedAddress }.toHashSet()
                val s = _settings.value
                _cleanerReport.value = SmartCleanerEngine.scan(
                    allMessages = allMsgs,
                    starredKeys = starKeys,
                    pinnedNormalizedAddresses = pinnedAddrs,
                    safeGuards = SmartCleanerEngine.SafeGuards(
                        protectStarred = true,
                        protectPinned = true,
                        protectBankTransactions = s.cleanerProtectBank,
                        protectSavedContacts = s.cleanerProtectContacts
                    ),
                    otpExpiryHours = otpExpiryHours,
                    oldDaysThreshold = oldDaysThreshold,
                    customKeyword = customKeyword
                )
            } finally {
                _isScanningCleaner.value = false
            }
        }
    }

    fun cleanSelectedCandidates(
        candidates: List<SmartCleanerEngine.CleanerCandidate>,
        moveToTrash: Boolean = true,
        otpExpiryHours: Int = _settings.value.autoCleanOtpHours,
        oldDaysThreshold: Int = 90,
        customKeyword: String = "",
        onDone: (Int) -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            if (candidates.isEmpty() || !DeviceSmsHelper.isDefaultSmsApp(context)) {
                launch(Dispatchers.Main) { onDone(0) }
                return@launch
            }
            val now = System.currentTimeMillis()
            val retentionDays = _settings.value.trashRetentionDays.coerceAtLeast(1)
            val expiresAt = now + retentionDays * 86_400_000L
            val trashedEntities = mutableListOf<TrashedSmsEntity>()
            var deletedCount = 0

            for (cand in candidates) {
                val ok = DeviceSmsHelper.deleteMessageById(context, cand.sms.id)
                if (ok) {
                    deletedCount++
                    if (moveToTrash) {
                        trashedEntities.add(
                            TrashedSmsEntity(
                                originalSmsId = cand.sms.id,
                                address = cand.sms.address,
                                displayName = cand.displayName,
                                body = cand.sms.body,
                                originalDate = cand.sms.date,
                                smsType = cand.sms.type,
                                read = cand.sms.read,
                                categoryTag = cand.category.id,
                                deletedAt = now,
                                expiresAt = expiresAt
                            )
                        )
                    }
                }
            }
            if (trashedEntities.isNotEmpty()) trashedSmsDao.insertAll(trashedEntities)
            if (deletedCount > 0) {
                refreshAll()
                scanForSmartCleaner(otpExpiryHours, oldDaysThreshold, customKeyword)
            }
            launch(Dispatchers.Main) { onDone(deletedCount) }
        }
    }

    fun clearQuarantineFromCleaner(onDone: (Int) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val count = quarantineDao.getAll().size
            if (count > 0) {
                quarantineDao.clearAll()
                refreshAll()
            }
            launch(Dispatchers.Main) { onDone(count) }
        }
    }

    fun restoreFromTrash(items: List<TrashedSmsEntity>, onDone: (Int) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            if (items.isEmpty() || !DeviceSmsHelper.isDefaultSmsApp(context)) {
                launch(Dispatchers.Main) { onDone(0) }
                return@launch
            }
            var restored = 0
            for (item in items) {
                val ok = DeviceSmsHelper.restoreSmsToSystem(
                    context = context,
                    address = item.address,
                    body = item.body,
                    originalDate = item.originalDate,
                    smsType = item.smsType,
                    read = item.read
                )
                if (ok) {
                    trashedSmsDao.deleteById(item.id)
                    restored++
                }
            }
            if (restored > 0) refreshAll()
            launch(Dispatchers.Main) { onDone(restored) }
        }
    }

    fun permanentlyDeleteTrashItem(item: TrashedSmsEntity) {
        viewModelScope.launch(Dispatchers.IO) { trashedSmsDao.deleteById(item.id) }
    }

    fun emptyTrash(onDone: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            trashedSmsDao.clearAll()
            launch(Dispatchers.Main) { onDone() }
        }
    }

    fun refreshAll() {
        _isDefaultSms.value = DeviceSmsHelper.isDefaultSmsApp(context)
        if (!DeviceSmsHelper.hasReadSmsPermission(context)) {
            _isLoadingConversations.value = false
            return
        }
        if (_conversations.value.isEmpty()) {
            _isLoadingConversations.value = true
        }
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch(Dispatchers.IO) {
            val allRules = ruleDao.getAll()
            val blocked = allRules
                .filter { it.type == "BLOCK_SENDER" }
                .map { SpamFilterEngine.normalizePhone(it.pattern) }
                .toSet()
            val prefMap = contactPrefDao.getAll().associateBy { it.normalizedAddress }

            // Stage 1: Instant single-pass SMS load (no blocking per-thread contact IPC)
            val (inboxFast, archFast) = DeviceSmsHelper.loadConversationsSplit(context, blocked, prefMap)
            _conversations.value = inboxFast
            _archivedConversations.value = archFast
            _isLoadingConversations.value = false

            // Stage 2: Fast single-query contact directory preload + thumbnail enrichment
            DeviceContactsHelper.preloadContactDirectory(context)
            val inboxEnriched = DeviceSmsHelper.enrichConversationsWithContacts(context, inboxFast)
            val archEnriched = DeviceSmsHelper.enrichConversationsWithContacts(context, archFast)
            if (inboxEnriched != inboxFast) _conversations.value = inboxEnriched
            if (archEnriched != archFast) _archivedConversations.value = archEnriched

            // Stage 3: Compute analytics stats in background without blocking inbox render
            val qList = quarantineDao.getAll()
            val thirtyDaysAgo = System.currentTimeMillis() - 30L * 86_400_000L
            val qRecent = qList.count { it.timestamp >= thirtyDaysAgo }
            _smsStats.value = DeviceSmsHelper.computeSmsStats(
                context = context,
                quarantinedCount = qList.size,
                quarantinedLast30DaysCount = qRecent,
                archivedCount = archEnriched.size,
                blockedSendersCount = blocked.size
            )

            // Stage 4: Update offline Auto Mood for VISI Profile Avatar when enabled
            val curSettings = _settings.value
            if (curSettings.profileAvatarEnabled && curSettings.profileAvatarAutoMood) {
                val now = System.currentTimeMillis()
                val recent = DeviceSmsHelper.loadMessagesSince(context, now - 48L * 3_600_000L, limit = 25)
                val unreadSum = inboxEnriched.sumOf { it.unreadCount }
                _autoMoodResult.value = AvatarAutoMoodEngine.analyze(
                    recentMessages = recent,
                    blockedAddresses = blocked,
                    unreadTotal = unreadSum,
                    includeBank = curSettings.profileAvatarAutoMoodFromBank,
                    includeChats = curSettings.profileAvatarAutoMoodFromChat,
                    nowMillis = now
                )
            }
        }
    }

    fun refreshAutoMoodNow() {
        val curSettings = _settings.value
        if (!curSettings.profileAvatarAutoMood) return
        if (!DeviceSmsHelper.hasReadSmsPermission(context)) return
        viewModelScope.launch(Dispatchers.IO) {
            val allRules = ruleDao.getAll()
            val blocked = allRules
                .filter { it.type == "BLOCK_SENDER" }
                .map { SpamFilterEngine.normalizePhone(it.pattern) }
                .toSet()
            val now = System.currentTimeMillis()
            val recent = DeviceSmsHelper.loadMessagesSince(context, now - 48L * 3_600_000L, limit = 25)
            val unreadSum = _conversations.value.sumOf { it.unreadCount }
            _autoMoodResult.value = AvatarAutoMoodEngine.analyze(
                recentMessages = recent,
                blockedAddresses = blocked,
                unreadTotal = unreadSum,
                includeBank = curSettings.profileAvatarAutoMoodFromBank,
                includeChats = curSettings.profileAvatarAutoMoodFromChat,
                nowMillis = now
            )
        }
    }

    fun loadConversation(address: String, threadIdToMarkRead: Long = -1L) {
        currentActiveAddress = address
        AppStateTracker.setActiveChat(address)
        NotificationHelper.cancelNotificationForSender(context, address)
        viewModelScope.launch(Dispatchers.IO) {
            if (threadIdToMarkRead > 0) {
                DeviceSmsHelper.markThreadAsRead(context, threadIdToMarkRead)
            } else {
                DeviceSmsHelper.markAddressAsRead(context, address)
            }
            _activeMessages.value = DeviceSmsHelper.loadMessagesForAddress(context, address)
            refreshAll()
        }
    }

    fun clearActiveConversation() {
        currentActiveAddress = null
        AppStateTracker.setActiveChat(null)
    }

    fun sendSms(address: String, text: String, extraRecipientsCsv: String = "", onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = DeviceSmsHelper.sendSms(context, address, text)
            val extras = extraRecipientsCsv.split(",", "،", ";")
                .map { it.trim() }
                .filter { it.isNotBlank() }
            for (extra in extras) {
                DeviceSmsHelper.sendSms(context, extra, text)
            }
            if (ok) {
                _activeMessages.value = DeviceSmsHelper.loadMessagesForAddress(context, address)
                refreshAll()
            }
            launch(Dispatchers.Main) { onDone(ok) }
        }
    }

    fun scheduleSms(
        address: String,
        displayName: String,
        text: String,
        scheduledAt: Long,
        deleteAfterSend: Boolean = false,
        batchId: String = "",
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val id = scheduledSmsDao.insert(
                ScheduledSmsEntity(
                    address = address,
                    displayName = displayName.ifBlank { address },
                    body = text,
                    scheduledAt = scheduledAt,
                    deleteAfterSend = deleteAfterSend,
                    batchId = batchId
                )
            )
            ScheduledSmsScheduler.scheduleAlarm(context, id, scheduledAt)
            launch(Dispatchers.Main) { onDone(id > 0L) }
        }
    }

    fun scheduleBulkSms(
        recipients: List<Pair<String, String>>,
        text: String,
        scheduledAt: Long,
        deleteAfterSend: Boolean,
        onDone: (Int) -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleanText = text.trim()
            if (cleanText.isBlank() || recipients.isEmpty()) {
                launch(Dispatchers.Main) { onDone(0) }
                return@launch
            }
            val batchId = "bulk_${System.currentTimeMillis()}"
            var scheduledCount = 0
            for ((idx, pair) in recipients.withIndex()) {
                val (addr, name) = pair
                if (addr.isBlank()) continue
                val triggerAt = scheduledAt + (idx * 500L)
                val id = scheduledSmsDao.insert(
                    ScheduledSmsEntity(
                        address = addr,
                        displayName = name.ifBlank { addr },
                        body = cleanText,
                        scheduledAt = triggerAt,
                        deleteAfterSend = deleteAfterSend,
                        batchId = batchId
                    )
                )
                if (id > 0L) {
                    ScheduledSmsScheduler.scheduleAlarm(context, id, triggerAt)
                    scheduledCount++
                }
            }
            launch(Dispatchers.Main) { onDone(scheduledCount) }
        }
    }

    fun sendBulkSmsNow(
        recipients: List<Pair<String, String>>,
        text: String,
        deleteAfterSend: Boolean,
        onProgress: (sentSoFar: Int, total: Int) -> Unit = { _, _ -> },
        onDone: (successCount: Int, total: Int) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleanText = text.trim()
            val validList = recipients.filter { it.first.isNotBlank() }
            if (cleanText.isBlank() || validList.isEmpty()) {
                launch(Dispatchers.Main) { onDone(0, 0) }
                return@launch
            }
            var okCount = 0
            val total = validList.size
            for ((idx, pair) in validList.withIndex()) {
                val (addr, _) = pair
                val ok = DeviceSmsHelper.sendSms(
                    context = context,
                    destination = addr,
                    text = cleanText,
                    saveToSentDb = !deleteAfterSend
                )
                if (ok) okCount++
                val progressNow = idx + 1
                launch(Dispatchers.Main) { onProgress(progressNow, total) }
                if (idx < validList.lastIndex) delay(260L)
            }
            if (!deleteAfterSend && okCount > 0) refreshAll()
            launch(Dispatchers.Main) { onDone(okCount, total) }
        }
    }

    fun sendScheduledNow(item: ScheduledSmsEntity, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            ScheduledSmsScheduler.cancelAlarm(context, item.id)
            val ok = DeviceSmsHelper.sendSms(
                context = context,
                destination = item.address,
                text = item.body,
                saveToSentDb = !item.deleteAfterSend
            )
            scheduledSmsDao.updateStatus(item.id, if (ok) "SENT" else "FAILED")
            if (ok && !item.deleteAfterSend) refreshAll()
            launch(Dispatchers.Main) { onDone(ok) }
        }
    }

    fun cancelScheduledSms(item: ScheduledSmsEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            ScheduledSmsScheduler.cancelAlarm(context, item.id)
            scheduledSmsDao.updateStatus(item.id, "CANCELLED")
        }
    }

    fun deleteScheduledSms(item: ScheduledSmsEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            ScheduledSmsScheduler.cancelAlarm(context, item.id)
            scheduledSmsDao.deleteById(item.id)
        }
    }

    fun clearCompletedScheduledSms() {
        viewModelScope.launch(Dispatchers.IO) { scheduledSmsDao.clearCompleted() }
    }

    fun deleteMessage(address: String, messageId: Long, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = DeviceSmsHelper.deleteMessageById(context, messageId)
            if (ok) {
                _activeMessages.value = DeviceSmsHelper.loadMessagesForAddress(context, address)
                refreshAll()
            }
            launch(Dispatchers.Main) { onDone(ok) }
        }
    }

    fun deleteThread(threadId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            DeviceSmsHelper.deleteThreadById(context, threadId)
            refreshAll()
        }
    }

    fun toggleStarMessage(address: String, msg: SmsItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val key = "${SpamFilterEngine.normalizePhone(address)}_${msg.id}_${msg.date}"
            val exists = starredDao.getAll().any { it.messageKey == key }
            if (exists) {
                starredDao.deleteByKey(key)
            } else {
                starredDao.upsert(StarredMessageEntity(key, address, msg.body, msg.date))
            }
        }
    }

    fun unstarMessageByKey(messageKey: String) {
        viewModelScope.launch(Dispatchers.IO) {
            starredDao.deleteByKey(messageKey)
        }
    }

    fun markThreadRead(threadId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            DeviceSmsHelper.markThreadAsRead(context, threadId)
            refreshAll()
        }
    }

    fun markAllRead() {
        viewModelScope.launch(Dispatchers.IO) {
            DeviceSmsHelper.markAllThreadsAsRead(context)
            refreshAll()
        }
    }

    fun setArchived(address: String, archived: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val norm = SpamFilterEngine.normalizePhone(address)
            val current = contactPrefDao.getByAddress(norm) ?: ContactPreferenceEntity(norm)
            contactPrefDao.upsert(current.copy(isArchived = archived))
            refreshAll()
        }
    }

    fun updatePinnedOrder(orderedNormalizedAddresses: List<String>) {
        val csv = orderedNormalizedAddresses
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(",")
        updateSettings { it.copy(pinnedOrderCsv = csv) }
    }

    private fun syncPinnedOrderCsv(normAddresses: List<String>, pinned: Boolean) {
        val currentOrder = _settings.value.pinnedOrderCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toMutableList()
        if (pinned) {
            for (norm in normAddresses.reversed()) {
                currentOrder.remove(norm)
                currentOrder.add(0, norm)
            }
        } else {
            currentOrder.removeAll(normAddresses.toSet())
        }
        updateSettings { it.copy(pinnedOrderCsv = currentOrder.distinct().joinToString(",")) }
    }

    fun togglePin(address: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val norm = SpamFilterEngine.normalizePhone(address)
            val current = contactPrefDao.getByAddress(norm) ?: ContactPreferenceEntity(norm)
            val nextPinned = !current.isPinned
            contactPrefDao.upsert(current.copy(isPinned = nextPinned))
            syncPinnedOrderCsv(listOf(norm), nextPinned)
            refreshAll()
        }
    }

    fun setPinnedForAddresses(addresses: List<String>, pinned: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val norms = mutableListOf<String>()
            for (addr in addresses) {
                if (addr.isBlank()) continue
                val norm = SpamFilterEngine.normalizePhone(addr)
                val current = contactPrefDao.getByAddress(norm) ?: ContactPreferenceEntity(norm)
                contactPrefDao.upsert(current.copy(isPinned = pinned))
                norms.add(norm)
            }
            if (norms.isNotEmpty()) syncPinnedOrderCsv(norms, pinned)
            refreshAll()
        }
    }

    fun toggleContactBubble(address: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val norm = SpamFilterEngine.normalizePhone(address)
            val current = contactPrefDao.getByAddress(norm) ?: ContactPreferenceEntity(norm)
            val newVal = !current.bubbleEnabled
            contactPrefDao.upsert(current.copy(bubbleEnabled = newVal))
            refreshAll()
            launch(Dispatchers.Main) { onResult(newVal) }
        }
    }

    fun toggleContactMute(address: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val norm = SpamFilterEngine.normalizePhone(address)
            val current = contactPrefDao.getByAddress(norm) ?: ContactPreferenceEntity(norm)
            val newVal = !current.isMuted
            contactPrefDao.upsert(current.copy(isMuted = newVal))
            refreshAll()
            launch(Dispatchers.Main) { onResult(newVal) }
        }
    }

    fun toggleContactNotifOnly(address: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val norm = SpamFilterEngine.normalizePhone(address)
            val current = contactPrefDao.getByAddress(norm) ?: ContactPreferenceEntity(norm)
            val newVal = !current.notifOnlyMode
            contactPrefDao.upsert(current.copy(notifOnlyMode = newVal))
            launch(Dispatchers.Main) { onResult(newVal) }
        }
    }

    fun updateContactBubbleColor(address: String, colorKey: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val norm = SpamFilterEngine.normalizePhone(address)
            val current = contactPrefDao.getByAddress(norm) ?: ContactPreferenceEntity(norm)
            contactPrefDao.upsert(current.copy(chatBubbleColor = colorKey))
        }
    }

    fun updateGroupMembers(address: String, membersCsv: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val norm = SpamFilterEngine.normalizePhone(address)
            val current = contactPrefDao.getByAddress(norm) ?: ContactPreferenceEntity(norm)
            contactPrefDao.upsert(current.copy(groupMembers = membersCsv.trim()))
        }
    }

    fun addRule(type: String, pattern: String, action: String = "QUARANTINE") {
        val clean = pattern.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val storedPattern = if (type == "BLOCK_SENDER" || type == "ALLOW_SENDER") {
                SpamFilterEngine.normalizePhone(clean).ifBlank { clean }
            } else {
                clean
            }
            val existingRules = ruleDao.getAll()
            if (type == "BLOCK_SENDER") {
                existingRules.filter { it.type == "ALLOW_SENDER" && SpamFilterEngine.addressesMatch(it.pattern, storedPattern) }
                    .forEach { ruleDao.delete(it) }
            } else if (type == "ALLOW_SENDER") {
                existingRules.filter { it.type == "BLOCK_SENDER" && SpamFilterEngine.addressesMatch(it.pattern, storedPattern) }
                    .forEach { ruleDao.delete(it) }
            }
            val alreadyExists = existingRules.any {
                it.type == type && (
                    if (type == "BLOCK_KEYWORD") SpamFilterEngine.normalizeForAntiSpam(it.pattern) == SpamFilterEngine.normalizeForAntiSpam(storedPattern)
                    else SpamFilterEngine.addressesMatch(it.pattern, storedPattern)
                )
            }
            if (!alreadyExists) {
                ruleDao.insert(FilterRuleEntity(type = type, pattern = storedPattern, action = action))
            }

            if (type == "BLOCK_KEYWORD") {
                val terms = clean.split(",", "،", "\n", ";").map { it.trim() }.filter { it.isNotEmpty() }
                val existingQ = quarantineDao.getAll()
                    .map { "${SpamFilterEngine.normalizePhone(it.address)}_${it.timestamp}" }
                    .toHashSet()
                for (term in terms) {
                    val hits = DeviceSmsHelper.searchMessages(context, term, limit = 60)
                    for (hit in hits) {
                        val key = "${SpamFilterEngine.normalizePhone(hit.address)}_${hit.date}"
                        when (action) {
                            "ARCHIVE" -> {
                                val norm = SpamFilterEngine.normalizePhone(hit.address)
                                val pref = contactPrefDao.getByAddress(norm) ?: ContactPreferenceEntity(norm)
                                contactPrefDao.upsert(pref.copy(isArchived = true))
                            }
                            "DELETE" -> {
                                DeviceSmsHelper.deleteMessageById(context, hit.id)
                            }
                            else -> {
                                if (existingQ.add(key)) {
                                    quarantineDao.insert(
                                        QuarantinedMessageEntity(
                                            address = hit.address,
                                            body = hit.body,
                                            timestamp = hit.date,
                                            reason = "کلمه کلیدی مسدود: $term",
                                            score = 95
                                        )
                                    )
                                }
                                DeviceSmsHelper.deleteMessageById(context, hit.id)
                            }
                        }
                    }
                }
            } else if (type == "BLOCK_SENDER") {
                val norm = SpamFilterEngine.normalizePhone(storedPattern)
                val senderMsgs = DeviceSmsHelper.loadMessagesForAddress(context, storedPattern)
                if (action == "ARCHIVE") {
                    val pref = contactPrefDao.getByAddress(norm) ?: ContactPreferenceEntity(norm)
                    contactPrefDao.upsert(pref.copy(isArchived = true))
                } else if (action == "DELETE") {
                    DeviceSmsHelper.deleteMessagesByAddress(context, storedPattern)
                } else {
                    val existingQ = quarantineDao.getAll()
                        .map { "${SpamFilterEngine.normalizePhone(it.address)}_${it.timestamp}" }
                        .toHashSet()
                    for (m in senderMsgs.takeLast(50)) {
                        val key = "${SpamFilterEngine.normalizePhone(m.address)}_${m.date}"
                        if (existingQ.add(key)) {
                            quarantineDao.insert(
                                QuarantinedMessageEntity(
                                    address = m.address,
                                    body = m.body,
                                    timestamp = m.date,
                                    reason = "فرستنده مسدود: $clean",
                                    score = 100
                                )
                            )
                        }
                    }
                    DeviceSmsHelper.deleteMessagesByAddress(context, storedPattern)
                }
            }
            refreshAll()
        }
    }

    fun clearLearnedTokens() {
        viewModelScope.launch(Dispatchers.IO) {
            learnedTokenDao.clearAll()
        }
    }

    fun deleteRule(rule: FilterRuleEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            ruleDao.delete(rule)
            refreshAll()
        }
    }

    fun blockSender(address: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val norm = SpamFilterEngine.normalizePhone(address).ifBlank { address.trim() }
            val allRules = ruleDao.getAll()
            allRules.filter { it.type == "ALLOW_SENDER" && SpamFilterEngine.addressesMatch(it.pattern, norm) }
                .forEach { ruleDao.delete(it) }

            val alreadyBlocked = allRules.any {
                it.type == "BLOCK_SENDER" && SpamFilterEngine.addressesMatch(it.pattern, norm)
            }
            val spamAction = _settings.value.defaultSpamAction
            if (!alreadyBlocked) {
                ruleDao.insert(FilterRuleEntity(type = "BLOCK_SENDER", pattern = norm, action = spamAction))
            }

            val senderMsgs = DeviceSmsHelper.loadMessagesForAddress(context, address)
            val existingQ = quarantineDao.getAll()
                .map { "${SpamFilterEngine.normalizePhone(it.address)}_${it.timestamp}" }
                .toHashSet()

            if (spamAction == "DELETE") {
                DeviceSmsHelper.deleteMessagesByAddress(context, address)
            } else if (spamAction == "ARCHIVE") {
                val curPref = contactPrefDao.getByAddress(norm) ?: ContactPreferenceEntity(norm)
                contactPrefDao.upsert(curPref.copy(isArchived = true))
            } else {
                if (senderMsgs.isEmpty()) {
                    val key = "${norm}_${System.currentTimeMillis()}"
                    if (existingQ.add(key)) {
                        quarantineDao.insert(
                            QuarantinedMessageEntity(
                                address = address,
                                body = "فرستنده مسدودشده: $address",
                                timestamp = System.currentTimeMillis(),
                                reason = "مسدودشده توسط شما",
                                score = 100
                            )
                        )
                    }
                } else {
                    for (m in senderMsgs.takeLast(50)) {
                        val key = "${SpamFilterEngine.normalizePhone(m.address)}_${m.date}"
                        if (existingQ.add(key)) {
                            quarantineDao.insert(
                                QuarantinedMessageEntity(
                                    address = m.address,
                                    body = m.body,
                                    timestamp = m.date,
                                    reason = "مسدودشده توسط شما",
                                    score = 100
                                )
                            )
                        }
                    }
                    DeviceSmsHelper.deleteMessagesByAddress(context, address)
                }
            }

            if (_settings.value.selfLearningEnabled && senderMsgs.isNotEmpty()) {
                val tokenBoosts = HashMap<String, Int>()
                for (m in senderMsgs.takeLast(12)) {
                    for (tok in SpamFilterEngine.extractTokens(m.body)) {
                        tokenBoosts[tok] = (tokenBoosts[tok] ?: 0) + 1
                    }
                }
                for ((tok, hits) in tokenBoosts) {
                    val existing = learnedTokenDao.getByToken(tok)
                    learnedTokenDao.upsert(
                        LearnedTokenEntity(
                            token = tok,
                            spamCount = (existing?.spamCount ?: 0) + (hits.coerceAtMost(3) + 1),
                            hamCount = existing?.hamCount ?: 0
                        )
                    )
                }
            }
            NotificationHelper.cancelNotificationForSender(context, address)
            refreshAll()
        }
    }

    fun scanInboxForSpam(onDone: (Int) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            var movedCount = 0
            try {
                val settings = _settings.value
                val rulesList = ruleDao.getAll()
                val learned = learnedTokenDao.getAll()
                val recentMsgs = DeviceSmsHelper.loadMessagesSince(
                    context = context,
                    sinceTimestamp = System.currentTimeMillis() - 90L * 86_400_000L,
                    limit = 1200
                )
                val existingQ = quarantineDao.getAll()
                    .map { "${SpamFilterEngine.normalizePhone(it.address)}_${it.timestamp}" }
                    .toHashSet()
                val contactCache = HashMap<String, Boolean>()

                for (msg in recentMsgs) {
                    if (msg.type != android.provider.Telephony.Sms.MESSAGE_TYPE_INBOX) continue
                    val norm = SpamFilterEngine.normalizePhone(msg.address)
                    val isContact = contactCache.getOrPut(norm) {
                        DeviceContactsHelper.lookupContactName(context, msg.address) != null
                    }
                    val decision = SpamFilterEngine.evaluate(
                        address = msg.address,
                        body = msg.body,
                        isContact = isContact,
                        rules = rulesList,
                        settings = settings,
                        learnedTokens = learned
                    )
                    if (decision.isSpam) {
                        val key = "${norm}_${msg.date}"
                        when (decision.action) {
                            "ARCHIVE" -> {
                                val pref = contactPrefDao.getByAddress(norm) ?: ContactPreferenceEntity(norm)
                                contactPrefDao.upsert(pref.copy(isArchived = true))
                                movedCount++
                            }
                            "DELETE" -> {
                                if (DeviceSmsHelper.deleteMessageById(context, msg.id)) movedCount++
                            }
                            else -> {
                                if (existingQ.add(key)) {
                                    quarantineDao.insert(
                                        QuarantinedMessageEntity(
                                            address = msg.address,
                                            body = msg.body,
                                            timestamp = msg.date,
                                            reason = decision.reason,
                                            score = decision.score
                                        )
                                    )
                                }
                                DeviceSmsHelper.deleteMessageById(context, msg.id)
                                movedCount++
                            }
                        }
                    }
                }
                refreshAll()
            } catch (_: Throwable) {
            }
            launch(Dispatchers.Main) { onDone(movedCount) }
        }
    }

    fun restoreFromQuarantine(item: QuarantinedMessageEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val norm = SpamFilterEngine.normalizePhone(item.address).ifBlank { item.address.trim() }
            val allRules = ruleDao.getAll()
            allRules.filter { it.type == "BLOCK_SENDER" && SpamFilterEngine.addressesMatch(it.pattern, norm) }
                .forEach { ruleDao.delete(it) }
            val hasAllow = allRules.any { it.type == "ALLOW_SENDER" && SpamFilterEngine.addressesMatch(it.pattern, norm) }
            if (!hasAllow) {
                ruleDao.insert(FilterRuleEntity(type = "ALLOW_SENDER", pattern = norm))
            }

            val sameSenderItems = quarantineDao.getAll()
                .filter { SpamFilterEngine.addressesMatch(it.address, item.address) }
            val itemsToRestore = if (sameSenderItems.isEmpty()) listOf(item) else sameSenderItems
            for (q in itemsToRestore) {
                DeviceSmsHelper.insertIncomingSmsToSystem(context, q.address, q.body, q.timestamp)
                quarantineDao.delete(q)
                if (_settings.value.selfLearningEnabled) {
                    for (tok in SpamFilterEngine.extractTokens(q.body)) {
                        val existing = learnedTokenDao.getByToken(tok)
                        learnedTokenDao.upsert(
                            LearnedTokenEntity(
                                token = tok,
                                spamCount = existing?.spamCount ?: 0,
                                hamCount = (existing?.hamCount ?: 0) + 2
                            )
                        )
                    }
                }
            }
            refreshAll()
        }
    }

    fun clearBackupStatus() {
        _backupState.value = BackupUiState()
    }

    fun exportOfflineBackup(
        uri: Uri,
        includeMessages: Boolean,
        includeSettings: Boolean,
        onDone: (BackupExportResult) -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val isEn = _settings.value.language == "en"
            _backupState.value = BackupUiState(
                isBusy = true,
                operation = "EXPORT",
                progress = 4f,
                indeterminate = false,
                currentStep = 0,
                totalSteps = 4,
                stageLabel = if (isEn) "Preparing local archive..." else "آماده‌سازی نسخه پشتیبان..."
            )
            val res = OfflineBackupManager.exportToUri(
                context = context,
                uri = uri,
                includeMessages = includeMessages,
                includeSettingsAndData = includeSettings,
                onProgress = { pct, step, total, fa, en ->
                    _backupState.value = _backupState.value.copy(
                        isBusy = true,
                        operation = "EXPORT",
                        progress = pct.coerceIn(0f, 100f),
                        indeterminate = false,
                        currentStep = step,
                        totalSteps = total,
                        stageLabel = if (isEn) en else fa
                    )
                }
            )
            val msg = if (res.success) {
                val kb = (res.bytesWritten / 1024L).coerceAtLeast(1L)
                if (isEn) {
                    "Backup saved ($kb KB) · ${res.smsCount} SMS, ${res.rulesCount} rules, ${res.starredCount} starred, ${res.cardsCount} cards"
                } else {
                    "فایل پشتیبان با موفقیت ذخیره شد ($kb کیلوبایت) · ${res.smsCount} پیامک، ${res.rulesCount} قانون، ${res.starredCount} ستاره‌دار و ${res.cardsCount} کارت بانکی"
                }
            } else {
                res.errorMessage ?: if (isEn) "Backup failed" else "خطا در تهیه فایل پشتیبان"
            }
            _backupState.value = BackupUiState(
                isBusy = false,
                operation = "EXPORT",
                progress = if (res.success) 100f else _backupState.value.progress,
                indeterminate = false,
                currentStep = if (res.success) 4 else _backupState.value.currentStep,
                totalSteps = 4,
                stageLabel = if (res.success) {
                    if (isEn) "Backup saved cleanly" else "پشتیبان‌گیری با موفقیت انجام شد"
                } else {
                    if (isEn) "Backup failed" else "خطا در پشتیبان‌گیری"
                },
                isCompleted = res.success,
                lastMessage = msg,
                isError = !res.success
            )
            launch(Dispatchers.Main) { onDone(res) }
        }
    }

    fun inspectOfflineBackup(uri: Uri, onResult: (BackupPreviewInfo) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val isEn = _settings.value.language == "en"
            _backupState.value = BackupUiState(
                isBusy = true,
                operation = "INSPECT",
                indeterminate = true,
                currentStep = 0,
                totalSteps = 4,
                stageLabel = if (isEn) "Inspecting backup file..." else "بررسی ساختار فایل پشتیبان..."
            )
            val info = OfflineBackupManager.inspectUri(context, uri)
            _backupState.value = BackupUiState()
            launch(Dispatchers.Main) { onResult(info) }
        }
    }

    fun restoreOfflineBackup(
        uri: Uri,
        restoreMessages: Boolean,
        restoreSettings: Boolean,
        onDone: (BackupRestoreResult) -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val isEn = _settings.value.language == "en"
            _backupState.value = BackupUiState(
                isBusy = true,
                operation = "RESTORE",
                progress = 6f,
                indeterminate = false,
                currentStep = 0,
                totalSteps = 4,
                stageLabel = if (isEn) "Opening backup archive..." else "بازگشایی فایل پشتیبان..."
            )
            val res = OfflineBackupManager.restoreFromUri(
                context = context,
                uri = uri,
                restoreMessages = restoreMessages,
                restoreSettingsAndData = restoreSettings,
                onProgress = { pct, step, total, fa, en ->
                    _backupState.value = _backupState.value.copy(
                        isBusy = true,
                        operation = "RESTORE",
                        progress = pct.coerceIn(0f, 100f),
                        indeterminate = false,
                        currentStep = step,
                        totalSteps = total,
                        stageLabel = if (isEn) en else fa
                    )
                }
            )
            if (res.success) {
                if (res.settingsRestored) {
                    _settings.value = settingsPrefs.load()
                }
                refreshAll()
            }
            val msg = if (res.success) {
                val defaultNote = if (res.smsSkippedNotDefault) {
                    if (isEn) " (Set as Default SMS app to restore SMS)" else " (برای بازیابی پیامک‌ها ابتدا اپ را پیش‌فرض کنید)"
                } else ""
                if (isEn) {
                    "Restored ${res.smsRestored} SMS (${res.smsSkippedDuplicates} duplicates skipped), ${res.rulesRestored} rules, ${res.starredRestored} starred, ${res.cardsRestored} cards$defaultNote"
                } else {
                    "بازیابی انجام شد: ${res.smsRestored} پیامک جدید (${res.smsSkippedDuplicates} تکراری رد شد)، ${res.rulesRestored} قانون، ${res.starredRestored} ستاره‌دار و ${res.cardsRestored} کارت بانکی$defaultNote"
                }
            } else {
                res.errorMessage ?: if (isEn) "Restore failed" else "خطا در بازیابی فایل پشتیبان"
            }
            _backupState.value = BackupUiState(
                isBusy = false,
                operation = "RESTORE",
                progress = if (res.success) 100f else _backupState.value.progress,
                indeterminate = false,
                currentStep = if (res.success) 4 else _backupState.value.currentStep,
                totalSteps = 4,
                stageLabel = if (res.success) {
                    if (isEn) "Restore complete" else "بازیابی با موفقیت انجام شد"
                } else {
                    if (isEn) "Restore failed" else "خطا در بازیابی فایل"
                },
                isCompleted = res.success,
                lastMessage = msg,
                isError = !res.success
            )
            launch(Dispatchers.Main) { onDone(res) }
        }
    }

    fun deleteQuarantined(item: QuarantinedMessageEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            quarantineDao.delete(item)
            refreshAll()
        }
    }

    fun clearQuarantine() {
        viewModelScope.launch(Dispatchers.IO) {
            quarantineDao.clearAll()
            refreshAll()
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val prev = _settings.value
        val updated = transform(prev)
        _settings.value = updated
        settingsPrefs.save(updated)
        if (updated.profileAvatarAutoMood && (
                prev.profileAvatarAutoMood != updated.profileAvatarAutoMood ||
                prev.profileAvatarAutoMoodFromBank != updated.profileAvatarAutoMoodFromBank ||
                prev.profileAvatarAutoMoodFromChat != updated.profileAvatarAutoMoodFromChat
            )
        ) {
            refreshAutoMoodNow()
        }
    }

    fun clearAgentChat() {
        agentMemory = OfflineSmsAgent.ConversationMemory()
        _agentMessages.value = listOf(
            AgentChatMessage(
                isUser = false,
                text = "گفتگو از نو شروع شد! هر کاری با پیام‌ها، گزارش بانکی، رمزهای پویا یا تنظیمات اپ داری بگو.",
                suggestedFollowUps = listOf(
                    "آخرین رمز پویا چی بود؟",
                    "امروز چقدر واریز و برداشت شده؟",
                    "خلاصه پیام‌های خوانده‌نشده"
                )
            )
        )
    }

    fun proposeDraftReplyToSend(phone: String, displayName: String, body: String) {
        _agentMessages.value = _agentMessages.value + AgentChatMessage(
            isUser = false,
            text = "متن انتخابی آماده ارسال به «$displayName» است. تایید می‌کنی؟",
            pendingAction = OfflineSmsAgent.AgentActionRequest.SendSmsConfirm(
                address = phone,
                displayName = displayName,
                body = body
            )
        )
    }

    fun sendAgentCommand(rawInput: String, modelMode: String = "fast") {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return

        _agentMessages.value = _agentMessages.value + AgentChatMessage(isUser = true, text = trimmed)

        agentJob?.cancel()
        agentJob = viewModelScope.launch(Dispatchers.IO) {
            _isAgentThinking.value = true
            val naturalThinkingMs = if (modelMode == "thinking") {
                (1350L + (trimmed.length * 20L)).coerceIn(1350L, 2500L)
            } else {
                (340L + (trimmed.length * 6L)).coerceIn(340L, 680L)
            }
            delay(naturalThinkingMs)
            val contacts = DeviceContactsHelper.loadAllContacts(context)
            val convMap = (_conversations.value + _archivedConversations.value)
                .associateBy { SpamFilterEngine.normalizePhone(it.address) }
            val convNameMap = convMap.mapValues { it.value.displayName }

            val cmd = OfflineSmsAgent.parse(
                rawInput = trimmed,
                conversations = _conversations.value,
                archivedConversations = _archivedConversations.value,
                contacts = contacts,
                memory = agentMemory
            )

            var nextMemory = agentMemory.copy(awaitingSlot = OfflineSmsAgent.AwaitingSlot.NONE)
            if (!cmd.keyword.isNullOrBlank()) {
                nextMemory = nextMemory.copy(lastKeyword = cmd.keyword)
            }
            if (!cmd.targetPhone.isNullOrBlank()) {
                nextMemory = nextMemory.copy(
                    lastContactPhone = cmd.targetPhone,
                    lastContactName = cmd.targetName ?: cmd.targetPhone
                )
            }

            val botMessage = when (cmd.intent) {
                OfflineSmsAgent.IntentType.GREETING -> AgentChatMessage(
                    isUser = false,
                    text = "سلام! چطور می‌تونم کمکت کنم؟ می‌تونی گزارش بانکی، آخرین رمزهای پویا، خلاصه پیام‌های خوانده‌نشده یا تغییر هر تنظیمی رو ازم بخوای.",
                    suggestedFollowUps = listOf("آخرین رمز پویا", "گزارش بانکی امروز", "خلاصه پیام‌های خوانده‌نشده")
                )

                OfflineSmsAgent.IntentType.WHO_ARE_YOU -> AgentChatMessage(
                    isUser = false,
                    text = "من دستیار هوشمند Amessages هستم؛ ۱۰۰٪ آفلاین روی گوشی خودت اجرا می‌شم و هیچ دسترسی به اینترنت ندارم.\n" +
                        "توانایی‌هام: تحلیل مالی پیامک‌های بانکی به تفکیک بانک، خزانه رمزهای پویا با کپی یک‌کلیکی، خلاصه پیام‌های خوانده‌نشده، ممیزی لینک‌های مشکوک، پاک‌سازی هوشمند و کنترل کامل تنظیمات.",
                    suggestedFollowUps = listOf("راهنما", "گزارش امنیتی", "آمار اسپم‌ها")
                )

                OfflineSmsAgent.IntentType.THANKS -> AgentChatMessage(
                    isUser = false,
                    text = "خواهش می‌کنم! هر وقت کاری داشتی همین‌جا بگو."
                )

                OfflineSmsAgent.IntentType.FIND_OTP -> {
                    val sevenDaysAgo = System.currentTimeMillis() - 7L * 86_400_000L
                    val recent = DeviceSmsHelper.loadMessagesSince(context, sevenDaysAgo, limit = 400)
                    val otps = OfflineSmsAgent.extractRecentOtps(recent, convNameMap, cmd.keyword)
                    if (otps.isEmpty()) {
                        val suffix = cmd.keyword?.let { " برای «$it»" } ?: ""
                        AgentChatMessage(
                            isUser = false,
                            text = "توی ۷ روز اخیر رمز پویا یا کد تاییدی$suffix پیدا نکردم.",
                            suggestedFollowUps = listOf("آخرین رمز پویا چی بود؟", "رمزهای پویای قدیمی رو پاک کن")
                        )
                    } else {
                        val header = if (cmd.keyword != null) {
                            "${otps.size} کد تایید مرتبط با «${cmd.keyword}» پیدا شد (برای کپی روی کد بزن):"
                        } else {
                            "${otps.size} رمز پویا و کد تایید اخیر (برای کپی فوری روی هر کارت بزن):"
                        }
                        AgentChatMessage(
                            isUser = false,
                            text = header,
                            otpHits = otps,
                            suggestedFollowUps = listOf("رمزهای پویای قدیمی رو پاک کن", "گزارش بانکی امروز")
                        )
                    }
                }

                OfflineSmsAgent.IntentType.UNREAD_DIGEST -> {
                    val unreadConvs = _conversations.value.filter { it.unreadCount > 0 }
                    if (unreadConvs.isEmpty()) {
                        AgentChatMessage(
                            isUser = false,
                            text = "همه پیام‌هات خوانده شدن! هیچ پیام خوانده‌نشده‌ای توی صندوق ورودی نداری.",
                            suggestedFollowUps = listOf("گزارش بانکی امروز", "آمار اسپم‌ها")
                        )
                    } else {
                        val totalUnread = unreadConvs.sumOf { it.unreadCount }
                        val bankCount = unreadConvs.count { OtpExtractor.isBankOrOtpMessage(it.lastMessage) }
                        val hits = unreadConvs.take(6).map { c ->
                            OfflineSmsAgent.AgentSearchHit(
                                address = c.address,
                                displayName = "${c.displayName} (${c.unreadCount})",
                                body = c.lastMessage,
                                timestamp = c.timestamp,
                                threadId = c.threadId
                            )
                        }
                        AgentChatMessage(
                            isUser = false,
                            text = "خلاصه صندوق ورودی:\n" +
                                "• $totalUnread پیام خوانده‌نشده در ${unreadConvs.size} گفتگو" +
                                if (bankCount > 0) "\n• شامل $bankCount گفتگوی بانکی / رمز پویا" else "",
                            searchHits = hits,
                            suggestedFollowUps = listOf("همه رو خوانده شده کن", "آخرین رمز پویا چی بود؟", "گزارش بانکی امروز")
                        )
                    }
                }

                OfflineSmsAgent.IntentType.SPAM_AUDIT -> {
                    val monthAgo = System.currentTimeMillis() - 30L * 86_400_000L
                    val recent = DeviceSmsHelper.loadMessagesSince(context, monthAgo, limit = 600)
                    val contactPhones = contacts.map { SpamFilterEngine.normalizePhone(it.phone) }.toSet()
                    val audit = OfflineSmsAgent.auditSecurity(recent, contactPhones, convNameMap)
                    val qCount = quarantineDao.getAll().size
                    val learnedCount = learnedTokenDao.getAll().size
                    val topUnknownText = if (audit.topUnknownSenders.isNotEmpty()) {
                        "\n• پرپیام‌ترین شماره‌های ناشناس: " + audit.topUnknownSenders.take(3).joinToString("، ") { "${it.first} (${it.second})" }
                    } else ""
                    val linkStatus = if (audit.suspiciousLinkHits.isEmpty()) {
                        "هیچ لینک کوتاه یا مشکوکی از شماره‌های ناشناس در ۳۰ روز اخیر دیده نشد."
                    } else {
                        "${audit.suspiciousLinkHits.size} پیام با لینک کوتاه/مشکوک از شماره‌های ناشناس شناسایی شد (روی هر مورد بزن تا بررسی کنی):"
                    }
                    AgentChatMessage(
                        isUser = false,
                        text = "گزارش امنیتی ۳۰ روز اخیر (${audit.scannedCount} پیام بررسی شد):\n" +
                            "• قرنطینه‌شده: $qCount پیام | کلمات یادگرفته‌شده: $learnedCount\n" +
                            "• $linkStatus$topUnknownText",
                        searchHits = audit.suspiciousLinkHits,
                        suggestedFollowUps = listOf("برو به قرنطینه", "ضداسپم رو بذار روی دژ", "پیامای حاوی لغو۱۱ رو حذف کن")
                    )
                }

                OfflineSmsAgent.IntentType.CONTACT_INFO -> {
                    val phone = cmd.targetPhone
                    val name = cmd.targetName
                    if (phone.isNullOrBlank()) {
                        AgentChatMessage(
                            isUser = false,
                            text = "اسم مخاطبی که دنبال شماره‌ش هستی رو پیدا نکردم؛ دقیق‌تر بگو مثلاً «شماره علی چنده؟»."
                        )
                    } else {
                        AgentChatMessage(
                            isUser = false,
                            text = "اطلاعات مخاطب:\n• نام: ${name ?: phone}\n• شماره: $phone",
                            suggestedFollowUps = listOf("بهش پیام بده سلام خوبی؟", "پینش کن", "بایگانی کن ${name ?: phone}")
                        )
                    }
                }

                OfflineSmsAgent.IntentType.DRAFT_SMART_REPLY -> {
                    val phone = cmd.targetPhone
                    val name = cmd.targetName ?: phone
                    val drafts = OfflineSmsAgent.generateReplyDrafts(cmd.keyword.orEmpty(), name)
                    val intro = if (!phone.isNullOrBlank()) {
                        "چند پیش‌نویس آماده برای «$name» (روی هر کدوم بزنی آماده ارسال می‌شه):"
                    } else {
                        "چند متن آماده برای پاسخ سریع (اگر اسم مخاطب رو هم بگی مستقیم آماده ارسال می‌شه):"
                    }
                    AgentChatMessage(
                        isUser = false,
                        text = intro,
                        replyDrafts = drafts,
                        replyTargetPhone = phone,
                        replyTargetName = name
                    )
                }

                OfflineSmsAgent.IntentType.DELETE_OLD_OTPS -> {
                    val oneDayAgo = System.currentTimeMillis() - 86_400_000L
                    val ninetyDaysAgo = System.currentTimeMillis() - 90L * 86_400_000L
                    val oldMsgs = DeviceSmsHelper.loadMessagesBetween(context, ninetyDaysAgo, oneDayAgo, limit = 1200)
                    val oldOtps = oldMsgs.filter { OtpExtractor.extractOtp(it.body) != null }
                    if (oldOtps.isEmpty()) {
                        AgentChatMessage(
                            isUser = false,
                            text = "هیچ پیامک رمز پویا یا کد تایید قدیمی‌تر از ۲۴ ساعت پیدا نشد؛ صندوقت تمیزه!"
                        )
                    } else {
                        AgentChatMessage(
                            isUser = false,
                            text = "${oldOtps.size} پیامک رمز پویا/کد تایید قدیمی‌تر از ۲۴ ساعت پیدا شد. برای پاک‌سازی امن تایید کن:",
                            pendingAction = OfflineSmsAgent.AgentActionRequest.DeleteMessagesConfirm(
                                keyword = "رمزهای پویای قدیمی",
                                messageIds = oldOtps.map { it.id },
                                count = oldOtps.size
                            )
                        )
                    }
                }

                OfflineSmsAgent.IntentType.CANCEL_SCHEDULED -> {
                    val pending = scheduledSmsDao.getPending()
                    if (pending.isEmpty()) {
                        AgentChatMessage(isUser = false, text = "هیچ پیامک زمان‌بندی‌شده‌ای در صف نیست که لغو بشه.")
                    } else {
                        pending.forEach {
                            ScheduledSmsScheduler.cancelAlarm(context, it.id)
                            scheduledSmsDao.updateStatus(it.id, "CANCELLED")
                        }
                        AgentChatMessage(isUser = false, text = "${pending.size} پیامک زمان‌بندی‌شده و آلارم پس‌زمینه آن‌ها لغو شد.")
                    }
                }

                OfflineSmsAgent.IntentType.BANK_SUMMARY -> {
                    val nowCal = Calendar.getInstance()
                    val todayStart = (nowCal.clone() as Calendar).apply {
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis

                    val (startMs, endMs) = when (cmd.bankTimeRange) {
                        OfflineSmsAgent.BankTimeRange.TODAY -> todayStart to Long.MAX_VALUE
                        OfflineSmsAgent.BankTimeRange.YESTERDAY -> {
                            val yStart = (nowCal.clone() as Calendar).apply {
                                add(Calendar.DAY_OF_YEAR, -1)
                                set(Calendar.HOUR_OF_DAY, 0)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }.timeInMillis
                            yStart to todayStart
                        }
                        OfflineSmsAgent.BankTimeRange.THIS_WEEK ->
                            (System.currentTimeMillis() - 7L * 86_400_000L) to Long.MAX_VALUE
                        OfflineSmsAgent.BankTimeRange.THIS_MONTH ->
                            (System.currentTimeMillis() - 30L * 86_400_000L) to Long.MAX_VALUE
                    }

                    val recent = DeviceSmsHelper.loadMessagesBetween(context, startMs, endMs, limit = 1500)
                    val summary = OfflineSmsAgent.analyzeBankMessages(recent, cmd.bankTimeRange.label)
                    if (summary.bankMessageCount == 0) {
                        AgentChatMessage(
                            isUser = false,
                            text = "توی بازه «${summary.timeLabel}» هیچ پیامک بانکی با تراکنش مالی پیدا نکردم.",
                            suggestedFollowUps = listOf("گزارش بانکی این هفته", "گزارش بانکی این ماه")
                        )
                    } else {
                        val netSign = if (summary.netFlowToman >= 0) "+" else ""
                        val largestLine = if (summary.largestWithdrawToman > 0) {
                            "\n• بیشترین برداشت: ${OfflineSmsAgent.formatToman(summary.largestWithdrawToman)}" +
                                (summary.largestWithdrawBank?.let { " ($it)" } ?: "")
                        } else ""
                        AgentChatMessage(
                            isUser = false,
                            text = "تحلیل تراکنش‌های بانکی (${summary.timeLabel}) — ${summary.bankMessageCount} پیام بررسی شد:\n" +
                                "• خالص جریان نقدی: $netSign${OfflineSmsAgent.formatToman(summary.netFlowToman)}$largestLine",
                            bankSummary = summary,
                            suggestedFollowUps = listOf("گزارش بانکی دیروز", "گزارش بانکی این هفته", "گزارش بانکی این ماه")
                        )
                    }
                }

                OfflineSmsAgent.IntentType.CHANGE_SETTING -> {
                    val sc = cmd.settingChange
                    if (sc == null) {
                        AgentChatMessage(isUser = false, text = "متوجه نشدم کدوم تنظیم رو عوض کنم. مثلاً بگو «تم رو امولد کن»، «پاپ‌آپ رو روشن کن» یا «ضداسپم رو بذار روی دژ».")
                    } else {
                        applyAgentSettingChange(sc)
                        AgentChatMessage(isUser = false, text = sc.humanDescription)
                    }
                }

                OfflineSmsAgent.IntentType.NAVIGATE_SCREEN -> {
                    val target = cmd.navigationTarget
                    if (target != null) {
                        _agentNavTarget.value = target
                        AgentChatMessage(isUser = false, text = "الان برات بازش می‌کنم...")
                    } else {
                        AgentChatMessage(isUser = false, text = "کدوم بخش برنامه رو باز کنم؟")
                    }
                }

                OfflineSmsAgent.IntentType.DELETE_MESSAGES_BY_KEYWORD -> {
                    val kw = cmd.keyword.orEmpty()
                    if (kw.isBlank()) {
                        nextMemory = nextMemory.copy(awaitingSlot = OfflineSmsAgent.AwaitingSlot.DELETE_KEYWORD)
                        AgentChatMessage(isUser = false, text = "پیام‌های شامل کدوم کلمه رو حذف کنم؟ کلمه رو بنویس:")
                    } else {
                        val matches = DeviceSmsHelper.searchMessages(context, kw, limit = 100)
                        if (matches.isEmpty()) {
                            AgentChatMessage(isUser = false, text = "هیچ پیامی که عبارت «$kw» داخلش باشه پیدا نشد.")
                        } else {
                            AgentChatMessage(
                                isUser = false,
                                text = "${matches.size} پیام حاوی «$kw» پیدا شد. تایید می‌کنی همشون حذف بشن؟",
                                pendingAction = OfflineSmsAgent.AgentActionRequest.DeleteMessagesConfirm(
                                    keyword = kw,
                                    messageIds = matches.map { it.id },
                                    count = matches.size
                                )
                            )
                        }
                    }
                }

                OfflineSmsAgent.IntentType.ARCHIVE_MESSAGES_BY_KEYWORD -> {
                    val kw = cmd.keyword.orEmpty()
                    if (kw.isBlank()) {
                        AgentChatMessage(isUser = false, text = "کدوم کلمه داخل پیام‌ها باشه تا بایگانی بشن؟")
                    } else {
                        val matches = DeviceSmsHelper.searchMessages(context, kw, limit = 100)
                        if (matches.isEmpty()) {
                            AgentChatMessage(isUser = false, text = "هیچ پیامی با عبارت «$kw» پیدا نشد.")
                        } else {
                            val uniqueAddrs = matches.map { it.address }.distinct()
                            uniqueAddrs.forEach { addr ->
                                val norm = SpamFilterEngine.normalizePhone(addr)
                                val current = contactPrefDao.getByAddress(norm) ?: ContactPreferenceEntity(norm)
                                contactPrefDao.upsert(current.copy(isArchived = true))
                            }
                            refreshAll()
                            AgentChatMessage(
                                isUser = false,
                                text = "${uniqueAddrs.size} گفتگو (${matches.size} پیام) که عبارت «$kw» داشتن به بایگانی منتقل شدن."
                            )
                        }
                    }
                }

                OfflineSmsAgent.IntentType.HELP -> AgentChatMessage(
                    isUser = false,
                    text = "قابلیت‌های دستیار هوشمند و آفلاین Amessages (نسخه ۲.۰):\n" +
                        "• بانکی حرفه‌ای: «امروز چقدر واریز و برداشت شده؟»، «گزارش بانکی این ماه»\n" +
                        "• رمز پویا و امنیت: «آخرین رمز پویا چی بود؟»، «گزارش امنیتی»\n" +
                        "• پاک‌سازی و سطل زباله: «صندوقم چقدر شلوغه؟»، «رمزهای پویای قدیمی رو پاک کن»، «آخرین پیام حذف‌شده رو برگردون»\n" +
                        "• مود آواتار و سنجاق‌ها: «حال آواتارم چطوره؟»، «مخاطبین سنجاق‌شده کیا هستن؟»\n" +
                        "• کنترل تنظیمات: «پاپ‌آپ آواتار بامزه رو فعال کن»، «حالت ماشین تحریر رو روشن کن»، «مرتب‌سازی رو بذار روی مخاطبین گوشی اول»، «آیکون تب رو خطی کن»\n" +
                        "• میان‌بر سریع: «برو به پیام گروهی»، «برو به پاک‌سازی هوشمند»، «برو به پیامک زمان‌بندی‌شده»، «کارتامو نشون بده»",
                    suggestedFollowUps = listOf("صندوقم چقدر شلوغه؟", "حال آواتارم چطوره؟", "آخرین رمز پویا", "برو به پیام گروهی")
                )

                OfflineSmsAgent.IntentType.SEARCH_MESSAGES -> {
                    val q = cmd.keyword.orEmpty()
                    if (q.isBlank()) {
                        nextMemory = nextMemory.copy(awaitingSlot = OfflineSmsAgent.AwaitingSlot.SEARCH_QUERY)
                        AgentChatMessage(isUser = false, text = "دنبال چه کلمه یا شماره‌ای توی پیام‌ها بگردم؟")
                    } else {
                        val items = DeviceSmsHelper.searchMessages(context, q, limit = 15)
                        val hits = items.map { sms ->
                            val norm = SpamFilterEngine.normalizePhone(sms.address)
                            val name = convMap[norm]?.displayName ?: contacts.firstOrNull {
                                SpamFilterEngine.normalizePhone(it.phone) == norm
                            }?.name ?: sms.address
                            OfflineSmsAgent.AgentSearchHit(
                                address = sms.address,
                                displayName = name,
                                body = sms.body,
                                timestamp = sms.date,
                                threadId = sms.threadId
                            )
                        }
                        if (hits.isEmpty()) {
                            AgentChatMessage(isUser = false, text = "هیچ پیامی با عبارت «$q» پیدا نشد.")
                        } else {
                            AgentChatMessage(
                                isUser = false,
                                text = "${hits.size} پیام برای «$q» پیدا شد:",
                                searchHits = hits,
                                suggestedFollowUps = listOf("حذفشون کن", "بایگانیشون کن", "بذارش تو بلک‌لیست")
                            )
                        }
                    }
                }

                OfflineSmsAgent.IntentType.ADD_BLACKLIST_KEYWORD -> {
                    val kw = cmd.keyword
                    if (kw.isNullOrBlank()) {
                        AgentChatMessage(isUser = false, text = "کدوم کلمه رو به بلک‌لیست اضافه کنم؟")
                    } else {
                        ruleDao.insert(FilterRuleEntity(type = "BLOCK_KEYWORD", pattern = kw, action = _settings.value.defaultSpamAction))
                        refreshAll()
                        AgentChatMessage(isUser = false, text = "کلمه «$kw» به بلک‌لیست اضافه شد و از این به بعد پیام‌های شامل این کلمه فیلتر می‌شن.")
                    }
                }

                OfflineSmsAgent.IntentType.ADD_BLACKLIST_SENDER -> {
                    val phone = cmd.targetPhone
                    if (phone.isNullOrBlank()) {
                        AgentChatMessage(isUser = false, text = "شماره یا اسم مخاطب برای مسدود کردن مشخص نبود؛ می‌تونی شماره‌ش رو بگی؟")
                    } else {
                        blockSender(phone)
                        val label = cmd.targetName?.let { "$it ($phone)" } ?: phone
                        AgentChatMessage(isUser = false, text = "فرستنده «$label» به بلک‌لیست اضافه و مسدود شد.")
                    }
                }

                OfflineSmsAgent.IntentType.ADD_WHITELIST_SENDER -> {
                    val phone = cmd.targetPhone
                    if (phone.isNullOrBlank()) {
                        AgentChatMessage(isUser = false, text = "کدوم شماره یا مخاطب رو به وایت‌لیست اضافه کنم؟")
                    } else {
                        val norm = SpamFilterEngine.normalizePhone(phone)
                        ruleDao.deleteByTypeAndPattern("BLOCK_SENDER", norm)
                        ruleDao.insert(FilterRuleEntity(type = "ALLOW_SENDER", pattern = norm))
                        refreshAll()
                        val label = cmd.targetName?.let { "$it ($phone)" } ?: phone
                        AgentChatMessage(isUser = false, text = "«$label» به وایت‌لیست (فهرست مجاز) اضافه شد.")
                    }
                }

                OfflineSmsAgent.IntentType.ADD_AUTO_ARCHIVE_KEYWORD -> {
                    val kw = cmd.keyword
                    if (kw.isNullOrBlank()) {
                        AgentChatMessage(isUser = false, text = "کدوم کلمه به‌صورت خودکار آرشیو بشه؟")
                    } else {
                        ruleDao.insert(FilterRuleEntity(type = "BLOCK_KEYWORD", pattern = kw, action = "ARCHIVE"))
                        refreshAll()
                        AgentChatMessage(isUser = false, text = "قانون آرشیو خودکار برای کلمه «$kw» ثبت شد.")
                    }
                }

                OfflineSmsAgent.IntentType.ARCHIVE_CHAT -> {
                    val phone = cmd.targetPhone
                    if (phone.isNullOrBlank()) {
                        AgentChatMessage(isUser = false, text = "اسم مخاطب یا شماره گفتگویی که می‌خوای بایگانی بشه رو واضح‌تر بگو.")
                    } else {
                        setArchived(phone, true)
                        val label = cmd.targetName ?: phone
                        AgentChatMessage(isUser = false, text = "گفتگوی «$label» به بایگانی منتقل شد.")
                    }
                }

                OfflineSmsAgent.IntentType.UNARCHIVE_CHAT -> {
                    val phone = cmd.targetPhone
                    if (phone.isNullOrBlank()) {
                        AgentChatMessage(isUser = false, text = "کدوم گفتگو رو از بایگانی دربیارم؟")
                    } else {
                        setArchived(phone, false)
                        val label = cmd.targetName ?: phone
                        AgentChatMessage(isUser = false, text = "گفتگوی «$label» از بایگانی خارج شد.")
                    }
                }

                OfflineSmsAgent.IntentType.MARK_ALL_READ -> {
                    markAllRead()
                    AgentChatMessage(isUser = false, text = "تمام گفتگوهای خوانده‌نشده، خوانده‌شده علامت‌گذاری شدند.")
                }

                OfflineSmsAgent.IntentType.MARK_CHAT_READ -> {
                    val conv = cmd.matchedConversation
                    if (conv == null) {
                        AgentChatMessage(isUser = false, text = "گفتگوی مورد نظر پیدا نشد؛ اسم مخاطب یا شماره رو دقیق‌تر بگو.")
                    } else {
                        markThreadRead(conv.threadId)
                        AgentChatMessage(isUser = false, text = "پیام‌های «${conv.displayName}» خوانده‌شده شد.")
                    }
                }

                OfflineSmsAgent.IntentType.PIN_CHAT -> {
                    val phone = cmd.targetPhone
                    if (phone.isNullOrBlank()) {
                        AgentChatMessage(isUser = false, text = "کدوم گفتگو رو پین (سنجاق) کنم؟")
                    } else {
                        togglePin(phone)
                        AgentChatMessage(isUser = false, text = "وضعیت سنجاق گفتگوی «${cmd.targetName ?: phone}» تغییر کرد.")
                    }
                }

                OfflineSmsAgent.IntentType.MUTE_CHAT -> {
                    val phone = cmd.targetPhone
                    if (phone.isNullOrBlank()) {
                        AgentChatMessage(isUser = false, text = "کدوم گفتگو رو بی‌صدا کنم؟")
                    } else {
                        toggleContactMute(phone)
                        AgentChatMessage(isUser = false, text = "وضعیت سکوت گفتگوی «${cmd.targetName ?: phone}» تغییر کرد.")
                    }
                }

                OfflineSmsAgent.IntentType.DELETE_THREAD -> {
                    val conv = cmd.matchedConversation
                    if (conv == null) {
                        AgentChatMessage(isUser = false, text = "گفتگوی مورد نظر پیدا نشد؛ اسم یا شماره فرستنده رو بگو.")
                    } else {
                        AgentChatMessage(
                            isUser = false,
                            text = "برای جلوگیری از حذف اشتباهی، لطفاً حذف گفتگوی «${conv.displayName}» را تایید کن:",
                            pendingAction = OfflineSmsAgent.AgentActionRequest.DeleteThreadConfirm(
                                threadId = conv.threadId,
                                address = conv.address,
                                displayName = conv.displayName
                            )
                        )
                    }
                }

                OfflineSmsAgent.IntentType.SEND_SMS -> {
                    val phone = cmd.targetPhone
                    val body = cmd.messageBody
                    when {
                        phone.isNullOrBlank() -> {
                            nextMemory = nextMemory.copy(awaitingSlot = OfflineSmsAgent.AwaitingSlot.RECIPIENT_FOR_SMS)
                            AgentChatMessage(isUser = false, text = "حتماً! به کی پیام بفرستم؟ (اسم مخاطب یا شماره‌ش رو بگو)")
                        }
                        body.isNullOrBlank() -> {
                            val label = cmd.targetName ?: phone
                            nextMemory = nextMemory.copy(
                                awaitingSlot = OfflineSmsAgent.AwaitingSlot.BODY_FOR_SMS,
                                pendingRecipientPhone = phone,
                                pendingRecipientName = label
                            )
                            AgentChatMessage(
                                isUser = false,
                                text = "برای «$label» چی بنویسم؟",
                                suggestedFollowUps = listOf("پیشنهاد جواب برای $label")
                            )
                        }
                        else -> {
                            val label = cmd.targetName ?: phone
                            AgentChatMessage(
                                isUser = false,
                                text = "پیش‌نویس پیامک آماده شد. تایید می‌کنی ارسال بشه؟",
                                pendingAction = OfflineSmsAgent.AgentActionRequest.SendSmsConfirm(
                                    address = phone,
                                    displayName = label,
                                    body = body
                                )
                            )
                        }
                    }
                }

                OfflineSmsAgent.IntentType.SCHEDULE_SMS -> {
                    val phone = cmd.targetPhone
                    val body = cmd.messageBody
                    val targetAt = cmd.scheduledAt
                    val timeLabel = cmd.humanTimeLabel ?: "زمان مشخص‌شده"
                    if (phone.isNullOrBlank() || body.isNullOrBlank() || targetAt == null) {
                        AgentChatMessage(
                            isUser = false,
                            text = "برای زمان‌بندی پیامک، زمان، گیرنده و متن رو بگو؛ مثلاً:\n«۱۰ دقیقه دیگه به علی پیام بده یادت نره»"
                        )
                    } else {
                        val label = cmd.targetName ?: phone
                        AgentChatMessage(
                            isUser = false,
                            text = "زمان‌بندی پیامک برای «$timeLabel» آماده شد. تایید می‌کنی؟",
                            pendingAction = OfflineSmsAgent.AgentActionRequest.ScheduleSmsConfirm(
                                address = phone,
                                displayName = label,
                                body = body,
                                scheduledAt = targetAt,
                                humanTimeLabel = timeLabel
                            )
                        )
                    }
                }

                OfflineSmsAgent.IntentType.LIST_SCHEDULED -> {
                    val pending = scheduledSmsDao.getPending()
                    if (pending.isEmpty()) {
                        AgentChatMessage(isUser = false, text = "در حال حاضر هیچ پیامک زمان‌بندی‌شده‌ای در صف نداری.")
                    } else {
                        val lines = pending.joinToString("\n") { "• به ${it.displayName}: «${it.body}»" }
                        AgentChatMessage(
                            isUser = false,
                            text = "پیامک‌های در صف زمان‌بندی (${pending.size}):\n$lines",
                            suggestedFollowUps = listOf("زمان‌بندی‌ها رو لغو کن")
                        )
                    }
                }

                OfflineSmsAgent.IntentType.SHOW_STATS -> {
                    val s = _smsStats.value
                    val ruleCount = ruleDao.getAll().size
                    val qCount = quarantineDao.getAll().size
                    AgentChatMessage(
                        isUser = false,
                        text = "گزارش سریع وضعیت Amessages:\n" +
                            "• کل پیام‌ها: ${s.totalMessages}\n" +
                            "• پیام‌های بانکی: ${s.bankMessages}\n" +
                            "• پیام‌های قرنطینه‌شده: $qCount\n" +
                            "• فرستنده‌های مسدود: ${s.blockedSendersCount}\n" +
                            "• گفتگوهای بایگانی‌شده: ${s.archivedCount}\n" +
                            "• قوانین هوشمند فعال: $ruleCount",
                        suggestedFollowUps = listOf("گزارش امنیتی", "گزارش بانکی امروز", "برو به آمار")
                    )
                }

                OfflineSmsAgent.IntentType.CLEAR_QUARANTINE -> {
                    val qSize = quarantineDao.getAll().size
                    if (qSize == 0) {
                        AgentChatMessage(isUser = false, text = "قرنطینه در حال حاضر خالیه.")
                    } else {
                        AgentChatMessage(
                            isUser = false,
                            text = "$qSize پیام در قرنطینه هست. مطمئنی همه پاک بشن؟",
                            pendingAction = OfflineSmsAgent.AgentActionRequest.ClearQuarantineConfirm
                        )
                    }
                }

                OfflineSmsAgent.IntentType.RESTORE_LAST_QUARANTINE -> {
                    val latest = quarantineDao.getAll().firstOrNull()
                    if (latest == null) {
                        AgentChatMessage(isUser = false, text = "پیامی توی قرنطینه نیست.")
                    } else {
                        restoreFromQuarantine(latest)
                        AgentChatMessage(isUser = false, text = "آخرین پیام از «${latest.address}» از قرنطینه به صندوق ورودی برگردونده شد.")
                    }
                }

                OfflineSmsAgent.IntentType.SMART_CLEAN_SCAN -> {
                    DeviceContactsHelper.preloadContactDirectory(context)
                    val allMsgs = DeviceSmsHelper.loadAllMessagesForCleaning(context, limit = 4000)
                    val starKeys = starredDao.getAll().map { it.messageKey }.toHashSet()
                    val pinnedAddrs = contactPrefDao.getAll().filter { it.isPinned }.map { it.normalizedAddress }.toHashSet()
                    val s = _settings.value
                    val report = SmartCleanerEngine.scan(
                        allMessages = allMsgs,
                        starredKeys = starKeys,
                        pinnedNormalizedAddresses = pinnedAddrs,
                        safeGuards = SmartCleanerEngine.SafeGuards(
                            protectStarred = true,
                            protectPinned = true,
                            protectBankTransactions = s.cleanerProtectBank,
                            protectSavedContacts = s.cleanerProtectContacts
                        ),
                        otpExpiryHours = s.autoCleanOtpHours
                    )
                    _cleanerReport.value = report
                    val qCount = quarantineDao.getAll().size
                    val trashCount = trashedSmsDao.getAll().size
                    AgentChatMessage(
                        isUser = false,
                        text = "گزارش اسکن پاک‌سازی هوشمند (${report.scannedTotal} پیام بررسی شد):\n" +
                            "• رمزهای پویای منقضی: ${report.expiredOtps.size}\n" +
                            "• تبلیغات و سرشماره‌ها: ${report.promoAds.size}\n" +
                            "• ناشناس قدیمی (+۷ روز): ${report.unknownOld.size}\n" +
                            "• پیامک‌های ناموفق: ${report.failedSms.size}\n" +
                            "• قرنطینه اسپم: $qCount · سطل زباله: $trashCount\n" +
                            "(${report.protectedSkipped} مورد ستاره‌دار/سنجاق‌شده قفل و ایمن ماندند)",
                        suggestedFollowUps = listOf("برو به پاک‌سازی هوشمند", "رمزهای پویای قدیمی رو پاک کن", "حذف خودکار رمز پویا رو روشن کن")
                    )
                }

                OfflineSmsAgent.IntentType.TRASH_STATUS -> {
                    val items = trashedSmsDao.getAll()
                    if (items.isEmpty()) {
                        AgentChatMessage(
                            isUser = false,
                            text = "سطل زباله الان خالیه. هر پیامی از طریق پاک‌سازی هوشمند یا دستیار حذف بشه تا ${_settings.value.trashRetentionDays} روز اینجا برای بازگردانی می‌مونه.",
                            suggestedFollowUps = listOf("صندوقم چقدر شلوغه؟", "برو به پاک‌سازی هوشمند")
                        )
                    } else {
                        val preview = items.take(3).joinToString("\n") { "• ${it.displayName}: «${it.body.take(40)}»" }
                        AgentChatMessage(
                            isUser = false,
                            text = "${items.size} پیام در سطل زباله آماده بازگردانی هست:\n$preview",
                            suggestedFollowUps = listOf("آخرین پیام حذف‌شده رو برگردون", "سطل زباله رو خالی کن", "برو به سطل زباله")
                        )
                    }
                }

                OfflineSmsAgent.IntentType.RESTORE_LAST_TRASH -> {
                    val latest = trashedSmsDao.getAll().firstOrNull()
                    if (latest == null) {
                        AgentChatMessage(isUser = false, text = "سطل زباله خالیه و پیامی برای بازگردانی وجود نداره.")
                    } else {
                        val ok = DeviceSmsHelper.restoreSmsToSystem(
                            context = context,
                            address = latest.address,
                            body = latest.body,
                            originalDate = latest.originalDate,
                            smsType = latest.smsType,
                            read = latest.read
                        )
                        if (ok) {
                            trashedSmsDao.deleteById(latest.id)
                            refreshAll()
                            AgentChatMessage(
                                isUser = false,
                                text = "آخرین پیام حذف‌شده از «${latest.displayName}» با همان تاریخ اصلی به اینباکس بازگردانی شد.",
                                suggestedFollowUps = listOf("سطل زباله چقدر پیام داره؟", "برو به صندوق اصلی")
                            )
                        } else {
                            AgentChatMessage(isUser = false, text = "بازگردانی انجام نشد (مطمئن شو Amessages پیام‌رسان پیش‌فرض گوشی هست).")
                        }
                    }
                }

                OfflineSmsAgent.IntentType.EMPTY_TRASH -> {
                    val items = trashedSmsDao.getAll()
                    if (items.isEmpty()) {
                        AgentChatMessage(isUser = false, text = "سطل زباله همین الان خالیه.")
                    } else {
                        AgentChatMessage(
                            isUser = false,
                            text = "${items.size} پیام داخل سطل زباله هست. برای حذف دائمی همه آن‌ها تایید کن:",
                            pendingAction = OfflineSmsAgent.AgentActionRequest.EmptyTrashConfirm(items.size)
                        )
                    }
                }

                OfflineSmsAgent.IntentType.RUN_AUTO_CLEAN -> {
                    lastAutoCleanRunMs = System.currentTimeMillis()
                    val affected = runAutoCleanInternal()
                    if (affected > 0) refreshAll()
                    val msgText = if (affected > 0) {
                        "پاک‌سازی خودکار اجرا شد و $affected مورد بررسی و پاک‌سازی شد (رمزهای پویا به سطل زباله منتقل شدند)."
                    } else {
                        "پاک‌سازی خودکار اجرا شد؛ در حال حاضر موردی برای حذف خودکار وجود نداشت."
                    }
                    AgentChatMessage(
                        isUser = false,
                        text = msgText,
                        suggestedFollowUps = listOf("سطل زباله چقدر پیام داره؟", "صندوقم چقدر شلوغه؟")
                    )
                }

                OfflineSmsAgent.IntentType.SHOW_MOOD -> {
                    val s = _settings.value
                    val allRules = ruleDao.getAll()
                    val blocked = allRules.filter { it.type == "BLOCK_SENDER" }.map { SpamFilterEngine.normalizePhone(it.pattern) }.toSet()
                    val now = System.currentTimeMillis()
                    val recent = DeviceSmsHelper.loadMessagesSince(context, now - 48L * 3_600_000L, limit = 25)
                    val unreadSum = _conversations.value.sumOf { it.unreadCount }
                    val res = AvatarAutoMoodEngine.analyze(
                        recentMessages = recent,
                        blockedAddresses = blocked,
                        unreadTotal = unreadSum,
                        includeBank = s.profileAvatarAutoMoodFromBank,
                        includeChats = s.profileAvatarAutoMoodFromChat,
                        nowMillis = now
                    )
                    _autoMoodResult.value = res
                    val feelingObj = VisiFeeling.fromId(res.feelingId)
                    val actObj = VisiActivity.fromId(res.activityId)
                    val modeHint = if (s.profileAvatarAutoMood) "حالت خودکار آواتار الان فعاله." else "می‌تونی بگی «احساس خودکار آواتار رو روشن کن» تا همیشه خودکار آپدیت بشه."
                    AgentChatMessage(
                        isUser = false,
                        text = "تحلیل آفلاین حال‌وهوای پیام‌های اخیر تو:\n" +
                            "• احساس تشخیص‌داده‌شده: ${feelingObj.titleFa} (${feelingObj.titleEn})\n" +
                            "• فعالیت فعلی: ${actObj.titleFa}\n" +
                            "• علت تشخیص: ${res.reasonFa}\n" +
                            modeHint,
                        suggestedFollowUps = listOf("احساس خودکار آواتار رو روشن کن", "برو به پروفایل و آواتار")
                    )
                }

                OfflineSmsAgent.IntentType.SHOW_PINNED -> {
                    val pinned = _conversations.value.filter { it.isPinned }
                    if (pinned.isEmpty()) {
                        AgentChatMessage(
                            isUser = false,
                            text = "هنوز هیچ گفتگویی به بالای اینباکس سنجاق نشده. می‌تونی بگی مثلاً «علی رو پین کن» یا از سوایپ ردیف پیام سنجاقش کنی.",
                            suggestedFollowUps = listOf("مرتب‌سازی رو بذار روی مخاطبین گوشی اول")
                        )
                    } else {
                        val lines = pinned.joinToString("\n") { "• ${it.displayName}" + (if (it.unreadCount > 0) " (${it.unreadCount} جدید)" else "") }
                        AgentChatMessage(
                            isUser = false,
                            text = "گفتگوهای سنجاق‌شده در بالای اینباکس (${pinned.size}):\n$lines",
                            suggestedFollowUps = listOf("برو به صندوق اصلی")
                        )
                    }
                }

                OfflineSmsAgent.IntentType.UNKNOWN -> AgentChatMessage(
                    isUser = false,
                    text = "متوجه منظورت نشدم؛ می‌تونی از یکی از پیشنهادهای زیر استفاده کنی یا واضح‌تر بگی:",
                    suggestedFollowUps = listOf("آخرین رمز پویا", "گزارش بانکی امروز", "خلاصه پیام‌های خوانده‌نشده", "راهنما")
                )
            }

            agentMemory = nextMemory
            _isAgentThinking.value = false
            _agentMessages.value = _agentMessages.value + botMessage
        }
    }

    private fun applyAgentSettingChange(sc: OfflineSmsAgent.SettingChange) {
        updateSettings { s ->
            when (sc.key) {
                "THEME" -> s.copy(themeMode = sc.value)
                "ACCENT" -> s.copy(accentColor = sc.value)
                "LANGUAGE" -> s.copy(language = sc.value)
                "CALENDAR" -> s.copy(calendarType = sc.value)
                "POPUP_SMS" -> s.copy(popupOnIncomingSms = sc.value == "true")
                "DIRECT_REPLY" -> s.copy(notificationDirectReplyEnabled = sc.value == "true")
                "FILTER_PROFILE" -> s.copy(filterProfile = sc.value)
                "SMART_FILTER" -> s.copy(smartFilterEnabled = sc.value == "true")
                "PRIVACY_BLUR" -> s.copy(inboxPrivacyBlurPreview = sc.value == "true")
                "NOTIFICATIONS" -> s.copy(notificationsEnabled = sc.value == "true")
                "PROTECT_OTP_BANK" -> s.copy(protectOtpAndBank = sc.value == "true")
                "AUTO_CLEAN_OTP" -> s.copy(autoCleanOtpEnabled = sc.value == "true")
                "POPUP_STYLE" -> s.copy(
                    popupStyle = sc.value,
                    popupOnIncomingSms = sc.value == "MASCOT_ISLAND" || sc.value == "CLASSIC"
                )
                "MASCOT_POS" -> s.copy(popupMascotPosition = sc.value, popupStyle = "MASCOT_ISLAND", popupOnIncomingSms = true)
                "PLATEN_MODE" -> s.copy(platenTypeMode = sc.value == "true")
                "PLATEN_KB" -> s.copy(
                    platenMechanicalKeyboard = sc.value == "true",
                    platenTypeMode = if (sc.value == "true") true else s.platenTypeMode
                )
                "AVATAR_AUTO_MOOD" -> s.copy(profileAvatarAutoMood = sc.value == "true")
                "INBOX_SORT" -> s.copy(inboxSortOrder = sc.value)
                "TAB_BAR_ICONS" -> s.copy(tabBarIconPack = sc.value)
                "TAB_BAR_STYLE" -> s.copy(tabBarStyle = sc.value)
                "GLASS_MARBLE" -> s.copy(glassMarbleEnabled = sc.value == "true")
                else -> s
            }
        }
    }

    fun confirmAgentAction(messageId: Long, action: OfflineSmsAgent.AgentActionRequest) {
        _agentMessages.value = _agentMessages.value.map {
            if (it.id == messageId) it.copy(actionResolved = true) else it
        }
        when (action) {
            is OfflineSmsAgent.AgentActionRequest.SendSmsConfirm -> {
                sendSms(action.address, action.body) { ok ->
                    val msg = if (ok) {
                        "پیامک به «${action.displayName}» ارسال شد."
                    } else {
                        "ارسال پیامک به «${action.displayName}» انجام نشد (دسترسی یا اپ پیش‌فرض را بررسی کن)."
                    }
                    _agentMessages.value = _agentMessages.value + AgentChatMessage(isUser = false, text = msg)
                }
            }

            is OfflineSmsAgent.AgentActionRequest.ScheduleSmsConfirm -> {
                scheduleSms(action.address, action.displayName, action.body, action.scheduledAt)
                _agentMessages.value = _agentMessages.value + AgentChatMessage(
                    isUser = false,
                    text = "پیامک برای «${action.displayName}» در زمان «${action.humanTimeLabel}» زمان‌بندی شد."
                )
            }

            is OfflineSmsAgent.AgentActionRequest.DeleteThreadConfirm -> {
                deleteThread(action.threadId)
                _agentMessages.value = _agentMessages.value + AgentChatMessage(
                    isUser = false,
                    text = "گفتگوی «${action.displayName}» حذف شد."
                )
            }

            is OfflineSmsAgent.AgentActionRequest.DeleteMessagesConfirm -> {
                viewModelScope.launch(Dispatchers.IO) {
                    val now = System.currentTimeMillis()
                    val expiresAt = now + _settings.value.trashRetentionDays.coerceAtLeast(1) * 86_400_000L
                    val toTrash = mutableListOf<TrashedSmsEntity>()
                    var deletedCount = 0
                    for (id in action.messageIds) {
                        val snapshot = DeviceSmsHelper.loadMessageById(context, id)
                        if (DeviceSmsHelper.deleteMessageById(context, id)) {
                            deletedCount++
                            if (snapshot != null) {
                                val norm = SpamFilterEngine.normalizePhone(snapshot.address)
                                val disp = DeviceContactsHelper.getCachedName(norm) ?: snapshot.address
                                toTrash.add(
                                    TrashedSmsEntity(
                                        originalSmsId = snapshot.id,
                                        address = snapshot.address,
                                        displayName = disp,
                                        body = snapshot.body,
                                        originalDate = snapshot.date,
                                        smsType = snapshot.type,
                                        read = snapshot.read,
                                        categoryTag = if (action.keyword.contains("رمز")) "OTP" else "KEYWORD",
                                        deletedAt = now,
                                        expiresAt = expiresAt
                                    )
                                )
                            }
                        }
                    }
                    if (toTrash.isNotEmpty()) trashedSmsDao.insertAll(toTrash)
                    refreshAll()
                    val msg = if (deletedCount > 0) {
                        "$deletedCount پیام (${action.keyword}) حذف و به سطل زباله منتقل شد (قابل بازگردانی)."
                    } else {
                        "حذف پیام‌ها انجام نشد (مطمئن شو Amessages اپ پیش‌فرض پیامک هست)."
                    }
                    _agentMessages.value = _agentMessages.value + AgentChatMessage(
                        isUser = false,
                        text = msg,
                        suggestedFollowUps = if (deletedCount > 0) listOf("آخرین پیام حذف‌شده رو برگردون", "برو به سطل زباله") else emptyList()
                    )
                }
            }

            OfflineSmsAgent.AgentActionRequest.ClearQuarantineConfirm -> {
                clearQuarantine()
                _agentMessages.value = _agentMessages.value + AgentChatMessage(
                    isUser = false,
                    text = "تمام پیام‌های قرنطینه پاک شدند."
                )
            }

            is OfflineSmsAgent.AgentActionRequest.EmptyTrashConfirm -> {
                emptyTrash {
                    _agentMessages.value = _agentMessages.value + AgentChatMessage(
                        isUser = false,
                        text = "سطل زباله به‌طور کامل تخلیه شد."
                    )
                }
            }
        }
    }

    fun dismissAgentAction(messageId: Long) {
        _agentMessages.value = _agentMessages.value.map {
            if (it.id == messageId) it.copy(actionResolved = true) else it
        }
        _agentMessages.value = _agentMessages.value + AgentChatMessage(
            isUser = false,
            text = "لغو شد؛ هیچ تغییری اعمال نشد."
        )
    }
}
