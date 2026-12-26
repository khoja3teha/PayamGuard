package ir.payamguard.sms

import android.app.KeyguardManager
import android.content.ClipData
import android.os.PowerManager
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.payamguard.sms.data.SettingsPrefs
import ir.payamguard.sms.domain.CalibratedDateFormatter
import ir.payamguard.sms.domain.OtpExtractor
import ir.payamguard.sms.sms.DeviceContactsHelper
import ir.payamguard.sms.sms.DeviceSmsHelper
import ir.payamguard.sms.sms.NotificationHelper
import ir.payamguard.sms.ui.ContactAvatarCircle
import ir.payamguard.sms.ui.PayamGuardTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PopupSmsEntry(
    val address: String,
    val displayName: String,
    val body: String,
    val timestamp: Long
)

/**
 * Lock-Screen & Incoming SMS Overlay redesigned in the dark frosted Beui notification-prompt style:
 * live lock-screen clock, animated stacked dark notification banners with contact avatar + badge,
 * 3 circular quick-action buttons, expandable inline reply, and vibrant blue pill CTA.
 */
class IncomingSmsPopupActivity : ComponentActivity() {

    private val entries = mutableStateListOf<PopupSmsEntry>()
    private var currentIndex by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(false)
            setTurnScreenOn(false)
        }
        if (keyguard?.isKeyguardLocked == true || powerManager?.isInteractive == false) {
            finish()
            return
        }

        val settings = SettingsPrefs(this).load()

        enqueueFromIntent(intent)
        if (entries.isEmpty()) {
            finish()
            return
        }

        setContent {
            val isEn = settings.language == "en"
            val layoutDir = if (isEn) LayoutDirection.Ltr else LayoutDirection.Rtl

            CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                PayamGuardTheme(settings = settings) {
                    LockScreenSmsOverlayContent(
                        entries = entries,
                        currentIndex = currentIndex.coerceIn(0, (entries.size - 1).coerceAtLeast(0)),
                        onSelectIndex = { currentIndex = it },
                        privacyHideBody = settings.notificationPrivacyHideBody || settings.lockScreenNotifMode in setOf("SENDER_ONLY", "MINIMAL"),
                        calendarType = settings.calendarType,
                        jalaliOffset = settings.jalaliDayOffset,
                        lang = settings.language,
                        onCopyOtp = { otp ->
                            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("OTP", otp))
                            Toast.makeText(
                                this,
                                if (isEn) "Copied: $otp" else "کپی شد: $otp",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onSendReply = { entry, replyText ->
                            val sent = withContext(Dispatchers.IO) {
                                val ok = DeviceSmsHelper.sendSms(this@IncomingSmsPopupActivity, entry.address, replyText)
                                if (ok) {
                                    DeviceSmsHelper.markAddressAsRead(this@IncomingSmsPopupActivity, entry.address)
                                    NotificationHelper.cancelNotificationForSender(this@IncomingSmsPopupActivity, entry.address)
                                    SmsEventBus.notifyRefresh(entry.address)
                                }
                                ok
                            }
                            if (sent) {
                                Toast.makeText(
                                    this,
                                    if (isEn) "Reply sent" else "پاسخ ارسال شد",
                                    Toast.LENGTH_SHORT
                                ).show()
                                removeCurrentAndMaybeFinish()
                            } else {
                                Toast.makeText(
                                    this,
                                    if (isEn) "Failed to send SMS" else "ارسال پیامک ناموفق بود",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onMarkRead = { entry ->
                            withContext(Dispatchers.IO) {
                                DeviceSmsHelper.markAddressAsRead(this@IncomingSmsPopupActivity, entry.address)
                                NotificationHelper.cancelNotificationForSender(this@IncomingSmsPopupActivity, entry.address)
                                SmsEventBus.notifyRefresh(entry.address)
                            }
                            removeCurrentAndMaybeFinish()
                        },
                        onOpenChat = { entry ->
                            NotificationHelper.cancelNotificationForSender(this, entry.address)
                            val openIntent = Intent(this, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                putExtra("extra_open_address", entry.address)
                                putExtra("extra_open_name", entry.displayName)
                            }
                            startActivity(openIntent)
                            finish()
                        },
                        onDismiss = { finish() }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        enqueueFromIntent(intent)
    }

    private fun enqueueFromIntent(intent: Intent?) {
        if (intent == null) return
        val addr = intent.getStringExtra(EXTRA_ADDRESS)?.trim().orEmpty()
        val body = intent.getStringExtra(EXTRA_BODY).orEmpty()
        if (addr.isBlank() || body.isBlank()) return
        val name = intent.getStringExtra(EXTRA_DISPLAY_NAME)?.takeIf { it.isNotBlank() }
            ?: DeviceContactsHelper.lookupContactName(this, addr)
            ?: addr
        val ts = intent.getLongExtra(EXTRA_TIMESTAMP, System.currentTimeMillis())

        entries.add(0, PopupSmsEntry(address = addr, displayName = name, body = body, timestamp = ts))
        currentIndex = 0
    }

    private fun removeCurrentAndMaybeFinish() {
        if (entries.isEmpty()) {
            finish()
            return
        }
        val idx = currentIndex.coerceIn(0, entries.lastIndex)
        entries.removeAt(idx)
        if (entries.isEmpty()) {
            finish()
        } else {
            currentIndex = idx.coerceAtMost(entries.lastIndex)
        }
    }

    companion object {
        const val EXTRA_ADDRESS = "extra_popup_address"
        const val EXTRA_DISPLAY_NAME = "extra_popup_display_name"
        const val EXTRA_BODY = "extra_popup_body"
        const val EXTRA_TIMESTAMP = "extra_popup_timestamp"

        fun createIntent(
            context: Context,
            address: String,
            displayName: String,
            body: String,
            timestamp: Long = System.currentTimeMillis()
        ): Intent = Intent(context, IncomingSmsPopupActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            putExtra(EXTRA_ADDRESS, address)
            putExtra(EXTRA_DISPLAY_NAME, displayName)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_TIMESTAMP, timestamp)
        }
    }
}

@Composable
private fun LockScreenSmsOverlayContent(
    entries: List<PopupSmsEntry>,
    currentIndex: Int,
    onSelectIndex: (Int) -> Unit,
    privacyHideBody: Boolean,
    calendarType: String,
    jalaliOffset: Int,
    lang: String,
    onCopyOtp: (String) -> Unit,
    onSendReply: suspend (PopupSmsEntry, String) -> Unit,
    onMarkRead: suspend (PopupSmsEntry) -> Unit,
    onOpenChat: (PopupSmsEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val isEn = lang == "en"
    val scope = rememberCoroutineScope()
    val entry = entries.getOrNull(currentIndex) ?: return

    var replyText by remember(entry.address, entry.timestamp) { mutableStateOf("") }
    var showReplyComposer by remember(entry.address, entry.timestamp) { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var revealed by remember(entry.timestamp) { mutableStateOf(!privacyHideBody) }
    var visible by remember { mutableStateOf(false) }

    // Live clock string for lock screen header
    var nowClock by remember { mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())) }
    LaunchedEffect(Unit) {
        visible = true
        while (true) {
            nowClock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            delay(15_000L)
        }
    }

    val otpCode = remember(entry.body) { OtpExtractor.extractOtp(entry.body) }
    val dateSubtitle = remember(entry.timestamp, calendarType, jalaliOffset, lang) {
        CalibratedDateFormatter.formatDayHeader(entry.timestamp, calendarType, jalaliOffset, lang)
    }

    val quickReplies = remember(isEn) {
        if (isEn) listOf("On my way", "OK, thanks!", "Call you soon", "Got it")
        else listOf("باشه ممنون", "الان می‌رسم", "بعداً تماس می‌گیرم", "رسید دستم")
    }

    val activeBlue = Color(0xFF0A84FF)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF141418),
                        Color(0xFF0B0B0E),
                        Color(0xFF070709)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Lock Screen Clock framed softly like reference video
            Spacer(Modifier.height(14.dp))
            Text(
                text = nowClock,
                color = Color(0xFF8E8E98),
                fontSize = 58.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-1.5).sp
            )
            Text(
                text = dateSubtitle,
                color = Color(0xFF63636D),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium
            )

            Spacer(Modifier.height(26.dp))

            // Animated Stack of Floating Dark Notification Cards (up to 3 visible)
            val stackEntries = entries.take(3)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                stackEntries.forEachIndexed { idx, item ->
                    val isSelected = idx == currentIndex
                    val itemVisibleBody = if (isSelected && revealed) item.body
                    else if (!privacyHideBody) item.body
                    else if (isEn) "New message · Tap to reveal" else "پیام جدید · لمس برای نمایش"

                    AnimatedVisibility(
                        visible = visible,
                        enter = fadeIn() + slideInVertically { -it / 3 }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    if (isSelected) Color(0xFF19191E) else Color(0xFF131317).copy(alpha = 0.85f)
                                )
                                .border(
                                    width = if (isSelected) 1.dp else 0.7.dp,
                                    color = if (isSelected) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.06f),
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .clickable {
                                    onSelectIndex(idx)
                                    if (privacyHideBody) revealed = !revealed
                                }
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Contact Avatar with small SMS app badge at bottom-right (matching reference video)
                            Box(modifier = Modifier.size(44.dp)) {
                                ContactAvatarCircle(
                                    displayName = item.displayName,
                                    avatarBitmap = null,
                                    size = 42.dp
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(17.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF19191E))
                                        .padding(2.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFF4F4F5)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ChatBubble,
                                        contentDescription = null,
                                        tint = Color(0xFF111827),
                                        modifier = Modifier.size(9.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.displayName,
                                        color = Color(0xFFF4F4F5),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (idx == 0) (if (isEn) "now" else "الان")
                                        else CalibratedDateFormatter.formatListTimestamp(
                                            item.timestamp, calendarType, jalaliOffset, lang
                                        ),
                                        color = Color(0xFF71717A),
                                        fontSize = 12.sp
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = itemVisibleBody,
                                    color = Color(0xFFA1A1AA),
                                    fontSize = 13.5.sp,
                                    lineHeight = 18.sp,
                                    maxLines = if (isSelected) 3 else 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // Lower Section matching "Stay in the loop" + 3 circular action icons + blue pill CTA + Dismiss
            Text(
                text = entry.displayName,
                color = Color(0xFFF4F4F5),
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(18.dp))

            // 3 Monochrome Circular Action Icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                LockScreenCircleAction(
                    icon = Icons.AutoMirrored.Filled.Reply,
                    label = if (isEn) "Quick\nreply" else "پاسخ\nسریع",
                    highlighted = showReplyComposer,
                    onClick = { showReplyComposer = !showReplyComposer }
                )
                LockScreenCircleAction(
                    icon = Icons.Default.DoneAll,
                    label = if (isEn) "Mark as\nread" else "خوانده\nشد",
                    highlighted = false,
                    onClick = { scope.launch { onMarkRead(entry) } }
                )
                if (otpCode != null) {
                    LockScreenCircleAction(
                        icon = Icons.Default.ContentCopy,
                        label = if (isEn) "Copy\n$otpCode" else "کپی\n$otpCode",
                        highlighted = true,
                        onClick = { onCopyOtp(otpCode) }
                    )
                } else {
                    LockScreenCircleAction(
                        icon = if (revealed) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        label = if (revealed) {
                            if (isEn) "Hide\ntext" else "مخفی\nکردن"
                        } else {
                            if (isEn) "Show\ntext" else "نمایش\nمتن"
                        },
                        highlighted = false,
                        onClick = { revealed = !revealed }
                    )
                }
            }

            // Expandable Inline Reply Composer
            AnimatedVisibility(
                visible = showReplyComposer,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickReplies.forEach { chip ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0xFF1C1C21))
                                    .border(0.7.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(999.dp))
                                    .clickable { replyText = chip }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(chip, color = Color(0xFFD4D4D8), fontSize = 12.5.sp)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF16161B))
                            .border(0.8.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (replyText.isEmpty()) {
                                Text(
                                    text = if (isEn) "Write a reply..." else "پاسخ خود را بنویسید...",
                                    color = Color(0xFF71717A),
                                    fontSize = 14.5.sp
                                )
                            }
                            BasicTextField(
                                value = replyText,
                                onValueChange = { replyText = it },
                                textStyle = TextStyle(color = Color(0xFFF4F4F5), fontSize = 14.5.sp),
                                cursorBrush = SolidColor(activeBlue),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        val txt = replyText.trim()
                                        if (txt.isNotEmpty() && !sending) {
                                            sending = true
                                            scope.launch {
                                                onSendReply(entry, txt)
                                                sending = false
                                            }
                                        }
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (replyText.isNotBlank()) {
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                tint = activeBlue,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable {
                                        val txt = replyText.trim()
                                        if (txt.isNotEmpty() && !sending) {
                                            sending = true
                                            scope.launch {
                                                onSendReply(entry, txt)
                                                sending = false
                                            }
                                        }
                                    }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Primary Full-Width Blue Pill CTA (matching "Turn on notifications" in reference video)
            val hasDraft = replyText.isNotBlank()
            Button(
                onClick = {
                    if (hasDraft) {
                        val txt = replyText.trim()
                        if (!sending) {
                            sending = true
                            scope.launch {
                                onSendReply(entry, txt)
                                sending = false
                            }
                        }
                    } else {
                        onOpenChat(entry)
                    }
                },
                enabled = !sending,
                colors = ButtonDefaults.buttonColors(
                    containerColor = activeBlue,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = when {
                        sending -> if (isEn) "Sending..." else "در حال ارسال..."
                        hasDraft -> if (isEn) "Send reply" else "ارسال پاسخ"
                        else -> if (isEn) "Open conversation" else "باز کردن گفتگو"
                    },
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(10.dp))

            // Subtle Dismiss button (matching "Maybe later" in reference video)
            Text(
                text = if (isEn) "Dismiss" else "بستن",
                color = Color(0xFF71717A),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun LockScreenCircleAction(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(86.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(if (highlighted) Color(0xFF0A84FF).copy(alpha = 0.22f) else Color(0xFF1A1A1F))
                .border(
                    0.8.dp,
                    if (highlighted) Color(0xFF0A84FF).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.08f),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) Color(0xFF38BDF8) else Color(0xFFD4D4D8),
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = label,
            color = Color(0xFF8E8E98),
            fontSize = 12.sp,
            lineHeight = 15.sp,
            textAlign = TextAlign.Center
        )
    }
}
