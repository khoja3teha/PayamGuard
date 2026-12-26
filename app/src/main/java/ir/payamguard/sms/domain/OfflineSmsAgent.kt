package ir.payamguard.sms.domain

import ir.payamguard.sms.sms.ConversationSummary
import ir.payamguard.sms.sms.DeviceContact
import ir.payamguard.sms.sms.SmsItem
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * 100% Offline Pro Conversational Persian/English AI Agent for Amessages.
 * Features:
 * - Multi-turn memory & pronoun resolution (contacts + keywords)
 * - Fuzzy contact/conversation matching (substring, token overlap, Levenshtein distance)
 * - Pro Iranian Bank SMS Financial Analyzer (per-bank breakdown, net cashflow, largest expense, balance)
 * - OTP Vault & Quick Finder with one-tap copy cards
 * - Unread Inbox Smart Digest & Security/Suspicious-Link Audit
 * - Smart Reply Draft Generator (formal, friendly, busy, on-the-way)
 * - Old OTP Cleanup, Bulk Keyword Actions, Scheduled SMS management, Full AppSettings Control
 */
object OfflineSmsAgent {

    enum class IntentType {
        GREETING,
        WHO_ARE_YOU,
        THANKS,
        BANK_SUMMARY,
        FIND_OTP,
        UNREAD_DIGEST,
        SPAM_AUDIT,
        CONTACT_INFO,
        DRAFT_SMART_REPLY,
        DELETE_OLD_OTPS,
        CANCEL_SCHEDULED,
        CHANGE_SETTING,
        NAVIGATE_SCREEN,
        SEARCH_MESSAGES,
        ADD_BLACKLIST_KEYWORD,
        ADD_BLACKLIST_SENDER,
        ADD_WHITELIST_SENDER,
        ADD_AUTO_ARCHIVE_KEYWORD,
        ARCHIVE_CHAT,
        ARCHIVE_MESSAGES_BY_KEYWORD,
        UNARCHIVE_CHAT,
        MARK_ALL_READ,
        MARK_CHAT_READ,
        DELETE_THREAD,
        DELETE_MESSAGES_BY_KEYWORD,
        SEND_SMS,
        SCHEDULE_SMS,
        PIN_CHAT,
        MUTE_CHAT,
        SHOW_STATS,
        CLEAR_QUARANTINE,
        RESTORE_LAST_QUARANTINE,
        LIST_SCHEDULED,
        SMART_CLEAN_SCAN,
        TRASH_STATUS,
        RESTORE_LAST_TRASH,
        EMPTY_TRASH,
        RUN_AUTO_CLEAN,
        SHOW_MOOD,
        SHOW_PINNED,
        HELP,
        UNKNOWN
    }

    enum class AwaitingSlot {
        NONE,
        RECIPIENT_FOR_SMS,
        BODY_FOR_SMS,
        SEARCH_QUERY,
        DELETE_KEYWORD
    }

    enum class NavigationTarget {
        INBOX, ARCHIVE, QUARANTINE, RULES, STATS, SETTINGS,
        BULK_SMS, SCHEDULED, CLEANER, CARDS, STARRED, PROFILE
    }

    enum class BankTimeRange(val label: String) {
        TODAY("امروز"),
        YESTERDAY("دیروز"),
        THIS_WEEK("۷ روز اخیر"),
        THIS_MONTH("۳۰ روز اخیر")
    }

    data class ConversationMemory(
        val awaitingSlot: AwaitingSlot = AwaitingSlot.NONE,
        val pendingRecipientPhone: String? = null,
        val pendingRecipientName: String? = null,
        val lastKeyword: String? = null,
        val lastContactPhone: String? = null,
        val lastContactName: String? = null
    )

    data class SettingChange(
        val key: String,
        val value: String,
        val humanDescription: String
    )

    data class BankAccountSnapshot(
        val bankName: String,
        val depositToman: Long,
        val withdrawToman: Long,
        val txCount: Int,
        val lastBalanceToman: Long?
    )

    data class BankSummary(
        val timeLabel: String,
        val bankMessageCount: Int,
        val depositCount: Int,
        val withdrawCount: Int,
        val totalDepositToman: Long,
        val totalWithdrawToman: Long,
        val netFlowToman: Long,
        val largestWithdrawToman: Long,
        val largestWithdrawBank: String?,
        val lastBalanceToman: Long?,
        val bankBreakdown: List<BankAccountSnapshot> = emptyList()
    )

    data class OtpHit(
        val code: String,
        val senderName: String,
        val address: String,
        val preview: String,
        val timestamp: Long,
        val relativeTime: String
    )

    data class SecurityAuditResult(
        val scannedCount: Int,
        val suspiciousLinkHits: List<AgentSearchHit>,
        val topUnknownSenders: List<Pair<String, Int>>
    )

    data class AgentSearchHit(
        val address: String,
        val displayName: String,
        val body: String,
        val timestamp: Long,
        val threadId: Long
    )

    sealed class AgentActionRequest {
        data class SendSmsConfirm(
            val address: String,
            val displayName: String,
            val body: String
        ) : AgentActionRequest()

        data class ScheduleSmsConfirm(
            val address: String,
            val displayName: String,
            val body: String,
            val scheduledAt: Long,
            val humanTimeLabel: String
        ) : AgentActionRequest()

        data class DeleteThreadConfirm(
            val threadId: Long,
            val address: String,
            val displayName: String
        ) : AgentActionRequest()

        data class DeleteMessagesConfirm(
            val keyword: String,
            val messageIds: List<Long>,
            val count: Int
        ) : AgentActionRequest()

        data object ClearQuarantineConfirm : AgentActionRequest()

        data class EmptyTrashConfirm(val count: Int) : AgentActionRequest()
    }

    data class ParsedCommand(
        val intent: IntentType,
        val targetPhone: String? = null,
        val targetName: String? = null,
        val keyword: String? = null,
        val messageBody: String? = null,
        val scheduledAt: Long? = null,
        val humanTimeLabel: String? = null,
        val bankTimeRange: BankTimeRange = BankTimeRange.TODAY,
        val settingChange: SettingChange? = null,
        val navigationTarget: NavigationTarget? = null,
        val matchedConversation: ConversationSummary? = null,
        val matchedContact: DeviceContact? = null
    )

    private val phoneRegex = Regex("""(\+?98|0098|0)?9\d{9}|\b\d{4,12}\b""")
    private val quoteRegex = Regex("""[«"']([^»"']+)[»"']""")
    private val keywordPronounCues = listOf(
        "همشونو", "همشون رو", "اونا رو", "اونارو", "اینا رو", "اینارو",
        "حذفشون", "پاکشون", "آرشیوشون", "ارشیوشون", "بایگانیشون"
    )
    private val personPronounCues = listOf("بهش", "براش", "بذارش", "بزارش", "بلاکش", "مسدودش", "پینش", "میوتش", "شمارش", "شماره‌ش")

    private val bankCatalog: List<Pair<String, List<String>>> = listOf(
        "بانک مهر ایران" to listOf("مهر ایران", "بانک مهر", "قرض الحسنه مهر", "قرضالحسنه مهر", "مهرایران", "mehriran", "mehr", "qmb", "9830009000", "30009000", "20001818", "9820001818"),
        "بانک ملت" to listOf("بانک ملت", "ملت", "mellat", "behpardakht"),
        "بانک ملی" to listOf("بانک ملی", "ملی", "melli", "بام", "bam", "bmi"),
        "بانک سامان" to listOf("بانک سامان", "سامان", "saman", "sb24"),
        "بلوبانک" to listOf("بلوبانک", "بلو بانک", "blubank", "blu"),
        "بانک تجارت" to listOf("بانک تجارت", "تجارت", "tejarat"),
        "بانک صادرات" to listOf("بانک صادرات", "صادرات", "saderat", "سپهر", "bsi"),
        "بانک سپه" to listOf("بانک سپه", "سپه", "sepah", "انصار", "قوامین", "حکمت", "کوثر"),
        "بانک پارسیان" to listOf("بانک پارسیان", "پارسیان", "parsian", "pec"),
        "بانک پاسارگاد" to listOf("بانک پاسارگاد", "پاسارگاد", "pasargad", "ویپاد", "wepod", "bpi"),
        "بانک کشاورزی" to listOf("بانک کشاورزی", "کشاورزی", "keshavarzi", "bki"),
        "بانک مسکن" to listOf("بانک مسکن", "مسکن", "maskan"),
        "بانک رفاه" to listOf("بانک رفاه", "رفاه", "refah"),
        "بانک رسالت" to listOf("بانک رسالت", "رسالت", "resalat", "rqbank"),
        "بانک شهر" to listOf("بانک شهر", "شهر", "shahr"),
        "بانک سینا" to listOf("بانک سینا", "سینا", "sina"),
        "بانک آینده" to listOf("بانک آینده", "آینده", "اینده", "ayandeh", "ba24"),
        "بانک دی" to listOf("بانک دی", "daybank", "bankday"),
        "بانک گردشگری" to listOf("گردشگری", "tourismbank"),
        "بانک کارآفرین" to listOf("کارآفرین", "کارافرین", "karafarin"),
        "بانک اقتصاد نوین" to listOf("اقتصاد نوین", "enbank"),
        "پست بانک" to listOf("پست بانک", "postbank"),
        "بانک ایران زمین" to listOf("ایران زمین", "izbank"),
        "بانک خاورمیانه" to listOf("خاورمیانه", "middleeastbank"),
        "بانک توسعه تعاون" to listOf("توسعه تعاون", "ttbank")
    )

