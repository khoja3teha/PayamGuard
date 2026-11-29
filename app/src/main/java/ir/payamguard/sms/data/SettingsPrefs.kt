package ir.payamguard.sms.data

import android.content.Context

data class AppSettings(
    val smartFilterEnabled: Boolean = true,
    val protectContacts: Boolean = true,
    val protectOtpAndBank: Boolean = true,
    val blockAdPrefixes: Boolean = true,
    val language: String = "fa",
    val themeMode: String = "DARK",          // "DARK", "AMOLED", "LIGHT", "SYSTEM"
    val accentColor: String = "PEACH",         // "PEACH", "EMERALD", "OCEAN", "VIOLET", "AMBER", "ROSE"
    val fontFamily: String = "DEFAULT",
    val fontScale: Float = 1.0f,
    val iconSizeDp: Float = 24f,
    val bubbleCornerDp: Float = 18f,
    val showInboxCardBorder: Boolean = true, // گزینه حذف کادر پیام در صفحه اصلی
    val customAppTitle: String = "",
    // تاریخ شمسی / میلادی و کالیبراسیون
    val calendarType: String = "JALALI",     // "JALALI", "GREGORIAN"
    val jalaliDayOffset: Int = 0,           // کالیبراسیون روز تاریخ شمسی (-3 .. +3)
    // پس‌زمینه و رنگ بالن گفتگو
    val chatBgMode: String = "DEFAULT",      // "DEFAULT", "PLAIN", "CUSTOM_IMAGE"
    val customChatBgUri: String = "",
    val sentBubbleColor: String = "PEACH",   // "PEACH", "EMERALD", "OCEAN", "VIOLET", "ROSE"
    val receivedBubbleColor: String = "DARK_SURFACE", // "DARK_SURFACE", "SLATE", "WARM_GRAY"
    // نوتیفیکیشن و حباب‌ها
    val notificationsEnabled: Boolean = true,
    val notificationSound: Boolean = true,
    val notificationVibrate: Boolean = true,
    val notificationPrivacyHideBody: Boolean = false,
    val notificationShowOtpAction: Boolean = true,
    val notifFilterMode: String = "ALL",     // "ALL", "BANK_ONLY", "SELECTED_CONTACTS", "NONE"
    val bubblesMode: String = "SELECTED",    // "ALL", "SELECTED", "NONE"
    // ژست‌های حرکتی، آرشیو و پیش‌نمایش لینک
    val swipeRightAction: String = "ARCHIVE",// "ARCHIVE", "PIN", "BLOCK", "MARK_READ", "NONE"
    val swipeLeftAction: String = "BLOCK",   // "ARCHIVE", "PIN", "BLOCK", "MARK_READ", "NONE"
    val archiveOnTopPull: Boolean = true,    // نمایش پوشه آرشیو با کشیدن لیست به پایین
    val safeLinkPreviewEnabled: Boolean = true,
    val inboxPrivacyBlurPreview: Boolean = false
)

class SettingsPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("payamguard_prefs_v4", Context.MODE_PRIVATE)

    fun load(): AppSettings = AppSettings(
        smartFilterEnabled = prefs.getBoolean("smart_filter", true),
        protectContacts = prefs.getBoolean("protect_contacts", true),
        protectOtpAndBank = prefs.getBoolean("protect_otp", true),
        blockAdPrefixes = prefs.getBoolean("block_ad_prefixes", true),
        language = prefs.getString("language", "fa") ?: "fa",
        themeMode = prefs.getString("theme_mode", "DARK") ?: "DARK",
        accentColor = prefs.getString("accent_color", "PEACH") ?: "PEACH",
        fontFamily = prefs.getString("font_family", "DEFAULT") ?: "DEFAULT",
        fontScale = prefs.getFloat("font_scale", 1.0f),
        iconSizeDp = prefs.getFloat("icon_size_dp", 24f),
        bubbleCornerDp = prefs.getFloat("bubble_corner_dp", 18f),
        showInboxCardBorder = prefs.getBoolean("show_inbox_card", true),
        customAppTitle = prefs.getString("custom_app_title", "") ?: "",
        calendarType = prefs.getString("calendar_type", "JALALI") ?: "JALALI",
        jalaliDayOffset = prefs.getInt("jalali_offset", 0),
        chatBgMode = prefs.getString("chat_bg_mode", "DEFAULT") ?: "DEFAULT",
        customChatBgUri = prefs.getString("custom_chat_bg_uri", "") ?: "",
        sentBubbleColor = prefs.getString("sent_bubble_color", "PEACH") ?: "PEACH",
        receivedBubbleColor = prefs.getString("received_bubble_color", "DARK_SURFACE") ?: "DARK_SURFACE",
        notificationsEnabled = prefs.getBoolean("notif_enabled", true),
        notificationSound = prefs.getBoolean("notif_sound", true),
        notificationVibrate = prefs.getBoolean("notif_vibrate", true),
        notificationPrivacyHideBody = prefs.getBoolean("notif_hide_body", false),
        notificationShowOtpAction = prefs.getBoolean("notif_otp_action", true),
        notifFilterMode = prefs.getString("notif_filter_mode", "ALL") ?: "ALL",
        bubblesMode = prefs.getString("bubbles_mode", "SELECTED") ?: "SELECTED",
        swipeRightAction = prefs.getString("swipe_right", "ARCHIVE") ?: "ARCHIVE",
        swipeLeftAction = prefs.getString("swipe_left", "BLOCK") ?: "BLOCK",
        archiveOnTopPull = prefs.getBoolean("archive_top_pull", true),
        safeLinkPreviewEnabled = prefs.getBoolean("safe_link_preview", true),
        inboxPrivacyBlurPreview = prefs.getBoolean("inbox_privacy_blur", false)
    )

    fun save(s: AppSettings) {
        prefs.edit()
            .putBoolean("smart_filter", s.smartFilterEnabled)
            .putBoolean("protect_contacts", s.protectContacts)
            .putBoolean("protect_otp", s.protectOtpAndBank)
            .putBoolean("block_ad_prefixes", s.blockAdPrefixes)
            .putString("language", s.language)
            .putString("theme_mode", s.themeMode)
            .putString("accent_color", s.accentColor)
            .putString("font_family", s.fontFamily)
            .putFloat("font_scale", s.fontScale)
            .putFloat("icon_size_dp", s.iconSizeDp)
            .putFloat("bubble_corner_dp", s.bubbleCornerDp)
            .putBoolean("show_inbox_card", s.showInboxCardBorder)
            .putString("custom_app_title", s.customAppTitle)
            .putString("calendar_type", s.calendarType)
            .putInt("jalali_offset", s.jalaliDayOffset)
            .putString("chat_bg_mode", s.chatBgMode)
            .putString("custom_chat_bg_uri", s.customChatBgUri)
            .putString("sent_bubble_color", s.sentBubbleColor)
            .putString("received_bubble_color", s.receivedBubbleColor)
            .putBoolean("notif_enabled", s.notificationsEnabled)
            .putBoolean("notif_sound", s.notificationSound)
            .putBoolean("notif_vibrate", s.notificationVibrate)
            .putBoolean("notif_hide_body", s.notificationPrivacyHideBody)
            .putBoolean("notif_otp_action", s.notificationShowOtpAction)
            .putString("notif_filter_mode", s.notifFilterMode)
            .putString("bubbles_mode", s.bubblesMode)
            .putString("swipe_right", s.swipeRightAction)
            .putString("swipe_left", s.swipeLeftAction)
            .putBoolean("archive_top_pull", s.archiveOnTopPull)
            .putBoolean("safe_link_preview", s.safeLinkPreviewEnabled)
            .putBoolean("inbox_privacy_blur", s.inboxPrivacyBlurPreview)
            .apply()
    }
}
