package ir.payamguard.sms.domain

import ir.payamguard.sms.data.AppSettings
import ir.payamguard.sms.data.FilterRuleEntity
import ir.payamguard.sms.data.LearnedTokenEntity

data class FilterDecision(
    val isSpam: Boolean,
    val score: Int,
    val reason: String,
    val action: String = "QUARANTINE" // "QUARANTINE", "ARCHIVE", "DELETE"
)

object SpamFilterEngine {

    private val defaultAdKeywords = listOf(
        "لغو11", "لغو 11", "لغو=11", "لغو",
        "تخفیف ویژه", "فروش ویژه", "جشنواره", "قرعه کشی",
        "وام فوری", "بدون ضامن", "کسب درآمد", "درآمد میلیونی",
        "ثبت نام رایگان", "کلیک کنید", "همین حالا خرید",
        "تبلیغات", "پیشنهاد ویژه", "ارسال رایگان", "کد تخفیف",
        "شارژ رایگان", "بسته هدیه", "برنده شدید", "جایزه نقدی",
        "اقساط", "بلک فرایدی", "حراج", "تخفیف", "قسطی", "خرید اقساطی",
        "سیگنال", "ارز دیجیتال", "تور لحظه آخری", "چک صیادی", "فروشگاه"
    )

    private val adPrefixes = listOf(
        "981000", "982000", "983000", "985000", "989000",
        "+981000", "+982000", "+983000", "+985000", "+989000",
        "1000", "2000", "3000", "5000", "9000"
    )

    private val stopWords = setOf(
        "سلام", "عزیز", "شما", "برای", "این", "است", "هست", "باشید",
        "لطفا", "تشکر", "ممنون", "از", "به", "در", "با", "که", "را",
        "the", "and", "for", "you", "your", "with", "from"
    )

    fun normalizePhone(raw: String): String {
        val normalized = OtpExtractor.normalizeDigits(raw).trim()
            .replace(" ", "")
            .replace("-", "")
        return when {
            normalized.startsWith("+989") && normalized.length == 13 -> "0" + normalized.substring(3)
            normalized.startsWith("00989") && normalized.length == 14 -> "0" + normalized.substring(4)
            normalized.startsWith("989") && normalized.length == 12 -> "0" + normalized.substring(2)
            else -> normalized
        }
    }