    fun parse(
        rawInput: String,
        conversations: List<ConversationSummary>,
        archivedConversations: List<ConversationSummary>,
        contacts: List<DeviceContact>,
        memory: ConversationMemory = ConversationMemory(),
        nowMillis: Long = System.currentTimeMillis()
    ): ParsedCommand {
        val text = SpamFilterEngine.normalizeForAntiSpam(rawInput)
        if (text.isBlank()) return ParsedCommand(IntentType.HELP)

        val allConvs = conversations + archivedConversations
        val extractedPhone = extractPhone(text)
        val quotedText = quoteRegex.find(rawInput)?.groupValues?.getOrNull(1)?.trim()

        // Allow cancelling multi-turn flow cleanly
        if (memory.awaitingSlot != AwaitingSlot.NONE && matchesAny(text, listOf("بیخیال", "لغو", "کنسل", "ولش کن", "نمیخوام", "cancel"))) {
            return ParsedCommand(IntentType.THANKS)
        }

        // Active multi-turn slot filling
        when (memory.awaitingSlot) {
            AwaitingSlot.RECIPIENT_FOR_SMS -> {
                val (conv, contact) = resolveRecipient(text, extractedPhone, allConvs, contacts)
                val phone = extractedPhone ?: conv?.address ?: contact?.phone
                val name = conv?.displayName ?: contact?.name ?: phone
                if (phone != null) {
                    return ParsedCommand(
                        intent = IntentType.SEND_SMS,
                        targetPhone = phone,
                        targetName = name,
                        matchedConversation = conv,
                        matchedContact = contact
                    )
                }
            }
            AwaitingSlot.BODY_FOR_SMS -> {
                if (!memory.pendingRecipientPhone.isNullOrBlank()) {
                    return ParsedCommand(
                        intent = IntentType.SEND_SMS,
                        targetPhone = memory.pendingRecipientPhone,
                        targetName = memory.pendingRecipientName ?: memory.pendingRecipientPhone,
                        messageBody = rawInput.trim()
                    )
                }
            }
            AwaitingSlot.SEARCH_QUERY -> {
                return ParsedCommand(IntentType.SEARCH_MESSAGES, keyword = rawInput.trim())
            }
            AwaitingSlot.DELETE_KEYWORD -> {
                return ParsedCommand(IntentType.DELETE_MESSAGES_BY_KEYWORD, keyword = rawInput.trim())
            }
            AwaitingSlot.NONE -> {}
        }

        // 0. Identity, Greetings & Thanks
        if (matchesAny(text, listOf("تو کی هستی", "معرفی کن", "خودت رو معرفی", "مدلت چیه", "چجوری کار میکنی", "who are you"))) {
            return ParsedCommand(IntentType.WHO_ARE_YOU)
        }

        val greetingSet = setOf(
            "سلام", "سلوم", "درود", "صبح بخیر", "عصر بخیر", "شب بخیر",
            "خوبی", "چطوری", "چخبر", "چه خبر", "هستی", "hi", "hello", "hey"
        )
        if (text in greetingSet || (text.split(" ").size <= 3 && matchesAny(text, listOf("سلام", "درود", "صبح بخیر", "چطوری", "خوبی")))) {
            if (!matchesAny(text, listOf("پیام", "جستجو", "بگرد", "بفرست", "حذف", "بلک", "آرشیو", "بایگانی", "بانک", "تم", "تنظیم", "رمز", "کد", "امنیت"))) {
                return ParsedCommand(IntentType.GREETING)
            }
        }

        if (matchesAny(text, listOf("مرسی", "ممنون", "متشکرم", "دستت درد نکنه", "دمت گرم", "عالی بود", "thanks", "thank you")) &&
            text.split(" ").size <= 4
        ) {
            return ParsedCommand(IntentType.THANKS)
        }

        // 1. Help
        if (matchesAny(text, listOf("کمک", "راهنما", "چیکار میتونی", "چیکار بلدی", "دستورات", "help", "چکار بلدی"))) {
            return ParsedCommand(IntentType.HELP)
        }

        // 1b. App Settings Control via Chat (checked early so settings like "حذف خودکار رمز پویا روشن" or "مرتب‌سازی بانکی اول" never collide!)
        val earlySetting = parseSettingChange(text)
        if (earlySetting != null) {
            return ParsedCommand(IntentType.CHANGE_SETTING, settingChange = earlySetting)
        }

        // 1c. In-App Navigation via Chat (checked early for explicit "برو به / باز کن")
        val earlyNav = parseNavigationTarget(text)
        if (earlyNav != null) {
            return ParsedCommand(IntentType.NAVIGATE_SCREEN, navigationTarget = earlyNav)
        }

        // 1d. Trash Bin Actions (Restore, Empty, Status)
        if (matchesAny(text, listOf("سطل زباله", "زباله", "حذف شده", "حذف‌شده", "trash"))) {
            return when {
                matchesAny(text, listOf("برگردون", "بازیابی", "برگرد", "restore", "undo")) ->
                    ParsedCommand(IntentType.RESTORE_LAST_TRASH)
                matchesAny(text, listOf("خالی", "تخلیه", "پاک کن", "حذف کن", "empty", "clear")) ->
                    ParsedCommand(IntentType.EMPTY_TRASH)
                else ->
                    ParsedCommand(IntentType.TRASH_STATUS)
            }
        }

        // 1e. Smart Cleaner Scan & Instant Auto-Clean
        if (matchesAny(text, listOf("پاکسازی خودکار", "پاک سازی خودکار", "حذف خودکار الان", "run auto clean")) &&
            matchesAny(text, listOf("اجرا", "انجام", "الان", "run", "now"))
        ) {
            return ParsedCommand(IntentType.RUN_AUTO_CLEAN)
        }
        if (matchesAny(text, listOf("صندوقم چقدر شلوغ", "اسکن پاکسازی", "اسکن پاک سازی", "گزارش پاکسازی", "گزارش پاک سازی", "پیام های اضافی", "پیامهای اضافی", "پیامای اضافی", "پاکسازی هوشمند", "پاک سازی هوشمند", "smart clean", "cleaner scan"))) {
            return ParsedCommand(IntentType.SMART_CLEAN_SCAN)
        }

        // 1f. Offline Profile Avatar Auto-Mood Analysis
        if (matchesAny(text, listOf("مود", "احساس اواتار", "احساس آواتار", "حال اواتار", "حال آواتار", "مودم چیه", "حالم چطوره", "احساس پیام", "auto mood", "my mood"))) {
            return ParsedCommand(IntentType.SHOW_MOOD)
        }

        // 1g. Pinned Conversations List
        if (matchesAny(text, listOf("سنجاق شده", "سنجاق‌شده", "پین شده", "پین‌شده", "لیست پین", "pinned")) &&
            !matchesAny(text, listOf("پین کن", "سنجاق کن", "پینش کن"))
        ) {
            return ParsedCommand(IntentType.SHOW_PINNED)
        }

        // 2. Old OTP Cleanup (check before generic OTP finder / delete)
        if (matchesAny(text, listOf("رمز", "پویا", "کد تایید", "otp")) &&
            matchesAny(text, listOf("قدیمی", "منقضی", "پاک کن", "حذف کن", "تمیز کن", "پاکسازی", "clean", "delete"))
        ) {
            return ParsedCommand(IntentType.DELETE_OLD_OTPS)
        }

        // 3. OTP Vault / Quick Finder (e.g., "آخرین رمز پویا چی بود؟", "کد تایید دیجی‌کالا")
        if (matchesAny(text, listOf("رمز پویا", "رمز دوم", "کد تایید", "کد ورود", "آخرین کد", "اخرین کد", "آخرین رمز", "اخرین رمز", "کدها", "otp")) &&
            !matchesAny(text, listOf("محافظت", "روشن", "خاموش", "فعال", "غیرفعال", "خودکار"))
        ) {
            val serviceFilter = extractOtpServiceFilter(text)
            return ParsedCommand(IntentType.FIND_OTP, keyword = serviceFilter)
        }

        // 4. Unread Inbox Smart Digest (e.g., "پیام‌های خوانده‌نشده چیا هستن؟", "خلاصه پیامای جدید")
        if (matchesAny(text, listOf("خوانده نشده", "نخوندم", "نخونده", "خلاصه پیام", "پیامای جدید", "پیام های جدید", "unread", "digest", "briefing")) &&
            !matchesAny(text, listOf("همه رو خوانده", "تیک بخوره", "سین کن", "mark all read", "اول باشن", "مرتب"))
        ) {
            return ParsedCommand(IntentType.UNREAD_DIGEST)
        }

        // 5. Security & Suspicious Link Audit
        if (matchesAny(text, listOf("گزارش امنیتی", "بررسی امنیتی", "لینک مشکوک", "لینک های مشکوک", "لینکای مشکوک", "فیشینگ", "اسپم ها رو بررسی", "security", "audit", "phishing"))) {
            return ParsedCommand(IntentType.SPAM_AUDIT)
        }

        // 6. Bank / Financial SMS Analysis
        val hasBankCue = matchesAny(text, listOf("بانک", "بانکی", "پول", "واریز", "برداشت", "کشیده", "خرید", "تراکنش", "حساب", "مانده", "موجودی", "خرج", "مالی", "هزینه"))
        if (hasBankCue && !matchesAny(text, listOf("بلک", "بلاک", "محافظت", "رمز دوم", "روشن", "خاموش", "کارتام", "کارت ها", "کارت‌ها", "مرتب", "اول باشن"))) {
            val range = when {
                text.contains("دیروز") -> BankTimeRange.YESTERDAY
                matchesAny(text, listOf("هفته", "7 روز", "هفت روز")) -> BankTimeRange.THIS_WEEK
                matchesAny(text, listOf("ماه", "30 روز", "سی روز")) -> BankTimeRange.THIS_MONTH
                else -> BankTimeRange.TODAY
            }
            return ParsedCommand(IntentType.BANK_SUMMARY, bankTimeRange = range)
        }

        // 9. Contact Info Lookup ("شماره علی چنده؟")
        if (matchesAny(text, listOf("شماره", "تلفن", "شمارش", "contact")) &&
            matchesAny(text, listOf("چنده", "چیه", "بده", "پیدا کن", "بیار", "number", "phone")) &&
            !matchesAny(text, listOf("بلک", "بلاک", "وایت", "مسدود", "بفرست"))
        ) {
            val (conv, contact) = resolveRecipient(text, extractedPhone, allConvs, contacts)
            val phone = extractedPhone ?: conv?.address ?: contact?.phone ?: memory.lastContactPhone
            val name = conv?.displayName ?: contact?.name ?: memory.lastContactName
            return ParsedCommand(
                intent = IntentType.CONTACT_INFO,
                targetPhone = phone,
                targetName = name,
                matchedConversation = conv,
                matchedContact = contact
            )
        }

        // 10. Smart Reply Draft Generator ("پیشنهاد جواب برای علی", "یه متن آماده بنویس")
        if (matchesAny(text, listOf("پیشنهاد جواب", "پیشنهاد پاسخ", "متن اماده", "متن آماده", "یه جواب", "جواب محترمانه", "جواب صمیمی", "smart reply", "draft reply"))) {
            val (conv, contact) = resolveRecipient(text, extractedPhone, allConvs, contacts)
            val phone = extractedPhone ?: conv?.address ?: contact?.phone ?: memory.lastContactPhone
            val name = conv?.displayName ?: contact?.name ?: memory.lastContactName
            return ParsedCommand(
                intent = IntentType.DRAFT_SMART_REPLY,
                targetPhone = phone,
                targetName = name,
                keyword = text,
                matchedConversation = conv,
                matchedContact = contact
            )
        }

        // 11. Stats / Report
        if (matchesAny(text, listOf("آمار", "امار", "گزارش", "چند تا پیام", "چقدر اسپم", "وضعیت پیام", "stats"))) {
            return ParsedCommand(IntentType.SHOW_STATS)
        }

        // 12. Cancel or List Scheduled SMS
        if (matchesAny(text, listOf("زمان بندی", "زمانبندی", "scheduled")) &&
            matchesAny(text, listOf("لغو", "کنسل", "حذف", "پاک", "cancel"))
        ) {
            return ParsedCommand(IntentType.CANCEL_SCHEDULED)
        }
        if (matchesAny(text, listOf("لیست زمان", "پیام های زمان", "پیامهای زمان", "پیامای زمان", "زمان بندی شده ها", "scheduled"))) {
            return ParsedCommand(IntentType.LIST_SCHEDULED)
        }

        // 13. Mark all read
        if (matchesAny(text, listOf("همه رو خوانده", "همه پیام ها خوانده", "همه پیامها خوانده", "همه پیامای", "همه خوانده شده", "mark all read"))) {
            return ParsedCommand(IntentType.MARK_ALL_READ)
        }

        // 14. Quarantine actions
        if (matchesAny(text, listOf("قرنطینه رو خالی", "پاک کردن قرنطینه", "حذف قرنطینه", "clear quarantine"))) {
            return ParsedCommand(IntentType.CLEAR_QUARANTINE)
        }
        if (matchesAny(text, listOf("قرنطینه رو برگردون", "بازیابی از قرنطینه", "اخرین پیام قرنطینه", "آخرین پیام قرنطینه", "restore quarantine"))) {
            return ParsedCommand(IntentType.RESTORE_LAST_QUARANTINE)
        }

        // 15. Follow-up pronoun resolution using memory.lastKeyword or memory.lastContactPhone
        if (matchesAny(text, keywordPronounCues) && !memory.lastKeyword.isNullOrBlank()) {
            when {
                matchesAny(text, listOf("حذف", "پاک", "دیلیت")) -> {
                    return ParsedCommand(IntentType.DELETE_MESSAGES_BY_KEYWORD, keyword = memory.lastKeyword)
                }
                matchesAny(text, listOf("بلک", "لیست سیاه", "بلاک", "مسدود")) -> {
                    return ParsedCommand(IntentType.ADD_BLACKLIST_KEYWORD, keyword = memory.lastKeyword)
                }
                matchesAny(text, listOf("آرشیو", "ارشیو", "بایگانی")) -> {
                    return ParsedCommand(IntentType.ARCHIVE_MESSAGES_BY_KEYWORD, keyword = memory.lastKeyword)
                }
            }
        }

        val usesPersonPronoun = matchesAny(text, personPronounCues)

        // 16. Schedule SMS
        val parsedTime = parseRelativeTime(text, nowMillis)
        val hasSendVerb = matchesAny(text, listOf("بفرست", "ارسال کن", "پیام بده", "پیامک بده", "بنویس براش", "جواب بده", "جوابش رو بده", "پاسخ بده", "send"))
        val hasScheduleCue = parsedTime != null || matchesAny(text, listOf("زمان بندی", "زمانبندی", "دقیقه دیگه", "ساعت دیگه", "فردا", "امشب", "schedule"))

        if (hasScheduleCue && (hasSendVerb || text.contains("به ") || extractedPhone != null || usesPersonPronoun)) {
            val (conv, contact) = resolveRecipient(text, extractedPhone, allConvs, contacts)
            val phone = extractedPhone ?: conv?.address ?: contact?.phone ?: memory.lastContactPhone
            val name = conv?.displayName ?: contact?.name ?: memory.lastContactName ?: phone
            val body = quotedText ?: extractMessageBody(rawInput, name)
            val targetTime = parsedTime?.first ?: (nowMillis + 30 * 60_000L)
            val label = parsedTime?.second ?: "۳۰ دقیقه دیگر"
            return ParsedCommand(
                intent = IntentType.SCHEDULE_SMS,
                targetPhone = phone,
                targetName = name,
                messageBody = body,
                scheduledAt = targetTime,
                humanTimeLabel = label,
                matchedConversation = conv,
                matchedContact = contact
            )
        }

        // 17. Send / Reply SMS
        if (hasSendVerb && !matchesAny(text, listOf("آرشیو", "ارشیو", "بایگانی", "بلک", "لیست سیاه", "قرنطینه"))) {
            val (conv, contact) = resolveRecipient(text, extractedPhone, allConvs, contacts)
            val phone = extractedPhone ?: conv?.address ?: contact?.phone ?: if (usesPersonPronoun) memory.lastContactPhone else null
            val name = conv?.displayName ?: contact?.name ?: if (usesPersonPronoun) memory.lastContactName else phone
            val body = quotedText ?: extractMessageBody(rawInput, name)
            return ParsedCommand(
                intent = IntentType.SEND_SMS,
                targetPhone = phone,
                targetName = name,
                messageBody = body,
                matchedConversation = conv,
                matchedContact = contact
            )
        }

        // 18. Bulk message actions by keyword
        val hasMessageCondition = matchesAny(
            text,
            listOf("پیامایی که", "پیام هایی که", "پیامهایی که", "پیام های حاوی", "پیامهای حاوی", "پیامای حاوی", "داخلشون", "توشون", "کلمه ")
        )
        val hasDeleteVerb = matchesAny(text, listOf("حذف کن", "پاک کن", "دیلیت", "delete"))
        val hasArchiveVerb = matchesAny(text, listOf("بایگانی کن", "آرشیو کن", "ارشیو کن", "بفرست آرشیو", "بفرست بایگانی", "archive"))
        val isAutoArchive = matchesAny(text, listOf("خودکار آرشیو", "خودکار ارشیو", "خودکار بایگانی", "از این به بعد"))

        if (hasMessageCondition && hasDeleteVerb) {
            val kw = quotedText ?: extractConditionKeyword(text)
            return ParsedCommand(intent = IntentType.DELETE_MESSAGES_BY_KEYWORD, keyword = kw)
        }

        if ((hasMessageCondition || text.contains("کلمه")) && hasArchiveVerb) {
            val kw = quotedText ?: extractConditionKeyword(text)
            return ParsedCommand(
                intent = if (isAutoArchive) IntentType.ADD_AUTO_ARCHIVE_KEYWORD else IntentType.ARCHIVE_MESSAGES_BY_KEYWORD,
                keyword = kw
            )
        }

        // 19. Search messages
        if (matchesAny(text, listOf("جستجو", "بگرد", "پیدا کن", "سرچ", "دنبال ", "پیام های حاوی", "پیامهای حاوی", "پیامای حاوی", "search"))) {
            val query = quotedText ?: extractSearchQuery(text)
            return ParsedCommand(intent = IntentType.SEARCH_MESSAGES, keyword = query.ifBlank { null })
        }

        // 20. Whitelist
        if (matchesAny(text, listOf("وایت لیست", "وایتلیست", "لیست سفید", "اعتماد", "مجاز کن", "از بلاک دربیار", "انبلاک", "آنبلاک", "whitelist"))) {
            val (conv, contact) = resolveRecipient(text, extractedPhone, allConvs, contacts)
            val phone = extractedPhone ?: conv?.address ?: contact?.phone ?: if (usesPersonPronoun) memory.lastContactPhone else null
            val name = conv?.displayName ?: contact?.name ?: if (usesPersonPronoun) memory.lastContactName else phone
            return ParsedCommand(
                intent = IntentType.ADD_WHITELIST_SENDER,
                targetPhone = phone,
                targetName = name,
                matchedConversation = conv,
                matchedContact = contact
            )
        }

        // 21. Blacklist rule
        val isBlacklist = matchesAny(text, listOf("بلک لیست", "بلکلیست", "لیست سیاه", "بلاک کن", "بلاکش", "مسدود کن", "مسدودش", "ببند", "blacklist", "block"))
        if (isBlacklist) {
            if (extractedPhone != null && !text.contains("کلمه")) {
                return ParsedCommand(IntentType.ADD_BLACKLIST_SENDER, targetPhone = extractedPhone)
            }
            val (conv, contact) = resolveRecipient(text, null, allConvs, contacts)
            if (conv != null && !text.contains("کلمه")) {
                return ParsedCommand(
                    intent = IntentType.ADD_BLACKLIST_SENDER,
                    targetPhone = conv.address,
                    targetName = conv.displayName,
                    matchedConversation = conv
                )
            }
            if (contact != null && !text.contains("کلمه")) {
                return ParsedCommand(
                    intent = IntentType.ADD_BLACKLIST_SENDER,
                    targetPhone = contact.phone,
                    targetName = contact.name,
                    matchedContact = contact
                )
            }
            if (usesPersonPronoun && !memory.lastContactPhone.isNullOrBlank() && !text.contains("کلمه")) {
                return ParsedCommand(
                    intent = IntentType.ADD_BLACKLIST_SENDER,
                    targetPhone = memory.lastContactPhone,
                    targetName = memory.lastContactName
                )
            }
            val kw = quotedText ?: extractConditionKeyword(text)
            return ParsedCommand(IntentType.ADD_BLACKLIST_KEYWORD, keyword = kw)
        }

        // 22. Unarchive / Archive chat
        if (matchesAny(text, listOf("از آرشیو در", "از ارشیو در", "از بایگانی در", "خروج از بایگانی", "خروج از آرشیو", "unarchive"))) {
            val (conv, contact) = resolveRecipient(text, extractedPhone, archivedConversations + conversations, contacts)
            return ParsedCommand(
                intent = IntentType.UNARCHIVE_CHAT,
                targetPhone = extractedPhone ?: conv?.address ?: contact?.phone ?: if (usesPersonPronoun) memory.lastContactPhone else null,
                targetName = conv?.displayName ?: contact?.name ?: if (usesPersonPronoun) memory.lastContactName else null,
                matchedConversation = conv,
                matchedContact = contact
            )
        }

        if (hasArchiveVerb) {
            val (conv, contact) = resolveRecipient(text, extractedPhone, allConvs, contacts)
            return ParsedCommand(
                intent = IntentType.ARCHIVE_CHAT,
                targetPhone = extractedPhone ?: conv?.address ?: contact?.phone ?: if (usesPersonPronoun) memory.lastContactPhone else null,
                targetName = conv?.displayName ?: contact?.name ?: if (usesPersonPronoun) memory.lastContactName else null,
                matchedConversation = conv,
                matchedContact = contact
            )
        }

        // 23. Mark single chat read
        if (matchesAny(text, listOf("خوانده شده", "تیک بخوره", "سین کن", "mark read"))) {
            val (conv, contact) = resolveRecipient(text, extractedPhone, allConvs, contacts)
            return ParsedCommand(
                intent = IntentType.MARK_CHAT_READ,
                targetPhone = extractedPhone ?: conv?.address ?: contact?.phone,
                targetName = conv?.displayName ?: contact?.name,
                matchedConversation = conv,
                matchedContact = contact
            )
        }

        // 24. Delete thread
        if (hasDeleteVerb) {
            val (conv, contact) = resolveRecipient(text, extractedPhone, allConvs, contacts)
            return ParsedCommand(
                intent = IntentType.DELETE_THREAD,
                targetPhone = extractedPhone ?: conv?.address ?: contact?.phone,
                targetName = conv?.displayName ?: contact?.name,
                matchedConversation = conv,
                matchedContact = contact
            )
        }

        // 25. Pin / Mute
        if (matchesAny(text, listOf("پین کن", "پینش", "سنجاق کن", "بالا نگه دار", "pin"))) {
            val (conv, contact) = resolveRecipient(text, extractedPhone, allConvs, contacts)
            return ParsedCommand(
                intent = IntentType.PIN_CHAT,
                targetPhone = extractedPhone ?: conv?.address ?: contact?.phone ?: if (usesPersonPronoun) memory.lastContactPhone else null,
                targetName = conv?.displayName ?: contact?.name ?: if (usesPersonPronoun) memory.lastContactName else null,
                matchedConversation = conv,
                matchedContact = contact
            )
        }
        if (matchesAny(text, listOf("سایلنت", "بی صدا", "بیصدا", "میوت", "ساکت", "mute"))) {
            val (conv, contact) = resolveRecipient(text, extractedPhone, allConvs, contacts)
            return ParsedCommand(
                intent = IntentType.MUTE_CHAT,
                targetPhone = extractedPhone ?: conv?.address ?: contact?.phone ?: if (usesPersonPronoun) memory.lastContactPhone else null,
                targetName = conv?.displayName ?: contact?.name ?: if (usesPersonPronoun) memory.lastContactName else null,
                matchedConversation = conv,
                matchedContact = contact
            )
        }

        return ParsedCommand(IntentType.UNKNOWN)
    }

