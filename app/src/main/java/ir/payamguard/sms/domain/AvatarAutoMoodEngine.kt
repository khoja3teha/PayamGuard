package ir.payamguard.sms.domain

import android.provider.Telephony
import ir.payamguard.sms.sms.SmsItem
import kotlin.math.exp

/**
 * 100% Offline Smart Mood & Activity Engine for the VISI Profile Avatar.
 * Reads only the user's recent non-spam local SMS messages (Iranian bank transactions + personal chats)
 * on-device with zero internet access, weighting newer messages higher to pick the best Feeling & Activity.
 */
object AvatarAutoMoodEngine {

    data class AutoMoodResult(
        val feelingId: String,
        val activityId: String,
        val reasonFa: String,
        val reasonEn: String,
        val sourceTag: String, // "BANK", "CHAT", "ACTIVITY", "DEFAULT"
        val updatedAt: Long = System.currentTimeMillis()
    )

    private val promoIgnoreKeywords = listOf(
        "لغو11", "لغو 11", "لغو ارسال", "تخفیف ویژه", "جشنواره", "قرعه کشی", "قرعه‌کشی",
        "کد تخفیف", "فروش فوق العاده", "فروش ویژه", "تبلیغ", "عضویت در باشگاه", "کمپین",
        "شارژ شگفت انگیز", "بسته اینترنت", "همراه اول", "ایرانسل", "رایتل", "unsubscribe"
    )

    private val bankSalaryKeywords = listOf(
        "حقوق", "پاداش", "عیدی", "مزایا", "دستمزد", "یارانه", "سود سهام", "سود سپرده", "salary", "bonus"
    )
    private val bankDepositKeywords = listOf(
        "واریز", "بستانکار", "افزایش موجودی", "برگشت وجه", "بازگشت مبلغ", "دریافت وجه", "واریزی",
        "deposit", "credited", "credit"
    )
    private val bankAlertKeywords = listOf(
        "موجودی ناکافی", "ناکافی", "جریمه", "تخلف", "معوق", "سررسید", "قسط", "بدهی",
        "مسدود", "ناموفق", "اخطار", "مالیات", "قبض برق", "قبض گاز", "قبض آب", "insufficient", "overdue"
    )
    private val bankWithdrawalKeywords = listOf(
        "برداشت", "کسر از حساب", "بدهکار", "انتقال وجه", "کارت به کارت", "خرید اینترنتی", "پرداخت قبض",
        "خرید", "debit", "withdrawn"
    )

