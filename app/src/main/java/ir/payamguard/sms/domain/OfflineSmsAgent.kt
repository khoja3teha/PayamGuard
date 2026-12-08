package ir.payamguard.sms.domain

import ir.payamguard.sms.sms.ConversationSummary
import ir.payamguard.sms.sms.DeviceContact
import java.util.Calendar
import kotlin.math.max

/**
 * 100% Offline Persian/English NLU & Intent Engine for PayamGuard.
 * Requires zero network/INTERNET permission and zero external model downloads.
 */
object OfflineSmsAgent {

    enum class IntentType {
        SEARCH_MESSAGES,
        ADD_BLACKLIST_KEYWORD,
        ADD_BLACKLIST_SENDER,
        ADD_WHITELIST_SENDER,
        ADD_AUTO_ARCHIVE_KEYWORD,
        ARCHIVE_CHAT,
        UNARCHIVE_CHAT,
        MARK_ALL_READ,
        MARK_CHAT_READ,
        DELETE_THREAD,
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
        val matchedConversation: ConversationSummary? = null,
        val matchedContact: DeviceContact? = null
    )

    private val phoneRegex = Regex("""(\+?98|0098|0)?9\d{9}|\b\d{4,12}\b""")
    private val quoteRegex = Regex("""[«"']([^»"']+)[»"']""")

