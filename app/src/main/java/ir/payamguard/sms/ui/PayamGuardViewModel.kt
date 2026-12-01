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
import ir.payamguard.sms.data.SettingsPrefs
import ir.payamguard.sms.data.StarredMessageEntity
import ir.payamguard.sms.domain.SpamFilterEngine
import ir.payamguard.sms.sms.ConversationSummary
import ir.payamguard.sms.sms.DeviceSmsHelper
import ir.payamguard.sms.sms.SmsAnalyticsStats
import ir.payamguard.sms.sms.SmsItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PayamGuardViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext
    private val db = PayamGuardDatabase.getInstance(context)
    private val ruleDao = db.filterRuleDao()
    private val quarantineDao = db.quarantinedMessageDao()
    private val contactPrefDao = db.contactPreferenceDao()
    private val starredDao = db.starredMessageDao()
    private val learnedTokenDao = db.learnedTokenDao()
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

            // Move latest message from this sender directly to Quarantine (قرنطینه) & train offline self-learning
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

            // Train offline self-learning that these tokens are safe (ham)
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
}