    private val warmKeywords = listOf(
        "❤️", "❤", "😍", "🥰", "😘", "💕", "💖", "💗", "🌹", "🫶", "🤗",
        "عزیزم", "عشقم", "فدات", "قربونت", "دورت بگردم", "دوستت دارم", "دوست دارم",
        "مرسی", "ممنون", "ممنونم", "سپاس", "دمت گرم", "لطف کردی", "خوش گذشت",
        "دلم تنگ", "جات خالی", "جای تو خالی", "مهربون", "عزیز دلم", "جونم",
        "love you", "thank you", "thanks", "miss you", "sweet"
    )
    private val delightedKeywords = listOf(
        "😂", "🤣", "🎉", "🥳", "🎊", "😁", "😄", "🙌", "✨", "🏆", "🔥", "🤩",
        "مبارک", "تبریک", "ایول", "عالیه", "عالی بود", "آفرین", "هورا", "خداروشکر", "خدا رو شکر",
        "خبر خوب", "قبول شدم", "برنده", "خوشحالم", "دمش گرم", "به به", "چه خوب", "فوق العاده",
        "awesome", "congrats", "congratulations", "happy", "yay", "woohoo", "great news"
    )
    private val angryKeywords = listOf(
        "😡", "🤬", "😤", "💢", "👎",
        "عصبانی", "اعصابم", "کلافه", "شورشو", "مسخره", "افتضاح", "گند زد", "لج",
        "ول کن", "بس کن", "چرت", "لعنت", "خسته شدم از دست", "شکايت", "شکایت", "بدقول",
        "angry", "furious", "annoyed", "hate", "terrible", "wtf"
    )
    private val deflatedKeywords = listOf(
        "😔", "😞", "😢", "😭", "😩", "😫", "💔", "🥀", "😪",
        "خستم", "خسته ام", "خسته‌ام", "حوصله ندارم", "بی حوصله", "بی‌حوصله",
        "دلم گرفته", "ناراحتم", "ناراحت", "ببخشید", "متاسفم", "متأسفم",
        "حالم خوب نیست", "مریضم", "سختمه", "داغونم", "افسرده", "تنهام", "درد دارم",
        "tired", "exhausted", "sad", "sorry", "depressed", "rough day"
    )
    private val startledKeywords = listOf(
        "😱", "😳", "🤯", "‼️", "⁉️", "🚨",
        "یا خدا", "واای", "وای نه", "جدی میگی", "شوخی میکنی", "باورم نمیشه",
        "فوری", "اورژانسی", "تصادف", "خطر", "هشدار امنیتی", "ورود مشکوک",
        "omg", "what?!", "urgent", "emergency", "shocked", "alert"
    )
    private val curiousKeywords = listOf(
        "🤔", "🧐", "❓", "؟",
        "کجایی", "چیکار", "چطور", "چرا", "کی میای", "چی شد", "خبر داری",
        "میدونی", "راستی", "به نظرت", "کو ببینم", "عکسم", "کدوم",
        "how ", "where ", "why ", "what happened", "curious"
    )
    private val unsureKeywords = listOf(
        "😕", "🫤", "😬", "🤷",
        "نمیدونم", "نمی‌دونم", "شاید", "مطمئن نیستم", "فکر کنم", "احتمالا", "احتمالاً",
        "ببینیم چی میشه", "فعلا نه", "فعلاً نه", "تردید", "شک دارم",
        "not sure", "maybe", "idk", "dunno", "unsure"
    )

    private fun isPromotionalNoise(body: String): Boolean {
        val lower = OtpExtractor.normalizeDigits(body).lowercase()
        return promoIgnoreKeywords.any { lower.contains(it) }
    }

    private fun extractLargestMoneyAmount(normalizedBody: String): Long {
        val cleaned = normalizedBody.replace(",", "").replace("،", "")
        val regex = Regex("(?<!\\d)(\\d{5,12})(?!\\d)")
        var maxVal = 0L
        for (m in regex.findAll(cleaned)) {
            val v = m.groupValues[1].toLongOrNull() ?: continue
            if (m.groupValues[1].length >= 11) continue
            if (v > maxVal) maxVal = v
        }
        return maxVal
    }