    private fun parseSettingChange(text: String): SettingChange? {
        val turnOn = matchesAny(text, listOf("روشن", "فعال", "بذار", "بزار", "on", "enable"))
        val turnOff = matchesAny(text, listOf("خاموش", "غیرفعال", "بردار", "off", "disable"))

        // Theme Mode
        if (matchesAny(text, listOf("تم", "پوسته", "حالت صفحه", "theme"))) {
            return when {
                matchesAny(text, listOf("امولد", "amoled", "مشکی مطلق")) -> SettingChange("THEME", "AMOLED", "تم برنامه روی «مشکی مطلق (AMOLED)» تنظیم شد.")
                matchesAny(text, listOf("دارک", "تیره", "شب", "dark")) -> SettingChange("THEME", "DARK", "تم برنامه روی «تیره (Dark)» تنظیم شد.")
                matchesAny(text, listOf("لایت", "روشن", "سفید", "light")) -> SettingChange("THEME", "LIGHT", "تم برنامه روی «روشن (Light)» تنظیم شد.")
                matchesAny(text, listOf("سیستم", "خودکار", "system")) -> SettingChange("THEME", "SYSTEM", "تم برنامه روی «هماهنگ با سیستم» تنظیم شد.")
                else -> null
            }
        }
        if (matchesAny(text, listOf("حالت شب", "دارک مود", "تم تیره"))) {
            return SettingChange("THEME", "DARK", "تم تیره (Dark Mode) فعال شد.")
        }
        if (matchesAny(text, listOf("تم روشن", "لایت مود"))) {
            return SettingChange("THEME", "LIGHT", "تم روشن (Light Mode) فعال شد.")
        }

        // Accent Color
        if (matchesAny(text, listOf("رنگ", "اکسنت", "accent"))) {
            return when {
                matchesAny(text, listOf("سبز", "زمرد", "emerald")) -> SettingChange("ACCENT", "EMERALD", "رنگ اصلی برنامه به «سبز زمردی» تغییر کرد.")
                matchesAny(text, listOf("آبی", "ابی", "اقیانوس", "ocean", "blue")) -> SettingChange("ACCENT", "OCEAN", "رنگ اصلی برنامه به «آبی اقیانوسی» تغییر کرد.")
                matchesAny(text, listOf("بنفش", "violet", "purple")) -> SettingChange("ACCENT", "VIOLET", "رنگ اصلی برنامه به «بنفش» تغییر کرد.")
                matchesAny(text, listOf("گلبهی", "هلو", "peach")) -> SettingChange("ACCENT", "PEACH", "رنگ اصلی برنامه به «گلبهی» تغییر کرد.")
                matchesAny(text, listOf("زرد", "نارنجی", "کهربا", "amber")) -> SettingChange("ACCENT", "AMBER", "رنگ اصلی برنامه به «کهربایی» تغییر کرد.")
                matchesAny(text, listOf("قرمز", "صورتی", "رز", "rose")) -> SettingChange("ACCENT", "ROSE", "رنگ اصلی برنامه به «رز» تغییر کرد.")
                else -> null
            }
        }

        // Language
        if (matchesAny(text, listOf("زبان", "language"))) {
            if (matchesAny(text, listOf("انگلیسی", "english", "en"))) {
                return SettingChange("LANGUAGE", "en", "زبان برنامه به انگلیسی تغییر کرد.")
            }
            if (matchesAny(text, listOf("فارسی", "persian", "fa"))) {
                return SettingChange("LANGUAGE", "fa", "زبان برنامه به فارسی تغییر کرد.")
            }
        }

        // Calendar
        if (matchesAny(text, listOf("تقویم", "تاریخ", "calendar"))) {
            if (matchesAny(text, listOf("شمسی", "جلالی", "jalali"))) {
                return SettingChange("CALENDAR", "JALALI", "تقویم برنامه روی «شمسی (جلالی)» تنظیم شد.")
            }
            if (matchesAny(text, listOf("میلادی", "gregorian"))) {
                return SettingChange("CALENDAR", "GREGORIAN", "تقویم برنامه روی «میلادی» تنظیم شد.")
            }
        }

        // Popup on incoming SMS
        if (matchesAny(text, listOf("پاپ اپ", "پاپ‌آپ", "پاپاپ", "پنجره پیام", "popup")) && (turnOn || turnOff)) {
            val v = if (turnOff) "false" else "true"
            val label = if (turnOff) "پاپ‌آپ پیام‌های جدید خارج از برنامه خاموش شد." else "پاپ‌آپ پیام‌های جدید خارج از برنامه فعال شد."
            return SettingChange("POPUP_SMS", v, label)
        }

        // Direct Reply in Notification
        if (matchesAny(text, listOf("پاسخ مستقیم", "ریپلای نوتیف", "پاسخ در اعلان", "direct reply")) && (turnOn || turnOff)) {
            val v = if (turnOff) "false" else "true"
            val label = if (turnOff) "پاسخ سریع از داخل نوار اعلان غیرفعال شد." else "پاسخ سریع از داخل نوار اعلان فعال شد."
            return SettingChange("DIRECT_REPLY", v, label)
        }

        // Anti-spam profile
        if (matchesAny(text, listOf("قلعه", "دژ", "سختگیر", "شدید", "fortress"))) {
            return SettingChange("FILTER_PROFILE", "FORTRESS", "حالت ضداسپم روی «دژ مستحکم (سخت‌گیرانه)» تنظیم شد.")
        }
        if (matchesAny(text, listOf("متعادل", "عادی", "balanced"))) {
            return SettingChange("FILTER_PROFILE", "BALANCED", "حالت ضداسپم روی «متعادل» تنظیم شد.")
        }
        if (matchesAny(text, listOf("ملایم", "آسان", "gentle"))) {
            return SettingChange("FILTER_PROFILE", "GENTLE", "حالت ضداسپم روی «ملایم» تنظیم شد.")
        }

        // Smart filter toggle
        if (matchesAny(text, listOf("فیلتر هوشمند", "ضداسپم", "ضد اسپم")) && (turnOn || turnOff)) {
            val v = if (turnOff) "false" else "true"
            val label = if (turnOff) "فیلتر هوشمند ضداسپم خاموش شد." else "فیلتر هوشمند ضداسپم روشن شد."
            return SettingChange("SMART_FILTER", v, label)
        }

        // Privacy blur
        if (matchesAny(text, listOf("تار کردن", "مخفی کردن متن", "حریم خصوصی", "بلور"))) {
            val v = if (turnOff) "false" else "true"
            val label = if (turnOff) "تار کردن پیش‌نمایش پیام‌ها غیرفعال شد." else "تار کردن پیش‌نمایش پیام‌ها (حریم خصوصی) فعال شد."
            return SettingChange("PRIVACY_BLUR", v, label)
        }

        // Notifications
        if (matchesAny(text, listOf("نوتیفیکیشن", "اعلان", "اعلان ها")) && (turnOn || turnOff)) {
            val v = if (turnOff) "false" else "true"
            val label = if (turnOff) "اعلان‌های برنامه خاموش شدند." else "اعلان‌های برنامه روشن شدند."
            return SettingChange("NOTIFICATIONS", v, label)
        }

        // Protect Bank & OTP
        if (matchesAny(text, listOf("محافظت بانکی", "رمز دوم", "پیام بانکی")) && (turnOn || turnOff)) {
            val v = if (turnOff) "false" else "true"
            val label = if (turnOff) "محافظت ویژه پیام‌های بانکی و رمز دوم خاموش شد." else "محافظت ویژه پیام‌های بانکی و رمز دوم روشن شد."
            return SettingChange("PROTECT_OTP_BANK", v, label)
        }

        // Auto-Clean Expired OTP toggle
        if (matchesAny(text, listOf("حذف خودکار رمز", "پاکسازی خودکار رمز", "پاک سازی خودکار رمز", "auto clean otp")) && (turnOn || turnOff)) {
            val v = if (turnOff) "false" else "true"
            val label = if (turnOff) "حذف خودکار رمزهای پویا خاموش شد." else "حذف خودکار رمزهای پویای منقضی فعال شد (با انتقال به سطل زباله)."
            return SettingChange("AUTO_CLEAN_OTP", v, label)
        }

        // Popup Style (Cute Mascot Island / Classic / System Banner / Shade Only)
        if (matchesAny(text, listOf("اواتار بامزه", "آواتار بامزه", "جزیره هوشمند", "جزیره", "coucou", "mascot")) && (turnOn || turnOff || matchesAny(text, listOf("پاپ", "سبک", "حالت", "کن")))) {
            if (turnOff) {
                return SettingChange("POPUP_STYLE", "SYSTEM_BANNER", "پاپ‌آپ آواتار بامزه خاموش شد و روی بنر استاندارد سیستم قرار گرفت.")
            }
            return SettingChange("POPUP_STYLE", "MASCOT_ISLAND", "سبک پاپ‌آپ روی «آواتار بامزه (جزیره هوشمند)» تنظیم شد.")
        }
        if (matchesAny(text, listOf("پاپ اپ کلاسیک", "پاپ‌آپ کلاسیک", "پاپاپ کلاسیک"))) {
            return SettingChange("POPUP_STYLE", "CLASSIC", "سبک پاپ‌آپ روی «پاپ‌آپ کلاسیک / شناور» تنظیم شد.")
        }
        if (matchesAny(text, listOf("بنر سیستم", "بنر استاندارد"))) {
            return SettingChange("POPUP_STYLE", "SYSTEM_BANNER", "نمایش پیام خارج از برنامه روی «بنر استاندارد سیستم» تنظیم شد.")
        }
        if (matchesAny(text, listOf("فقط نوار اعلان", "فقط در نوار اعلان", "بدون پاپ اپ", "بدون پاپ‌آپ"))) {
            return SettingChange("POPUP_STYLE", "SHADE_ONLY", "نمایش پیام خارج از برنامه روی «فقط در نوار اعلان» تنظیم شد.")
        }

        // Mascot Position
        if (matchesAny(text, listOf("دوربین سلفی", "اطراف دوربین", "وسط بالا")) && matchesAny(text, listOf("اواتار", "آواتار", "پاپ", "جزیره", "بذار", "بزار"))) {
            return SettingChange("MASCOT_POS", "TOP_CENTER", "محل آواتار پاپ‌آپ روی «اطراف دوربین سلفی» تنظیم شد.")
        }
        if (matchesAny(text, listOf("بالا راست")) && matchesAny(text, listOf("اواتار", "آواتار", "پاپ", "جزیره"))) {
            return SettingChange("MASCOT_POS", "TOP_RIGHT", "محل آواتار پاپ‌آپ روی «بالا راست» تنظیم شد.")
        }
        if (matchesAny(text, listOf("بالا چپ")) && matchesAny(text, listOf("اواتار", "آواتار", "پاپ", "جزیره"))) {
            return SettingChange("MASCOT_POS", "TOP_LEFT", "محل آواتار پاپ‌آپ روی «بالا چپ» تنظیم شد.")
        }

        // Platen Mechanical Keyboard (check before generic Platen Mode)
        if (matchesAny(text, listOf("کیبورد مکانیکی", "کیبورد ماشین تحریر", "mechanical keyboard")) && (turnOn || turnOff)) {
            val v = if (turnOff) "false" else "true"
            val label = if (turnOff) "کیبورد مکانیکی ماشین تحریر خاموش شد." else "کیبورد مکانیکی کلاسیک ماشین تحریر (Platen) فعال شد."
            return SettingChange("PLATEN_KB", v, label)
        }

        // Platen Type Mode
        if (matchesAny(text, listOf("ماشین تحریر", "پلاتن", "platen")) && (turnOn || turnOff)) {
            val v = if (turnOff) "false" else "true"
            val label = if (turnOff) "حالت تایپ ماشین تحریر (Platen) خاموش شد." else "حالت تایپ ماشین تحریر (Platen) با چراغ مطالعه فعال شد."
            return SettingChange("PLATEN_MODE", v, label)
        }

        // Profile Avatar Auto Mood
        if (matchesAny(text, listOf("احساس خودکار", "حالت خودکار اواتار", "حالت خودکار آواتار", "مود خودکار", "auto mood")) && (turnOn || turnOff)) {
            val v = if (turnOff) "false" else "true"
            val label = if (turnOff) "تشخیص خودکار احساس آواتار پروفایل خاموش شد." else "تشخیص خودکار احساس آواتار پروفایل از روی چت‌ها و پیامک‌های بانکی فعال شد."
            return SettingChange("AVATAR_AUTO_MOOD", v, label)
        }

        // Inbox Sort Order
        if (matchesAny(text, listOf("مرتب سازی", "مرتب‌سازی", "ترتیب اینباکس", "ترتیب پیام", "سورت", "اول باشن", "اول باشند", "sort"))) {
            return when {
                matchesAny(text, listOf("مخاطب", "مخاطبین", "contacts")) ->
                    SettingChange("INBOX_SORT", "CONTACTS_FIRST", "ترتیب اینباکس روی «مخاطبین گوشی اول» تنظیم شد.")
                matchesAny(text, listOf("خوانده نشده", "نخونده", "unread")) ->
                    SettingChange("INBOX_SORT", "UNREAD_FIRST", "ترتیب اینباکس روی «خوانده‌نشده‌ها اول» تنظیم شد.")
                matchesAny(text, listOf("بانک", "بانکی", "رمز", "bank")) ->
                    SettingChange("INBOX_SORT", "BANK_FIRST", "ترتیب اینباکس روی «پیامک‌های بانکی اول» تنظیم شد.")
                matchesAny(text, listOf("اسم", "نام", "حروف الفبا", "name")) ->
                    SettingChange("INBOX_SORT", "NAME_ASC", "ترتیب اینباکس روی «مرتب‌سازی بر اساس نام» تنظیم شد.")
                matchesAny(text, listOf("جدید", "پیش فرض", "پیش‌فرض", "عادی", "recent", "default")) ->
                    SettingChange("INBOX_SORT", "RECENT", "ترتیب اینباکس به حالت «جدیدترین (پیش‌فرض)» برگشت.")
                else -> null
            }
        }

        // Global Glass Marble Magnifier
        if (matchesAny(text, listOf("تیله", "ذره بین", "ذره‌بین", "عدسی", "marble", "magnifier"))) {
            val turnOff = matchesAny(text, listOf("خاموش", "ببند", "غیرفعال", "حذف", "off", "disable", "hide"))
            val turnOn = matchesAny(text, listOf("روشن", "فعال", "باز", "نشون", "on", "enable", "show"))
            if (turnOff) {
                return SettingChange("GLASS_MARBLE", "false", "تیله شیشه‌ای ذره‌بین خاموش شد.")
            } else if (turnOn) {
                return SettingChange("GLASS_MARBLE", "true", "تیله شیشه‌ای ذره‌بین در کل برنامه فعال شد — با کشیدن آن روی هر متنی می‌توانید بزرگ‌نمایی کنید.")
            }
        }

        // Tab Bar Icon Pack (all 9 beUI Icon styles)
        if (matchesAny(text, listOf("آیکون تب", "ایکن تب", "آیکون های تب", "آیکون‌های تب", "مدل آیکون", "icon pack", "بلوپرینت", "blueprint"))) {
            return when {
                matchesAny(text, listOf("بلوپرینت", "فنی", "معماری", "blueprint")) ->
                    SettingChange("TAB_BAR_ICONS", "BLUEPRINT", "آیکون‌های نوار تب به استایل «بلوپرینت فنی (Blueprint)» تغییر کرد.")
                matchesAny(text, listOf("متالیک", "فلزی", "metallic")) ->
                    SettingChange("TAB_BAR_ICONS", "METALLIC_GLASS", "آیکون‌های نوار تب به استایل «شیشه متالیک (Metallic Glass)» تغییر کرد.")
                matchesAny(text, listOf("شیشه", "شیشه‌ای", "مات", "glass")) ->
                    SettingChange("TAB_BAR_ICONS", "GLASS", "آیکون‌های نوار تب به استایل «شیشه‌ای مات (Glass)» تغییر کرد.")
                matchesAny(text, listOf("دیتر", "پیکسلی", "نقطه", "dither")) ->
                    SettingChange("TAB_BAR_ICONS", "DITHER", "آیکون‌های نوار تب به استایل «دیتر پیکسلی (Dither)» تغییر کرد.")
                matchesAny(text, listOf("استیکر", "برچسب", "sticker")) ->
                    SettingChange("TAB_BAR_ICONS", "STICKER", "آیکون‌های نوار تب به استایل «استیکر (Sticker)» تغییر کرد.")
                matchesAny(text, listOf("خمیری", "سه بعدی", "سه‌بعدی", "clay")) ->
                    SettingChange("TAB_BAR_ICONS", "CLAY", "آیکون‌های نوار تب به استایل «خمیری سه‌بعدی (Clay)» تغییر کرد.")
                matchesAny(text, listOf("خطی", "مینیمال", "outline", "outlined")) ->
                    SettingChange("TAB_BAR_ICONS", "OUTLINE", "آیکون‌های نوار تب به استایل «خطی مینیمال (Outline)» تغییر کرد.")
                matchesAny(text, listOf("توپر", "کلاسیک", "solid", "filled")) ->
                    SettingChange("TAB_BAR_ICONS", "SOLID", "آیکون‌های نوار تب به استایل «توپر خالص (Solid)» تغییر کرد.")
                matchesAny(text, listOf("دورنگ", "duotone", "two tone")) ->
                    SettingChange("TAB_BAR_ICONS", "DUOTONE", "آیکون‌های نوار تب به استایل «دورنگ (Duotone)» تغییر کرد.")
                else -> null
            }
        }

        // Tab Bar Animation Style
        if (matchesAny(text, listOf("نوار تب", "تب بار", "tab bar"))) {
            return when {
                matchesAny(text, listOf("مینیمال", "اینستا", "اینستاگرام", "ساده", "minimal", "pill", "instagram")) ->
                    SettingChange("TAB_BAR_STYLE", "MINIMAL_PILL", "نوار تب روی «مینیمال شناور (اینستاگرامی)» تنظیم شد.")
                matchesAny(text, listOf("شیشه", "شیشه‌ای", "دوردیفه", "دو ردیفه", "داک جدید", "glass", "dual")) ->
                    SettingChange("TAB_BAR_STYLE", "GLASS_DUAL_DOCK", "نوار تب روی «داک شیشه‌ای دوردیفه» تنظیم شد.")
                matchesAny(text, listOf("چرخش", "سه بعدی", "سه‌بعدی", "flip")) ->
                    SettingChange("TAB_BAR_STYLE", "FLIP_3D", "انیمیشن نوار تب روی «چرخش سه‌بعدی» تنظیم شد.")
                matchesAny(text, listOf("شهاب", "دنباله", "نوری", "trail")) ->
                    SettingChange("TAB_BAR_STYLE", "GLOW_TRAIL", "انیمیشن نوار تب روی «دنباله نوری» تنظیم شد.")
                matchesAny(text, listOf("ذرات", "ذره", "particle")) ->
                    SettingChange("TAB_BAR_STYLE", "PARTICLE_GATHER", "انیمیشن نوار تب روی «تجمع ذرات» تنظیم شد.")
                matchesAny(text, listOf("ریسمان", "کشسان", "string")) ->
                    SettingChange("TAB_BAR_STYLE", "ELASTIC_STRING", "انیمیشن نوار تب روی «ریسمان کشسان» تنظیم شد.")
                matchesAny(text, listOf("الاکلنگ", "کج", "seesaw")) ->
                    SettingChange("TAB_BAR_STYLE", "SEESAW_TILT", "انیمیشن نوار تب روی «الاکلنگ سه‌بعدی» تنظیم شد.")
                matchesAny(text, listOf("گردونه", "چرخ", "slot", "reel")) ->
                    SettingChange("TAB_BAR_STYLE", "SLOT_REEL", "انیمیشن نوار تب روی «چرخ گردونه» تنظیم شد.")
                matchesAny(text, listOf("ذره بین", "ذره‌بین", "داک", "magnifying")) ->
                    SettingChange("TAB_BAR_STYLE", "MAGNIFYING", "انیمیشن نوار تب روی «داک ذره‌بینی» تنظیم شد.")
                else -> null
            }
        }

        return null
    }

