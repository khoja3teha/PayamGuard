package ir.payamguard.sms.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.payamguard.sms.data.AppSettings
import ir.payamguard.sms.data.ScheduledSmsEntity
import ir.payamguard.sms.domain.CalibratedDateFormatter
import ir.payamguard.sms.domain.SpamFilterEngine
import ir.payamguard.sms.sms.ConversationSummary
import ir.payamguard.sms.sms.DeviceContact
import ir.payamguard.sms.sms.DeviceContactsHelper
import ir.payamguard.sms.sms.ScheduledSmsScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class PickedRecipient(
    val phone: String,
    val normalized: String,
    val name: String
)

private fun estimateSmsSegmentInfo(text: String, isEnglish: Boolean): String {
    if (text.isEmpty()) return if (isEnglish) "0 chars · 1 SMS" else "۰ کاراکتر · ۱ پیامک"
    val hasUnicode = text.any { it.code > 127 }
    val singleLimit = if (hasUnicode) 70 else 160
    val multiLimit = if (hasUnicode) 67 else 153
    val parts = if (text.length <= singleLimit) 1 else ((text.length + multiLimit - 1) / multiLimit)
    return if (isEnglish) "${text.length} chars · $parts SMS" else "${text.length} کاراکتر · $parts پیامک"
}

private fun formatRelativeCountdown(targetMs: Long, isEnglish: Boolean): String {
    val diffMin = ((targetMs - System.currentTimeMillis()) / 60_000L)
    if (diffMin <= 0L) return if (isEnglish) "Ready to send" else "آماده ارسال"
    val days = diffMin / (24 * 60)
    val hours = (diffMin % (24 * 60)) / 60
    val mins = diffMin % 60
    return if (isEnglish) {
        buildString {
            append("In ")
            if (days > 0) append("${days}d ")
            if (hours > 0) append("${hours}h ")
            if (mins > 0 || (days == 0L && hours == 0L)) append("${mins}m")
        }.trim()
    } else {
        buildString {
            if (days > 0) append("$days روز ")
            if (hours > 0) append("$hours ساعت ")
            if (mins > 0 || (days == 0L && hours == 0L)) append("$mins دقیقه ")
            append("دیگر")
        }.trim()
    }
}

