package ir.payamguard.sms.domain

import android.provider.Telephony
import ir.payamguard.sms.sms.DeviceContactsHelper
import ir.payamguard.sms.sms.SmsItem

object SmartCleanerEngine {

    enum class CleanerCategory(
        val id: String,
        val titleFa: String,
        val titleEn: String,
        val descFa: String,
        val descEn: String
    ) {
        EXPIRED_OTP("OTP", "رمزهای پویا و کد تایید منقضی", "Expired OTP & Verification Codes", "کدهای ورود و رمز یک‌بارمصرف که زمان اعتبارشان گذشته است", "Login & dynamic verification codes past their useful window"),
        PROMO_ADS("PROMO", "تبلیغات و سرشماره‌های مزاحم", "Promotions & Ad Shortcodes", "پیامک‌های تبلیغاتی، لغو۱۱، تخفیف، جشنواره و اپراتورها", "Promotional offers, unsubscribe ads, and marketing shortcodes"),
        UNKNOWN_OLD("UNKNOWN", "شماره‌های ناشناس قدیمی", "Old Unknown Senders", "پیام از شماره‌های ذخیره نشده (غیربانکی) قدیمی‌تر از ۷ روز", "Non-bank messages from unsaved numbers older than 7 days"),
        OLD_MESSAGES("OLD", "پیام‌های قدیمی بر اساس تاریخ", "Old Messages by Age", "پیامک‌های قدیمی‌تر از بازه زمانی انتخاب‌شده شما", "Messages older than your selected retention threshold"),
        FAILED_SMS("FAILED", "پیامک‌های ارسال‌نشده (ناموفق)", "Failed Outgoing SMS", "پیام‌هایی که ارسال آن‌ها با خطا مواجه شده است", "Outgoing messages that failed to send"),
        KEYWORD_MATCH("KEYWORD", "نتایج کلیدواژه دلخواه", "Keyword Matches", "تمام پیام‌های حاوی کلمه یا عبارت واردشده", "All messages containing your custom search phrase")
    }

    data class SafeGuards(
        val protectStarred: Boolean = true,
        val protectPinned: Boolean = true,
        val protectBankTransactions: Boolean = true,
        val protectSavedContacts: Boolean = true
    )

    data class CleanerCandidate(
        val sms: SmsItem,
        val displayName: String,
        val category: CleanerCategory,
        val normalizedAddress: String,
        val isFromContact: Boolean,
        val isBankTransaction: Boolean
    )

    data class CleanerScanReport(
        val scannedTotal: Int = 0,
        val protectedSkipped: Int = 0,
        val expiredOtps: List<CleanerCandidate> = emptyList(),
        val promoAds: List<CleanerCandidate> = emptyList(),
        val unknownOld: List<CleanerCandidate> = emptyList(),
        val oldMessages: List<CleanerCandidate> = emptyList(),
        val failedSms: List<CleanerCandidate> = emptyList(),
        val keywordMatches: List<CleanerCandidate> = emptyList(),
        val scannedAt: Long = System.currentTimeMillis()
    ) {
        val uniqueQuickCleanCount: Int
            get() = (expiredOtps.map { it.sms.id } + promoAds.map { it.sms.id } + failedSms.map { it.sms.id })
                .toSet().size

        fun itemsFor(category: CleanerCategory): List<CleanerCandidate> = when (category) {
            CleanerCategory.EXPIRED_OTP -> expiredOtps
            CleanerCategory.PROMO_ADS -> promoAds
            CleanerCategory.UNKNOWN_OLD -> unknownOld
            CleanerCategory.OLD_MESSAGES -> oldMessages
            CleanerCategory.FAILED_SMS -> failedSms
            CleanerCategory.KEYWORD_MATCH -> keywordMatches
        }
    }

    private val promoSignals = listOf(
        "لغو11", "لغو 11", "لغو ارسال", "لغو پیامک", "تخفیف", "جشنواره", "قرعه کشی", "قرعه‌کشی",
        "کد تخفیف", "فروش ویژه", "فروش فوق العاده", "کمپین", "باشگاه مشتریان", "بسته اینترنت",
        "شارژ شگفت", "همراه اول", "ایرانسل", "رایتل", "شاتل", "پیشنهاد ویژه", "پیشنهاد شگفت",
        "جایزه", "برنده شوید", "عضویت", "تبلیغ", "unsubscribe", "promo", "discount", "offer"
    )

    private val bankTransactionSignals = listOf(
        "برداشت", "واریز", "مانده", "موجودی", "بستانکار", "بدهکار", "انتقال وجه", "کارت به کارت",
        "حقوق", "پاداش", "قسط", "شبا", "تراکنش", "حساب", "ریال", "تومان"
    )

    private fun isBankTransactionNotPureOtp(body: String): Boolean {
        val lower = OtpExtractor.normalizeDigits(body).lowercase()
        val hasOtp = OtpExtractor.extractOtp(body) != null
        val txHits = bankTransactionSignals.count { lower.contains(it) }
        return if (hasOtp) txHits >= 3 else txHits >= 2
    }

