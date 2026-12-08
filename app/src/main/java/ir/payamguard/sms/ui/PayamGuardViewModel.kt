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
import java.util.Calendar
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
                text = "سلام! من یک مدل زبانی سبک و کوانتایز‌شده هستم که کاملاً آفلاین و بدون نیاز به اینترنت کار می‌کنم.\n" +
                    "توی قالب همین گفتگو می‌تونم امکانات و تنظیمات پیام‌گارد رو برات انجام بدم؛ مثلاً توی پیام‌های بانکی بگردم، تنظیمات تم و ضداسپم رو عوض کنم، پیام‌ها رو مدیریت کنم یا برات پیامک بفرستم."
            )
        )
    )
    val agentMessages: StateFlow<List<AgentChatMessage>> = _agentMessages.asStateFlow()

    private val _isAgentThinking = MutableStateFlow(false)
    val isAgentThinking: StateFlow<Boolean> = _isAgentThinking.asStateFlow()

    private val _agentNavTarget = MutableStateFlow<OfflineSmsAgent.NavigationTarget?>(null)
    val agentNavTarget: StateFlow<OfflineSmsAgent.NavigationTarget?> = _agentNavTarget.asStateFlow()

    private var agentMemory = OfflineSmsAgent.ConversationMemory()

    fun consumeAgentNavigation() {
        _agentNavTarget.value = null
    }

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
        agentMemory = OfflineSmsAgent.ConversationMemory()
        _agentMessages.value = listOf(
            AgentChatMessage(
                isUser = false,
                text = "گفتگو از نو شروع شد! هر کاری با پیام‌ها یا تنظیمات اپ داری بگو."
            )
        )
    }

    fun sendAgentCommand(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return

        _agentMessages.value = _agentMessages.value + AgentChatMessage(isUser = true, text = trimmed)

        viewModelScope.launch(Dispatchers.IO) {
            _isAgentThinking.value = true
            delay(220)
            val contacts = DeviceContactsHelper.loadAllContacts(context)
            val cmd = OfflineSmsAgent.parse(
                rawInput = trimmed,
                conversations = _conversations.value,
                archivedConversations = _archivedConversations.value,
                contacts = contacts,
                memory = agentMemory
            )

            // Reset awaitingSlot unless this turn sets a new one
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
                    text = "سلام! چطور می‌تونم کمکت کنم؟ می‌تونی بگی آمار بانکی امروز رو دربیارم، تنظیمی رو عوض کنم، یا پیام‌ها رو برات مدیریت کنم."
                )

                OfflineSmsAgent.IntentType.WHO_ARE_YOU -> AgentChatMessage(
                    isUser = false,
                    text = "من دستیار هوشمند و سبک پیام‌گارد هستم که با پردازش کاملاً آفلاین روی گوشی خودت کار می‌کنم و هیچ دسترسی به اینترنت ندارم. هر دستوری برای جستجو، گزارش بانکی، تغییر تنظیمات اپ، فیلتر ضداسپم یا ارسال پیامک داشته باشی، همین‌جا انجامش می‌دم."
                )

                OfflineSmsAgent.IntentType.THANKS -> AgentChatMessage(
                    isUser = false,
                    text = "خواهش می‌کنم! هر وقت کاری داشتی همین‌جا بگو."
                )

                OfflineSmsAgent.IntentType.BANK_SUMMARY -> {
                    val cal = Calendar.getInstance()
                    when (cmd.bankTimeRange) {
                        OfflineSmsAgent.BankTimeRange.TODAY -> {
                            cal.set(Calendar.HOUR_OF_DAY, 0)
                            cal.set(Calendar.MINUTE, 0)
                            cal.set(Calendar.SECOND, 0)
                        }
                        OfflineSmsAgent.BankTimeRange.YESTERDAY -> {
                            cal.add(Calendar.DAY_OF_YEAR, -1)
                            cal.set(Calendar.HOUR_OF_DAY, 0)
                            cal.set(Calendar.MINUTE, 0)
                            cal.set(Calendar.SECOND, 0)
                        }
                        OfflineSmsAgent.BankTimeRange.THIS_WEEK -> cal.add(Calendar.DAY_OF_YEAR, -7)
                        OfflineSmsAgent.BankTimeRange.THIS_MONTH -> cal.add(Calendar.DAY_OF_YEAR, -30)
                    }
                    val recent = DeviceSmsHelper.loadMessagesSince(context, cal.timeInMillis)
                    val summary = OfflineSmsAgent.analyzeBankMessages(recent, cmd.bankTimeRange.label)
                    if (summary.bankMessageCount == 0) {
                        AgentChatMessage(
                            isUser = false,
                            text = "توی بازه «${summary.timeLabel}» هیچ پیامک بانکی با مبلغ تراکنش پیدا نکردم."
                        )
                    } else {
                        val balLine = summary.lastBalanceToman?.let {
                            "\n• آخرین مانده دیده‌شده: ${OfflineSmsAgent.formatToman(it)}"
                        } ?: ""
                        AgentChatMessage(
                            isUser = false,
                            text = "گزارش پیامک‌های بانکی (${summary.timeLabel}):\n" +
                                "• تعداد پیام بانکی: ${summary.bankMessageCount}\n" +
                                "• مجموع واریزی (${summary.depositCount} مورد): ${OfflineSmsAgent.formatToman(summary.totalDepositToman)}\n" +
                                "• مجموع برداشت/خرید (${summary.withdrawCount} مورد): ${OfflineSmsAgent.formatToman(summary.totalWithdrawToman)}" +
                                balLine
                        )
                    }
                }

                OfflineSmsAgent.IntentType.CHANGE_SETTING -> {
                    val sc = cmd.settingChange
                    if (sc == null) {
                        AgentChatMessage(isUser = false, text = "متوجه نشدم کدوم تنظیم رو عوض کنم. واضح‌تر بگو مثلاً «تم رو دارک کن» یا «ضداسپم رو بذار روی قلعه».")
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
                    text = "من می‌تونم تمام کارهای اپ رو توی گفتگو انجام بدم:\n" +
                        "• بانکی: «امروز چقدر پول واریز یا برداشت شده؟»\n" +
                        "• تنظیمات: «تم رو دارک کن»، «رنگ اپ رو سبز کن»، «ضداسپم رو بذار روی قلعه»\n" +
                        "• جستجو و پاک‌سازی: «پیامای حاوی لغو۱۱ رو حذف کن»، «دنبال کلمه کد بگرد»\n" +
                        "• قوانین: «کلمه وام رو بلک‌لیست کن»، «شماره ۰۹۱۲... رو وایت‌لیست کن»\n" +
                        "• پیامک و زمان‌بندی: «به علی پیام بده ساعت ۵ می‌رسم»، «فردا ساعت ۹ یادآوری بفرست»\n" +
                        "• ناوبری و آمار: «برو به قرنطینه»، «آمار اسپم‌ها رو بده»"
                )

                OfflineSmsAgent.IntentType.SEARCH_MESSAGES -> {
                    val q = cmd.keyword.orEmpty()
                    if (q.isBlank()) {
                        nextMemory = nextMemory.copy(awaitingSlot = OfflineSmsAgent.AwaitingSlot.SEARCH_QUERY)
                        AgentChatMessage(isUser = false, text = "دنبال چه کلمه یا شماره‌ای توی پیام‌ها بگردم؟")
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
                                text = "${hits.size} پیام برای «$q» پیدا شد (اگر خواستی بگو «حذفشون کن» یا «بذارش تو بلک‌لیست»):",
                                searchHits = hits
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
                        AgentChatMessage(isUser = false, text = "کلمه «$kw» به بلک‌لیست اضافه شد و از این به بعد پیام‌های شامل این کلمه قرنطینه می‌شن.")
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
                            AgentChatMessage(isUser = false, text = "برای «$label» چی بنویسم؟")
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
                    text = "متوجه منظورت نشدم؛ می‌تونی واضح‌تر بگی؟ مثلاً بگو توی پیام‌های بانکی بگردم، تنظیمی از اپ رو تغییر بدم، یا پیامکی رو مدیریت کنم."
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
                "FILTER_PROFILE" -> s.copy(filterProfile = sc.value)
                "SMART_FILTER" -> s.copy(smartFilterEnabled = sc.value == "true")
                "PRIVACY_BLUR" -> s.copy(inboxPrivacyBlurPreview = sc.value == "true")
                "NOTIFICATIONS" -> s.copy(notificationsEnabled = sc.value == "true")
                "PROTECT_OTP_BANK" -> s.copy(protectOtpAndBank = sc.value == "true")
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
                    var deletedCount = 0
                    for (id in action.messageIds) {
                        if (DeviceSmsHelper.deleteMessageById(context, id)) {
                            deletedCount++
                        }
                    }
                    refreshAll()
                    val msg = if (deletedCount > 0) {
                        "$deletedCount پیام حاوی «${action.keyword}» حذف شد."
                    } else {
                        "حذف پیام‌ها انجام نشد (مطمئن شو پیام‌گارد اپ پیش‌فرض پیامک هست)."
                    }
                    _agentMessages.value = _agentMessages.value + AgentChatMessage(isUser = false, text = msg)
                }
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
