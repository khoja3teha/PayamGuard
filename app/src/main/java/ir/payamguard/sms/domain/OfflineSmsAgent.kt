package ir.payamguard.sms.domain

import ir.payamguard.sms.sms.ConversationSummary
import ir.payamguard.sms.sms.DeviceContact
import ir.payamguard.sms.sms.SmsItem
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.max

/**
 * 100% Offline Stateful Conversational Persian/English Agent for PayamGuard.
 * Supports multi-turn context, bank SMS financial analysis, full AppSettings control,
 * in-app navigation, and natural clarification when input is ambiguous.
 */
object OfflineSmsAgent {

    enum class IntentType {
        GREETING,
        WHO_ARE_YOU,
        THANKS,
        BANK_SUMMARY,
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
        INBOX, ARCHIVE, QUARANTINE, RULES, STATS, SETTINGS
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

    data class BankSummary(
        val timeLabel: String,
        val bankMessageCount: Int,
        val depositCount: Int,
        val withdrawCount: Int,
        val totalDepositToman: Long,
        val totalWithdrawToman: Long,
        val lastBalanceToman: Long?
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
    private val pronounCues = listOf("همشونو", "همشون رو", "اونا رو", "اونارو", "اینا رو", "اینارو", "بذارش", "بزارش", "حذفشون", "پاکشون", "آرشیوشون", "بایگانیشون")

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

        // Handle active multi-turn slot filling first
        if (memory.awaitingSlot == AwaitingSlot.RECIPIENT_FOR_SMS) {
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
        } else if (memory.awaitingSlot == AwaitingSlot.BODY_FOR_SMS && !memory.pendingRecipientPhone.isNullOrBlank()) {
            return ParsedCommand(
                intent = IntentType.SEND_SMS,
                targetPhone = memory.pendingRecipientPhone,
                targetName = memory.pendingRecipientName ?: memory.pendingRecipientPhone,
                messageBody = rawInput.trim()
            )
        } else if (memory.awaitingSlot == AwaitingSlot.SEARCH_QUERY) {
            return ParsedCommand(IntentType.SEARCH_MESSAGES, keyword = rawInput.trim())
        } else if (memory.awaitingSlot == AwaitingSlot.DELETE_KEYWORD) {
            return ParsedCommand(IntentType.DELETE_MESSAGES_BY_KEYWORD, keyword = rawInput.trim())
        }

        // 0. Identity & Greetings & Small Talk
        if (matchesAny(text, listOf("تو کی هستی", "معرفی کن", "خودت رو معرفی", "مدلت چیه", "چجوری کار میکنی", "who are you"))) {
            return ParsedCommand(IntentType.WHO_ARE_YOU)
        }

        val greetingSet = setOf(
            "سلام", "سلوم", "درود", "صبح بخیر", "عصر بخیر", "شب بخیر",
            "خوبی", "چطوری", "چخبر", "چه خبر", "هستی", "hi", "hello", "hey"
        )
        if (text in greetingSet || (text.split(" ").size <= 3 && matchesAny(text, listOf("سلام", "درود", "صبح بخیر", "چطوری", "خوبی")))) {
            if (!matchesAny(text, listOf("پیام", "جستجو", "بگرد", "بفرست", "حذف", "بلک", "آرشیو", "بایگانی", "بانک", "تم", "تنظیم"))) {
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

        // 2. Bank / Financial SMS Analysis (e.g., "تو پیامای بانکی بگرد ببین امروز چقد پول کشیده شده یا واریز شده")
        val hasBankCue = matchesAny(text, listOf("بانک", "بانکی", "پول", "واریز", "برداشت", "کشیده", "خرید", "تراکنش", "حساب", "مانده", "موجودی", "خرج"))
        if (hasBankCue && !matchesAny(text, listOf("بلک", "بلاک", "محافظت", "رمز دوم", "روشن", "خاموش"))) {
            val range = when {
                text.contains("دیروز") -> BankTimeRange.YESTERDAY
                matchesAny(text, listOf("هفته", "۷ روز", "7 روز")) -> BankTimeRange.THIS_WEEK
                matchesAny(text, listOf("ماه", "۳۰ روز", "30 روز")) -> BankTimeRange.THIS_MONTH
                else -> BankTimeRange.TODAY
            }
            return ParsedCommand(IntentType.BANK_SUMMARY, bankTimeRange = range)
        }

        // 3. App Settings Control via Chat
        val setting = parseSettingChange(text)
        if (setting != null) {
            return ParsedCommand(IntentType.CHANGE_SETTING, settingChange = setting)
        }

        // 4. In-App Navigation via Chat
        val nav = parseNavigationTarget(text)
        if (nav != null) {
            return ParsedCommand(IntentType.NAVIGATE_SCREEN, navigationTarget = nav)
        }

        // 5. Stats / Report
        if (matchesAny(text, listOf("آمار", "امار", "گزارش", "چند تا پیام", "چقدر اسپم", "وضعیت پیام", "stats"))) {
            return ParsedCommand(IntentType.SHOW_STATS)
        }

        // 6. List scheduled
        if (matchesAny(text, listOf("لیست زمان", "پیام های زمان", "پیامهای زمان", "پیامای زمان", "زمان بندی شده ها", "scheduled"))) {
            return ParsedCommand(IntentType.LIST_SCHEDULED)
        }

        // 7. Mark all read
        if (matchesAny(text, listOf("همه رو خوانده", "همه پیام ها خوانده", "همه پیامها خوانده", "همه پیامای", "همه خوانده شده", "mark all read"))) {
            return ParsedCommand(IntentType.MARK_ALL_READ)
        }

        // 8. Quarantine actions
        if (matchesAny(text, listOf("قرنطینه رو خالی", "پاک کردن قرنطینه", "حذف قرنطینه", "clear quarantine"))) {
            return ParsedCommand(IntentType.CLEAR_QUARANTINE)
        }
        if (matchesAny(text, listOf("قرنطینه رو برگردون", "بازیابی از قرنطینه", "اخرین پیام قرنطینه", "آخرین پیام قرنطینه", "restore quarantine"))) {
            return ParsedCommand(IntentType.RESTORE_LAST_QUARANTINE)
        }

        // 9. Follow-up pronoun resolution using memory.lastKeyword (e.g., "حذفشون کن", "بذارش تو بلک لیست")
        val usesPronoun = matchesAny(text, pronounCues)
        if (usesPronoun && !memory.lastKeyword.isNullOrBlank()) {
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

        // 10. Schedule SMS (must check BEFORE generic Send SMS)
        val parsedTime = parseRelativeTime(text, nowMillis)
        val hasSendVerb = matchesAny(text, listOf("بفرست", "ارسال کن", "پیام بده", "پیامک بده", "بنویس براش", "جواب بده", "جوابش رو بده", "پاسخ بده", "send"))
        val hasScheduleCue = parsedTime != null || matchesAny(text, listOf("زمان بندی", "زمانبندی", "دقیقه دیگه", "ساعت دیگه", "فردا", "امشب", "schedule"))

        if (hasScheduleCue && (hasSendVerb || text.contains("به ") || extractedPhone != null)) {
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

        // 11. Send / Reply SMS
        if (hasSendVerb && !matchesAny(text, listOf("آرشیو", "ارشیو", "بایگانی", "بلک", "لیست سیاه", "قرنطینه"))) {
            val (conv, contact) = resolveRecipient(text, extractedPhone, allConvs, contacts)
            val phone = extractedPhone ?: conv?.address ?: contact?.phone
            val name = conv?.displayName ?: contact?.name ?: phone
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

        // 12. Bulk message actions by keyword (e.g., "پیامایی که کلمه لغو۱۱ داخلشون هست رو حذف کن")
        val hasMessageCondition = matchesAny(
            text,
            listOf("پیامایی که", "پیام هایی که", "پیامهایی که", "پیام های حاوی", "پیامهای حاوی", "پیامای حاوی", "داخلشون", "توشون", "کلمه ")
        )
        val hasDeleteVerb = matchesAny(text, listOf("حذف کن", "پاک کن", "دیلیت", "delete"))
        val hasArchiveVerb = matchesAny(text, listOf("بایگانی کن", "آرشیو کن", "ارشیو کن", "بفرست آرشیو", "بفرست بایگانی", "archive"))
        val isAutoArchive = matchesAny(text, listOf("خودکار آرشیو", "خودکار ارشیو", "خودکار بایگانی", "از این به بعد"))

        if (hasMessageCondition && hasDeleteVerb) {
            val kw = quotedText ?: extractConditionKeyword(text)
            return ParsedCommand(
                intent = IntentType.DELETE_MESSAGES_BY_KEYWORD,
                keyword = kw
            )
        }

        if ((hasMessageCondition || text.contains("کلمه")) && hasArchiveVerb) {
            val kw = quotedText ?: extractConditionKeyword(text)
            return ParsedCommand(
                intent = if (isAutoArchive) IntentType.ADD_AUTO_ARCHIVE_KEYWORD else IntentType.ARCHIVE_MESSAGES_BY_KEYWORD,
                keyword = kw
            )
        }

        // 13. Search messages
        if (matchesAny(text, listOf("جستجو", "بگرد", "پیدا کن", "سرچ", "دنبال ", "پیام های حاوی", "پیامهای حاوی", "پیامای حاوی", "search"))) {
            val query = quotedText ?: extractSearchQuery(text)
            return ParsedCommand(
                intent = IntentType.SEARCH_MESSAGES,
                keyword = query.ifBlank { null }
            )
        }

        // 14. Whitelist
        if (matchesAny(text, listOf("وایت لیست", "وایتلیست", "لیست سفید", "اعتماد", "مجاز کن", "از بلاک دربیار", "انبلاک", "آنبلاک", "whitelist"))) {
            val (conv, contact) = resolveRecipient(text, extractedPhone, allConvs, contacts)
            val phone = extractedPhone ?: conv?.address ?: contact?.phone
            val name = conv?.displayName ?: contact?.name ?: phone
            return ParsedCommand(
                intent = IntentType.ADD_WHITELIST_SENDER,
                targetPhone = phone,
                targetName = name,
                matchedConversation = conv,
                matchedContact = contact
            )
        }

        // 15. Blacklist rule
        val isBlacklist = matchesAny(text, listOf("بلک لیست", "بلکلیست", "لیست سیاه", "بلاک کن", "مسدود کن", "ببند", "blacklist", "block"))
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
            val kw = quotedText ?: extractConditionKeyword(text)
            return ParsedCommand(IntentType.ADD_BLACKLIST_KEYWORD, keyword = kw)
        }

        // 16. Unarchive / Archive chat
        if (matchesAny(text, listOf("از آرشیو در", "از ارشیو در", "از بایگانی در", "خروج از بایگانی", "خروج از آرشیو", "unarchive"))) {
            val (conv, contact) = resolveRecipient(text, extractedPhone, archivedConversations + conversations, contacts)
            return ParsedCommand(
                intent = IntentType.UNARCHIVE_CHAT,
                targetPhone = extractedPhone ?: conv?.address ?: contact?.phone,
                targetName = conv?.displayName ?: contact?.name,
                matchedConversation = conv,
                matchedContact = contact
            )
        }

        if (hasArchiveVerb) {
            val (conv, contact) = resolveRecipient(text, extractedPhone, allConvs, contacts)
            return ParsedCommand(
                intent = IntentType.ARCHIVE_CHAT,
                targetPhone = extractedPhone ?: conv?.address ?: contact?.phone,
                targetName = conv?.displayName ?: contact?.name,
                matchedConversation = conv,
                matchedContact = contact
            )
        }

        // 17. Mark single chat read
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

        // 18. Delete thread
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

        // 19. Pin / Mute
        if (matchesAny(text, listOf("پین کن", "سنجاق کن", "بالا نگه دار", "pin"))) {
            val (conv, contact) = resolveRecipient(text, extractedPhone, allConvs, contacts)
            return ParsedCommand(
                intent = IntentType.PIN_CHAT,
                targetPhone = extractedPhone ?: conv?.address ?: contact?.phone,
                targetName = conv?.displayName ?: contact?.name,
                matchedConversation = conv,
                matchedContact = contact
            )
        }
        if (matchesAny(text, listOf("سایلنت", "بی صدا", "بیصدا", "میوت", "ساکت", "mute"))) {
            val (conv, contact) = resolveRecipient(text, extractedPhone, allConvs, contacts)
            return ParsedCommand(
                intent = IntentType.MUTE_CHAT,
                targetPhone = extractedPhone ?: conv?.address ?: contact?.phone,
                targetName = conv?.displayName ?: contact?.name,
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

        // Anti-spam profile
        if (matchesAny(text, listOf("قلعه", "سختگیر", "شدید", "fortress"))) {
            return SettingChange("FILTER_PROFILE", "FORTRESS", "حالت ضداسپم روی «قلعه (سخت‌گیرانه)» تنظیم شد.")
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

        return null
    }

    private fun parseNavigationTarget(text: String): NavigationTarget? {
        val hasNavCue = matchesAny(text, listOf("برو به", "باز کن", "نشون بده", "نشان بده", "ببرم به", "صفحه", "بخش"))
        if (!hasNavCue) return null
        return when {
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
     * Offline Financial & Bank SMS Analyzer.
     */
    fun analyzeBankMessages(messages: List<SmsItem>, timeLabel: String): BankSummary {
        var bankCount = 0
        var depositCount = 0
        var withdrawCount = 0
        var totalDepositToman = 0L
        var totalWithdrawToman = 0L
        var lastBalanceToman: Long? = null

        val bankSenderMarkers = listOf("bank", "بانک", "mellat", "melli", "tejarat", "saderat", "sepah", "parsian", "pasargad", "saman", "blu", "keshavarzi", "maskan", "refah", "resalat", "shahr", "sina", "ayandeh", "mehr")
        val bankBodyMarkers = listOf("واریز", "برداشت", "انتقال", "خرید", "مانده", "موجودی", "حساب", "کارت", "شبا", "مبلغ")
        val depositMarkers = listOf("واریز", "بستانکار", "افزایش موجودی", "+")
        val withdrawMarkers = listOf("برداشت", "خرید", "انتقال به", "بدهکار", "کسر", "پرداخت", "-")

        // Matches numbers like 1,250,000 or 1500000
        val amountRegex = Regex("""(\d{1,3}(?:[,\u066C]\d{3})+|\d{4,12})""")

        for (sms in messages) {
            val normBody = SpamFilterEngine.normalizeForAntiSpam(sms.body)
            val normAddr = SpamFilterEngine.normalizeForAntiSpam(sms.address)
            val isBankSender = bankSenderMarkers.any { normAddr.contains(it) || normBody.contains(it) }
            val hasBankTerms = bankBodyMarkers.count { normBody.contains(it) } >= 2
            if (!isBankSender && !hasBankTerms) continue

            bankCount++
            val isRial = normBody.contains("ریال") || normBody.contains("ريال") || !normBody.contains("تومان")

            // Extract balance ("مانده") if present
            val balanceMatch = Regex("""(?:مانده|موجودی)[^\d]{0,14}(\d{1,3}(?:[,\u066C]\d{3})+|\d{4,12})""").find(normBody)
            if (lastBalanceToman == null && balanceMatch != null) {
                val rawBal = balanceMatch.groupValues[1].replace(",", "").replace("\u066C", "").toLongOrNull()
                if (rawBal != null && rawBal > 0) {
                    lastBalanceToman = if (isRial) rawBal / 10 else rawBal
                }
            }

            // Extract primary transaction amount (before مانده if possible)
            val beforeBalance = balanceMatch?.let { normBody.substring(0, it.range.first) } ?: normBody
            val amtMatch = amountRegex.find(beforeBalance) ?: continue
            val rawAmt = amtMatch.groupValues[1].replace(",", "").replace("\u066C", "").toLongOrNull() ?: continue
            if (rawAmt < 100) continue
            val tomanAmt = if (isRial) rawAmt / 10 else rawAmt

            val isDep = depositMarkers.any { normBody.contains(it) } && !normBody.contains("برداشت")
            val isWith = withdrawMarkers.any { normBody.contains(it) }

            if (isDep) {
                depositCount++
                totalDepositToman += tomanAmt
            } else if (isWith) {
                withdrawCount++
                totalWithdrawToman += tomanAmt
            }
        }

        return BankSummary(
            timeLabel = timeLabel,
            bankMessageCount = bankCount,
            depositCount = depositCount,
            withdrawCount = withdrawCount,
            totalDepositToman = totalDepositToman,
            totalWithdrawToman = totalWithdrawToman,
            lastBalanceToman = lastBalanceToman
        )
    }

    fun formatToman(amount: Long): String {
        val nf = NumberFormat.getInstance(Locale.US)
        return "${nf.format(amount)} تومان"
    }

    private fun matchesAny(text: String, patterns: List<String>): Boolean {
        return patterns.any { text.contains(SpamFilterEngine.normalizeForAntiSpam(it)) }
    }

    private fun extractPhone(text: String): String? {
        val m = phoneRegex.find(text) ?: return null
        val candidate = SpamFilterEngine.normalizePhone(m.value)
        return if (candidate.length >= 4) candidate else null
    }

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

        var bestConv: ConversationSummary? = null
        var bestConvScore = 0
        for (c in conversations) {
            val normName = SpamFilterEngine.normalizeForAntiSpam(c.displayName)
            if (normName.length < 2) continue
            if (normalizedText.contains(normName)) {
                val score = normName.length * 10
                if (score > bestConvScore) {
                    bestConvScore = score
                    bestConv = c
                }
            }
        }

        var bestContact: DeviceContact? = null
        var bestContactScore = 0
        for (ct in contacts) {
            val normName = SpamFilterEngine.normalizeForAntiSpam(ct.name)
            if (normName.length < 2) continue
            if (normalizedText.contains(normName)) {
                val score = normName.length * 10
                if (score > bestContactScore) {
                    bestContactScore = score
                    bestContact = ct
                }
            }
        }

        return bestConv to bestContact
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