    private fun parseNavigationTarget(text: String): NavigationTarget? {
        val hasNavCue = matchesAny(text, listOf("برو به", "باز کن", "نشون بده", "نشان بده", "ببرم به", "صفحه", "بخش", "open"))
        if (!hasNavCue) return null
        return when {
            matchesAny(text, listOf("پیام گروهی", "ارسال گروهی", "bulk", "گروهی")) -> NavigationTarget.BULK_SMS
            matchesAny(text, listOf("زمان بندی", "زمانبندی", "زمان‌بندی", "scheduled")) -> NavigationTarget.SCHEDULED
            matchesAny(text, listOf("پاکسازی", "پاک سازی", "پاک‌سازی", "سطل زباله", "cleaner", "trash")) -> NavigationTarget.CLEANER
            matchesAny(text, listOf("کارت بانکی", "کارت های بانکی", "کارت‌های بانکی", "کارتام", "کارت ها", "cards")) -> NavigationTarget.CARDS
            matchesAny(text, listOf("ستاره دار", "ستاره‌دار", "starred")) -> NavigationTarget.STARRED
            matchesAny(text, listOf("پروفایل", "اواتار", "آواتار", "profile")) -> NavigationTarget.PROFILE
            matchesAny(text, listOf("قرنطینه", "اسپم ها")) -> NavigationTarget.QUARANTINE
            matchesAny(text, listOf("قوانین", "بلک لیست", "فیلترها")) -> NavigationTarget.RULES
            matchesAny(text, listOf("تنظیمات", "settings")) -> NavigationTarget.SETTINGS
            matchesAny(text, listOf("آمار", "داشبورد", "تحلیل")) -> NavigationTarget.STATS
            matchesAny(text, listOf("بایگانی", "آرشیو")) -> NavigationTarget.ARCHIVE
            matchesAny(text, listOf("صندوق", "اصلی", "لیست پیام")) -> NavigationTarget.INBOX
            else -> null
        }
    }

