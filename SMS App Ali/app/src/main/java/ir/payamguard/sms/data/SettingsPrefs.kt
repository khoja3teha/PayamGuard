package ir.payamguard.sms.data

import android.content.Context

data class AppSettings(
    val smartFilterEnabled: Boolean = true,
    val protectContacts: Boolean = true,
    val protectOtpAndBank: Boolean = true,
    val blockAdPrefixes: Boolean = true,
    val language: String = "fa",
    val themeMode: String = "DARK",
    val accentColor: String = "EMERALD",
    val fontFamily: String = "DEFAULT",
    val fontScale: Float = 1.0f,
    val iconSizeDp: Float = 24f,
    val bubbleCornerDp: Float = 16f,
    val customAppTitle: String = "",
    val notificationsEnabled: Boolean = true,
    val notificationSound: Boolean = true,
    val notificationVibrate: Boolean = true,
    val notificationPrivacyHideBody: Boolean = false,
    val notificationShowOtpAction: Boolean = true,
    val bubblesMode: String = "SELECTED",
    val swipeRightAction: String = "PIN",
    val swipeLeftAction: String = "BLOCK",
    val safeLinkPreviewEnabled: Boolean = true,
    val inboxPrivacyBlurPreview: Boolean = false
)

class SettingsPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("payamguard_prefs_v3", Context.MODE_PRIVATE)

    fun load(): AppSettings = AppSettings(
        smartFilterEnabled = prefs.getBoolean("smart_filter", true),
        protectContacts = prefs.getBoolean("protect_contacts", true),
        protectOtpAndBank = prefs.getBoolean("protect_otp", true),
        blockAdPrefixes = prefs.getBoolean("block_ad_prefixes", true),
        language = prefs.getString("language", "fa") ?: "fa",
        themeMode = prefs.getString("theme_mode", "DARK") ?: "DARK",
        accentColor = prefs.getString("accent_color", "EMERALD") ?: "EMERALD",
        fontFamily = prefs.getString("font_family", "DEFAULT") ?: "DEFAULT",
        fontScale = prefs.getFloat("font_scale", 1.0f),
        iconSizeDp = prefs.getFloat("icon_size_dp", 24f),
        bubbleCornerDp = prefs.getFloat("bubble_corner_dp", 16f),
        customAppTitle = prefs.getString("custom_app_title", "") ?: "",
        notificationsEnabled = prefs.getBoolean("notif_enabled", true),
        notificationSound = prefs.getBoolean("notif_sound", true),
        notificationVibrate = prefs.getBoolean("notif_vibrate", true),
        notificationPrivacyHideBody = prefs.getBoolean("notif_hide_body", false),
        notificationShowOtpAction = prefs.getBoolean("notif_otp_action", true),
        bubblesMode = prefs.getString("bubbles_mode", "SELECTED") ?: "SELECTED",
        swipeRightAction = prefs.getString("swipe_right", "PIN") ?: "PIN",
        swipeLeftAction = prefs.getString("swipe_left", "BLOCK") ?: "BLOCK",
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
            .putString("custom_app_title", s.customAppTitle)
            .putBoolean("notif_enabled", s.notificationsEnabled)
            .putBoolean("notif_sound", s.notificationSound)
            .putBoolean("notif_vibrate", s.notificationVibrate)
            .putBoolean("notif_hide_body", s.notificationPrivacyHideBody)
            .putBoolean("notif_otp_action", s.notificationShowOtpAction)
            .putString("bubbles_mode", s.bubblesMode)
            .putString("swipe_right", s.swipeRightAction)
            .putString("swipe_left", s.swipeLeftAction)
            .putBoolean("safe_link_preview", s.safeLinkPreviewEnabled)
            .putBoolean("inbox_privacy_blur", s.inboxPrivacyBlurPreview)
            .apply()
    }
}