    private fun isPromoMessage(address: String, body: String): Boolean {
        val lower = OtpExtractor.normalizeDigits(body).lowercase()
        if (promoSignals.any { lower.contains(it) }) return true
        val digitsOnly = address.filter { it.isDigit() }
        val adPrefix = digitsOnly.startsWith("985000") || digitsOnly.startsWith("5000") ||
            digitsOnly.startsWith("983000") || digitsOnly.startsWith("3000") ||
            digitsOnly.startsWith("981000") || digitsOnly.startsWith("1000") ||
            digitsOnly.startsWith("982000") || digitsOnly.startsWith("2000")
        return adPrefix && !OtpExtractor.isBankOrOtpMessage(body)
    }

    fun scan(
        allMessages: List<SmsItem>,
        starredKeys: Set<String>,
        pinnedNormalizedAddresses: Set<String>,
        safeGuards: SafeGuards,
        otpExpiryHours: Int = 24,
        oldDaysThreshold: Int = 90,
        customKeyword: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): CleanerScanReport {
        val otpCutoffMs = nowMillis - otpExpiryHours.coerceAtLeast(1) * 3_600_000L
        val oldCutoffMs = nowMillis - oldDaysThreshold.coerceAtLeast(7) * 86_400_000L
        val unknownOldCutoffMs = nowMillis - 7L * 86_400_000L
        val trimmedKeyword = customKeyword.trim()

        val expiredOtps = mutableListOf<CleanerCandidate>()
        val promoAds = mutableListOf<CleanerCandidate>()
        val unknownOld = mutableListOf<CleanerCandidate>()
        val oldMessages = mutableListOf<CleanerCandidate>()
        val failedSms = mutableListOf<CleanerCandidate>()
        val keywordMatches = mutableListOf<CleanerCandidate>()
        var protectedCount = 0

        for (msg in allMessages) {
            val norm = SpamFilterEngine.normalizePhone(msg.address)
            val starKey = "${norm}_${msg.id}_${msg.date}"
            val isStarred = starKey in starredKeys
            val isPinned = norm in pinnedNormalizedAddresses

            if ((safeGuards.protectStarred && isStarred) || (safeGuards.protectPinned && isPinned)) {
                protectedCount++
                continue
            }

            val cachedContact = DeviceContactsHelper.getCachedName(norm)
            val isFromContact = cachedContact != null
            val displayName = cachedContact ?: msg.address.ifBlank { "Unknown" }
            val isBankTx = isBankTransactionNotPureOtp(msg.body)
            val hasOtp = OtpExtractor.extractOtp(msg.body) != null
            val isFailed = msg.type == Telephony.Sms.MESSAGE_TYPE_FAILED || msg.status == Telephony.Sms.STATUS_FAILED

            if (isFailed) failedSms.add(CleanerCandidate(msg, displayName, CleanerCategory.FAILED_SMS, norm, isFromContact, isBankTx))
            if (hasOtp && msg.date <= otpCutoffMs && (!safeGuards.protectBankTransactions || !isBankTx)) {
                expiredOtps.add(CleanerCandidate(msg, displayName, CleanerCategory.EXPIRED_OTP, norm, isFromContact, isBankTx))
            }
            if (isPromoMessage(msg.address, msg.body) &&
                (!safeGuards.protectSavedContacts || !isFromContact) &&
                (!safeGuards.protectBankTransactions || !isBankTx) && !hasOtp
            ) {
                promoAds.add(CleanerCandidate(msg, displayName, CleanerCategory.PROMO_ADS, norm, isFromContact, isBankTx))
            }
            if (!isFromContact && !isBankTx && msg.date <= unknownOldCutoffMs && msg.type == Telephony.Sms.MESSAGE_TYPE_INBOX) {
                unknownOld.add(CleanerCandidate(msg, displayName, CleanerCategory.UNKNOWN_OLD, norm, isFromContact, isBankTx))
            }
            if (msg.date <= oldCutoffMs &&
                (!safeGuards.protectBankTransactions || !isBankTx) &&
                (!safeGuards.protectSavedContacts || !isFromContact)
            ) {
                oldMessages.add(CleanerCandidate(msg, displayName, CleanerCategory.OLD_MESSAGES, norm, isFromContact, isBankTx))
            }
            if (trimmedKeyword.isNotEmpty() &&
                (msg.body.contains(trimmedKeyword, ignoreCase = true) ||
                    displayName.contains(trimmedKeyword, ignoreCase = true) ||
                    msg.address.contains(trimmedKeyword, ignoreCase = true))
            ) {
                keywordMatches.add(CleanerCandidate(msg, displayName, CleanerCategory.KEYWORD_MATCH, norm, isFromContact, isBankTx))
            }
        }

        return CleanerScanReport(
            scannedTotal = allMessages.size,
            protectedSkipped = protectedCount,
            expiredOtps = expiredOtps,
            promoAds = promoAds,
            unknownOld = unknownOld,
            oldMessages = oldMessages,
            failedSms = failedSms,
            keywordMatches = keywordMatches,
            scannedAt = nowMillis
        )
    }
}
