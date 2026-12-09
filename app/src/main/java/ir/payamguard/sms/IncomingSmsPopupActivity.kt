package ir.payamguard.sms

import android.content.ClipData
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.payamguard.sms.data.SettingsPrefs
import ir.payamguard.sms.domain.CalibratedDateFormatter
import ir.payamguard.sms.domain.OtpExtractor
import ir.payamguard.sms.sms.DeviceContactsHelper
import ir.payamguard.sms.sms.DeviceSmsHelper
import ir.payamguard.sms.sms.NotificationHelper
import ir.payamguard.sms.ui.ContactAvatarCircle
import ir.payamguard.sms.ui.LiquidGlassSurface
import ir.payamguard.sms.ui.PayamGuardTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PopupSmsEntry(
    val address: String,
    val displayName: String,
    val body: String,
    val timestamp: Long
)

/**
 * Floating Quick-Reply Popup shown when a new SMS arrives while the user is outside Amessages.
 * Supports stacking multiple incoming messages, one-tap OTP copy, quick reply chips, inline reply,
 * mark as read, privacy hide/reveal, and opening the full conversation.
 */
class IncomingSmsPopupActivity : ComponentActivity() {

    private val entries = mutableStateListOf<PopupSmsEntry>()
    private var currentIndex by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val settings = SettingsPrefs(this).load()
        if (settings.popupShowOnLockScreen) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                setShowWhenLocked(true)
                setTurnScreenOn(true)
            } else {
                @Suppress("DEPRECATION")
                window.addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                )
            }
        }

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
                    IncomingSmsPopupContent(
                        entries = entries,
                        currentIndex = currentIndex.coerceIn(0, (entries.size - 1).coerceAtLeast(0)),
                        onSelectIndex = { currentIndex = it },
                        privacyHideBody = settings.notificationPrivacyHideBody,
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
        val address = intent.getStringExtra(EXTRA_ADDRESS)?.takeIf { it.isNotBlank() } ?: return
        val displayName = intent.getStringExtra(EXTRA_DISPLAY_NAME)?.takeIf { it.isNotBlank() } ?: address
        val body = intent.getStringExtra(EXTRA_BODY).orEmpty()
        val ts = intent.getLongExtra(EXTRA_TIMESTAMP, System.currentTimeMillis())
        entries.add(PopupSmsEntry(address, displayName, body, ts))
        currentIndex = entries.lastIndex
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
        const val EXTRA_ADDRESS = "popup_extra_address"
        const val EXTRA_DISPLAY_NAME = "popup_extra_display_name"
        const val EXTRA_BODY = "popup_extra_body"
        const val EXTRA_TIMESTAMP = "popup_extra_timestamp"
    }
}

@Composable
private fun IncomingSmsPopupContent(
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
    val entry = entries.getOrNull(currentIndex) ?: return
    val isEn = lang == "en"
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    var replyText by remember(entry.address, entry.timestamp) { mutableStateOf("") }
    var isSending by remember(entry.address, entry.timestamp) { mutableStateOf(false) }
    var revealed by remember(entry.address, entry.timestamp) { mutableStateOf(!privacyHideBody) }

    val avatarBitmap = remember(entry.address) {
        DeviceContactsHelper.lookupContactPhoto(context, entry.address)
    }
    val otp = remember(entry.body) { OtpExtractor.extractOtp(entry.body) }
    val timeLabel = remember(entry.timestamp, calendarType, jalaliOffset, lang) {
        CalibratedDateFormatter.formatListTimestamp(entry.timestamp, calendarType, jalaliOffset, lang)
    }
    val quickReplies = remember(isEn) {
        if (isEn) listOf("OK 👍", "Thanks!", "I'll call you", "On my way")
        else listOf("باشه 👍", "ممنون", "الان تماس می‌گیرم", "در راهم")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.48f))
            .clickable(onClick = onDismiss)
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = true,
            enter = fadeIn() + scaleIn(initialScale = 0.92f)
        ) {
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .clickable(enabled = false) {}, // absorb clicks inside card
                shape = RoundedCornerShape(28.dp),
                tint = MaterialTheme.colorScheme.surface,
                tintAlpha = 0.92f,
                highlightAlpha = 0.65f,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header: Sender + Pager + Close
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ContactAvatarCircle(
                            displayName = entry.displayName,
                            avatarBitmap = avatarBitmap,
                            size = 44.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (entry.displayName != entry.address) {
                                    "${entry.address} • $timeLabel"
                                } else {
                                    timeLabel
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (entries.size > 1) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { if (currentIndex > 0) onSelectIndex(currentIndex - 1) },
                                    enabled = currentIndex > 0,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Default.ChevronRight, null, modifier = Modifier.size(18.dp))
                                }
                                Text(
                                    "${currentIndex + 1}/${entries.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(
                                    onClick = { if (currentIndex < entries.lastIndex) onSelectIndex(currentIndex + 1) },
                                    enabled = currentIndex < entries.lastIndex,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Default.ChevronLeft, null, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = if (isEn) "Close" else "بستن",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Message Body Card
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp, max = 180.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f)
                    ) {
                        if (!revealed) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { revealed = true }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Default.Visibility,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isEn) "Tap to reveal message" else "برای نمایش متن پیامک ضربه بزنید",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = entry.body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // One-Tap OTP Copy Pill
                    if (otp != null && revealed) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onCopyOtp(otp) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isEn) "Copy OTP: $otp" else "کپی سریع رمز پویا: $otp",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Quick Reply Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickReplies.forEach { chip ->
                            SuggestionChip(
                                onClick = {
                                    if (!isSending) {
                                        isSending = true
                                        scope.launch {
                                            onSendReply(entry, chip)
                                            isSending = false
                                        }
                                    }
                                },
                                label = { Text(chip, style = MaterialTheme.typography.labelMedium) },
                                shape = CircleShape
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Inline Reply Input + Send
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                RoundedCornerShape(22.dp)
                            )
                            .padding(start = 6.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextField(
                            value = replyText,
                            onValueChange = { replyText = it },
                            modifier = Modifier.weight(1f),
                            placeholder = {
                                Text(
                                    if (isEn) "Quick reply..." else "پاسخ سریع...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                                )
                            },
                            maxLines = 3,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    val clean = replyText.trim()
                                    if (clean.isNotEmpty() && !isSending) {
                                        isSending = true
                                        scope.launch {
                                            onSendReply(entry, clean)
                                            isSending = false
                                        }
                                    }
                                }
                            )
                        )
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.tertiary
                                        )
                                    )
                                )
                                .clickable(enabled = replyText.isNotBlank() && !isSending) {
                                    val clean = replyText.trim()
                                    if (clean.isNotEmpty()) {
                                        isSending = true
                                        scope.launch {
                                            onSendReply(entry, clean)
                                            isSending = false
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSending) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = if (isEn) "Send" else "ارسال",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Bottom Action Buttons: Mark Read & Open Full Chat
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { scope.launch { onMarkRead(entry) } },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.DoneAll, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isEn) "Mark Read" else "خوانده شد", maxLines = 1)
                        }
                        Button(
                            onClick = { onOpenChat(entry) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isEn) "Open Chat" else "باز کردن گفتگو", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