    /**
     * Pro Offline Iranian Bank SMS Financial Analyzer.
     * Fixes false-positive '+'/'-' matching, excludes card numbers/OTP/years,
     * and computes per-bank breakdown, net cashflow, and largest withdrawal.
     */
    fun analyzeBankMessages(messages: List<SmsItem>, timeLabel: String): BankSummary {
        var bankCount = 0
        var depositCount = 0
        var withdrawCount = 0
        var totalDepositToman = 0L
        var totalWithdrawToman = 0L
        var largestWithdrawToman = 0L
        var largestWithdrawBank: String? = null
        var lastBalanceToman: Long? = null

        val perBankDep = linkedMapOf<String, Long>()
        val perBankWith = linkedMapOf<String, Long>()
        val perBankCount = linkedMapOf<String, Int>()
        val perBankBal = linkedMapOf<String, Long>()

        val bankBodyMarkers = listOf(
            "واریز", "برداشت", "انتقال", "خرید", "مانده", "موجودی", "حساب",
            "کارت", "شبا", "مبلغ", "بستانکار", "بدهکار", "تراکنش", "ساتنا", "پایا", "ریال", "تومان"
        )
        val depositStrong = listOf(
            "واریز", "بستانکار", "افزایش موجودی", "برگشت وجه", "عودت", "دریافت وجه", "واریز به حساب", "واریز حقوق", "واریز سود"
        )
        val withdrawStrong = listOf(
            "برداشت", "خرید", "انتقال به", "انتقال وجه", "بدهکار", "کسر", "پرداخت", "قبض", "کارمزد", "برداشت از حساب", "کارت به کارت"
        )

        val balanceRegex = Regex("""(?:مانده(?:\s*قابل\s*برداشت|\s*حساب|\s*فعلی)?|موجودی(?:\s*فعلی|\s*حساب)?)[^\d]{0,28}(\d{1,3}(?:[,\u066C.]\d{3})+|\d{4,14})""")
        val labeledAmountRegex = Regex("""(?:مبلغ(?:\s*تراکنش)?|واریز(?:\s*به\s*حساب)?|برداشت(?:\s*از\s*حساب)?|خرید|انتقال(?:\s*وجه)?|پرداخت|بستانکار|بدهکار|[+\-])\s*:?\s*(\d{1,3}(?:[,\u066C.]\d{3})+|\d{4,14})""")
        val trailingCurrencyRegex = Regex("""(\d{1,3}(?:[,\u066C.]\d{3})+|\d{4,14})\s*(?:ریال|تومان|rial|irr|toman)""")
        val formattedAmountRegex = Regex("""(?<!\d)(\d{1,3}(?:[,\u066C]\d{3})+)(?!\d)""")
        val signedDepositRegex = Regex("""(?:(?<![\dA-Za-z])\+\s*(\d{1,3}(?:[,\u066C.]\d{3})+|\d{4,13})|(\d{1,3}(?:[,\u066C.]\d{3})+|\d{4,13})\s*\+)""")
        val signedWithdrawRegex = Regex("""(?:(?<![\dA-Za-z])-\s*(\d{1,3}(?:[,\u066C.]\d{3})+|\d{4,13})|(\d{1,3}(?:[,\u066C.]\d{3})+|\d{4,13})\s*-)""")

        for (sms in messages) {
            // Skip pure OTP messages that don't report a completed transaction
            val normBody = SpamFilterEngine.normalizeForAntiSpam(sms.body)
            val normAddr = SpamFilterEngine.normalizeForAntiSpam(sms.address)
            if (OtpExtractor.extractOtp(sms.body) != null &&
                !normBody.contains("مانده") && !normBody.contains("واریز") && !normBody.contains("برداشت")
            ) {
                continue
            }

            val detectedBank = detectBankName(normAddr, normBody)
            val hasBankTerms = bankBodyMarkers.count { normBody.contains(it) } >= 2
            if (detectedBank == null && !hasBankTerms) continue
            val bankName = detectedBank ?: "سایر بانک‌ها"

            bankCount++
            perBankCount[bankName] = (perBankCount[bankName] ?: 0) + 1

            val isRial = normBody.contains("ریال") || !normBody.contains("تومان")

            // 1. Extract balance ("مانده" / "موجودی")
            val balanceMatch = balanceRegex.find(normBody)
            if (balanceMatch != null) {
                val rawBal = parseCleanAmount(balanceMatch.groupValues[1])
                if (rawBal != null && rawBal >= 100) {
                    val balToman = if (isRial) rawBal / 10 else rawBal
                    if (lastBalanceToman == null) lastBalanceToman = balToman
                    if (!perBankBal.containsKey(bankName)) perBankBal[bankName] = balToman
                }
            }

            // 2. Extract transaction amount (strictly before balance section when available)
            val beforeBalance = balanceMatch?.let { normBody.substring(0, it.range.first) } ?: normBody
            // Remove masked/full card numbers (16 digits or 6219-xxxx) and phone numbers before matching
            val scrubbed = beforeBalance
                .replace(Regex("""\b\d{4}[\-*xX]{4,8}\d{4}\b"""), " ")
                .replace(Regex("""\b09\d{9}\b"""), " ")
                .replace(Regex("""\b\d{4}/\d{1,2}/\d{1,2}\b"""), " ")

            val amtStr = labeledAmountRegex.find(scrubbed)?.groupValues?.getOrNull(1)
                ?: trailingCurrencyRegex.find(scrubbed)?.groupValues?.getOrNull(1)
                ?: formattedAmountRegex.find(scrubbed)?.groupValues?.getOrNull(1)
                ?: trailingCurrencyRegex.find(normBody)?.groupValues?.getOrNull(1)
            val rawAmt = amtStr?.let { parseCleanAmount(it) } ?: continue
            if (rawAmt < 1000L && isRial) continue
            if (rawAmt < 100L) continue
            val tomanAmt = if (isRial) rawAmt / 10 else rawAmt
            if (tomanAmt <= 0L) continue

            val isDep = (depositStrong.any { normBody.contains(it) } || signedDepositRegex.containsMatchIn(scrubbed)) &&
                !normBody.contains("برداشت")
            val isWith = withdrawStrong.any { normBody.contains(it) } || signedWithdrawRegex.containsMatchIn(scrubbed)

            if (isDep) {
                depositCount++
                totalDepositToman += tomanAmt
                perBankDep[bankName] = (perBankDep[bankName] ?: 0L) + tomanAmt
            } else if (isWith) {
                withdrawCount++
                totalWithdrawToman += tomanAmt
                perBankWith[bankName] = (perBankWith[bankName] ?: 0L) + tomanAmt
                if (tomanAmt > largestWithdrawToman) {
                    largestWithdrawToman = tomanAmt
                    largestWithdrawBank = bankName
                }
            }
        }

        val breakdown = perBankCount.entries
            .sortedByDescending { (perBankDep[it.key] ?: 0L) + (perBankWith[it.key] ?: 0L) }
            .take(5)
            .map { (bank, count) ->
                BankAccountSnapshot(
                    bankName = bank,
                    depositToman = perBankDep[bank] ?: 0L,
                    withdrawToman = perBankWith[bank] ?: 0L,
                    txCount = count,
                    lastBalanceToman = perBankBal[bank]
                )
            }

        return BankSummary(
            timeLabel = timeLabel,
            bankMessageCount = bankCount,
            depositCount = depositCount,
            withdrawCount = withdrawCount,
            totalDepositToman = totalDepositToman,
            totalWithdrawToman = totalWithdrawToman,
            netFlowToman = totalDepositToman - totalWithdrawToman,
            largestWithdrawToman = largestWithdrawToman,
            largestWithdrawBank = largestWithdrawBank,
            lastBalanceToman = lastBalanceToman,
            bankBreakdown = breakdown
        )
    }