    /**
     * Anti-evasion Persian/Arabic text normalization:
     * - Converts digits to ASCII
     * - Replaces Arabic ي/ك/ة/أ/إ/آ with Persian ی/ک/ه/ا
     * - Strips kashida (ـ), zero-width joiners/non-joiners, and diacritics
     */
    fun normalizeForAntiSpam(raw: String): String {
        val digits = OtpExtractor.normalizeDigits(raw).lowercase()
        val sb = StringBuilder(digits.length)
        for (ch in digits) {
            when (ch) {
                'ي', 'ى' -> sb.append('ی')
                'ك' -> sb.append('ک')
                'ة' -> sb.append('ه')
                'أ', 'إ', 'آ' -> sb.append('ا')
                'ـ', '‌', '‍', '‎', '‏' -> { /* strip kashida & ZWNJ */ }
                in 'ً'..'ٟ' -> { /* strip Arabic diacritics */ }
                else -> sb.append(ch)
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    fun extractTokens(body: String): List<String> {
        val clean = normalizeForAntiSpam(body)
        return clean.split(Regex("[^\\p{L}\\p{N}]+"))
            .map { it.trim() }
            .filter { it.length >= 3 && !it.all { ch -> ch.isDigit() } && it !in stopWords }
            .distinct()
            .take(18)
    }

    fun evaluate(
        address: String,
        body: String,
        isContact: Boolean,
        rules: List<FilterRuleEntity>,
        settings: AppSettings,
        learnedTokens: List<LearnedTokenEntity> = emptyList()
    ): FilterDecision {
        val cleanAddr = normalizePhone(address)
        val cleanBody = normalizeForAntiSpam(body)
        val collapsedBody = cleanBody.replace(" ", "")
        val defaultAction = settings.defaultSpamAction

        // 1. Whitelist always wins
        val allowMatch = rules.firstOrNull {
            it.type == "ALLOW_SENDER" &&
                (normalizePhone(it.pattern).equals(cleanAddr, ignoreCase = true) ||
                    cleanAddr.contains(normalizePhone(it.pattern), ignoreCase = true))
        }
        if (allowMatch != null) return FilterDecision(false, 0, "در لیست سفید", "NONE")

        // 2. Explicit blocked sender (matches exact, prefix, or substring across normalized address)
        val normAddrText = normalizeForAntiSpam(address)
        val blockSenderMatch = rules.firstOrNull { rule ->
            if (rule.type != "BLOCK_SENDER") false
            else {
                val np = normalizePhone(rule.pattern)
                val nt = normalizeForAntiSpam(rule.pattern)
                (np.isNotEmpty() && (cleanAddr.equals(np, ignoreCase = true) || cleanAddr.startsWith(np, ignoreCase = true) || cleanAddr.contains(np, ignoreCase = true))) ||
                    (nt.isNotEmpty() && normAddrText.contains(nt, ignoreCase = true))
            }
        }
        if (blockSenderMatch != null) {
            return FilterDecision(true, 100, "مسدودشده توسط شما (${blockSenderMatch.pattern})", blockSenderMatch.action)
        }

        // 3. Explicit blocked keyword (anti-evasion aware; supports comma/newline multi-keywords & checks both body and sender)
        val collapsedAddr = normAddrText.replace(" ", "")
        val blockKeywordMatch = rules.firstOrNull { rule ->
            if (rule.type != "BLOCK_KEYWORD") false
            else {
                val terms = rule.pattern.split(",", "،", "\n", ";").map { it.trim() }.filter { it.isNotEmpty() }
                terms.any { term ->
                    val normPattern = normalizeForAntiSpam(term)
                    val collapsedPattern = normPattern.replace(" ", "")
                    normPattern.isNotEmpty() && (
                        cleanBody.contains(normPattern) ||
                            collapsedBody.contains(collapsedPattern) ||
                            normAddrText.contains(normPattern) ||
                            collapsedAddr.contains(collapsedPattern)
                    )
                }
            }
        }
        if (blockKeywordMatch != null) {
            return FilterDecision(true, 95, "کلمه کلیدی مسدود: ${blockKeywordMatch.pattern}", blockKeywordMatch.action)
        }

        if (!settings.smartFilterEnabled) return FilterDecision(false, 0, "فیلتر هوشمند خاموش", "NONE")
        if (settings.protectContacts && isContact) return FilterDecision(false, 0, "مخاطب ذخیره‌شده", "NONE")
        if (settings.protectOtpAndBank && OtpExtractor.isBankOrOtpMessage(body)) {
            return FilterDecision(false, 0, "پیامک بانکی یا رمز پویا", "NONE")
        }

        // 4. FORTRESS profile: only contacts, banks/OTP, and whitelisted senders allowed
        if (settings.filterProfile == "FORTRESS") {
            return FilterDecision(true, 92, "پروفایل دژ مستحکم (ناشناس / غیربانکی)", defaultAction)
        }

        var score = 0
        val reasons = mutableListOf<String>()

        // Conditional rule: Alphanumeric / English brand sender
        val isAlphaSender = address.any { it.isLetter() }
        if (settings.ruleBlockAlphaSenders && isAlphaSender && !isContact) {
            score += 65
            reasons.add("فرستنده متنی/انگلیسی")
        }

        // Ad prefixes (active in BALANCED)
        val isGentle = settings.filterProfile == "GENTLE"
        if (!isGentle && settings.blockAdPrefixes && adPrefixes.any { cleanAddr.startsWith(it) }) {
            score += 45
            reasons.add("سرشماره تبلیغاتی")
        }

        // Anti-evasion keyword matching (catches تـخـفـیـف and ت خ ف ی ف)
        val matchedKeywords = defaultAdKeywords.filter { kw ->
            val normKw = normalizeForAntiSpam(kw)
            cleanBody.contains(normKw) || (normKw.length >= 4 && collapsedBody.contains(normKw.replace(" ", "")))
        }
        if (matchedKeywords.isNotEmpty()) {
            score += (matchedKeywords.size * 35).coerceAtMost(75)
            reasons.add("کلمات تبلیغاتی (${matchedKeywords.first()})")
        }

        // Conditional rule: Unknown sender + Link (especially shortened/suspicious)
        val link = LinkParser.extractFirstLink(body)
        if (link != null && !isContact) {
            if (settings.ruleBlockUnknownLinks && link.isShortenedOrSuspicious) {
                score += 65
                reasons.add("لینک کوتاه/مشکوک از ناشناس")
            } else if (!isGentle) {
                score += 30
                reasons.add("حاوی لینک تبلیغاتی")
            }
        }

        if (isAlphaSender && matchedKeywords.isNotEmpty() && !settings.ruleBlockAlphaSenders) {
            score += 20
            reasons.add("فرستنده متنی تبلیغاتی")
        }

        // 5. Offline Self-Learning token scoring
        if (settings.selfLearningEnabled && learnedTokens.isNotEmpty()) {
            val tokenMap = learnedTokens.associateBy { it.token }
            val msgTokens = extractTokens(body)
            var learnedDelta = 0
            val hitSpamWords = mutableListOf<String>()
            for (t in msgTokens) {
                val entry = tokenMap[t] ?: continue
                val net = entry.spamCount - entry.hamCount
                if (net >= 2) {
                    learnedDelta += (net * 12).coerceAtMost(28)
                    hitSpamWords.add(t)
                } else if (net <= -2) {
                    learnedDelta -= 15
                }
            }
            if (learnedDelta > 0) {
                score += learnedDelta.coerceAtMost(50)
                reasons.add("یادگیری هوشمند (${hitSpamWords.firstOrNull() ?: ""})")
            } else if (learnedDelta < 0) {
                score = (score + learnedDelta).coerceAtLeast(0)
            }
        }

        val threshold = if (isGentle) 70 else 60
        return if (score >= threshold) {
            FilterDecision(true, score.coerceAtMost(100), reasons.joinToString(" + "), defaultAction)
        } else {
            FilterDecision(false, score.coerceAtMost(100), if (reasons.isEmpty()) "عادی" else reasons.joinToString(" + "), "NONE")
        }
    }
}
