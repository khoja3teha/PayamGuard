package ir.payamguard.sms.domain

object OtpExtractor {
    private val otpKeywords = listOf(
        "رمز", "کد", "پویا", "تایید", "تأیید", "احراز", "ورود", "یکبار", "یک‌بار",
        "otp", "code", "verify", "verification", "passcode", "pin", "auth"
    )

    private val bankKeywords = listOf(
        "برداشت", "واریز", "مانده", "موجودی", "حساب", "کارت", "بانک", "تراکنش", "شبا", "ریال", "تومان", "بام", "همراه"
    )

    fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun extractOtp(body: String): String? {
        val normalized = normalizeDigits(body)
        val lower = normalized.lowercase()
        if (otpKeywords.none { lower.contains(it) }) return null
        val regex = Regex("(?<!\\d)(\\d{4,8})(?!\\d)")
        return regex.findAll(normalized)
            .map { it.groupValues[1] }
            .firstOrNull { it !in listOf("1403", "1404", "1405", "1406", "2025", "2026", "2027") }
    }

    fun isBankOrOtpMessage(body: String): Boolean {
        if (extractOtp(body) != null) return true
        val lower = normalizeDigits(body).lowercase()
        return bankKeywords.count { lower.contains(it) } >= 2
    }
}
