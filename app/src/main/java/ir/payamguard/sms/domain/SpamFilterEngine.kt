package ir.payamguard.sms.domain

import ir.payamguard.sms.data.AppSettings
import ir.payamguard.sms.data.FilterRuleEntity

data class FilterDecision(
    val isSpam: Boolean,
    val score: Int,
    val reason: String
)

object SpamFilterEngine {

    private val defaultAdKeywords = listOf(
        "لغو11", "لغو 11", "لغو۱۱", "لغو ۱۱", "لغو=11", "لغو=۱۱",
        "تخفیف ویژه", "فروش ویژه", "جشنواره", "قرعه کشی", "قرعه‌کشی",
        "وام فوری", "بدون ضامن", "کسب درآمد", "درآمد میلیونی",
        "ثبت نام رایگان", "ثبت‌نام رایگان", "کلیک کنید", "همین حالا خرید",
        "تبلیغات", "پیشنهاد ویژه", "ارسال رایگان", "کد تخفیف",
        "شارژ رایگان", "بسته هدیه", "برنده شدید", "جایزه نقدی"
    )

    private val adPrefixes = listOf(
        "981000", "982000", "983000", "985000", "989000",
        "+981000", "+982000", "+983000", "+985000", "+989000",
        "1000", "2000", "3000", "5000", "9000"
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

    fun evaluate(
        address: String,
        body: String,
        isContact: Boolean,
        rules: List<FilterRuleEntity>,
        settings: AppSettings
    ): FilterDecision {
        val cleanAddr = normalizePhone(address)
        val cleanBody = OtpExtractor.normalizeDigits(body).lowercase()

        val allowMatch = rules.firstOrNull {
            it.type == "ALLOW_SENDER" &&
                (normalizePhone(it.pattern).equals(cleanAddr, ignoreCase = true) ||
                    cleanAddr.contains(normalizePhone(it.pattern), ignoreCase = true))
        }
        if (allowMatch != null) return FilterDecision(false, 0, "در لیست سفید")

        val blockSenderMatch = rules.firstOrNull {
            it.type == "BLOCK_SENDER" &&
                (normalizePhone(it.pattern).equals(cleanAddr, ignoreCase = true) ||
                    cleanAddr.startsWith(normalizePhone(it.pattern), ignoreCase = true))
        }
        if (blockSenderMatch != null) {
            return FilterDecision(true, 100, "مسدودشده توسط شما (${blockSenderMatch.pattern})")
        }

        val blockKeywordMatch = rules.firstOrNull {
            it.type == "BLOCK_KEYWORD" &&
                cleanBody.contains(OtpExtractor.normalizeDigits(it.pattern).lowercase())
        }
        if (blockKeywordMatch != null) {
            return FilterDecision(true, 95, "کلمه کلیدی مسدود: ${blockKeywordMatch.pattern}")
        }

        if (!settings.smartFilterEnabled) return FilterDecision(false, 0, "فیلتر هوشمند خاموش")
        if (settings.protectContacts && isContact) return FilterDecision(false, 0, "مخاطب ذخیره‌شده")
        if (settings.protectOtpAndBank && OtpExtractor.isBankOrOtpMessage(body)) {
            return FilterDecision(false, 0, "پیامک بانکی یا رمز پویا")
        }

        var score = 0
        val reasons = mutableListOf<String>()

        if (settings.blockAdPrefixes && adPrefixes.any { cleanAddr.startsWith(it) }) {
            score += 45
            reasons.add("سرشماره تبلیغاتی")
        }

        val matchedKeywords = defaultAdKeywords.filter { cleanBody.contains(it) }
        if (matchedKeywords.isNotEmpty()) {
            score += (matchedKeywords.size * 35).coerceAtMost(70)
            reasons.add("کلمات تبلیغاتی (${matchedKeywords.first()})")
        }

        if (LinkParser.extractFirstLink(body) != null && !isContact) {
            score += 30
            reasons.add("حاوی لینک تبلیغاتی")
        }

        if (address.any { it.isLetter() } && matchedKeywords.isNotEmpty()) {
            score += 20
            reasons.add("فرستنده متنی تبلیغاتی")
        }

        return if (score >= 60) {
            FilterDecision(true, score.coerceAtMost(100), reasons.joinToString(" + "))
        } else {
            FilterDecision(false, score, "عادی")
        }
    }
}