    fun analyze(
        recentMessages: List<SmsItem>,
        blockedAddresses: Set<String> = emptySet(),
        unreadTotal: Int = 0,
        includeBank: Boolean = true,
        includeChats: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): AutoMoodResult {
        if (!includeBank && !includeChats) {
            return AutoMoodResult(
                feelingId = "CALM",
                activityId = if (unreadTotal > 0) "LISTEN" else "IDLE",
                reasonFa = "حالت آرام (منبع تحلیل انتخاب نشده)",
                reasonEn = "Calm (no analysis source enabled)",
                sourceTag = "DEFAULT",
                updatedAt = nowMillis
            )
        }

        val maxAgeMs = 48L * 3_600_000L
        val filtered = recentMessages
            .asSequence()
            .filter { it.body.isNotBlank() }
            .filter { nowMillis - it.date <= maxAgeMs }
            .filter { SpamFilterEngine.normalizePhone(it.address) !in blockedAddresses }
            .filter { !isPromotionalNoise(it.body) }
            .take(18)
            .toList()

        if (filtered.isEmpty()) {
            val act = if (unreadTotal > 0) "LISTEN" else "IDLE"
            return AutoMoodResult(
                feelingId = "CALM",
                activityId = act,
                reasonFa = if (unreadTotal > 0) "در انتظار خواندن پیام‌ها" else "صندوق ورودی آرام و خلوت",
                reasonEn = if (unreadTotal > 0) "Listening for unread messages" else "Calm & quiet inbox",
                sourceTag = "DEFAULT",
                updatedAt = nowMillis
            )
        }

        val scores = mutableMapOf(
            "DELIGHTED" to 0.0,
            "WARM" to 0.0,
            "ANGRY" to 0.0,
            "DEFLATED" to 0.0,
            "STARTLED" to 0.0,
            "CURIOUS" to 0.0,
            "UNSURE" to 0.0
        )
        val topReasonFa = mutableMapOf<String, String>()
        val topReasonEn = mutableMapOf<String, String>()
        val topSource = mutableMapOf<String, String>()
        val topBestWeight = mutableMapOf<String, Double>()

        fun addScore(feeling: String, pts: Double, rFa: String, rEn: String, src: String) {
            if (pts <= 0.0) return
            scores[feeling] = (scores[feeling] ?: 0.0) + pts
            if (pts > (topBestWeight[feeling] ?: -1.0)) {
                topBestWeight[feeling] = pts
                topReasonFa[feeling] = rFa
                topReasonEn[feeling] = rEn
                topSource[feeling] = src
            }
        }

        var recentOtpOrBankWork = false

        for ((idx, msg) in filtered.withIndex()) {
            val ageHours = ((nowMillis - msg.date).coerceAtLeast(0L)).toDouble() / 3_600_000.0
            val recencyWeight = (exp(-ageHours / 9.0) + 0.22) * (1.0 / (1.0 + idx * 0.22))
            val normalized = OtpExtractor.normalizeDigits(msg.body)
            val lower = normalized.lowercase()
            val isBank = OtpExtractor.isBankOrOtpMessage(msg.body)

            if (isBank) {
                if (!includeBank) continue
                val hasOtp = OtpExtractor.extractOtp(msg.body) != null
                if (hasOtp && ageHours <= 0.35) {
                    recentOtpOrBankWork = true
                }

                val hasSalary = bankSalaryKeywords.any { lower.contains(it) }
                val hasDeposit = bankDepositKeywords.any { lower.contains(it) }
                val hasAlert = bankAlertKeywords.any { lower.contains(it) }
                val hasWithdraw = bankWithdrawalKeywords.any { lower.contains(it) }
                val amount = extractLargestMoneyAmount(normalized)

                when {
                    hasSalary -> {
                        addScore("DELIGHTED", recencyWeight * 5.2, "واریز حقوق / پاداش بانکی", "Salary or bonus credited", "BANK")
                    }
                    hasDeposit && !hasWithdraw -> {
                        val boost = if (amount >= 10_000_000L) 4.4 else 3.4
                        addScore("DELIGHTED", recencyWeight * boost, "واریز بانکی به حساب", "Bank deposit received", "BANK")
                    }
                    hasAlert -> {
                        val isSevere = lower.contains("ناکافی") || lower.contains("مسدود") || lower.contains("جریمه")
                        if (isSevere) {
                            addScore("STARTLED", recencyWeight * 3.8, "هشدار مهم بانکی", "Important bank alert", "BANK")
                        } else {
                            addScore("DEFLATED", recencyWeight * 3.0, "یادآور قسط یا قبض", "Bill or installment notice", "BANK")
                        }
                    }
                    hasWithdraw -> {
                        if (ageHours <= 0.5) recentOtpOrBankWork = true
                        if (amount >= 20_000_000L) {
                            addScore("STARTLED", recencyWeight * 3.2, "برداشت سنگین از حساب", "Large bank withdrawal", "BANK")
                        } else {
                            addScore("UNSURE", recencyWeight * 1.5, "تراکنش برداشت بانکی", "Bank withdrawal activity", "BANK")
                        }
                    }
                }
            } else {
                if (!includeChats) continue
                val warmHits = warmKeywords.count { lower.contains(it) }
                val delightHits = delightedKeywords.count { lower.contains(it) }
                val angryHits = angryKeywords.count { lower.contains(it) }
                val deflatedHits = deflatedKeywords.count { lower.contains(it) }
                val startledHits = startledKeywords.count { lower.contains(it) }
                val curiousHits = curiousKeywords.count { lower.contains(it) }
                val unsureHits = unsureKeywords.count { lower.contains(it) }

                if (warmHits > 0) addScore("WARM", recencyWeight * (2.2 + (warmHits - 1) * 0.7), "گفتگوی صمیمی و گرم", "Warm personal chat", "CHAT")
                if (delightHits > 0) addScore("DELIGHTED", recencyWeight * (2.3 + (delightHits - 1) * 0.7), "حال‌وهوای شاد گفتگو", "Cheerful chat vibes", "CHAT")
                if (angryHits > 0) addScore("ANGRY", recencyWeight * (2.5 + (angryHits - 1) * 0.8), "پیام‌های پرتنش اخیر", "Tense recent messages", "CHAT")
                if (deflatedHits > 0) addScore("DEFLATED", recencyWeight * (2.2 + (deflatedHits - 1) * 0.7), "خستگی یا دلتنگی در چت", "Tired or low-energy chat", "CHAT")
                if (startledHits > 0) addScore("STARTLED", recencyWeight * (2.4 + (startledHits - 1) * 0.7), "پیام فوری یا غافلگیرکننده", "Surprising or urgent chat", "CHAT")
                if (curiousHits > 0) addScore("CURIOUS", recencyWeight * (1.4 + (curiousHits - 1) * 0.5), "گفتگوی پرسشگرانه", "Curious conversation", "CHAT")
                if (unsureHits > 0) addScore("UNSURE", recencyWeight * (1.5 + (unsureHits - 1) * 0.5), "تردید در پیام‌های اخیر", "Uncertain tone in chat", "CHAT")
            }
        }

        val bestEntry = scores.maxByOrNull { it.value }
        val winningFeeling = if (bestEntry != null && bestEntry.value >= 0.85) bestEntry.key else "CALM"

        val newest = filtered.first()
        val newestAgeMin = ((nowMillis - newest.date).coerceAtLeast(0L)) / 60_000L
        val winningActivity = when {
            recentOtpOrBankWork -> "WORK"
            unreadTotal > 0 || (!newest.read && newest.type == Telephony.Sms.MESSAGE_TYPE_INBOX && newestAgeMin <= 120L) -> "LISTEN"
            newest.type == Telephony.Sms.MESSAGE_TYPE_SENT && newestAgeMin <= 15L -> "SPEAK"
            (winningFeeling == "CURIOUS" || winningFeeling == "UNSURE") && newestAgeMin <= 45L -> "THINK"
            else -> "IDLE"
        }

        val reasonFa = if (winningFeeling == "CALM") {
            when (winningActivity) {
                "WORK" -> "در حال انجام کار بانکی / رمز پویا"
                "LISTEN" -> "دریافت پیام جدید خوانده‌نشده"
                "SPEAK" -> "تازه پیام ارسال کرده‌اید"
                else -> "حال‌وهوای آرام و عادی"
            }
        } else {
            topReasonFa[winningFeeling] ?: "تحلیل هوشمند پیام‌های اخیر"
        }

        val reasonEn = if (winningFeeling == "CALM") {
            when (winningActivity) {
                "WORK" -> "Handling OTP / bank code"
                "LISTEN" -> "New unread message waiting"
                "SPEAK" -> "Recently sent a message"
                else -> "Calm & balanced mood"
            }
        } else {
            topReasonEn[winningFeeling] ?: "Detected from recent messages"
        }

        val src = if (winningFeeling == "CALM") {
            if (winningActivity == "WORK") "BANK" else "ACTIVITY"
        } else {
            topSource[winningFeeling] ?: "CHAT"
        }

        return AutoMoodResult(
            feelingId = winningFeeling,
            activityId = winningActivity,
            reasonFa = reasonFa,
            reasonEn = reasonEn,
            sourceTag = src,
            updatedAt = nowMillis
        )
    }
}
