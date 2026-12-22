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
        "لغو11", "لغو 11", "لغو=11", "لغو۱۱", "عدد 11", "ارسال 11", "لغو پیامک",
        "تخفیف ویژه", "فروش ویژه", "جشنواره", "قرعه کشی", "قرعهکشی",
        "وام فوری", "بدون ضامن", "کسب درآمد", "درآمد میلیونی", "درآمد تضمینی",
        "ثبت نام رایگان", "کلیک کنید", "همین حالا خرید", "همین الان ثبت",
        "تبلیغات", "پیشنهاد ویژه", "ارسال رایگان", "کد تخفیف", "بن تخفیف",
        "شارژ رایگان", "بسته هدیه", "برنده شدید", "جایزه نقدی", "هدیه ویژه",
        "اقساط", "اقساطی", "قسطی", "خرید اقساطی", "بلک فرایدی", "حراج", "تخفیف",
        "سیگنال", "ارز دیجیتال", "تور لحظه آخری", "چک صیادی", "فروشگاه",
        "ظرفیت محدود", "فرصت محدود", "مشاوره رایگان", "پکیج آموزشی", "دوره آموزشی",
        "کاشت مو", "لیزر مو", "کلینیک زیبایی", "ایمپلنت", "لمینت دندان",
        "مهاجرت تضمینی", "اخذ ویزا", "شرط بندی", "کازینو", "بونوس", "فالوور"
    )

    private val phishingLures = listOf(
        "ثنا", "عدل ایران", "ابلاغیه", "قوه قضاییه", "دادگستری", "شکایت",
        "سهام عدالت", "یارانه", "کالابرگ", "مسدودی حساب", "بسته شدن حساب",
        "پلیس فتا", "جریمه خودرو", "خلافی خودرو", "تعویض پلاک"
    )

    private val adPrefixes = listOf(
        "1000", "2000", "3000", "5000", "9000", "9999", "9998",
        "981000", "982000", "983000", "985000", "989000", "98999"
    )

    private val stopWords = setOf(
        "سلام", "عزیز", "شما", "برای", "این", "است", "هست", "باشید", "می", "نمی",
        "لطفا", "تشکر", "ممنون", "از", "به", "در", "با", "که", "را", "های", "شده",
        "شود", "کنید", "باشه", "دارد", "دارید", "خود", "همه", "فقط", "خیلی",
        "the", "and", "for", "you", "your", "with", "from", "this", "that", "have"
    )

    private val cancel11Regex = Regex("""(?:لغو\s*[=:\-]?\s*11|ارسال\s*(?:عدد\s*)?11)""")
    private val percentOffRegex = Regex("""(?:\d{1,2}\s*%|تا\s*\d{1,2}\s*درصد)""")
    private val phoneInBodyRegex = Regex("""(?:09\d{9}|021\d{7,8})""")

    fun normalizePhone(raw: String): String {
        val sb = StringBuilder(raw.length)
        val ascii = OtpExtractor.normalizeDigits(raw)
        for (ch in ascii) {
            when (ch) {
                ' ', '-', '(', ')', '.', '\t', '\n', '\r',
                '\u200C', '\u200D', '\u200E', '\u200F',
                '\u202A', '\u202B', '\u202C', '\u202D', '\u202E', '\uFEFF' -> { /* strip */ }
                else -> sb.append(ch)
            }
        }
        val cleaned = sb.toString().trim()
        if (cleaned.isEmpty()) return ""

        if (cleaned.any { it.isLetter() }) {
            return normalizeForAntiSpam(cleaned).replace(" ", "")
        }

        when {
            cleaned.startsWith("+989") && cleaned.length == 13 -> return "0" + cleaned.substring(3)
            cleaned.startsWith("00989") && cleaned.length == 14 -> return "0" + cleaned.substring(4)
            cleaned.startsWith("989") && cleaned.length == 12 -> return "0" + cleaned.substring(2)
        }

        val withoutIranPrefix = when {
            cleaned.startsWith("+98") && cleaned.length >= 7 -> cleaned.substring(3)
            cleaned.startsWith("0098") && cleaned.length >= 8 -> cleaned.substring(4)
            cleaned.startsWith("98") && cleaned.length >= 6 &&
                (cleaned.startsWith("981000") || cleaned.startsWith("982000") ||
                    cleaned.startsWith("983000") || cleaned.startsWith("985000") ||
                    cleaned.startsWith("989000") || cleaned.startsWith("98999")) -> cleaned.substring(2)
            else -> null
        }
        if (withoutIranPrefix != null) {
            if (withoutIranPrefix.length == 10 && !withoutIranPrefix.startsWith("0") &&
                !withoutIranPrefix.startsWith("1000") && !withoutIranPrefix.startsWith("2000") &&
                !withoutIranPrefix.startsWith("3000") && !withoutIranPrefix.startsWith("5000") &&
                !withoutIranPrefix.startsWith("9000")
            ) {
                return "0$withoutIranPrefix"
            }
            return withoutIranPrefix
        }

        return cleaned
    }

    fun addressesMatch(addrA: String, addrB: String): Boolean {
        val a = normalizePhone(addrA)
        val b = normalizePhone(addrB)
        if (a.isEmpty() || b.isEmpty()) return false
        if (a.equals(b, ignoreCase = true)) return true
        val da = a.filter { it.isDigit() }
        val db = b.filter { it.isDigit() }
        if (da.length >= 10 && db.length >= 10 && da.takeLast(10) == db.takeLast(10) && da.takeLast(10).startsWith("9")) {
            return true
        }
        return false
    }

    fun isSenderBlocked(address: String, blockedPatterns: Collection<String>): Boolean {
        if (blockedPatterns.isEmpty() || address.isBlank()) return false
        val cleanAddr = normalizePhone(address)
        val normAddrText = normalizeForAntiSpam(address)
        for (rawPattern in blockedPatterns) {
            val np = normalizePhone(rawPattern)
            if (np.isEmpty()) continue
            if (addressesMatch(cleanAddr, np)) return true
            if (np.length >= 4 && cleanAddr.startsWith(np, ignoreCase = true)) return true
            val nt = normalizeForAntiSpam(rawPattern).replace(" ", "")
            if (nt.length >= 3 && nt.any { it.isLetter() } && normAddrText.replace(" ", "").contains(nt)) return true
        }
        return false
    }

    fun normalizeForAntiSpam(raw: String): String {
        val digits = OtpExtractor.normalizeDigits(raw).lowercase()
        val sb = StringBuilder(digits.length)
        for (ch in digits) {
            when (ch) {
                'ي', 'ى' -> sb.append('ی')
                'ك' -> sb.append('ک')
                'ة', 'ۀ' -> sb.append('ه')
                'أ', 'إ', 'آ' -> sb.append('ا')
                'ـ', '\u200C', '\u200D', '\u200E', '\u200F', '\uFEFF' -> { /* strip */ }
                in 'ً'..'ٟ' -> { /* strip Arabic diacritics */ }
                else -> sb.append(ch)
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    fun extractTokens(body: String): List<String> {
        val clean = normalizeForAntiSpam(body)
        val words = clean.split(Regex("[^\\p{L}\\p{N}]+"))
            .map { it.trim() }
            .filter { it.length >= 3 && !it.all { ch -> ch.isDigit() } && it !in stopWords }
        val result = linkedSetOf<String>()
        for (w in words.take(16)) {
            result.add(w)
        }
        for (i in 0 until (words.size - 1).coerceAtMost(10)) {
            val bigram = "${words[i]}_${words[i + 1]}"
            if (bigram.length >= 7) result.add(bigram)
        }
        return result.take(24)
    }

    private fun isLikelyPhishing(address: String, cleanBody: String, isContact: Boolean): String? {
        if (isContact) return null
        val link = LinkParser.extractFirstLink(cleanBody) ?: return null
        val hasLure = phishingLures.any { cleanBody.contains(normalizeForAntiSpam(it)) }
        val isApkOrBadHost = link.fullUrl.contains(".apk", ignoreCase = true) ||
            link.isShortenedOrSuspicious ||
            Regex("""\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}""").containsMatchIn(link.domain)
        val normAddr = normalizePhone(address)
        val isPersonalMobile = normAddr.startsWith("09") && normAddr.length == 11
        if (hasLure && (isApkOrBadHost || isPersonalMobile)) {
            return "احتمال فیشینگ / لینک جعلی"
        }
        if (link.fullUrl.contains(".apk", ignoreCase = true)) {
            return "لینک فایل APK مشکوک از ناشناس"
        }
        return null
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
        val allowMatch = rules.firstOrNull { rule ->
            rule.type == "ALLOW_SENDER" &&
                (addressesMatch(rule.pattern, cleanAddr) ||
                    (normalizePhone(rule.pattern).length >= 4 && cleanAddr.startsWith(normalizePhone(rule.pattern), ignoreCase = true)))
        }
        if (allowMatch != null) return FilterDecision(false, 0, "در لیست سفید", "NONE")

        // 2. Explicit blocked sender
        val normAddrText = normalizeForAntiSpam(address)
        val blockSenderMatch = rules.firstOrNull { rule ->
            if (rule.type != "BLOCK_SENDER") false
            else {
                val np = normalizePhone(rule.pattern)
                val nt = normalizeForAntiSpam(rule.pattern).replace(" ", "")
                (np.isNotEmpty() && (addressesMatch(cleanAddr, np) || (np.length >= 4 && cleanAddr.startsWith(np, ignoreCase = true)))) ||
                    (nt.length >= 3 && nt.any { it.isLetter() } && normAddrText.replace(" ", "").contains(nt))
            }
        }
        if (blockSenderMatch != null) {
            return FilterDecision(true, 100, "مسدودشده توسط شما (${blockSenderMatch.pattern})", blockSenderMatch.action)
        }

        // 3. Explicit blocked keyword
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

        val phishingReason = isLikelyPhishing(address, cleanBody, isContact)
        if (phishingReason != null) {
            return FilterDecision(true, 96, phishingReason, defaultAction)
        }

        if (settings.protectOtpAndBank && OtpExtractor.isBankOrOtpMessage(body)) {
            return FilterDecision(false, 0, "پیامک بانکی یا رمز پویا", "NONE")
        }

        if (settings.filterProfile == "FORTRESS") {
            return FilterDecision(true, 92, "پروفایل دژ مستحکم (ناشناس / غیربانکی)", defaultAction)
        }

        var score = 0
        val reasons = mutableListOf<String>()

        val isAlphaSender = address.any { it.isLetter() }
        if (settings.ruleBlockAlphaSenders && isAlphaSender && !isContact) {
            score += 65
            reasons.add("فرستنده متنی/انگلیسی")
        }

        val isGentle = settings.filterProfile == "GENTLE"
        val hasAdPrefix = adPrefixes.any { cleanAddr.startsWith(it) }
        if (!isGentle && settings.blockAdPrefixes && hasAdPrefix) {
            score += 40
            reasons.add("سرشماره تبلیغاتی")
        }

        if (cancel11Regex.containsMatchIn(cleanBody) || collapsedBody.contains("لغو11")) {
            score += 55
            reasons.add("الگوی تبلیغاتی لغو۱۱")
        }

        val matchedKeywords = defaultAdKeywords.filter { kw ->
            val normKw = normalizeForAntiSpam(kw)
            cleanBody.contains(normKw) || (normKw.length >= 4 && collapsedBody.contains(normKw.replace(" ", "")))
        }
        if (matchedKeywords.isNotEmpty()) {
            score += (matchedKeywords.size * 30).coerceAtMost(75)
            reasons.add("کلمات تبلیغاتی (${matchedKeywords.first()})")
        }

        if (!isGentle && percentOffRegex.containsMatchIn(cleanBody)) {
            score += 22
            reasons.add("درصد تخفیف تبلیغاتی")
        }
        if (!isGentle && hasAdPrefix && phoneInBodyRegex.containsMatchIn(cleanBody)) {
            score += 20
            reasons.add("شماره تماس تبلیغاتی در متن")
        }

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

        if (settings.selfLearningEnabled && learnedTokens.isNotEmpty()) {
            val tokenMap = learnedTokens.associateBy { it.token }
            val msgTokens = extractTokens(body)
            var learnedDelta = 0
            val hitSpamWords = mutableListOf<String>()
            for (t in msgTokens) {
                val entry = tokenMap[t] ?: continue
                val net = entry.spamCount - entry.hamCount
                val isBigram = t.contains("_")
                if (net >= 2) {
                    learnedDelta += ((net * if (isBigram) 16 else 12)).coerceAtMost(34)
                    hitSpamWords.add(t.replace("_", " "))
                } else if (net == 1) {
                    learnedDelta += if (isBigram) 14 else 8
                    hitSpamWords.add(t.replace("_", " "))
                } else if (net <= -2) {
                    learnedDelta -= 18
                }
            }
            if (learnedDelta > 0) {
                score += learnedDelta.coerceAtMost(65)
                reasons.add("یادگیری هوشمند (${hitSpamWords.firstOrNull() ?: ""})")
            } else if (learnedDelta < 0) {
                score = (score + learnedDelta).coerceAtLeast(0)
            }
        }

        val threshold = if (isGentle) 70 else 58
        return if (score >= threshold) {
            FilterDecision(true, score.coerceAtMost(100), reasons.distinct().joinToString(" + "), defaultAction)
        } else {
            FilterDecision(false, score.coerceAtMost(100), if (reasons.isEmpty()) "عادی" else reasons.distinct().joinToString(" + "), "NONE")
        }
    }
}