    /**
     * Scans recent SMS messages and returns extracted OTP codes with relative time labels.
     */
    fun extractRecentOtps(
        messages: List<SmsItem>,
        convNameMap: Map<String, String>,
        serviceFilter: String? = null,
        nowMillis: Long = System.currentTimeMillis(),
        limit: Int = 6
    ): List<OtpHit> {
        val normFilter = serviceFilter?.let { SpamFilterEngine.normalizeForAntiSpam(it) }?.takeIf { it.length >= 2 }
        val results = mutableListOf<OtpHit>()
        val seenCodes = hashSetOf<String>()

        for (sms in messages) {
            if (results.size >= limit) break
            val code = OtpExtractor.extractOtp(sms.body) ?: continue
            val normAddr = SpamFilterEngine.normalizePhone(sms.address)
            val senderName = convNameMap[normAddr] ?: sms.address
            if (normFilter != null) {
                val haystack = SpamFilterEngine.normalizeForAntiSpam("$senderName ${sms.body}")
                if (!haystack.contains(normFilter)) continue
            }
            val dedupeKey = "${normAddr}_$code"
            if (!seenCodes.add(dedupeKey)) continue
            results.add(
                OtpHit(
                    code = code,
                    senderName = senderName,
                    address = sms.address,
                    preview = sms.body.replace("\n", " ").take(90),
                    timestamp = sms.date,
                    relativeTime = formatRelativeTimeFa(sms.date, nowMillis)
                )
            )
        }
        return results
    }