@Composable
fun BulkSmsScreen(
    viewModel: PayamGuardViewModel,
    conversations: List<ConversationSummary>,
    settings: AppSettings,
    isEnglish: Boolean,
    onOpenScheduledQueue: () -> Unit
) {
    val context = LocalContext.current
    val accent = LocalAppPaletteTokens.current.accent
    val onAccent = LocalAppPaletteTokens.current.onAccent

    val selectedRecipients = remember { mutableStateListOf<PickedRecipient>() }
    var showContactPicker by remember { mutableStateOf(false) }
    var messageText by remember { mutableStateOf("") }
    var deleteAfterSend by remember { mutableStateOf(true) }
    var scheduleEnabled by remember { mutableStateOf(false) }
    var scheduledAtMs by remember { mutableLongStateOf(System.currentTimeMillis() + 30L * 60_000L) }

    var isSendingNow by remember { mutableStateOf(false) }
    var sentProgress by remember { mutableIntStateOf(0) }
    var sentTotal by remember { mutableIntStateOf(0) }
    var lastResultBanner by remember { mutableStateOf<String?>(null) }

    val hasExactAlarmPerm = remember(scheduleEnabled) {
        ScheduledSmsScheduler.canUseExactAlarms(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BeuiSettingsTokens.canvasBg())
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (isEnglish) {
                "Send one message to multiple contacts at once (e.g. holiday greetings). Enable auto-delete after send to keep your inbox clean."
            } else {
                "یک متن را هم‌زمان برای چندین مخاطب بفرستید (مثلاً تبریک عید). با فعال کردن «حذف پیام بعد از ارسال»، صندوق ورودی شما شلوغ نمی‌شود."
            },
            color = BeuiSettingsTokens.secondaryInk(),
            fontSize = 13.sp,
            lineHeight = 19.sp
        )

        BeuiSettingsSectionHeader(if (isEnglish) "Recipients (${selectedRecipients.size})" else "گیرندگان (${selectedRecipients.size} مخاطب)")
        BeuiSettingsGroup {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT); showContactPicker = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PersonAdd, null, tint = onAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isEnglish) "Select Contacts" else "انتخاب مخاطبین", color = onAccent, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                    }
                    if (selectedRecipients.isNotEmpty()) {
                        OutlinedButton(onClick = { selectedRecipients.clear() }, shape = RoundedCornerShape(14.dp), border = BorderStroke(0.9.dp, BeuiSettingsTokens.cardBorder())) {
                            Text(if (isEnglish) "Clear" else "پاک کردن", color = BeuiSettingsTokens.secondaryInk(), fontSize = 12.5.sp)
                        }
                    }
                }
                if (selectedRecipients.isEmpty()) {
                    Text(
                        text = if (isEnglish) "No contacts selected yet. Tap above to pick from your phonebook or enter numbers."
                        else "هنوز مخاطبی انتخاب نشده است. از دکمه بالا مخاطبین را انتخاب یا شماره وارد کنید.",
                        color = BeuiSettingsTokens.secondaryInk(), fontSize = 12.sp
                    )
                } else {
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        selectedRecipients.forEach { rec ->
                            Row(
                                modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(accent.copy(alpha = 0.14f)).border(0.8.dp, accent.copy(alpha = 0.40f), RoundedCornerShape(999.dp)).padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(rec.name, color = BeuiSettingsTokens.primaryInk(), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                                Icon(Icons.Default.Close, null, tint = BeuiSettingsTokens.secondaryInk(), modifier = Modifier.size(15.dp).clickable { selectedRecipients.remove(rec) })
                            }
                        }
                    }
                }
            }
        }

        BeuiSettingsSectionHeader(if (isEnglish) "Message Text" else "متن پیام گروهی")
        BeuiSettingsGroup {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = messageText, onValueChange = { messageText = it },
                    placeholder = { Text(if (isEnglish) "Type your group message here..." else "متن پیام را اینجا بنویسید (مثلاً: سال نو مبارک...)") },
                    minLines = 3, maxLines = 7, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(estimateSmsSegmentInfo(messageText, isEnglish), color = BeuiSettingsTokens.secondaryInk(), fontSize = 11.5.sp)
                    if (selectedRecipients.isNotEmpty() && messageText.isNotBlank()) {
                        Text(if (isEnglish) "Total: ${selectedRecipients.size} recipients" else "ارسال به ${selectedRecipients.size} نفر", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        BeuiSettingsSectionHeader(if (isEnglish) "Sending Options" else "تنظیمات ارسال")
        BeuiSettingsGroup {
            BeuiToggleRow(
                icon = Icons.Default.DeleteSweep,
                title = if (isEnglish) "Delete Message After Sending" else "حذف پیام بعد از ارسال",
                subtitle = if (isEnglish) "Sends SMS normally without cluttering the top of your inbox" else "پیام ارسال می‌شود ولی در اینباکس ذخیره نمی‌شود تا لیست پیام‌ها شلوغ نشود",
                checked = deleteAfterSend
            ) { v -> deleteAfterSend = v }
            BeuiRowDivider()
            BeuiToggleRow(
                icon = Icons.Default.ScheduleSend,
                title = if (isEnglish) "Schedule Sending Time" else "زمان‌بندی ارسال",
                subtitle = if (isEnglish) "Automatically sends at the exact date & time even if the app is closed" else "ارسال خودکار در تاریخ و ساعت مشخص حتی وقتی برنامه بسته است",
                checked = scheduleEnabled
            ) { v ->
                scheduleEnabled = v
                if (v && scheduledAtMs <= System.currentTimeMillis() + 60_000L) scheduledAtMs = System.currentTimeMillis() + 30L * 60_000L
            }
        }

        AnimatedVisibility(visible = scheduleEnabled, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ScheduleDateTimeCard(scheduledAtMs = scheduledAtMs, onScheduledAtChange = { scheduledAtMs = it }, settings = settings, isEnglish = isEnglish)
                if (!hasExactAlarmPerm) ExactAlarmPrecisionHint(isEnglish = isEnglish)
            }
        }

        if (isSendingNow && sentTotal > 0) {
            Surface(shape = RoundedCornerShape(16.dp), color = BeuiSettingsTokens.cardBg(), border = BorderStroke(0.8.dp, BeuiSettingsTokens.cardBorder()), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isEnglish) "Sending $sentProgress of $sentTotal..." else "در حال ارسال $sentProgress از $sentTotal...", color = BeuiSettingsTokens.primaryInk(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    LinearProgressIndicator(progress = { (sentProgress.toFloat() / sentTotal.toFloat()).coerceIn(0f, 1f) }, color = accent, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)))
                }
            }
        }

        lastResultBanner?.let { banner ->
            Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF10B981).copy(alpha = 0.14f), border = BorderStroke(0.9.dp, Color(0xFF10B981).copy(alpha = 0.45f)), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF10B981), modifier = Modifier.size(20.dp))
                    Text(banner, color = BeuiSettingsTokens.primaryInk(), fontSize = 12.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    if (scheduleEnabled) {
                        TextButton(onClick = onOpenScheduledQueue) {
                            Text(if (isEnglish) "View Queue" else "مشاهده صف", color = Color(0xFF10B981), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        val canSubmit = selectedRecipients.isNotEmpty() && messageText.isNotBlank() && !isSendingNow
        Button(
            enabled = canSubmit,
            onClick = {
                val recipientsPairs = selectedRecipients.map { it.phone to it.name }
                if (scheduleEnabled) {
                    if (scheduledAtMs <= System.currentTimeMillis() + 10_000L) {
                        Toast.makeText(context, if (isEnglish) "Please choose a future date & time" else "لطفاً تاریخ و ساعت در آینده انتخاب کنید", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    viewModel.scheduleBulkSms(recipientsPairs, messageText, scheduledAtMs, deleteAfterSend) { count ->
                        SoundEffectsManager.play(context, AmessagesSound.STAR_POP)
                        lastResultBanner = if (isEnglish) "Scheduled for $count recipients!" else "پیام برای $count مخاطب با موفقیت زمان‌بندی شد!"
                        messageText = ""; selectedRecipients.clear()
                    }
                } else {
                    isSendingNow = true; sentProgress = 0; sentTotal = recipientsPairs.size
                    viewModel.sendBulkSmsNow(
                        recipients = recipientsPairs, text = messageText, deleteAfterSend = deleteAfterSend,
                        onProgress = { cur, tot -> sentProgress = cur; sentTotal = tot },
                        onDone = { okCount, total ->
                            isSendingNow = false
                            SoundEffectsManager.play(context, AmessagesSound.MESSAGE_SENT)
                            lastResultBanner = if (isEnglish) {
                                val cleanNote = if (deleteAfterSend) " (inbox kept clean)" else ""
                                "Sent to $okCount of $total recipients$cleanNote"
                            } else {
                                val cleanNote = if (deleteAfterSend) " (بدون شلوغ شدن اینباکس)" else ""
                                "پیام با موفقیت به $okCount از $total مخاطب ارسال شد$cleanNote"
                            }
                            if (okCount > 0) { messageText = ""; selectedRecipients.clear() }
                        }
                    )
                }
            },
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accent),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Icon(if (scheduleEnabled) Icons.Default.ScheduleSend else Icons.AutoMirrored.Filled.Send, null, tint = onAccent, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (scheduleEnabled) {
                    if (isEnglish) "Schedule Bulk SMS (${selectedRecipients.size})" else "ثبت زمان‌بندی گروهی (${selectedRecipients.size} نفر)"
                } else {
                    if (isEnglish) "Send Now (${selectedRecipients.size})" else "ارسال هم‌زمان (${selectedRecipients.size} نفر)"
                },
                color = onAccent, fontSize = 15.sp, fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showContactPicker) {
        MultiContactPickerDialog(
            conversations = conversations, initiallySelected = selectedRecipients.toList(), isEnglish = isEnglish,
            onConfirm = { picked -> selectedRecipients.clear(); selectedRecipients.addAll(picked); showContactPicker = false },
            onDismiss = { showContactPicker = false }
        )
    }
}

@Composable
fun ScheduledSmsScreen(
    viewModel: PayamGuardViewModel,
    conversations: List<ConversationSummary>,
    settings: AppSettings,
    isEnglish: Boolean
) {
    val context = LocalContext.current
    val accent = LocalAppPaletteTokens.current.accent
    val onAccent = LocalAppPaletteTokens.current.onAccent
    val allScheduled by viewModel.scheduledSms.collectAsState()

    val pendingCount = remember(allScheduled) { allScheduled.count { it.status == "PENDING" } }
    var activeTab by remember { mutableIntStateOf(0) }

    val selectedRecipients = remember { mutableStateListOf<PickedRecipient>() }
    var showContactPicker by remember { mutableStateOf(false) }
    var messageText by remember { mutableStateOf("") }
    var deleteAfterSend by remember { mutableStateOf(false) }
    var scheduledAtMs by remember { mutableLongStateOf(System.currentTimeMillis() + 30L * 60_000L) }
    val hasExactAlarmPerm = remember(activeTab) { ScheduledSmsScheduler.canUseExactAlarms(context) }

    Column(modifier = Modifier.fillMaxSize().background(BeuiSettingsTokens.canvasBg()).navigationBarsPadding()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(BeuiSettingsTokens.cardBg())
                .border(0.8.dp, BeuiSettingsTokens.cardBorder(), RoundedCornerShape(16.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                0 to (if (isEnglish) "New Schedule" else "زمان‌بندی جدید"),
                1 to (if (isEnglish) "Scheduled ($pendingCount)" else "صف ارسال ($pendingCount)")
            ).forEach { (idx, label) ->
                val isSel = activeTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSel) accent else Color.Transparent)
                        .clickable { SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT); activeTab = idx }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = if (isSel) onAccent else BeuiSettingsTokens.secondaryInk(), fontSize = 13.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }

        if (activeTab == 0) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!hasExactAlarmPerm) ExactAlarmPrecisionHint(isEnglish = isEnglish)

                BeuiSettingsSectionHeader(if (isEnglish) "Recipient(s) (${selectedRecipients.size})" else "مخاطب یا مخاطبین (${selectedRecipients.size})")
                BeuiSettingsGroup {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT); showContactPicker = true },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = accent),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PersonAdd, null, tint = onAccent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isEnglish) "Choose Contact / Number" else "انتخاب مخاطب یا شماره", color = onAccent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                            if (selectedRecipients.isNotEmpty()) {
                                OutlinedButton(onClick = { selectedRecipients.clear() }, shape = RoundedCornerShape(14.dp), border = BorderStroke(0.9.dp, BeuiSettingsTokens.cardBorder())) {
                                    Text(if (isEnglish) "Clear" else "پاک", color = BeuiSettingsTokens.secondaryInk(), fontSize = 12.5.sp)
                                }
                            }
                        }
                        if (selectedRecipients.isNotEmpty()) {
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                selectedRecipients.forEach { rec ->
                                    Row(
                                        modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(accent.copy(alpha = 0.14f)).border(0.8.dp, accent.copy(alpha = 0.40f), RoundedCornerShape(999.dp)).padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(rec.name, color = BeuiSettingsTokens.primaryInk(), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                                        Icon(Icons.Default.Close, null, tint = BeuiSettingsTokens.secondaryInk(), modifier = Modifier.size(15.dp).clickable { selectedRecipients.remove(rec) })
                                    }
                                }
                            }
                        }
                    }
                }

                BeuiSettingsSectionHeader(if (isEnglish) "Message" else "متن پیامک")
                BeuiSettingsGroup {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = messageText, onValueChange = { messageText = it },
                            placeholder = { Text(if (isEnglish) "Write the message to send later..." else "متن پیام زمان‌بندی‌شده را بنویسید...") },
                            minLines = 3, maxLines = 6, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                        )
                        Text(estimateSmsSegmentInfo(messageText, isEnglish), color = BeuiSettingsTokens.secondaryInk(), fontSize = 11.5.sp)
                    }
                }

                BeuiSettingsSectionHeader(if (isEnglish) "Date & Exact Time" else "تاریخ و ساعت دقیق ارسال")
                ScheduleDateTimeCard(scheduledAtMs = scheduledAtMs, onScheduledAtChange = { scheduledAtMs = it }, settings = settings, isEnglish = isEnglish)

                BeuiSettingsGroup {
                    BeuiToggleRow(
                        icon = Icons.Default.DeleteSweep,
                        title = if (isEnglish) "Delete Message After Sending" else "حذف پیام بعد از ارسال",
                        subtitle = if (isEnglish) "Send silently without leaving a copy in Inbox" else "ارسال بدون شلوغ شدن لیست پیامک‌های اینباکس",
                        checked = deleteAfterSend
                    ) { v -> deleteAfterSend = v }
                }

                Button(
                    enabled = selectedRecipients.isNotEmpty() && messageText.isNotBlank(),
                    onClick = {
                        if (scheduledAtMs <= System.currentTimeMillis() + 10_000L) {
                            Toast.makeText(context, if (isEnglish) "Please choose a future date & time" else "لطفاً تاریخ و ساعت در آینده انتخاب کنید", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        viewModel.scheduleBulkSms(selectedRecipients.map { it.phone to it.name }, messageText, scheduledAtMs, deleteAfterSend) { count ->
                            SoundEffectsManager.play(context, AmessagesSound.STAR_POP)
                            Toast.makeText(context, if (isEnglish) "Scheduled $count SMS!" else "$count پیامک با موفقیت زمان‌بندی شد!", Toast.LENGTH_SHORT).show()
                            messageText = ""; selectedRecipients.clear(); activeTab = 1
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Icon(Icons.Default.ScheduleSend, null, tint = onAccent, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isEnglish) "Save Scheduled SMS" else "ذخیره و زمان‌بندی ارسال", color = onAccent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            if (allScheduled.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(32.dp)) {
                        Icon(Icons.Default.Schedule, null, tint = accent.copy(alpha = 0.65f), modifier = Modifier.size(54.dp))
                        Text(if (isEnglish) "No scheduled messages yet" else "هنوز پیامک زمان‌بندی‌شده‌ای ثبت نشده", color = BeuiSettingsTokens.primaryInk(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (isEnglish) "Messages scheduled here or from Bulk SMS are sent automatically even when Amessages is closed."
                            else "پیام‌هایی که اینجا یا در پیام گروهی زمان‌بندی کنید، سر ساعت دقیق حتی در حالت بسته بودن برنامه ارسال می‌شوند.",
                            color = BeuiSettingsTokens.secondaryInk(), fontSize = 12.5.sp, textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                val hasCompleted = allScheduled.any { it.status != "PENDING" }
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (hasCompleted) {
                        item(key = "clear_completed_btn") {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { viewModel.clearCompletedScheduledSms() }) {
                                    Icon(Icons.Default.DoneAll, null, tint = BeuiSettingsTokens.secondaryInk(), modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isEnglish) "Clear sent / cancelled" else "پاک‌سازی ارسال‌شده‌ها و لغوشده‌ها", color = BeuiSettingsTokens.secondaryInk(), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                    items(allScheduled, key = { it.id }) { item ->
                        ScheduledSmsCardItem(
                            item = item, settings = settings, isEnglish = isEnglish,
                            onSendNow = {
                                viewModel.sendScheduledNow(item) { ok ->
                                    Toast.makeText(context, if (ok) (if (isEnglish) "Sent now!" else "ارسال شد!") else (if (isEnglish) "Send failed" else "ارسال ناموفق بود"), Toast.LENGTH_SHORT).show()
                                }
                            },
                            onCancel = { viewModel.cancelScheduledSms(item) },
                            onDelete = { viewModel.deleteScheduledSms(item) }
                        )
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }

    if (showContactPicker) {
        MultiContactPickerDialog(
            conversations = conversations, initiallySelected = selectedRecipients.toList(), isEnglish = isEnglish,
            onConfirm = { picked -> selectedRecipients.clear(); selectedRecipients.addAll(picked); showContactPicker = false },
            onDismiss = { showContactPicker = false }
        )
    }
}

@Composable
private fun ScheduledSmsCardItem(
    item: ScheduledSmsEntity, settings: AppSettings, isEnglish: Boolean,
    onSendNow: () -> Unit, onCancel: () -> Unit, onDelete: () -> Unit
) {
    val isPending = item.status == "PENDING"
    val statusColor = when (item.status) {
        "PENDING" -> Color(0xFF38BDF8); "SENT" -> Color(0xFF10B981); "FAILED" -> Color(0xFFEF4444); else -> Color(0xFF9CA3AF)
    }
    val statusText = when (item.status) {
        "PENDING" -> if (isEnglish) "Pending" else "در انتظار ارسال"
        "SENT" -> if (isEnglish) "Sent" else "ارسال شد"
        "FAILED" -> if (isEnglish) "Failed" else "ناموفق"
        else -> if (isEnglish) "Cancelled" else "لغو شده"
    }
    val formattedDate = remember(item.scheduledAt, settings.calendarType, settings.jalaliDayOffset, settings.language) {
        val dateStr = CalibratedDateFormatter.formatDayHeader(item.scheduledAt, settings.calendarType, settings.jalaliDayOffset, settings.language)
        val timeStr = SimpleDateFormat("HH:mm", Locale.US).format(Date(item.scheduledAt))
        "$dateStr · $timeStr"
    }

    Surface(shape = RoundedCornerShape(18.dp), color = BeuiSettingsTokens.cardBg(), border = BorderStroke(0.8.dp, if (isPending) statusColor.copy(alpha = 0.35f) else BeuiSettingsTokens.cardBorder()), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.displayName.ifBlank { item.address }, color = BeuiSettingsTokens.primaryInk(), fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (item.displayName != item.address) Text(item.address, color = BeuiSettingsTokens.secondaryInk(), fontSize = 11.5.sp)
                }
                Box(modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(statusColor.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Text(statusText, color = statusColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(item.body, color = BeuiSettingsTokens.primaryInk().copy(alpha = 0.90f), fontSize = 13.5.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.AccessTime, null, tint = statusColor, modifier = Modifier.size(14.dp))
                Text(formattedDate, color = BeuiSettingsTokens.secondaryInk(), fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                if (item.deleteAfterSend) {
                    Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFFF59E0B).copy(alpha = 0.14f)).padding(horizontal = 7.dp, vertical = 2.dp)) {
                        Text(if (isEnglish) "Auto-delete" else "حذف خودکار", color = Color(0xFFF59E0B), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            HorizontalDivider(color = BeuiSettingsTokens.cardBorder().copy(alpha = 0.5f))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isPending) {
                    TextButton(onClick = onSendNow) {
                        Icon(Icons.AutoMirrored.Filled.Send, null, tint = Color(0xFF10B981), modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isEnglish) "Send Now" else "ارسال فوری", color = Color(0xFF10B981), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = onCancel) {
                        Icon(Icons.Default.Cancel, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isEnglish) "Cancel" else "لغو", color = Color(0xFFF59E0B), fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Delete, null, tint = Color(0xFFEF4444).copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ScheduleDateTimeCard(
    scheduledAtMs: Long,
    onScheduledAtChange: (Long) -> Unit,
    settings: AppSettings,
    isEnglish: Boolean
) {
    val context = LocalContext.current
    val accent = LocalAppPaletteTokens.current.accent
    val onAccent = LocalAppPaletteTokens.current.onAccent

    // Local calendar mode toggle (starts synced with settings.calendarType, toggleable inline between Jalali & Gregorian)
    var useJalali by remember(settings.calendarType) {
        mutableStateOf(settings.calendarType == "JALALI")
    }
    var tickSoundEnabled by remember { mutableStateOf(true) }

    val activeCalType = if (useJalali) "JALALI" else "GREGORIAN"
    val cal = remember(scheduledAtMs) {
        Calendar.getInstance().apply {
            timeInMillis = scheduledAtMs
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    val curGy = cal.get(Calendar.YEAR)
    val curGm = cal.get(Calendar.MONTH) + 1 // 1..12
    val curGd = cal.get(Calendar.DAY_OF_MONTH)
    val curHour = cal.get(Calendar.HOUR_OF_DAY)
    val curMinute = cal.get(Calendar.MINUTE)

    val jDate = remember(curGy, curGm, curGd) {
        CalibratedDateFormatter.gregorianToJalali(curGy, curGm, curGd)
    }

    // Year range: current year .. current year + 5
    val nowCal = remember { Calendar.getInstance() }
    val baseYear = remember(useJalali) {
        if (useJalali) {
            CalibratedDateFormatter.gregorianToJalali(
                nowCal.get(Calendar.YEAR),
                nowCal.get(Calendar.MONTH) + 1,
                nowCal.get(Calendar.DAY_OF_MONTH)
            ).year
        } else {
            nowCal.get(Calendar.YEAR)
        }
    }
    val yearNumbers = remember(baseYear) { (baseYear..(baseYear + 5)).toList() }
    val yearLabels = remember(yearNumbers) { yearNumbers.map { it.toString() } }
    val monthLabels = remember(activeCalType, settings.language) {
        CalibratedDateFormatter.monthNames(activeCalType, settings.language)
    }

    val selYear = if (useJalali) jDate.year else curGy
    val selMonth1 = if (useJalali) jDate.month else curGm
    val selDay = if (useJalali) jDate.day else curGd

    val maxDaysInSelMonth = remember(useJalali, selYear, selMonth1) {
        if (useJalali) CalibratedDateFormatter.jalaliDaysInMonth(selYear, selMonth1)
        else CalibratedDateFormatter.gregorianDaysInMonth(selYear, selMonth1)
    }
    val dayLabels = remember(maxDaysInSelMonth) { (1..maxDaysInSelMonth).map { it.toString() } }
    val hourLabels = remember { (0..23).map { String.format(Locale.US, "%02d", it) } }
    val minuteLabels = remember { (0..59).map { String.format(Locale.US, "%02d", it) } }

    val yearIdx = yearNumbers.indexOf(selYear).coerceIn(0, yearNumbers.lastIndex)
    val monthIdx = (selMonth1 - 1).coerceIn(0, 11)
    val dayIdx = (selDay - 1).coerceIn(0, (maxDaysInSelMonth - 1).coerceAtLeast(0))

    fun commitDateTime(
        newYear: Int = selYear,
        newMonth1: Int = selMonth1,
        newDay: Int = selDay,
        newHour: Int = curHour,
        newMinute: Int = curMinute
    ) {
        val clampedDay = if (useJalali) {
            newDay.coerceIn(1, CalibratedDateFormatter.jalaliDaysInMonth(newYear, newMonth1))
        } else {
            newDay.coerceIn(1, CalibratedDateFormatter.gregorianDaysInMonth(newYear, newMonth1))
        }
        val (gy, gm, gd) = if (useJalali) {
            val g = CalibratedDateFormatter.jalaliToGregorian(newYear, newMonth1, clampedDay)
            Triple(g.year, g.month, g.day)
        } else {
            Triple(newYear, newMonth1, clampedDay)
        }
        val nextCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, gy)
            set(Calendar.MONTH, gm - 1)
            set(Calendar.DAY_OF_MONTH, gd)
            set(Calendar.HOUR_OF_DAY, newHour.coerceIn(0, 23))
            set(Calendar.MINUTE, newMinute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        onScheduledAtChange(nextCal.timeInMillis)
    }

    val dateFormatted = remember(scheduledAtMs, activeCalType, settings.jalaliDayOffset, settings.language) {
        CalibratedDateFormatter.formatDayHeader(scheduledAtMs, activeCalType, settings.jalaliDayOffset, settings.language)
    }
    val timeFormatted = String.format(Locale.US, "%02d:%02d", curHour, curMinute)

    val wheelTrayBg = if (BeuiSettingsTokens.isDark()) Color(0xFF0E1015) else Color(0xFFF6F7FA)
    val highlightPillBg = if (BeuiSettingsTokens.isDark()) Color.White.copy(alpha = 0.085f) else Color.Black.copy(alpha = 0.055f)
    val highlightPillBorder = accent.copy(alpha = 0.35f)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = BeuiSettingsTokens.cardBg(),
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Live Formatted Summary Header + Countdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.CalendarMonth, null, tint = accent, modifier = Modifier.size(19.dp))
                    Text(
                        text = "$dateFormatted  ·  $timeFormatted",
                        color = BeuiSettingsTokens.primaryInk(),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = formatRelativeCountdown(scheduledAtMs, isEnglish),
                    color = accent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // 2. Quick Time Presets Strip
            val presets = listOf(
                (if (isEnglish) "+15 min" else "+۱۵ دقیقه") to { System.currentTimeMillis() + 15L * 60_000L },
                (if (isEnglish) "+1 hour" else "+۱ ساعت") to { System.currentTimeMillis() + 60L * 60_000L },
                (if (isEnglish) "Tonight 21:00" else "امشب ۲۱:۰۰") to {
                    Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, 21); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                        if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
                    }.timeInMillis
                },
                (if (isEnglish) "Tomorrow 09:00" else "فردا ۰۹:۰۰") to {
                    Calendar.getInstance().apply {
                        add(Calendar.DAY_OF_YEAR, 1)
                        set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { (label, computeMs) ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(BeuiSettingsTokens.iconBadgeBg())
                            .border(0.8.dp, BeuiSettingsTokens.cardBorder(), RoundedCornerShape(999.dp))
                            .clickable {
                                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                onScheduledAtChange(computeMs())
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(label, color = BeuiSettingsTokens.primaryInk(), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // 3. Date 3D WheelPicker Tray (Month · Day · Year — exact Motion WheelPicker design)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(wheelTrayBg)
                    .border(0.9.dp, BeuiSettingsTokens.cardBorder(), RoundedCornerShape(24.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                // Unified center selection band across Month · Day · Year
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(highlightPillBg)
                        .border(0.8.dp, highlightPillBorder, RoundedCornerShape(13.dp))
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MotionWheelPicker(
                        options = monthLabels,
                        selectedIndex = monthIdx,
                        onSelectedIndexChange = { newIdx ->
                            commitDateTime(newMonth1 = newIdx + 1)
                        },
                        visibleCount = 5,
                        itemHeight = 38.dp,
                        soundEnabled = tickSoundEnabled,
                        fadeBgColor = wheelTrayBg,
                        modifier = Modifier.weight(1.45f)
                    )
                    MotionWheelPicker(
                        options = dayLabels,
                        selectedIndex = dayIdx,
                        onSelectedIndexChange = { newIdx ->
                            commitDateTime(newDay = newIdx + 1)
                        },
                        visibleCount = 5,
                        itemHeight = 38.dp,
                        soundEnabled = tickSoundEnabled,
                        tabularNums = true,
                        fadeBgColor = wheelTrayBg,
                        modifier = Modifier.weight(0.75f)
                    )
                    MotionWheelPicker(
                        options = yearLabels,
                        selectedIndex = yearIdx,
                        onSelectedIndexChange = { newIdx ->
                            val pickedYear = yearNumbers.getOrElse(newIdx) { selYear }
                            commitDateTime(newYear = pickedYear)
                        },
                        visibleCount = 5,
                        itemHeight = 38.dp,
                        soundEnabled = tickSoundEnabled,
                        tabularNums = true,
                        fadeBgColor = wheelTrayBg,
                        modifier = Modifier.weight(1.0f)
                    )
                }
            }

            // 4. Time 3D WheelPicker Tray (Hour : Minute in LTR numerical order)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(wheelTrayBg)
                        .border(0.9.dp, BeuiSettingsTokens.cardBorder(), RoundedCornerShape(24.dp))
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(highlightPillBg)
                            .border(0.8.dp, highlightPillBorder, RoundedCornerShape(13.dp))
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        MotionWheelPicker(
                            options = hourLabels,
                            selectedIndex = curHour,
                            onSelectedIndexChange = { h -> commitDateTime(newHour = h) },
                            visibleCount = 3,
                            itemHeight = 40.dp,
                            soundEnabled = tickSoundEnabled,
                            tabularNums = true,
                            fadeBgColor = wheelTrayBg,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = ":",
                            color = accent,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        MotionWheelPicker(
                            options = minuteLabels,
                            selectedIndex = curMinute,
                            onSelectedIndexChange = { m -> commitDateTime(newMinute = m) },
                            visibleCount = 3,
                            itemHeight = 40.dp,
                            soundEnabled = tickSoundEnabled,
                            tabularNums = true,
                            fadeBgColor = wheelTrayBg,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 5. Footer Controls: Tick Sound Switch + Inline Jalali/Gregorian Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { tickSoundEnabled = !tickSoundEnabled }
                        .padding(end = 6.dp)
                ) {
                    Switch(
                        checked = tickSoundEnabled,
                        onCheckedChange = { tickSoundEnabled = it },
                        modifier = Modifier.scale(0.80f)
                    )
                    Text(
                        text = if (isEnglish) "Tick sound" else "صدای تیک",
                        color = BeuiSettingsTokens.secondaryInk(),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Inline Jalali / Gregorian calendar switch pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(BeuiSettingsTokens.iconBadgeBg())
                        .border(0.7.dp, BeuiSettingsTokens.cardBorder(), RoundedCornerShape(999.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf(
                        true to (if (isEnglish) "Jalali" else "شمسی"),
                        false to (if (isEnglish) "Gregorian" else "میلادی")
                    ).forEach { (jalaliOpt, label) ->
                        val isSel = useJalali == jalaliOpt
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isSel) accent else Color.Transparent)
                                .clickable {
                                    SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                    useJalali = jalaliOpt
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (isSel) onAccent else BeuiSettingsTokens.secondaryInk(),
                                fontSize = 11.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExactAlarmPrecisionHint(isEnglish: Boolean) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFF59E0B).copy(alpha = 0.12f),
        border = BorderStroke(0.8.dp, Color(0xFFF59E0B).copy(alpha = 0.40f)),
        modifier = Modifier.fillMaxWidth().clickable { ScheduledSmsScheduler.openExactAlarmSettings(context) }
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Default.WarningAmber, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(20.dp))
            Text(
                text = if (isEnglish) "For minute-exact background sending when closed, tap to allow Exact Alarms."
                else "برای ارسال دقیق سرِ ثانیه وقتی برنامه بسته است، اینجا بزنید و مجوز آلارم دقیق را فعال کنید.",
                color = BeuiSettingsTokens.primaryInk(), fontSize = 11.5.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MultiContactPickerDialog(
    conversations: List<ConversationSummary>,
    initiallySelected: List<PickedRecipient>,
    isEnglish: Boolean,
    onConfirm: (List<PickedRecipient>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val accent = LocalAppPaletteTokens.current.accent
    val onAccent = LocalAppPaletteTokens.current.onAccent

    var allContacts by remember { mutableStateOf<List<PickedRecipient>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var manualPhone by remember { mutableStateOf("") }
    val selectedMap = remember { mutableStateListOf<PickedRecipient>().apply { addAll(initiallySelected) } }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            val map = linkedMapOf<String, PickedRecipient>()
            val phonebook: List<DeviceContact> = DeviceContactsHelper.loadAllContacts(context)
            for (c in phonebook) {
                val norm = SpamFilterEngine.normalizePhone(c.phone)
                if (norm.isNotBlank() && !map.containsKey(norm)) map[norm] = PickedRecipient(c.phone, norm, c.name)
            }
            for (conv in conversations) {
                val norm = conv.normalizedAddress
                if (norm.isNotBlank() && !map.containsKey(norm)) map[norm] = PickedRecipient(conv.address, norm, conv.displayName.ifBlank { conv.address })
            }
            map.values.toList()
        }
        allContacts = loaded
    }

    val filtered = remember(allContacts, searchQuery) {
        if (searchQuery.isBlank()) allContacts
        else allContacts.filter { it.name.contains(searchQuery, ignoreCase = true) || it.phone.contains(searchQuery, ignoreCase = true) }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp), color = BeuiSettingsTokens.canvasBg(),
            border = BorderStroke(0.9.dp, BeuiSettingsTokens.cardBorder()),
            modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.84f)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (isEnglish) "Select Contacts (${selectedMap.size})" else "انتخاب مخاطبین (${selectedMap.size})", color = BeuiSettingsTokens.primaryInk(), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, null, tint = BeuiSettingsTokens.secondaryInk()) }
                }
                OutlinedTextField(
                    value = searchQuery, onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(19.dp)) },
                    placeholder = { Text(if (isEnglish) "Search name or phone..." else "جستجوی نام یا شماره...") },
                    singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = manualPhone, onValueChange = { manualPhone = it },
                        placeholder = { Text(if (isEnglish) "Add number manually (e.g. 0912...)" else "افزودن شماره دستی (مثلاً 0912...)") },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(accent).clickable {
                            val clean = manualPhone.trim()
                            if (clean.length >= 3) {
                                val norm = SpamFilterEngine.normalizePhone(clean)
                                if (selectedMap.none { it.normalized == norm }) selectedMap.add(0, PickedRecipient(clean, norm, clean))
                                manualPhone = ""
                            }
                        },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.Add, null, tint = onAccent, modifier = Modifier.size(22.dp)) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        val existing = selectedMap.map { it.normalized }.toHashSet()
                        filtered.forEach { c -> if (existing.add(c.normalized)) selectedMap.add(c) }
                    }) { Text(if (isEnglish) "Select All (${filtered.size})" else "انتخاب همه (${filtered.size})", color = accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold) }
                    if (selectedMap.isNotEmpty()) {
                        TextButton(onClick = { selectedMap.clear() }) { Text(if (isEnglish) "Clear Selection" else "لغو همه", color = Color(0xFFEF4444), fontSize = 12.5.sp) }
                    }
                }
                LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BeuiSettingsTokens.cardBg()).border(0.7.dp, BeuiSettingsTokens.cardBorder(), RoundedCornerShape(16.dp))) {
                    items(filtered, key = { it.normalized }) { contact ->
                        val isChecked = selectedMap.any { it.normalized == contact.normalized }
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (isChecked) selectedMap.removeAll { it.normalized == contact.normalized } else selectedMap.add(contact)
                            }.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    if (checked) { if (selectedMap.none { it.normalized == contact.normalized }) selectedMap.add(contact) }
                                    else selectedMap.removeAll { it.normalized == contact.normalized }
                                },
                                colors = CheckboxDefaults.colors(checkedColor = accent, checkmarkColor = onAccent)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(contact.name, color = BeuiSettingsTokens.primaryInk(), fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(contact.phone, color = BeuiSettingsTokens.secondaryInk(), fontSize = 11.5.sp, maxLines = 1)
                            }
                        }
                        HorizontalDivider(color = BeuiSettingsTokens.cardBorder().copy(alpha = 0.45f))
                    }
                }
                Button(onClick = { onConfirm(selectedMap.toList()) }, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = accent), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Icon(Icons.Default.Check, null, tint = onAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isEnglish) "Confirm (${selectedMap.size} selected)" else "تایید (${selectedMap.size} مخاطب)", color = onAccent, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
