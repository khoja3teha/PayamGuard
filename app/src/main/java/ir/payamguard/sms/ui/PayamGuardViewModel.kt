package ir.payamguard.sms.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.payamguard.sms.data.AppSettings
import ir.payamguard.sms.data.ContactPreferenceEntity
import ir.payamguard.sms.data.FilterRuleEntity
import ir.payamguard.sms.data.LearnedTokenEntity
import ir.payamguard.sms.data.PayamGuardDatabase
import ir.payamguard.sms.data.QuarantinedMessageEntity
import ir.payamguard.sms.data.ScheduledSmsEntity
import ir.payamguard.sms.data.SettingsPrefs
import ir.payamguard.sms.data.StarredMessageEntity
import ir.payamguard.sms.domain.OfflineSmsAgent
import ir.payamguard.sms.domain.SpamFilterEngine
import ir.payamguard.sms.sms.ConversationSummary
import ir.payamguard.sms.sms.DeviceContactsHelper
import ir.payamguard.sms.sms.DeviceSmsHelper
import ir.payamguard.sms.sms.SmsAnalyticsStats
import ir.payamguard.sms.sms.SmsItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AgentChatMessage(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String,
    val searchHits: List<OfflineSmsAgent.AgentSearchHit> = emptyList(),
    val pendingAction: OfflineSmsAgent.AgentActionRequest? = null,
    val actionResolved: Boolean = false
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

    private val _conversations = MutableStateFlow<List<ConversationSummary>>(emptyList())
    val conversations: StateFlow<List<ConversationSummary>> = _conversations.asStateFlow()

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

    private val _agentMessages = MutableStateFlow(
        listOf(
            AgentChatMessage(
                isUser = false,
                text = "سلام! من دستیار ۱۰۰٪ آفلاین پیام‌گارد هستم (بدون نیاز به اینترنت).\n" +
                    "می‌تونی باهام چت کنی تا پیام‌ها رو بگردم، بلک‌لیست یا وایت‌لیست بسازم، آرشیو یا خوانده‌شده کنم، و برات پیامک بفرستم یا زمان‌بندی کنم."
            )
        )
    )
    val agentMessages: StateFlow<List<AgentChatMessage>> = _agentMessages.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                processDueScheduledSms()
                delay(15_000L)
            }
        }
    }

    private suspend fun processDueScheduledSms() {
        val now = System.currentTimeMillis()
        val due = scheduledSmsDao.getPending().filter { it.scheduledAt <= now }
        if (due.isEmpty()) return
        for (item in due) {
            val ok = DeviceSmsHelper.sendSms(context, item.address, item.body)
            scheduledSmsDao.updateStatus(item.id, if (ok) "SENT" else "FAILED")
        }
        refreshAll()
    }

    fun refreshAll() {
        _isDefaultSms.value = DeviceSmsHelper.isDefaultSmsApp(context)
        viewModelScope.launch(Dispatchers.IO) {
            val allRules = ruleDao.getAll()
            val blocked = allRules
                .filter { it.type == "BLOCK_SENDER" }
                .map { SpamFilterEngine.normalizePhone(it.pattern) }
                .toSet()
            val prefMap = contactPrefDao.getAll().associateBy { it.normalizedAddress }
            val inboxList = DeviceSmsHelper.loadConversations(context, blocked, prefMap, archivedOnly = false)
            val archList = DeviceSmsHelper.loadConversations(context, blocked, prefMap, archivedOnly = true)
            _conversations.value = inboxList
            _archivedConversations.value = archList
            val qList = quarantined.value
            val thirtyDaysAgo = System.currentTimeMillis() - 30L * 86_400_000L
            val qRecent = qList.count { it.timestamp >= thirtyDaysAgo }
            _smsStats.value = DeviceSmsHelper.computeSmsStats(
                context = context,
                quarantinedCount = qList.size,
                quarantinedLast30DaysCount = qRecent,
                archivedCount = archList.size,
                blockedSendersCount = blocked.size
            )
        }
    }

    fun loadConversation(address: String, threadIdToMarkRead: Long = -1L) {
        viewModelScope.launch(Dispatchers.IO) {
            if (threadIdToMarkRead > 0) {
                DeviceSmsHelper.markThreadAsRead(context, threadIdToMarkRead)
            }
            _activeMessages.value = DeviceSmsHelper.loadMessagesForAddress(context, address)
            refreshAll()
        }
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

    fun scheduleSms(address: String, displayName: String, text: String, scheduledAt: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            scheduledSmsDao.insert(
                ScheduledSmsEntity(
                    address = address,
                    displayName = displayName,
                    body = text,
                    scheduledAt = scheduledAt
                )
            )
        }
    }

    fun cancelScheduledSms(item: ScheduledSmsEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            scheduledSmsDao.updateStatus(item.id, "CANCELLED")
        }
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

    fun togglePin(address: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val norm = SpamFilterEngine.normalizePhone(address)
            val current = contactPrefDao.getByAddress(norm) ?: ContactPreferenceEntity(norm)
            contactPrefDao.upsert(current.copy(isPinned = !current.isPinned))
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
            ruleDao.insert(FilterRuleEntity(type = type, pattern = clean, action = action))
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
            val norm = SpamFilterEngine.normalizePhone(address)
            ruleDao.deleteByTypeAndPattern("ALLOW_SENDER", norm)
            ruleDao.insert(FilterRuleEntity(type = "BLOCK_SENDER", pattern = norm, action = _settings.value.defaultSpamAction))

            val senderMsgs = DeviceSmsHelper.loadMessagesForAddress(context, address)
            val latest = senderMsgs.lastOrNull()
            val bodyToQuarantine = latest?.body ?: "فرستنده مسدودشده: $address"
            val tsToQuarantine = latest?.date ?: System.currentTimeMillis()
            quarantineDao.insert(
                QuarantinedMessageEntity(
                    address = address,
                    body = bodyToQuarantine,
                    timestamp = tsToQuarantine,
                    reason = "مسدودشده توسط شما",
                    score = 100
                )
            )

            if (_settings.value.selfLearningEnabled && latest != null) {
                for (tok in SpamFilterEngine.extractTokens(latest.body)) {
                    val existing = learnedTokenDao.getByToken(tok)
                    learnedTokenDao.upsert(
                        LearnedTokenEntity(
                            token = tok,
                            spamCount = (existing?.spamCount ?: 0) + 2,
                            hamCount = existing?.hamCount ?: 0
                        )
                    )
                }
            }
            refreshAll()
        }
    }

    fun restoreFromQuarantine(item: QuarantinedMessageEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val norm = SpamFilterEngine.normalizePhone(item.address)
            ruleDao.deleteByTypeAndPattern("BLOCK_SENDER", norm)
            ruleDao.insert(FilterRuleEntity(type = "ALLOW_SENDER", pattern = norm))
            DeviceSmsHelper.insertIncomingSmsToSystem(context, item.address, item.body, item.timestamp)
            quarantineDao.delete(item)

            if (_settings.value.selfLearningEnabled) {
                for (tok in SpamFilterEngine.extractTokens(item.body)) {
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
            refreshAll()
        }
    }

    fun deleteQuarantined(item: QuarantinedMessageEntity) {
        viewModelScope.launch(Dispatchers.IO) { quarantineDao.delete(item) }
    }

    fun clearQuarantine() {
        viewModelScope.launch(Dispatchers.IO) { quarantineDao.clearAll() }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        settingsPrefs.save(updated)
    }

    fun clearAgentChat() {
        _agentMessages.value = listOf(
            AgentChatMessage(
                isUser = false,
                text = "گفتگو پاک شد. دستور بعدی رو بگو!"
            )
        )
    }

    fun sendAgentCommand(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return

        _agentMessages.value = _agentMessages.value + AgentChatMessage(isUser = true, text = trimmed)

        viewModelScope.launch(Dispatchers.IO) {
            val contacts = DeviceContactsHelper.loadAllContacts(context)
            val cmd = OfflineSmsAgent.parse(
                rawInput = trimmed,
                conversations = _conversations.value,
                archivedConversations = _archivedConversations.value,
                contacts = contacts
            )

            val botMessage = when (cmd.intent) {
                OfflineSmsAgent.IntentType.HELP -> AgentChatMessage(
                    isUser = false,
                    text = "این کارها رو کاملاً آفلاین انجام می‌دم:\n" +
                        "۱. جستجو: «پیام‌های حاوی وام رو پیدا کن»\n" +
                        "۲. بلک‌لیست: «کلمه تبلیغ رو بذار تو بلک لیست» یا «۰۹۱۲... رو بلاک کن»\n" +
                        "۳. وایت‌لیست: «شماره ۰۹۱۲... رو وایت لیست کن»\n" +
                        "۴. آرشیو خودکار: «هر پیامی کلمه تخفیف داره خودکار آرشیو بشه»\n" +
                        "۵. بایگانی/خروج: «گفتگوی ایرانسل رو بایگانی کن»\n" +
                        "۶. خوانده‌شده: «همه رو خوانده شده کن»\n" +
                        "۷. حذف گفتگو: «گفتگوی ۵۰۰۰... رو حذف کن»\n" +
                        "۸. ارسال پیام: «به علی پیام بده ساعت ۵ می‌رسم»\n" +
                        "۹. زمان‌بندی: «۱۰ دقیقه دیگه به علی پیام بده یادت نره»\n" +
                        "۱۰. آمار و قرنطینه: «آمار اسپم‌ها رو بده» یا «قرنطینه رو خالی کن»"
                )

                OfflineSmsAgent.IntentType.SEARCH_MESSAGES -> {
                    val q = cmd.keyword.orEmpty()
                    if (q.isBlank()) {
                        AgentChatMessage(isUser = false, text = "چی رو جستجو کنم؟ مثلاً بنویس: «دنبال کلمه کد تخفیف بگرد»")
                    } else {
                        val items = DeviceSmsHelper.searchMessages(context, q, limit = 15)
                        val convMap = (_conversations.value + _archivedConversations.value)
                            .associateBy { SpamFilterEngine.normalizePhone(it.address) }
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
                                text = "${hits.size} پیام برای «$q» پیدا شد (برای باز کردن گفتگو روی هر مورد بزن):",
                                searchHits = hits
                            )
                        }
                    }
                }

                OfflineSmsAgent.IntentType.ADD_BLACKLIST_KEYWORD -> {
                    val kw = cmd.keyword
                    if (kw.isNullOrBlank()) {
                        AgentChatMessage(isUser = false, text = "کدوم کلمه رو به بلک‌لیست اضافه کنم؟ مثلاً: «کلمه وام رو بذار تو بلک لیست»")
                    } else {
                        ruleDao.insert(FilterRuleEntity(type = "BLOCK_KEYWORD", pattern = kw, action = _settings.value.defaultSpamAction))
                        refreshAll()
                        AgentChatMessage(isUser = false, text = "کلمه «$kw» به بلک‌لیست اضافه شد و از این به بعد پیام‌های شامل این کلمه قرنطینه می‌شن.")
                    }
                }

                OfflineSmsAgent.IntentType.ADD_BLACKLIST_SENDER -> {
                    val phone = cmd.targetPhone
                    if (phone.isNullOrBlank()) {
                        AgentChatMessage(isUser = false, text = "شماره یا اسم مخاطب برای مسدود کردن مشخص نبود.")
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
                        AgentChatMessage(isUser = false, text = "اسم مخاطب یا شماره گفتگویی که می‌خوای بایگانی بشه رو بگو.")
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
                        AgentChatMessage(isUser = false, text = "گفتگوی مورد نظر برای حذف پیدا نشد.")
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
                    if (phone.isNullOrBlank() || body.isNullOrBlank()) {
                        AgentChatMessage(
                            isUser = false,
                            text = "برای ارسال پیام، گیرنده و متن پیام رو کامل بگو؛ مثلاً:\n«به علی پیام بده ساعت ۵ می‌رسم»"
                        )
                    } else {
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
                        AgentChatMessage(isUser = false, text = "پیامک‌های در صف زمان‌بندی (${pending.size}):\n$lines")
                    }
                }

                OfflineSmsAgent.IntentType.SHOW_STATS -> {
                    val s = _smsStats.value
                    val ruleCount = ruleDao.getAll().size
                    val qCount = quarantined.value.size
                    AgentChatMessage(
                        isUser = false,
                        text = "گزارش سریع وضعیت پیام‌گارد:\n" +
                            "• کل پیام‌ها: ${s.totalMessages}\n" +
                            "• پیام‌های بانکی: ${s.bankMessages}\n" +
                            "• پیام‌های قرنطینه‌شده: $qCount\n" +
                            "• فرستنده‌های مسدود: ${s.blockedSendersCount}\n" +
                            "• گفتگوهای بایگانی‌شده: ${s.archivedCount}\n" +
                            "• قوانین هوشمند فعال: $ruleCount"
                    )
                }

                OfflineSmsAgent.IntentType.CLEAR_QUARANTINE -> {
                    if (quarantined.value.isEmpty()) {
                        AgentChatMessage(isUser = false, text = "قرنطینه در حال حاضر خالیه.")
                    } else {
                        AgentChatMessage(
                            isUser = false,
                            text = "${quarantined.value.size} پیام در قرنطینه هست. مطمئنی همه پاک بشن؟",
                            pendingAction = OfflineSmsAgent.AgentActionRequest.ClearQuarantineConfirm
                        )
                    }
                }

                OfflineSmsAgent.IntentType.RESTORE_LAST_QUARANTINE -> {
                    val latest = quarantined.value.firstOrNull()
                    if (latest == null) {
                        AgentChatMessage(isUser = false, text = "پیامی توی قرنطینه نیست.")
                    } else {
                        restoreFromQuarantine(latest)
                        AgentChatMessage(isUser = false, text = "آخرین پیام از «${latest.address}» از قرنطینه به صندوق ورودی برگردونده شد.")
                    }
                }

                OfflineSmsAgent.IntentType.UNKNOWN -> AgentChatMessage(
                    isUser = false,
                    text = "متوجه نشدم دقیقاً چی کار کنم. بنویس «راهنما» تا لیست دستورات آفلاین رو نشون بدم."
                )
            }

            _agentMessages.value = _agentMessages.value + botMessage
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

            OfflineSmsAgent.AgentActionRequest.ClearQuarantineConfirm -> {
                clearQuarantine()
                _agentMessages.value = _agentMessages.value + AgentChatMessage(
                    isUser = false,
                    text = "تمام پیام‌های قرنطینه پاک شدند."
                )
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