    fun parse(
        rawInput: String,
        conversations: List<ConversationSummary>,
        archivedConversations: List<ConversationSummary>,
        contacts: List<DeviceContact>,
        nowMillis: Long = System.currentTimeMillis()
    ): ParsedCommand {
        val text = SpamFilterEngine.normalizeForAntiSpam(rawInput)
        if (text.isBlank()) return ParsedCommand(IntentType.HELP)

        val allConvs = conversations + archivedConversations
        val extractedPhone = extractPhone(text)
        val quotedText = quoteRegex.find(rawInput)?.groupValues?.getOrNull(1)?.trim()

        // 1. Help
        if (matchesAny(text, listOf("کمک", "راهنما", "چیکار میتونی", "دستورات", "help", "چکار بلدی"))) {
            return ParsedCommand(IntentType.HELP)
        }

        // 2. Stats / Report
        if (matchesAny(text, listOf("آمار", "امار", "گزارش", "چند تا پیام", "چقدر اسپم", "وضعیت پیام", "stats"))) {
            return ParsedCommand(IntentType.SHOW_STATS)
        }

        // 3. List scheduled
        if (matchesAny(text, listOf("لیست زمان", "پیام های زمان", "پیامهای زمان", "زمان بندی شده ها", "scheduled"))) {
            return ParsedCommand(IntentType.LIST_SCHEDULED)
        }

        // 4. Mark all read
        if (matchesAny(text, listOf("همه رو خوانده", "همه پیام ها خوانده", "همه پیامها خوانده", "همه خوانده شده", "mark all read"))) {
            return ParsedCommand(IntentType.MARK_ALL_READ)
        }

        // 5. Quarantine actions
        if (matchesAny(text, listOf("قرنطینه رو خالی", "پاک کردن قرنطینه", "حذف قرنطینه", "clear quarantine"))) {
            return ParsedCommand(IntentType.CLEAR_QUARANTINE)
        }
        if (matchesAny(text, listOf("قرنطینه رو برگردون", "بازیابی از قرنطینه", "اخرین پیام قرنطینه", "آخرین پیام قرنطینه", "restore quarantine"))) {
            return ParsedCommand(IntentType.RESTORE_LAST_QUARANTINE)
        }

        // 6. Schedule SMS (must check BEFORE generic Send SMS)
        val parsedTime = parseRelativeTime(text, nowMillis)
        val hasSendVerb = matchesAny(text, listOf("بفرست", "ارسال کن", "پیام بده", "پیامک بده", "بنویس براش", "جواب بده", "جوابش رو بده", "پاسخ بده", "send"))
        val hasScheduleCue = parsedTime != null || matchesAny(text, listOf("زمان بندی", "زمانبندی", "دقیقه دیگه", "ساعت دیگه", "فردا", "امشب", "schedule"))

        if (hasScheduleCue && (hasSendVerb || text.contains("به ") || extractedPhone != null)) {
            val (conv, contact) = resolveRecipient(text, extractedPhone, allConvs, contacts)
            val phone = extractedPhone ?: conv?.address ?: contact?.phone
            val name = conv?.displayName ?: contact?.name ?: phone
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

        // 7. Send / Reply SMS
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

        // 8. Search messages
        if (matchesAny(text, listOf("جستجو", "بگرد", "پیدا کن", "سرچ", "دنبال ", "پیام های حاوی", "پیامهای حاوی", "search"))) {
            val query = quotedText ?: extractSearchQuery(text)
            return ParsedCommand(
                intent = IntentType.SEARCH_MESSAGES,
                keyword = query.ifBlank { null }
            )
        }

        // 9. Whitelist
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

        // 10. Auto-archive rule vs Blacklist rule
        val isBlacklist = matchesAny(text, listOf("بلک لیست", "بلکلیست", "لیست سیاه", "بلاک کن", "مسدود کن", "ببند", "تبلیغ", "blacklist", "block"))
        val isAutoArchive = matchesAny(text, listOf("خودکار آرشیو", "خودکار ارشیو", "خودکار بایگانی", "هر پیامی کلمه"))

        if (isAutoArchive) {
            val kw = quotedText ?: extractKeywordAfterCue(text)
            return ParsedCommand(
                intent = IntentType.ADD_AUTO_ARCHIVE_KEYWORD,
                keyword = kw,
                targetPhone = extractedPhone
            )
        }

        if (isBlacklist) {
            if (extractedPhone != null && !text.contains("کلمه")) {
                return ParsedCommand(
                    intent = IntentType.ADD_BLACKLIST_SENDER,
                    targetPhone = extractedPhone
                )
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
            val kw = quotedText ?: extractKeywordAfterCue(text)
            return ParsedCommand(
                intent = IntentType.ADD_BLACKLIST_KEYWORD,
                keyword = kw
            )
        }

        // 11. Unarchive / Archive chat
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

        if (matchesAny(text, listOf("بایگانی کن", "آرشیو کن", "ارشیو کن", "بفرست آرشیو", "بفرست بایگانی", "archive"))) {
            val kw = quotedText ?: if (text.contains("کلمه")) extractKeywordAfterCue(text) else null
            if (!kw.isNullOrBlank()) {
                return ParsedCommand(IntentType.ADD_AUTO_ARCHIVE_KEYWORD, keyword = kw)
            }
            val (conv, contact) = resolveRecipient(text, extractedPhone, allConvs, contacts)
            return ParsedCommand(
                intent = IntentType.ARCHIVE_CHAT,
                targetPhone = extractedPhone ?: conv?.address ?: contact?.phone,
                targetName = conv?.displayName ?: contact?.name,
                matchedConversation = conv,
                matchedContact = contact
            )
        }

        // 12. Mark single chat read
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

        // 13. Delete thread
        if (matchesAny(text, listOf("حذف کن", "پاک کن", "دیلیت", "delete"))) {
            val (conv, contact) = resolveRecipient(text, extractedPhone, allConvs, contacts)
            return ParsedCommand(
                intent = IntentType.DELETE_THREAD,
                targetPhone = extractedPhone ?: conv?.address ?: contact?.phone,
                targetName = conv?.displayName ?: contact?.name,
                matchedConversation = conv,
                matchedContact = contact
            )
        }

        // 14. Pin / Mute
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

        // Fallback: if input looks like a short search term or contact name, try searching
        if (text.length >= 2) {
            return ParsedCommand(IntentType.SEARCH_MESSAGES, keyword = rawInput.trim())
        }

        return ParsedCommand(IntentType.UNKNOWN)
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

    private fun extractKeywordAfterCue(text: String): String? {
        val cues = listOf("کلمه ", "عبارت ", "واژه ", "متن ", "keyword ")
        for (cue in cues) {
            val idx = text.indexOf(cue)
            if (idx >= 0) {
                val after = text.substring(idx + cue.length)
                    .replace(Regex("(رو|را|بذار|بزار|اضافه کن|تو بلک لیست|در بلک لیست|تو لیست سیاه|بلاک کن|مسدود کن|آرشیو کن|ارشیو کن|بایگانی کن|خودکار).*"), "")
                    .trim()
                if (after.isNotBlank()) return after
            }
        }
        val cleaned = text
            .replace(Regex("(کلمه|عبارت|واژه|رو|را|بذار|بزار|اضافه کن|تو|در|به|بلک لیست|بلکلیست|لیست سیاه|بلاک کن|مسدود کن|ببند|خودکار|آرشیو کن|ارشیو کن|بایگانی کن)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned.takeIf { it.length >= 2 }
    }

    private fun extractSearchQuery(text: String): String {
        return text
            .replace(Regex("(جستجو کن|جستجو|بگرد دنبال|بگرد|پیدا کن|سرچ کن|سرچ|دنبال|پیام های حاوی|پیامهای حاوی|پیام های|پیامهای|پیام|رو|را|توی|تو|بین|برام|بیار)"), " ")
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
