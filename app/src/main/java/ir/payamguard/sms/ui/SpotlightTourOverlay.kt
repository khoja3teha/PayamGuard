package ir.payamguard.sms.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkChatUnread
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * Interactive 22-step Spotlight Coach-Mark Tour for Amessages.
 * Highlights the target button/feature sharply while the rest of the screen stays blurred,
 * and positions a callout balloon with a pointer arrow right beside the highlighted element.
 * Every step provides both "Next" (بعدی) and "Finish" (اتمام) controls.
 */
data class SpotlightTourStep(
    val id: String,
    val anchorKey: String?,          // Live UI anchor key if on the Home screen, null for feature-card spotlight
    val categoryFa: String,
    val categoryEn: String,
    val titleFa: String,
    val titleEn: String,
    val descFa: String,
    val descEn: String,
    val icon: ImageVector,
    val accent: Color,
    val spotlightChipFa: String,
    val spotlightChipEn: String
)

private val SPOTLIGHT_STEPS = listOf(
    SpotlightTourStep(
        id = "welcome",
        anchorKey = null,
        categoryFa = "شروع تور",
        categoryEn = "Welcome",
        titleFa = "به Amessages خوش آمدید",
        titleEn = "Welcome to Amessages",
        descFa = "یک پیام‌رسان پیامکی کاملاً آفلاین، سریع و زیبا. در ۲۲ مرحله کوتاه همه امکانات کلیدی برنامه را با نمایش مستقیم هر دکمه به شما معرفی می‌کنیم.",
        descEn = "A 100% offline, fast, and expressive SMS messenger. Across 22 short steps, we'll spotlight every core button and feature in the app.",
        icon = Icons.AutoMirrored.Rounded.Message,
        accent = Color(0xFF6366F1),
        spotlightChipFa = "تور تعاملی ۲۲ مرحله‌ای",
        spotlightChipEn = "22-Step Interactive Tour"
    ),
    SpotlightTourStep(
        id = "profile_menu",
        anchorKey = "profile_avatar",
        categoryFa = "منوی کاربری",
        categoryEn = "Profile Menu",
        titleFa = "پروفایل و منوی کشویی",
        titleEn = "Profile & Slide-In Menu",
        descFa = "با لمس آیکون پروفایل در بالای صفحه، منوی کشویی باز می‌شود؛ از آنجا به آمار، قوانین ضداسپم، کارت‌های بانکی، تنظیمات، راهنما و تغییر سریع تم دسترسی دارید.",
        descEn = "Tap your profile avatar at the top to open the slide-in drawer for Stats, Smart Rules, My Cards, Settings, Guide, and instant theme switching.",
        icon = Icons.Rounded.Person,
        accent = Color(0xFF34D399),
        spotlightChipFa = "منوی پروفایل",
        spotlightChipEn = "Profile Menu"
    ),
    SpotlightTourStep(
        id = "search",
        anchorKey = "search_btn",
        categoryFa = "جستجو",
        categoryEn = "Search",
        titleFa = "جستجوی فوری و آفلاین",
        titleEn = "Instant Offline Search",
        descFa = "دکمه ذره‌بین در بالای صفحه به شما اجازه می‌دهد در لحظه بین تمام پیام‌ها، شماره‌ها و مخاطبین جستجو کنید بدون آنکه هیچ داده‌ای از گوشی خارج شود.",
        descEn = "Tap the search button at the top to instantly search across all conversations, numbers, and contacts — completely on-device.",
        icon = Icons.Rounded.Search,
        accent = Color(0xFF38BDF8),
        spotlightChipFa = "جستجوی سریع",
        spotlightChipEn = "Quick Search"
    ),
    SpotlightTourStep(
        id = "eye_ai",
        anchorKey = "eye_tracker",
        categoryFa = "دستیار هوشمند",
        categoryEn = "Smart Assistant",
        titleFa = "آیکون دستیار هوشمند آفلاین",
        titleEn = "Offline Smart Assistant Icon",
        descFa = "این آیکون تعاملی مسیر دسترسی به قابلیت‌های هوشمند آفلاین برنامه است که به مرور دسته‌بندی و مدیریت پیامک‌ها را برایتان ساده‌تر می‌کند.",
        descEn = "This interactive icon is your gateway to Amessages' offline smart tools for effortless message organization.",
        icon = Icons.Rounded.AutoAwesome,
        accent = Color(0xFFA78BFA),
        spotlightChipFa = "دستیار آفلاین",
        spotlightChipEn = "Offline Assistant"
    ),
    SpotlightTourStep(
        id = "compose_fab",
        anchorKey = "fab_compose",
        categoryFa = "ارسال پیام",
        categoryEn = "Compose",
        titleFa = "دکمه شروع گفتگوی جدید",
        titleEn = "Start a New Conversation",
        descFa = "با زدن این دکمه شناور می‌توانید سریعاً مخاطب یا شماره جدیدی انتخاب کنید و پیامک تازه یا پیام گروهی بفرستید.",
        descEn = "Tap this floating button anytime to pick a contact or enter a number and start a new SMS conversation.",
        icon = Icons.Rounded.Edit,
        accent = Color(0xFFF59E0B),
        spotlightChipFa = "پیام جدید",
        spotlightChipEn = "New Message"
    ),
    SpotlightTourStep(
        id = "dock_all",
        anchorKey = "dock_bar",
        categoryFa = "نوار ذره‌بینی پایین",
        categoryEn = "Magnifying Dock",
        titleFa = "نوار پایین با افکت بزرگ‌نمایی",
        titleEn = "Magnifying Glass Bottom Dock",
        descFa = "انگشت خود را روی نوار پایین بکشید تا آیکون‌ها مثل لنز بزرگ شوند! تب اول همه گفتگوهای اصلی شما را یکجا نمایش می‌دهد.",
        descEn = "Slide your finger across the bottom dock to see icons magnify smoothly! The first tab shows all your active conversations.",
        icon = Icons.Rounded.ChatBubble,
        accent = Color(0xFF60A5FA),
        spotlightChipFa = "تب همه پیام‌ها",
        spotlightChipEn = "All Messages Tab"
    ),
    SpotlightTourStep(
        id = "dock_unread",
        anchorKey = "dock_bar",
        categoryFa = "فیلتر سریع",
        categoryEn = "Quick Filter",
        titleFa = "تب پیام‌های خوانده‌نشده",
        titleEn = "Unread Messages Tab",
        descFa = "تب دوم فقط گفتگوهایی را فیلتر می‌کند که هنوز نخوانده‌اید تا هیچ پیام مهمی در شلوغی صندوق ورودی گم نشود.",
        descEn = "The second dock tab filters only your unread threads so important texts never get buried.",
        icon = Icons.Rounded.MarkChatUnread,
        accent = Color(0xFF38BDF8),
        spotlightChipFa = "تب خوانده‌نشده",
        spotlightChipEn = "Unread Tab"
    ),
    SpotlightTourStep(
        id = "dock_starred",
        anchorKey = "dock_bar",
        categoryFa = "نشان‌شده‌ها",
        categoryEn = "Bookmarks",
        titleFa = "تب پیام‌های ستاره‌دار",
        titleEn = "Starred Messages Tab",
        descFa = "با آیکون ستاره در نوار پایین، به همه پیام‌های مهمی که در گفتگوها ستاره‌دار کرده‌اید یکجا دسترسی دارید و می‌توانید مستقیم به همان چت بروید.",
        descEn = "The Star tab gathers every message you've starred across chats in one quick hub with one-tap copy and jump-to-chat.",
        icon = Icons.Rounded.Star,
        accent = Color(0xFFFBBF24),
        spotlightChipFa = "پیام‌های ستاره‌دار",
        spotlightChipEn = "Starred Tab"
    ),
    SpotlightTourStep(
        id = "dock_spam",
        anchorKey = "dock_bar",
        categoryFa = "قرنطینه هرزنامه",
        categoryEn = "Spam Shield",
        titleFa = "تب اسپم و قرنطینه",
        titleEn = "Spam & Quarantine Tab",
        descFa = "پیامک‌های تبلیغاتی و مشکوک به‌صورت خودکار اینجا قرنطینه می‌شوند؛ هر زمان بخواهید می‌توانید آن‌ها را بازگردانی یا یکجا پاک کنید.",
        descEn = "Promotional and suspicious SMS are automatically quarantined here — restore any message or clear all with a tap.",
        icon = Icons.Rounded.Shield,
        accent = Color(0xFFF43F5E),
        spotlightChipFa = "قرنطینه اسپم",
        spotlightChipEn = "Spam Quarantine"
    ),
    SpotlightTourStep(
        id = "dock_archive",
        anchorKey = "dock_bar",
        categoryFa = "بایگانی",
        categoryEn = "Archive",
        titleFa = "تب آرشیو گفتگوها",
        titleEn = "Archived Threads Tab",
        descFa = "گفتگوهایی را که نمی‌خواهید حذف شوند اما فعلاً نیاز ندارید، آرشیو کنید تا صندوق اصلی خلوت بماند و از اینجا همیشه در دسترس باشند.",
        descEn = "Keep your main inbox clean by archiving finished threads — they stay safely organized in the Archive tab.",
        icon = Icons.Rounded.Archive,
        accent = Color(0xFF10B981),
        spotlightChipFa = "پوشه آرشیو",
        spotlightChipEn = "Archive Tab"
    ),
    SpotlightTourStep(
        id = "swipe_gestures",
        anchorKey = null,
        categoryFa = "ژست‌های حرکتی",
        categoryEn = "Swipe Gestures",
        titleFa = "سوایپ چپ و راست روی گفتگوها",
        titleEn = "Left & Right Conversation Swipes",
        descFa = "در لیست گفتگوها هر مکالمه را به چپ یا راست بکشید تا سریعاً آرشیو، مسدود، بی‌صدا یا حذف شود. عملکرد هر جهت در تنظیمات قابل شخصی‌سازی است.",
        descEn = "Swipe any conversation left or right to instantly archive, block, mute, or delete it. Customize both directions in Settings.",
        icon = Icons.Rounded.Swipe,
        accent = Color(0xFF2DD4BF),
        spotlightChipFa = "سوایپ هوشمند",
        spotlightChipEn = "Smart Swipes"
    ),
    SpotlightTourStep(
        id = "chat_bubbles",
        anchorKey = null,
        categoryFa = "صفحه گفتگو",
        categoryEn = "Expressive Chat",
        titleFa = "حباب‌های گروهی و طراحی مدرن چت",
        titleEn = "Grouped Expressive Chat Bubbles",
        descFa = "پیام‌های پشت‌سرهم به‌صورت خودکار با گوشه‌های نرم گروه‌بندی می‌شوند و کدهای تایید (OTP) با دکمه کپی فوری نمایش داده می‌شوند.",
        descEn = "Consecutive messages group smoothly with expressive pill corners, and OTP codes surface instant copy pills.",
        icon = Icons.Rounded.ChatBubble,
        accent = Color(0xFFF97316),
        spotlightChipFa = "گفتگوی مدرن",
        spotlightChipEn = "Modern Chat UI"
    ),
    SpotlightTourStep(
        id = "long_press_blur",
        anchorKey = null,
        categoryFa = "منوی پیام",
        categoryEn = "Message Actions",
        titleFa = "لمس طولانی بلوری و رنگ حباب‌ها",
        titleEn = "Blurred Long-Press Menu & Colors",
        descFa = "روی هر پیام لمس طولانی کنید تا بقیه صفحه بلوری شود و منوی شناور برای فوروارد، کپی، ستاره‌دار کردن، حذف و تغییر رنگ حباب گفتگو باز شود.",
        descEn = "Long-press any bubble to blur the rest of the chat and reveal Forward, Copy, Star, Delete, and instant Bubble Color swatches.",
        icon = Icons.Rounded.Palette,
        accent = Color(0xFFEC4899),
        spotlightChipFa = "لمس طولانی + رنگ حباب",
        spotlightChipEn = "Blur Menu & Colors"
    ),
    SpotlightTourStep(
        id = "stickers_panel",
        anchorKey = null,
        categoryFa = "اموجی و استیکر",
        categoryEn = "Stickers & Emoji",
        titleFa = "پنل کامل اموجی، استیکر و کائوموجی",
        titleEn = "Offline Emoji, Stickers & Kaomoji",
        descFa = "از آیکون لبخند کنار کادر پیام، به پنل ۴ تبی اموجی، استیکر، کائوموجی و پاسخ‌های سریع با جستجوی لحظه‌ای و لیست اخیراً استفاده‌شده دسترسی دارید.",
        descEn = "Tap the smiley icon in chat for a 4-tab offline panel of Emoji, Stickers, Kaomoji, and Quick Replies with live search.",
        icon = Icons.Rounded.EmojiEmotions,
        accent = Color(0xFFF59E0B),
        spotlightChipFa = "پنل استیکر و اموجی",
        spotlightChipEn = "Sticker & Emoji Panel"
    ),
    SpotlightTourStep(
        id = "voice_typing",
        anchorKey = null,
        categoryFa = "تایپ صوتی",
        categoryEn = "Voice Typing",
        titleFa = "حالت تایپ صوتی با حلقه نوری شیشه‌ای",
        titleEn = "Voice Typing & Glass Voice Ring",
        descFa = "دکمه میکروفون کنار کادر پیام، تایپ صوتی هوشمند فارسی و انگلیسی را با انیمیشن حلقه نوری واکنش‌گرا به صدا و اصلاح خودکار متن باز می‌کند.",
        descEn = "Tap the mic button to launch translucent Voice Mode with a voice-reactive glass ring and automatic Persian/English text cleanup.",
        icon = Icons.Rounded.Mic,
        accent = Color(0xFF818CF8),
        spotlightChipFa = "تایپ صوتی هوشمند",
        spotlightChipEn = "Smart Voice Mode"
    ),
    SpotlightTourStep(
        id = "bank_cards_vault",
        anchorKey = null,
        categoryFa = "کارت‌های بانکی",
        categoryEn = "My Bank Cards",
        titleFa = "خزانه آفلاین کارت‌های بانکی شما",
        titleEn = "Offline Bank Cards Vault",
        descFa = "از منوی پروفایل وارد «کارت‌های بانکی» شوید و نام بانک، شماره کارت، شماره حساب و شبا را کاملاً آفلاین ذخیره کنید تا همیشه همراهتان باشد.",
        descEn = "Open My Cards from the side menu to securely store bank names, card numbers, account numbers, and IBANs completely offline.",
        icon = Icons.Rounded.CreditCard,
        accent = Color(0xFF10B981),
        spotlightChipFa = "مدیریت کارت‌ها",
        spotlightChipEn = "My Cards Vault"
    ),
    SpotlightTourStep(
        id = "card_extractor",
        anchorKey = null,
        categoryFa = "ارسال سریع کارت",
        categoryEn = "Quick Card Share",
        titleFa = "استخراج کارت در چت و کپی تک‌لمسی",
        titleEn = "In-Chat Card Picker & 1-Tap Copy",
        descFa = "داخل چت از دکمه «+» گزینه کارت را بزنید، فیلدهای دلخواه را تیک بزنید و استخراج کنید؛ شماره‌ها طوری ارسال می‌شوند که با یک لمس کپی شوند.",
        descEn = "In chat, tap '+' → Cards, check only the fields you want (Card/IBAN/Account), and insert them in a 1-tap copyable format.",
        icon = Icons.Rounded.ContentCopy,
        accent = Color(0xFF06B6D4),
        spotlightChipFa = "استخراج و کپی کارت",
        spotlightChipEn = "Extract & 1-Tap Copy"
    ),
    SpotlightTourStep(
        id = "smart_rules",
        anchorKey = null,
        categoryFa = "قوانین هوشمند",
        categoryEn = "Smart Rules",
        titleFa = "سپرهای ضداسپم و تستر زنده قوانین",
        titleEn = "Anti-Spam Shields & Live Tester",
        descFa = "در بخش قوانین (Rules) می‌توانید سطح محافظت، فیلتر لینک‌های ناشناس، قوانین سفارشی و تستر زنده را مدیریت کنید تا پیامک‌های مزاحم مسدود شوند.",
        descEn = "Manage protection profiles, unknown-link shields, custom keyword/sender rules, and test sample messages live in the Smart Rules dashboard.",
        icon = Icons.Rounded.Rule,
        accent = Color(0xFFEF4444),
        spotlightChipFa = "داشبورد قوانین",
        spotlightChipEn = "Smart Rules Center"
    ),
    SpotlightTourStep(
        id = "floating_popup",
        anchorKey = null,
        categoryFa = "پاسخ سریع شناور",
        categoryEn = "Floating Popup",
        titleFa = "پاپ‌آپ و آیکون شناور روی برنامه‌های دیگر",
        titleEn = "Floating Quick-Reply & Chat-Head",
        descFa = "وقتی خارج از برنامه (مثلاً حین تماشای فیلم) پیامک می‌آید، با پاپ‌آپ یا آیکون شناور می‌توانید همان‌جا بدون خروج از فیلم پاسخ دهید.",
        descEn = "Reply to incoming SMS right over videos or games via a non-intrusive floating popup card or draggable chat-head icon.",
        icon = Icons.Rounded.PictureInPictureAlt,
        accent = Color(0xFF3B82F6),
        spotlightChipFa = "پاپ‌آپ و حباب شناور",
        spotlightChipEn = "Floating Quick-Reply"
    ),
    SpotlightTourStep(
        id = "app_lock",
        anchorKey = null,
        categoryFa = "امنیت ورود",
        categoryEn = "App Lock",
        titleFa = "قفل برنامه با رمز عبور و بیومتریک",
        titleEn = "Passcode & Biometric App Lock",
        descFa = "از تنظیمات ← قفل برنامه می‌توانید رمز ۴ رقمی، اثر انگشت/تشخیص چهره، زمان قفل خودکار و سوال بازیابی برای محافظت از پیامک‌ها فعال کنید.",
        descEn = "Enable a 4-digit passcode, biometric unlock, auto-lock timer, and offline recovery question in Settings → App Lock.",
        icon = Icons.Rounded.Lock,
        accent = Color(0xFF8B5CF6),
        spotlightChipFa = "قفل و رمز عبور",
        spotlightChipEn = "Passcode & Biometric"
    ),
    SpotlightTourStep(
        id = "sound_effects",
        anchorKey = null,
        categoryFa = "بازخورد صوتی",
        categoryEn = "Sound Effects",
        titleFa = "افکت‌های صوتی ظریف و قابل تنظیم",
        titleEn = "Subtle Configurable Sound Effects",
        descFa = "برای ارسال پیام، لمس دکمه‌ها و صفحه‌کلید رمز افکت‌های صوتی نرم طراحی شده است؛ از تنظیمات ← افکت‌های صوتی می‌توانید میزان صدا یا هر بخش را خاموش کنید.",
        descEn = "Enjoy gentle tactile sounds for sending messages, taps, and keypad entry — customize volume or toggle each category in Settings → Sound Effects.",
        icon = Icons.Rounded.VolumeUp,
        accent = Color(0xFF14B8A6),
        spotlightChipFa = "افکت‌های صوتی",
        spotlightChipEn = "UI Sound Effects"
    ),
    SpotlightTourStep(
        id = "offline_stats",
        anchorKey = null,
        categoryFa = "آمار و حریم خصوصی",
        categoryEn = "100% Offline",
        titleFa = "آمار پیامک‌ها و تضمین ۱۰۰٪ آفلاین",
        titleEn = "SMS Analytics & 100% Offline Guarantee",
        descFa = "Amessages هیچ مجوز اینترنتی ندارد! تمام آمار، کارت‌ها، رمزها و پیام‌های شما فقط روی دستگاه خودتان پردازش و نگهداری می‌شوند.",
        descEn = "Amessages has ZERO internet permission! All your messages, stats, cards, and passcode stay 100% private on your device.",
        icon = Icons.Rounded.WifiOff,
        accent = Color(0xFF22C55E),
        spotlightChipFa = "کاملاً آفلاین و امن",
        spotlightChipEn = "Zero Internet · Private"
    )
)