    /**
     * Scans recent messages for shortened/suspicious links and top unknown bulk senders.
     */
    fun auditSecurity(
        messages: List<SmsItem>,
        contactPhones: Set<String>,
        convNameMap: Map<String, String>
    ): SecurityAuditResult {
        val suspiciousHits = mutableListOf<AgentSearchHit>()
        val unknownCounts = hashMapOf<String, Int>()

        for (sms in messages) {
            val norm = SpamFilterEngine.normalizePhone(sms.address)
            val isContact = norm in contactPhones
            if (!isContact) {
                unknownCounts[sms.address] = (unknownCounts[sms.address] ?: 0) + 1
                val link = LinkParser.extractFirstLink(sms.body)
                if (link != null && link.isShortenedOrSuspicious && suspiciousHits.size < 6) {
                    suspiciousHits.add(
                        AgentSearchHit(
                            address = sms.address,
                            displayName = convNameMap[norm] ?: sms.address,
                            body = sms.body,
                            timestamp = sms.date,
                            threadId = sms.threadId
                        )
                    )
                }
            }
        }

        val topUnknown = unknownCounts.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key to it.value }

        return SecurityAuditResult(
            scannedCount = messages.size,
            suspiciousLinkHits = suspiciousHits,
            topUnknownSenders = topUnknown
        )
    }

    /**
     * Generates ready-to-send Persian/English reply drafts tailored to user tone cues.
     */
    fun generateReplyDrafts(toneCue: String, recipientName: String?): List<Pair<String, String>> {
        val namePrefix = recipientName?.takeIf { it.isNotBlank() && !it.all { ch -> ch.isDigit() || ch == '+' } }
        val formalGreeting = if (namePrefix != null) "سلام $namePrefix عزیز، " else "سلام وقت بخیر، "
        return listOf(
            "رسمی" to "${formalGreeting}پیام شما رسید. در اولین فرصت بررسی می‌کنم و اطلاع می‌دهم.",
            "صمیمی" to "سلام! پیامت رو دیدم، الان یکم درگیرم ولی تا کمی دیگه بهت خبر می‌دم.",
            "مشغولم / رانندگی" to "الان پشت فرمانم / در جلسه‌ام، بعداً باهات تماس می‌گیرم.",
            "تشکر سریع" to "ممنون از اطلاعت، حتماً پیگیری می‌کنم."
        )
    }

    fun formatToman(amount: Long): String {
        val nf = NumberFormat.getInstance(Locale.US)
        val sign = if (amount < 0) "-" else ""
        return "$sign${nf.format(abs(amount))} تومان"
    }

    private fun detectBankName(normAddr: String, normBody: String): String? {
        val collapsedAddr = normAddr.replace(" ", "")
        val collapsedBody = normBody.replace(" ", "")
        for ((bankLabel, markers) in bankCatalog) {
            if (markers.any { rawM ->
                    val m = SpamFilterEngine.normalizeForAntiSpam(rawM)
                    val mc = m.replace(" ", "")
                    normAddr.contains(m) || normBody.contains(m) ||
                        (mc.length >= 3 && (collapsedAddr.contains(mc) || collapsedBody.contains(mc)))
                }
            ) {
                return bankLabel
            }
        }
        if (normAddr.contains("bank") || normBody.contains("بانک") || normBody.contains("قرض الحسنه")) return "بانک"
        return null
    }

    private fun parseCleanAmount(raw: String): Long? =
        raw.replace(",", "").replace("\u066C", "").replace(".", "").trim().toLongOrNull()

    private fun formatRelativeTimeFa(timestamp: Long, nowMillis: Long): String {
        val diffMin = ((nowMillis - timestamp) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin < 1 -> "همین الان"
            diffMin < 60 -> "$diffMin دقیقه پیش"
            diffMin < 24 * 60 -> "${diffMin / 60} ساعت پیش"
            else -> "${diffMin / (24 * 60)} روز پیش"
        }
    }

    private fun extractOtpServiceFilter(text: String): String? {
        val cleaned = text
            .replace(Regex("(آخرین|اخرین|رمز پویا|رمز دوم|رمز|کد تایید|کد ورود|کدها|کد|otp|چی بود|چیه|بده|بیار|برام|پیدا کن|نشان بده|نشون بده|رو|را|از|برای)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned.takeIf { it.length >= 2 }
    }

    private fun matchesAny(text: String, patterns: List<String>): Boolean {
        return patterns.any { text.contains(SpamFilterEngine.normalizeForAntiSpam(it)) }
    }

    private fun extractPhone(text: String): String? {
        val m = phoneRegex.find(text) ?: return null
        val candidate = SpamFilterEngine.normalizePhone(m.value)
        return if (candidate.length >= 4) candidate else null
    }

    /**
     * Fuzzy contact & conversation resolver using exact substring, token overlap,
     * and Levenshtein edit distance for minor Persian/English typos.
     */
    private fun resolveRecipient(
        normalizedText: String,
        extractedPhone: String?,
        conversations: List<ConversationSummary>,
        contacts: List<DeviceContact>
    ): Pair<ConversationSummary?, DeviceContact?> {
        if (extractedPhone != null) {
            val normTarget = SpamFilterEngine.normalizePhone(extractedPhone)
            val conv = conversations.firstOrNull {
                SpamFilterEngine.normalizePhone(it.address) == normTarget
            }
            val contact = contacts.firstOrNull {
                SpamFilterEngine.normalizePhone(it.phone) == normTarget
            }
            return conv to contact
        }

        val inputWords = normalizedText.split(Regex("\\s+")).filter { it.length >= 2 }

        fun scoreName(rawName: String): Int {
            val normName = SpamFilterEngine.normalizeForAntiSpam(rawName)
            if (normName.length < 2) return 0
            if (normalizedText.contains(normName)) return 100 + normName.length * 10
            val nameTokens = normName.split(Regex("\\s+")).filter { it.length >= 2 }
            var bestTokenScore = 0
            for (nt in nameTokens) {
                if (nt in inputWords) {
                    bestTokenScore = max(bestTokenScore, 70 + nt.length * 5)
                } else if (nt.length >= 3) {
                    for (iw in inputWords) {
                        if (abs(iw.length - nt.length) <= 1 && levenshtein(iw, nt) <= 1) {
                            bestTokenScore = max(bestTokenScore, 55 + nt.length * 3)
                        }
                    }
                }
            }
            return bestTokenScore
        }

        var bestConv: ConversationSummary? = null
        var bestConvScore = 0
        for (c in conversations) {
            val s = scoreName(c.displayName)
            if (s > bestConvScore) {
                bestConvScore = s
                bestConv = c
            }
        }

        var bestContact: DeviceContact? = null
        var bestContactScore = 0
        for (ct in contacts) {
            val s = scoreName(ct.name)
            if (s > bestContactScore) {
                bestContactScore = s
                bestContact = ct
            }
        }

        return bestConv to bestContact
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }

    private fun extractConditionKeyword(text: String): String? {
        val cues = listOf("کلمه ", "عبارت ", "واژه ", "متن ", "حاوی ", "keyword ")
        val trailingNoise = Regex("""\s*(داخلشون|توشون|دارن|دارند|داره|هست|هستند|باشه|رو|را|بذار|بزار|اضافه کن|تو بلک لیست|در بلک لیست|تو لیست سیاه|بلاک کن|مسدود کن|آرشیو کن|ارشیو کن|بایگانی کن|حذف کن|پاک کن|دیلیت|خودکار).*""")
        for (cue in cues) {
            val idx = text.indexOf(cue)
            if (idx >= 0) {
                val after = text.substring(idx + cue.length)
                    .replace(trailingNoise, "")
                    .trim()
                if (after.isNotBlank()) return after
            }
        }
        val cleaned = text
            .replace(Regex("(پیامایی که|پیام هایی که|پیامهایی که|هر پیامی که|هر پیامی|کلمه|عبارت|واژه|داخلشون|توشون|دارن|دارند|داره|هست|هستند|رو|را|بذار|بزار|اضافه کن|تو|در|به|بلک لیست|بلکلیست|لیست سیاه|بلاک کن|مسدود کن|ببند|خودکار|آرشیو کن|ارشیو کن|بایگانی کن|حذف کن|پاک کن)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned.takeIf { it.length >= 2 }
    }

    private fun extractSearchQuery(text: String): String {
        return text
            .replace(Regex("(جستجو کن|جستجو|بگرد دنبال|بگرد|پیدا کن|سرچ کن|سرچ|دنبال|پیام های حاوی|پیامهای حاوی|پیامای حاوی|پیام های|پیامهای|پیامای|پیام|رو|را|توی|تو|بین|برام|بیار|کلمه)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun extractMessageBody(rawInput: String, recipientName: String?): String? {
        val markers = listOf("بگو ", "بنویس ", "پیام بده ", "پیامک بده ", "جواب بده ", "بفرست ", "متن ", ":")
        var best: String? = null
        for (m in markers) {
            val idx = rawInput.indexOf(m, ignoreCase = true)
            if (idx >= 0) {
                val candidate = rawInput.substring(idx + m.length).trim()
                if (candidate.isNotBlank() && (best == null || candidate.length < best.length)) {
                    best = candidate
                }
            }
        }
        val cleaned = best
            ?.replace(Regex("^که\\s+"), "")
            ?.replace(Regex("^بهش\\s+"), "")
            ?.trim()
        if (!cleaned.isNullOrBlank()) return cleaned

        if (!recipientName.isNullOrBlank()) {
            val idx = rawInput.indexOf(recipientName, ignoreCase = true)
            if (idx >= 0) {
                val after = rawInput.substring(idx + recipientName.length)
                    .replace(Regex("^(رو|را|به|بگو|پیام بده|بنویس)\\s*"), "")
                    .trim()
                if (after.isNotBlank()) return after
            }
        }
        return null
    }

    private fun parseRelativeTime(text: String, nowMillis: Long): Pair<Long, String>? {
        val minMatch = Regex("""(\d+)\s*دقیقه\s*(دیگه|دیگر|بعد)""").find(text)
        if (minMatch != null) {
            val mins = max(1, minMatch.groupValues[1].toIntOrNull() ?: 5)
            return (nowMillis + mins * 60_000L) to "$mins دقیقه دیگر"
        }

        val hourMatch = Regex("""(\d+)\s*ساعت\s*(دیگه|دیگر|بعد)""").find(text)
        if (hourMatch != null) {
            val hrs = max(1, hourMatch.groupValues[1].toIntOrNull() ?: 1)
            return (nowMillis + hrs * 3_600_000L) to "$hrs ساعت دیگر"
        }

        val isTomorrow = text.contains("فردا")
        val isTonight = text.contains("امشب")
        val atHourMatch = Regex("""ساعت\s*(\d{1,2})(?::(\d{1,2}))?""").find(text)
        if (isTomorrow || isTonight || atHourMatch != null) {
            val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            if (isTomorrow) cal.add(Calendar.DAY_OF_YEAR, 1)
            var hour = atHourMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: if (isTonight) 21 else 9
            val minute = atHourMatch?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0
            if (isTonight && hour < 12) hour += 12
            if ((text.contains("عصر") || text.contains("بعدازظهر") || text.contains("شب")) && hour < 12) {
                hour += 12
            }
            cal.set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            cal.set(Calendar.MINUTE, minute.coerceIn(0, 59))
            cal.set(Calendar.SECOND, 0)
            if (cal.timeInMillis <= nowMillis) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            val dayLabel = if (isTomorrow) "فردا" else if (isTonight) "امشب" else "ساعت"
            val formattedMin = minute.toString().padStart(2, '0')
            return cal.timeInMillis to "$dayLabel $hour:$formattedMin"
        }

        return null
    }
}
