package ir.payamguard.sms.data

import android.content.Context
import java.util.Locale

fun defaultSystemLanguage(): String {
    val sysLang = Locale.getDefault().language.lowercase(Locale.ROOT)
    return if (sysLang == "fa" || sysLang == "prs") "fa" else "en"
}

data class AppSettings(
    val smartFilterEnabled: Boolean = true,
    val protectContacts: Boolean = true,
    val protectOtpAndBank: Boolean = true,
    val blockAdPrefixes: Boolean = true,
    val language: String = defaultSystemLanguage(),
    val themeMode: String = "DARK",          // "DARK", "AMOLED", "LIGHT", "SYSTEM"
    val accentColor: String = "PEACH",       // "PEACH", "EMERALD", "OCEAN", "VIOLET", "AMBER", "ROSE"
    val colorPalette: String = "DEFAULT",    // "DEFAULT" or any of the 20 curated palettes
    val fontFamily: String = "DEFAULT",
    val fontScale: Float = 1.0f,
    val chatFontScale: Float = 1.0f,
    val tabBarOpacity: Float = 0.94f,
    val tabBarStyle: String = "MINIMAL_PILL", // "MINIMAL_PILL", "GLASS_DUAL_DOCK", "FLIP_3D", "GLOW_TRAIL", "PARTICLE_GATHER", "ELASTIC_STRING", "SEESAW_TILT", "SLOT_REEL", "MAGNIFYING"
    val tabBarAutoCollapseOnScroll: Boolean = true,
    val tabBarGlassMonochrome: Boolean = true,
    val tabBarIconPack: String = "ADAPTIVE_MINIMAL", // "ADAPTIVE_MINIMAL", "BLUEPRINT", "METALLIC_GLASS", "GLASS", "DITHER", "OUTLINE", "SOLID", "DUOTONE", "STICKER", "CLAY"
    val inboxSortOrder: String = "RECENT",  // "RECENT", "CONTACTS_FIRST", "UNREAD_FIRST", "BANK_FIRST", "NAME_ASC"
    val pinnedOrderCsv: String = "",
    val glassMarbleEnabled: Boolean = false,
    val glassMarbleZoom: Float = 1.60f,
    val glassMarbleSizeDp: Float = 112f,
    // مرکز پاک‌سازی هوشمند و سطل زباله (آفلاین)
    val autoCleanOtpEnabled: Boolean = false,
    val autoCleanOtpHours: Int = 24,
    val autoCleanQuarantineDays: Int = 0, // 0 = Off, 7, 30
    val trashRetentionDays: Int = 30,     // 7, 30
    val cleanerProtectBank: Boolean = true,
    val cleanerProtectContacts: Boolean = true,
    val iconSizeDp: Float = 24f,
    val bubbleCornerDp: Float = 20f,
    val showInboxCardBorder: Boolean = false,
    val customAppTitle: String = "",
    // تنظیمات عدد پیام‌های خوانده‌نشده
    val unreadBadgeSizeSp: Float = 15f,
    val unreadBadgeColor: String = "PRIMARY", // "PRIMARY", "EMERALD", "OCEAN", "ROSE", "AMBER", "WHITE"
    // تاریخ شمسی / میلادی و کالیبراسیون
    val calendarType: String = if (defaultSystemLanguage() == "fa") "JALALI" else "GREGORIAN",
    val jalaliDayOffset: Int = 0,
    // پس‌زمینه پترن‌دار / عکس و رنگ بالن گفتگو
    val chatBgMode: String = "NONE",
    val customChatBgUri: String = "",
    val sentBubbleColor: String = "PEACH",
    val receivedBubbleColor: String = "DARK_SURFACE",
    // نوتیفیکیشن، پاسخ سریع، پاپ‌آپ و حباب‌ها
    val notificationsEnabled: Boolean = true,
    val notificationSound: Boolean = true,
    val notificationVibrate: Boolean = true,
    val notificationPrivacyHideBody: Boolean = false,
    val notificationShowOtpAction: Boolean = true,
    val notificationDirectReplyEnabled: Boolean = true,
    val popupOnIncomingSms: Boolean = true,
    val lockScreenNotifMode: String = "FULL", // "FULL", "SENDER_ONLY", "MINIMAL", "HIDDEN"
    val floatingBubbleIconEnabled: Boolean = false,
    val popupStyle: String = "SYSTEM_BANNER",     // "SYSTEM_BANNER", "MASCOT_ISLAND", "CLASSIC", "SHADE_ONLY"
    val popupMascotPosition: String = "TOP_CENTER", // "TOP_CENTER", "TOP_RIGHT", "TOP_LEFT", "FLOATING" 
    val notifFilterMode: String = "ALL",
    val bubblesMode: String = "ALL",
    // ژست‌های حرکتی، آرشیو و پیش‌نمایش لینک
    val swipeRightAction: String = "ARCHIVE",
    val swipeLeftAction: String = "BLOCK",
    val archiveOnTopPull: Boolean = true,
    val safeLinkPreviewEnabled: Boolean = true,
    val inboxPrivacyBlurPreview: Boolean = false,
    // تایپ صوتی و افکت‌های نوری
    val voiceTypingLanguage: String = if (defaultSystemLanguage() == "fa") "fa-IR" else "en-US",
    val voiceTypingAutoSpace: Boolean = true,
    val voiceOrbEnabled: Boolean = true,
    val voiceRingStyle: String = "RIBBON_RING",
    val voiceBeamVariant: String = "COLORFUL",
    val voicePositionEnabled: Boolean = true,
    val borderBeamEnabled: Boolean = true,
    val borderBeamVariant: String = "COLORFUL",
    val borderBeamStyle: String = "SWEEP",
    val innerGlowEnabled: Boolean = true,
    val innerGlowStyle: String = "AURORA",
    val botAvatarType: String = "CLOVER",
    // موتور هوشمند ضداسپم پیشرفته
    val filterProfile: String = "BALANCED",     // "GENTLE", "BALANCED", "FORTRESS"
    val defaultSpamAction: String = "QUARANTINE", // "QUARANTINE", "ARCHIVE", "DELETE"
    val ruleBlockUnknownLinks: Boolean = true,
    val ruleBlockAlphaSenders: Boolean = false,
    val selfLearningEnabled: Boolean = true,
    // افکت‌های صوتی رابط کاربری (آفلاین)
    val soundEffectsEnabled: Boolean = true,
    val soundEffectsVolume: Float = 0.7f,
    val soundSendReceiveEnabled: Boolean = true,
    val soundUiClicksEnabled: Boolean = true,
    val soundRespectSilentMode: Boolean = true,
    // حالت تایپ ماشین تحریر Platen (آفلاین)
    val platenTypeMode: Boolean = false,
    val platenLampOn: Boolean = true,
    val platenSoundsEnabled: Boolean = true,
    val platenMechanicalKeyboard: Boolean = false,
    // صفحه خوش‌آمدگویی موج‌دار اولین اجرا
    val hasSeenWelcomeIntro: Boolean = false,
    // تنظیمات پروفایل آفلاین و آواتار متحرک (الهام از VISI) + حالت خودکار هوشمند
    val profileAvatarEnabled: Boolean = true,
    val profileAvatarShowInHome: Boolean = true,
    val profileAvatarShowInDrawer: Boolean = true,
    val profileAvatarCharacter: String = "SPROUT",
    val profileAvatarFeeling: String = "CALM",
    val profileAvatarActivity: String = "IDLE",
    val profileAvatarColor: String = "PERIWINKLE",
    val profileDisplayName: String = "",
    val profileAvatarAutoMood: Boolean = false,
    val profileAvatarAutoMoodFromBank: Boolean = true,
    val profileAvatarAutoMoodFromChat: Boolean = true,
    // قفل برنامه و رمز عبور (آفلاین با هش SHA-256)
    val appLockEnabled: Boolean = false,
    val appLockPasscodeHash: String = "",
    val appLockSalt: String = "",
    val appLockBiometricEnabled: Boolean = false,
    val appLockTimeoutSeconds: Int = 0, // 0=Immediately, 30, 60, 300, -1=Restart only
    val appLockRecoveryQuestion: String = "",
    val appLockRecoveryAnswerHash: String = ""
)

class SettingsPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("payamguard_prefs_v5", Context.MODE_PRIVATE)

    fun load(): AppSettings {
        val sysLang = defaultSystemLanguage()
        val defaultCal = if (sysLang == "fa") "JALALI" else "GREGORIAN"
        val defaultVoice = if (sysLang == "fa") "fa-IR" else "en-US"
        var storedTabStyle = prefs.getString("tab_bar_style", "MINIMAL_PILL") ?: "MINIMAL_PILL"
        var storedTabIconPack = prefs.getString("tab_bar_icon_pack", "ADAPTIVE_MINIMAL") ?: "ADAPTIVE_MINIMAL"
        if (!prefs.getBoolean("tab_bar_v207_minimal_migrated", false)) {
            storedTabStyle = "MINIMAL_PILL"
            storedTabIconPack = "ADAPTIVE_MINIMAL"
            prefs.edit()
                .putString("tab_bar_style", storedTabStyle)
                .putString("tab_bar_icon_pack", storedTabIconPack)
                .putBoolean("tab_bar_v204_migrated", true)
                .putBoolean("tab_bar_icons_v206_migrated", true)
            .putBoolean("tab_bar_v207_minimal_migrated", true)
                .putBoolean("tab_bar_v207_minimal_migrated", true)
                .apply()
        }
        return AppSettings(
        smartFilterEnabled = prefs.getBoolean("smart_filter", true),
        protectContacts = prefs.getBoolean("protect_contacts", true),
        protectOtpAndBank = prefs.getBoolean("protect_otp", true),
        blockAdPrefixes = prefs.getBoolean("block_ad_prefixes", true),
        language = prefs.getString("language", sysLang) ?: sysLang,
        themeMode = prefs.getString("theme_mode", "DARK") ?: "DARK",
        accentColor = prefs.getString("accent_color", "PEACH") ?: "PEACH",
        colorPalette = prefs.getString("color_palette", "DEFAULT") ?: "DEFAULT",
        fontFamily = prefs.getString("font_family", "DEFAULT") ?: "DEFAULT",
        fontScale = prefs.getFloat("font_scale", 1.0f),
        chatFontScale = prefs.getFloat("chat_font_scale", 1.0f),
        tabBarOpacity = prefs.getFloat("tab_bar_opacity", 0.94f),
        tabBarStyle = storedTabStyle,
        tabBarAutoCollapseOnScroll = prefs.getBoolean("tab_bar_auto_collapse", true),
        tabBarGlassMonochrome = prefs.getBoolean("tab_bar_glass_monochrome", true),
        tabBarIconPack = storedTabIconPack,
        inboxSortOrder = prefs.getString("inbox_sort_order", "RECENT") ?: "RECENT",
        pinnedOrderCsv = prefs.getString("pinned_order_csv", "") ?: "",
        glassMarbleEnabled = prefs.getBoolean("glass_marble_enabled", false),
        glassMarbleZoom = prefs.getFloat("glass_marble_zoom", 1.60f),
        glassMarbleSizeDp = prefs.getFloat("glass_marble_size_dp", 112f),
        autoCleanOtpEnabled = prefs.getBoolean("cleaner_auto_otp", false),
        autoCleanOtpHours = prefs.getInt("cleaner_auto_otp_hours", 24),
        autoCleanQuarantineDays = prefs.getInt("cleaner_auto_quarantine_days", 0),
        trashRetentionDays = prefs.getInt("cleaner_trash_days", 30),
        cleanerProtectBank = prefs.getBoolean("cleaner_protect_bank", true),
        cleanerProtectContacts = prefs.getBoolean("cleaner_protect_contacts", true),
        iconSizeDp = prefs.getFloat("icon_size_dp", 24f),
        bubbleCornerDp = prefs.getFloat("bubble_corner_dp", 20f),
        showInboxCardBorder = prefs.getBoolean("show_inbox_card", false),
        customAppTitle = prefs.getString("custom_app_title", "") ?: "",
        unreadBadgeSizeSp = prefs.getFloat("unread_badge_size_sp", 15f),
        unreadBadgeColor = prefs.getString("unread_badge_color", "PRIMARY") ?: "PRIMARY",
        calendarType = prefs.getString("calendar_type", defaultCal) ?: defaultCal,
        jalaliDayOffset = prefs.getInt("jalali_offset", 0),
        chatBgMode = prefs.getString("chat_bg_mode_v2", "NONE") ?: "NONE",
        customChatBgUri = prefs.getString("custom_chat_bg_uri", "") ?: "",
        sentBubbleColor = prefs.getString("sent_bubble_color", "PEACH") ?: "PEACH",
        receivedBubbleColor = prefs.getString("received_bubble_color", "DARK_SURFACE") ?: "DARK_SURFACE",
        notificationsEnabled = prefs.getBoolean("notif_enabled", true),
        notificationSound = prefs.getBoolean("notif_sound", true),
        notificationVibrate = prefs.getBoolean("notif_vibrate", true),
        notificationPrivacyHideBody = prefs.getBoolean("notif_hide_body", false),
        notificationShowOtpAction = prefs.getBoolean("notif_otp_action", true),
        notificationDirectReplyEnabled = prefs.getBoolean("notif_direct_reply", true),
        popupOnIncomingSms = prefs.getBoolean("popup_incoming_sms", true),
        lockScreenNotifMode = prefs.getString("notif_lock_screen_mode", if (prefs.getBoolean("notif_hide_body", false)) "MINIMAL" else "FULL") ?: "FULL",
        floatingBubbleIconEnabled = prefs.getBoolean("floating_bubble_icon", false),
        popupStyle = prefs.getString("popup_style", if (prefs.getBoolean("popup_incoming_sms", true)) "CLASSIC" else "SYSTEM_BANNER") ?: "SYSTEM_BANNER",
        popupMascotPosition = prefs.getString("popup_mascot_position", "TOP_CENTER") ?: "TOP_CENTER",
        notifFilterMode = prefs.getString("notif_filter_mode", "ALL") ?: "ALL",
        bubblesMode = prefs.getString("bubbles_mode", "ALL") ?: "ALL",
        swipeRightAction = prefs.getString("swipe_right", "ARCHIVE") ?: "ARCHIVE",
        swipeLeftAction = prefs.getString("swipe_left", "BLOCK") ?: "BLOCK",
        archiveOnTopPull = prefs.getBoolean("archive_top_pull", true),
        safeLinkPreviewEnabled = prefs.getBoolean("safe_link_preview", true),
        inboxPrivacyBlurPreview = prefs.getBoolean("inbox_privacy_blur", false),
        voiceTypingLanguage = prefs.getString("voice_lang", defaultVoice) ?: defaultVoice,
        voiceTypingAutoSpace = prefs.getBoolean("voice_auto_space", true),
        voiceOrbEnabled = prefs.getBoolean("voice_orb_enabled", true),
        voiceRingStyle = prefs.getString("voice_ring_style", "RIBBON_RING") ?: "RIBBON_RING",
        voiceBeamVariant = prefs.getString("voice_beam_variant", "COLORFUL") ?: "COLORFUL",
        voicePositionEnabled = prefs.getBoolean("voice_pos_enabled", true),
        borderBeamEnabled = prefs.getBoolean("border_beam_enabled", true),
        borderBeamVariant = prefs.getString("border_beam_variant", "COLORFUL") ?: "COLORFUL",
        borderBeamStyle = prefs.getString("border_beam_style", "SWEEP") ?: "SWEEP",
        innerGlowEnabled = prefs.getBoolean("inner_glow_enabled", true),
        innerGlowStyle = prefs.getString("inner_glow_style", "AURORA") ?: "AURORA",
        botAvatarType = prefs.getString("bot_avatar_type", "CLOVER") ?: "CLOVER",
        filterProfile = prefs.getString("filter_profile", "BALANCED") ?: "BALANCED",
        defaultSpamAction = prefs.getString("default_spam_action", "QUARANTINE") ?: "QUARANTINE",
        ruleBlockUnknownLinks = prefs.getBoolean("rule_block_unknown_links", true),
        ruleBlockAlphaSenders = prefs.getBoolean("rule_block_alpha_senders", false),
        selfLearningEnabled = prefs.getBoolean("self_learning_enabled", true),
        soundEffectsEnabled = prefs.getBoolean("sound_fx_enabled", true),
        soundEffectsVolume = prefs.getFloat("sound_fx_volume", 0.7f),
        soundSendReceiveEnabled = prefs.getBoolean("sound_fx_send_recv", true),
        soundUiClicksEnabled = prefs.getBoolean("sound_fx_ui_clicks", true),
        soundRespectSilentMode = prefs.getBoolean("sound_fx_respect_silent", true),
        platenTypeMode = prefs.getBoolean("platen_type_mode", false),
        platenLampOn = prefs.getBoolean("platen_lamp_on", true),
        platenSoundsEnabled = prefs.getBoolean("platen_sounds_enabled", true),
        platenMechanicalKeyboard = prefs.getBoolean("platen_mechanical_keyboard", false),
        hasSeenWelcomeIntro = prefs.getBoolean("has_seen_welcome_intro", false),
        profileAvatarEnabled = prefs.getBoolean("profile_avatar_enabled", true),
        profileAvatarShowInHome = prefs.getBoolean("profile_avatar_show_home", true),
        profileAvatarShowInDrawer = prefs.getBoolean("profile_avatar_show_drawer", true),
        profileAvatarCharacter = prefs.getString("profile_avatar_character", "SPROUT") ?: "SPROUT",
        profileAvatarFeeling = prefs.getString("profile_avatar_feeling", "CALM") ?: "CALM",
        profileAvatarActivity = prefs.getString("profile_avatar_activity", "IDLE") ?: "IDLE",
        profileAvatarColor = prefs.getString("profile_avatar_color", "PERIWINKLE") ?: "PERIWINKLE",
        profileDisplayName = prefs.getString("profile_display_name", "") ?: "",
        profileAvatarAutoMood = prefs.getBoolean("profile_avatar_auto_mood", false),
        profileAvatarAutoMoodFromBank = prefs.getBoolean("profile_avatar_auto_mood_bank", true),
        profileAvatarAutoMoodFromChat = prefs.getBoolean("profile_avatar_auto_mood_chat", true),
        appLockEnabled = prefs.getBoolean("app_lock_enabled", false),
        appLockPasscodeHash = prefs.getString("app_lock_hash", "") ?: "",
        appLockSalt = prefs.getString("app_lock_salt", "") ?: "",
        appLockBiometricEnabled = prefs.getBoolean("app_lock_biometric", false),
        appLockTimeoutSeconds = prefs.getInt("app_lock_timeout_sec", 0),
        appLockRecoveryQuestion = prefs.getString("app_lock_rec_q", "") ?: "",
        appLockRecoveryAnswerHash = prefs.getString("app_lock_rec_a_hash", "") ?: ""
        )
    }

    fun save(s: AppSettings) {
        prefs.edit()
            .putBoolean("smart_filter", s.smartFilterEnabled)
            .putBoolean("protect_contacts", s.protectContacts)
            .putBoolean("protect_otp", s.protectOtpAndBank)
            .putBoolean("block_ad_prefixes", s.blockAdPrefixes)
            .putString("language", s.language)
            .putString("theme_mode", s.themeMode)
            .putString("accent_color", s.accentColor)
            .putString("color_palette", s.colorPalette)
            .putString("font_family", s.fontFamily)
            .putFloat("font_scale", s.fontScale)
            .putFloat("chat_font_scale", s.chatFontScale)
            .putFloat("tab_bar_opacity", s.tabBarOpacity)
            .putString("tab_bar_style", s.tabBarStyle)
            .putBoolean("tab_bar_auto_collapse", s.tabBarAutoCollapseOnScroll)
            .putBoolean("tab_bar_glass_monochrome", s.tabBarGlassMonochrome)
            .putBoolean("tab_bar_v204_migrated", true)
            .putString("tab_bar_icon_pack", s.tabBarIconPack)
            .putBoolean("tab_bar_icons_v206_migrated", true)
            .putString("inbox_sort_order", s.inboxSortOrder)
            .putString("pinned_order_csv", s.pinnedOrderCsv)
            .putBoolean("glass_marble_enabled", s.glassMarbleEnabled)
            .putFloat("glass_marble_zoom", s.glassMarbleZoom)
            .putFloat("glass_marble_size_dp", s.glassMarbleSizeDp)
            .putBoolean("cleaner_auto_otp", s.autoCleanOtpEnabled)
            .putInt("cleaner_auto_otp_hours", s.autoCleanOtpHours)
            .putInt("cleaner_auto_quarantine_days", s.autoCleanQuarantineDays)
            .putInt("cleaner_trash_days", s.trashRetentionDays)
            .putBoolean("cleaner_protect_bank", s.cleanerProtectBank)
            .putBoolean("cleaner_protect_contacts", s.cleanerProtectContacts)
            .putFloat("icon_size_dp", s.iconSizeDp)
            .putFloat("bubble_corner_dp", s.bubbleCornerDp)
            .putBoolean("show_inbox_card", s.showInboxCardBorder)
            .putString("custom_app_title", s.customAppTitle)
            .putFloat("unread_badge_size_sp", s.unreadBadgeSizeSp)
            .putString("unread_badge_color", s.unreadBadgeColor)
            .putString("calendar_type", s.calendarType)
            .putInt("jalali_offset", s.jalaliDayOffset)
            .putString("chat_bg_mode_v2", s.chatBgMode)
            .putString("custom_chat_bg_uri", s.customChatBgUri)
            .putString("sent_bubble_color", s.sentBubbleColor)
            .putString("received_bubble_color", s.receivedBubbleColor)
            .putBoolean("notif_enabled", s.notificationsEnabled)
            .putBoolean("notif_sound", s.notificationSound)
            .putBoolean("notif_vibrate", s.notificationVibrate)
            .putBoolean("notif_hide_body", s.notificationPrivacyHideBody)
            .putBoolean("notif_otp_action", s.notificationShowOtpAction)
            .putBoolean("notif_direct_reply", s.notificationDirectReplyEnabled)
            .putBoolean("popup_incoming_sms", s.popupOnIncomingSms)
            .putString("notif_lock_screen_mode", s.lockScreenNotifMode)
            .putBoolean("floating_bubble_icon", s.floatingBubbleIconEnabled)
            .putString("popup_style", s.popupStyle)
            .putString("popup_mascot_position", s.popupMascotPosition)
            .putString("notif_filter_mode", s.notifFilterMode)
            .putString("bubbles_mode", s.bubblesMode)
            .putString("swipe_right", s.swipeRightAction)
            .putString("swipe_left", s.swipeLeftAction)
            .putBoolean("archive_top_pull", s.archiveOnTopPull)
            .putBoolean("safe_link_preview", s.safeLinkPreviewEnabled)
            .putBoolean("inbox_privacy_blur", s.inboxPrivacyBlurPreview)
            .putString("voice_lang", s.voiceTypingLanguage)
            .putBoolean("voice_auto_space", s.voiceTypingAutoSpace)
            .putBoolean("voice_orb_enabled", s.voiceOrbEnabled)
            .putString("voice_ring_style", s.voiceRingStyle)
            .putString("voice_beam_variant", s.voiceBeamVariant)
            .putBoolean("voice_pos_enabled", s.voicePositionEnabled)
            .putBoolean("border_beam_enabled", s.borderBeamEnabled)
            .putString("border_beam_variant", s.borderBeamVariant)
            .putString("border_beam_style", s.borderBeamStyle)
            .putBoolean("inner_glow_enabled", s.innerGlowEnabled)
            .putString("inner_glow_style", s.innerGlowStyle)
            .putString("bot_avatar_type", s.botAvatarType)
            .putString("filter_profile", s.filterProfile)
            .putString("default_spam_action", s.defaultSpamAction)
            .putBoolean("rule_block_unknown_links", s.ruleBlockUnknownLinks)
            .putBoolean("rule_block_alpha_senders", s.ruleBlockAlphaSenders)
            .putBoolean("self_learning_enabled", s.selfLearningEnabled)
            .putBoolean("sound_fx_enabled", s.soundEffectsEnabled)
            .putFloat("sound_fx_volume", s.soundEffectsVolume)
            .putBoolean("sound_fx_send_recv", s.soundSendReceiveEnabled)
            .putBoolean("sound_fx_ui_clicks", s.soundUiClicksEnabled)
            .putBoolean("sound_fx_respect_silent", s.soundRespectSilentMode)
            .putBoolean("platen_type_mode", s.platenTypeMode)
            .putBoolean("platen_lamp_on", s.platenLampOn)
            .putBoolean("platen_sounds_enabled", s.platenSoundsEnabled)
            .putBoolean("platen_mechanical_keyboard", s.platenMechanicalKeyboard)
            .putBoolean("has_seen_welcome_intro", s.hasSeenWelcomeIntro)
            .putBoolean("profile_avatar_enabled", s.profileAvatarEnabled)
            .putBoolean("profile_avatar_show_home", s.profileAvatarShowInHome)
            .putBoolean("profile_avatar_show_drawer", s.profileAvatarShowInDrawer)
            .putString("profile_avatar_character", s.profileAvatarCharacter)
            .putString("profile_avatar_feeling", s.profileAvatarFeeling)
            .putString("profile_avatar_activity", s.profileAvatarActivity)
            .putString("profile_avatar_color", s.profileAvatarColor)
            .putString("profile_display_name", s.profileDisplayName)
            .putBoolean("profile_avatar_auto_mood", s.profileAvatarAutoMood)
            .putBoolean("profile_avatar_auto_mood_bank", s.profileAvatarAutoMoodFromBank)
            .putBoolean("profile_avatar_auto_mood_chat", s.profileAvatarAutoMoodFromChat)
            .putBoolean("app_lock_enabled", s.appLockEnabled)
            .putString("app_lock_hash", s.appLockPasscodeHash)
            .putString("app_lock_salt", s.appLockSalt)
            .putBoolean("app_lock_biometric", s.appLockBiometricEnabled)
            .putInt("app_lock_timeout_sec", s.appLockTimeoutSeconds)
            .putString("app_lock_rec_q", s.appLockRecoveryQuestion)
            .putString("app_lock_rec_a_hash", s.appLockRecoveryAnswerHash)
            .apply()
    }
}