@Composable
fun InteractiveSpotlightTourOverlay(
    isEnglish: Boolean,
    anchors: Map<String, Rect>,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val config = LocalConfiguration.current
    val screenWidthPx = with(density) { config.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { config.screenHeightDp.dp.toPx() }

    var stepIndex by remember { mutableIntStateOf(0) }
    val step = SPOTLIGHT_STEPS[stepIndex]
    val total = SPOTLIGHT_STEPS.size
    val progress by animateFloatAsState(
        targetValue = (stepIndex + 1).toFloat() / total.toFloat(),
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "tour_progress"
    )

    val pulseTransition = rememberInfiniteTransition(label = "spotlight_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val liveAnchor = step.anchorKey?.let { anchors[it] }
    val hasLiveAnchor = liveAnchor != null && liveAnchor.width > 10f && liveAnchor.height > 10f

    // Determine whether the balloon sits below or above the spotlighted anchor
    val anchorInTopHalf = hasLiveAnchor && liveAnchor!!.center.y < screenHeightPx * 0.48f
    val anchorInBottomHalf = hasLiveAnchor && liveAnchor!!.center.y >= screenHeightPx * 0.48f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07080D).copy(alpha = 0.68f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {} // Consume taps behind overlay
            )
    ) {
        // Top-right quick Finish pill so user can always exit immediately
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xFF1A1C24).copy(alpha = 0.92f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Text(
                    text = "${stepIndex + 1} / $total",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xFF1A1C24).copy(alpha = 0.92f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier.clickable {
                    SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                    onFinish()
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isEnglish) "Finish" else "اتمام",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // 1. LIVE HIGHLIGHTED TARGET RING (when anchoring to an actual button on screen)
        if (hasLiveAnchor) {
            val rect = liveAnchor!!
            val padPx = with(density) { 8.dp.toPx() }
            val boxW = with(density) { (rect.width + padPx * 2).toDp() }
            val boxH = with(density) { (rect.height + padPx * 2).toDp() }
            val offsetX = (rect.left - padPx).roundToInt()
            val offsetY = (rect.top - padPx).roundToInt()
            val cornerRadius = if (rect.width < rect.height * 1.4f) 999.dp else 24.dp

            // Luminous pulsing focus ring around the real UI element
            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetX, offsetY) }
                    .size(boxW, boxH)
                    .clip(RoundedCornerShape(cornerRadius))
                    .background(step.accent.copy(alpha = 0.18f))
                    .border(
                        width = (2.4f * pulseScale).dp,
                        brush = Brush.linearGradient(
                            listOf(step.accent, Color.White.copy(alpha = 0.9f), step.accent)
                        ),
                        shape = RoundedCornerShape(cornerRadius)
                    ),
                contentAlignment = Alignment.Center
            ) {
                // Sharp floating icon badge inside the spotlight so the target stays unmistakable over blur
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF14161F),
                    border = BorderStroke(1.5.dp, step.accent),
                    shadowElevation = 10.dp
                ) {
                    Icon(
                        imageVector = step.icon,
                        contentDescription = null,
                        tint = step.accent,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(22.dp)
                    )
                }
            }
        }

        // 2. CALLOUT BALLOON WITH POINTER ARROW
        val balloonAlignment = when {
            anchorInTopHalf -> Alignment.TopCenter
            anchorInBottomHalf -> Alignment.BottomCenter
            else -> Alignment.Center
        }

        val topMarginDp = if (anchorInTopHalf) {
            with(density) { (liveAnchor!!.bottom + 20.dp.toPx()).toDp() }.coerceIn(96.dp, 260.dp)
        } else 0.dp

        val bottomMarginDp = if (anchorInBottomHalf) {
            val distFromBottom = (screenHeightPx - liveAnchor!!.top).coerceAtLeast(100f)
            with(density) { (distFromBottom + 18.dp.toPx()).toDp() }.coerceIn(110.dp, 260.dp)
        } else 0.dp

        val arrowFractionX = if (hasLiveAnchor) {
            (liveAnchor!!.center.x / screenWidthPx).coerceIn(0.14f, 0.86f)
        } else 0.5f

        Column(
            modifier = Modifier
                .align(balloonAlignment)
                .padding(horizontal = 20.dp)
                .padding(top = topMarginDp, bottom = bottomMarginDp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // For non-home features, render a crisp unblurred spotlight preview badge right above the balloon
            if (!hasLiveAnchor) {
                SpotlightFeatureBadge(step = step, isEnglish = isEnglish, pulseScale = pulseScale)
                Spacer(Modifier.height(10.dp))
            }

            // Upward pointer arrow when spotlight target is above the balloon
            if (anchorInTopHalf || !hasLiveAnchor) {
                BalloonPointerArrow(
                    pointingUp = true,
                    fractionX = arrowFractionX,
                    fillColor = Color(0xFF171923),
                    borderColor = step.accent.copy(alpha = 0.55f)
                )
            }

            // Main Callout Speech Balloon Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF171923),
                border = BorderStroke(1.2.dp, step.accent.copy(alpha = 0.55f)),
                shadowElevation = 18.dp
            ) {
                AnimatedContent(
                    targetState = stepIndex,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    label = "tour_balloon_content"
                ) { idx ->
                    val current = SPOTLIGHT_STEPS[idx]
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Category + Progress bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(current.accent.copy(alpha = 0.18f))
                                        .border(1.dp, current.accent.copy(alpha = 0.5f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = current.icon,
                                        contentDescription = null,
                                        tint = current.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = current.accent.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = if (isEnglish) current.categoryEn else current.categoryFa,
                                        color = current.accent,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${idx + 1} / $total",
                                color = Color(0xFF9CA3AF),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = current.accent,
                            trackColor = Color.White.copy(alpha = 0.08f)
                        )

                        // Title & Description
                        Text(
                            text = if (isEnglish) current.titleEn else current.titleFa,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = if (isEnglish) current.descEn else current.descFa,
                            color = Color(0xFFD1D5DB),
                            fontSize = 13.8.sp,
                            lineHeight = 21.sp
                        )

                        // Footer Controls: Finish (اتمام) + Back + Next (بعدی)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(
                                onClick = {
                                    SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                    onFinish()
                                }
                            ) {
                                Text(
                                    text = if (isEnglish) "Finish" else "اتمام",
                                    color = Color(0xFF9CA3AF),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (idx > 0) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.08f),
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                                stepIndex = (stepIndex - 1).coerceAtLeast(0)
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                val isLast = idx == total - 1
                                Button(
                                    onClick = {
                                        if (isLast) {
                                            SoundEffectsManager.play(context, AmessagesSound.UNLOCK_SUCCESS)
                                            onFinish()
                                        } else {
                                            SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                            stepIndex++
                                        }
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = current.accent,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text(
                                        text = if (isLast) {
                                            if (isEnglish) "Done" else "اتمام تور"
                                        } else {
                                            if (isEnglish) "Next" else "بعدی"
                                        },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Icon(
                                        imageVector = if (isLast) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Downward pointer arrow when spotlight target is below the balloon (e.g. Magnifying Dock or FAB)
            if (anchorInBottomHalf) {
                BalloonPointerArrow(
                    pointingUp = false,
                    fractionX = arrowFractionX,
                    fillColor = Color(0xFF171923),
                    borderColor = step.accent.copy(alpha = 0.55f)
                )
            }
        }
    }
}

@Composable
private fun SpotlightFeatureBadge(
    step: SpotlightTourStep,
    isEnglish: Boolean,
    pulseScale: Float
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(0xFF151722),
        border = BorderStroke(
            width = (1.6f * pulseScale).dp,
            brush = Brush.linearGradient(listOf(step.accent, Color.White.copy(alpha = 0.85f), step.accent))
        ),
        shadowElevation = 14.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(step.accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = step.icon,
                    contentDescription = null,
                    tint = step.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = if (isEnglish) step.spotlightChipEn else step.spotlightChipFa,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun BalloonPointerArrow(
    pointingUp: Boolean,
    fractionX: Float,
    fillColor: Color,
    borderColor: Color
) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(12.dp)
    ) {
        val tipX = (size.width * fractionX).coerceIn(28f, size.width - 28f)
        val halfW = 11.dp.toPx()
        val path = Path().apply {
            if (pointingUp) {
                moveTo(tipX, 0f)
                lineTo(tipX - halfW, size.height)
                lineTo(tipX + halfW, size.height)
                close()
            } else {
                moveTo(tipX, size.height)
                lineTo(tipX - halfW, 0f)
                lineTo(tipX + halfW, 0f)
                close()
            }
        }
        drawPath(path = path, color = fillColor)
        drawLine(
            color = borderColor,
            start = androidx.compose.ui.geometry.Offset(tipX, if (pointingUp) 0f else size.height),
            end = androidx.compose.ui.geometry.Offset(tipX - halfW, if (pointingUp) size.height else 0f),
            strokeWidth = 1.4.dp.toPx()
        )
        drawLine(
            color = borderColor,
            start = androidx.compose.ui.geometry.Offset(tipX, if (pointingUp) 0f else size.height),
            end = androidx.compose.ui.geometry.Offset(tipX + halfW, if (pointingUp) size.height else 0f),
            strokeWidth = 1.4.dp.toPx()
        )
    }
}
