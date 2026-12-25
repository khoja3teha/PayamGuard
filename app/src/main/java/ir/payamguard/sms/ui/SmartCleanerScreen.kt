package ir.payamguard.sms.ui

import android.widget.Toast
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoDelete
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.payamguard.sms.data.AppSettings
import ir.payamguard.sms.data.TrashedSmsEntity
import ir.payamguard.sms.domain.CalibratedDateFormatter
import ir.payamguard.sms.domain.SmartCleanerEngine
import java.util.concurrent.TimeUnit

@Composable
fun SmartCleanerScreen(
    viewModel: PayamGuardViewModel,
    settings: AppSettings,
    quarantinedCount: Int,
    isEnglish: Boolean
) {
    val context = LocalContext.current
    val accent = LocalAppPaletteTokens.current.accent
    val onAccent = LocalAppPaletteTokens.current.onAccent

    val report by viewModel.cleanerReport.collectAsState()
    val isScanning by viewModel.isScanningCleaner.collectAsState()
    val trashedItems by viewModel.trashedSms.collectAsState()

    var activeTab by remember { mutableIntStateOf(0) }
    var otpHoursFilter by remember(settings.autoCleanOtpHours) { mutableIntStateOf(settings.autoCleanOtpHours) }
    var oldDaysFilter by remember { mutableIntStateOf(90) }
    var keywordQuery by remember { mutableStateOf("") }

    var previewCategory by remember { mutableStateOf<SmartCleanerEngine.CleanerCategory?>(null) }
    var showEmptyTrashConfirm by remember { mutableStateOf(false) }
    var showClearQuarantineConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(otpHoursFilter, oldDaysFilter, settings.cleanerProtectBank, settings.cleanerProtectContacts) {
        viewModel.scanForSmartCleaner(otpExpiryHours = otpHoursFilter, oldDaysThreshold = oldDaysFilter, customKeyword = keywordQuery)
    }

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
                0 to (if (isEnglish) "Clean" else "پاک‌سازی"),
                1 to (if (isEnglish) "Auto-Clean" else "خودکار"),
                2 to (if (isEnglish) "Trash (${trashedItems.size})" else "سطل زباله (${trashedItems.size})")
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
                    Text(label, color = if (isSel) onAccent else BeuiSettingsTokens.secondaryInk(), fontSize = 12.5.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        when (activeTab) {
            0 -> {
                val curReport = report
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(shape = RoundedCornerShape(20.dp), color = BeuiSettingsTokens.cardBg(), border = BorderStroke(0.9.dp, accent.copy(alpha = 0.35f)), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Box(modifier = Modifier.size(50.dp).clip(CircleShape).background(accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                                if (isScanning) CircularProgressIndicator(color = accent, strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
                                else Icon(Icons.Default.CleaningServices, null, tint = accent, modifier = Modifier.size(25.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                val quickCount = (curReport?.uniqueQuickCleanCount ?: 0) + quarantinedCount
                                Text(
                                    text = if (isScanning) (if (isEnglish) "Scanning inbox offline..." else "در حال اسکن آفلاین پیامک‌ها...")
                                    else (if (isEnglish) "$quickCount clutter messages found" else "$quickCount پیام اضافی قابل پاک‌سازی"),
                                    color = BeuiSettingsTokens.primaryInk(), fontSize = 15.sp, fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isEnglish) "Scanned ${curReport?.scannedTotal ?: 0} SMS · ${curReport?.protectedSkipped ?: 0} starred/pinned locked"
                                    else "بررسی ${curReport?.scannedTotal ?: 0} پیامک · ${curReport?.protectedSkipped ?: 0} مورد ستاره‌دار/سنجاق‌شده محافظت شد",
                                    color = BeuiSettingsTokens.secondaryInk(), fontSize = 11.5.sp
                                )
                            }
                            IconButton(onClick = { SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT); viewModel.scanForSmartCleaner(otpHoursFilter, oldDaysFilter, keywordQuery) }) {
                                Icon(Icons.Default.Refresh, null, tint = accent, modifier = Modifier.size(22.dp))
                            }
                        }
                    }

                    BeuiSettingsSectionHeader(if (isEnglish) "Safety Shields" else "سپرهای محافظت خودکار")
                    BeuiSettingsGroup {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Shield, null, tint = Color(0xFF10B981), modifier = Modifier.size(18.dp))
                            Text(
                                text = if (isEnglish) "Starred messages & Pinned chats are always locked." else "پیام‌های ستاره‌دار و گفتگوهای سنجاق‌شده همیشه قفل و ایمن می‌مانند.",
                                color = Color(0xFF10B981), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)
                            )
                        }
                        BeuiRowDivider(indented = false)
                        BeuiToggleRow(
                            icon = Icons.Default.AccountBalance,
                            title = if (isEnglish) "Protect Bank Transactions" else "محافظت از پیامک‌های بانکی",
                            subtitle = if (isEnglish) "Keep deposit, withdrawal & balance records safe" else "جلوگیری از حذف واریزها، برداشت‌ها و رسیدهای بانکی",
                            checked = settings.cleanerProtectBank
                        ) { v -> viewModel.updateSettings { it.copy(cleanerProtectBank = v) } }
                        BeuiRowDivider()
                        BeuiToggleRow(
                            icon = Icons.Default.Contacts,
                            title = if (isEnglish) "Protect Phone Contacts" else "محافظت از مخاطبین ذخیره در گوشی",
                            subtitle = if (isEnglish) "Exclude saved contacts from Promo & Old Message scans" else "مخاطبین دفترچه تلفن وارد لیست حذف تبلیغات و پیام‌های قدیمی نشوند",
                            checked = settings.cleanerProtectContacts
                        ) { v -> viewModel.updateSettings { it.copy(cleanerProtectContacts = v) } }
                    }

                    BeuiSettingsSectionHeader(if (isEnglish) "Smart Categories (Tap to Preview)" else "دسته‌بندی‌های هوشمند (لمس برای پیش‌نمایش)")

                    CleanerCategoryCard(
                        icon = Icons.Default.Key, iconTint = Color(0xFF38BDF8),
                        title = if (isEnglish) SmartCleanerEngine.CleanerCategory.EXPIRED_OTP.titleEn else SmartCleanerEngine.CleanerCategory.EXPIRED_OTP.titleFa,
                        subtitle = if (isEnglish) SmartCleanerEngine.CleanerCategory.EXPIRED_OTP.descEn else SmartCleanerEngine.CleanerCategory.EXPIRED_OTP.descFa,
                        count = curReport?.expiredOtps?.size ?: 0, isEnglish = isEnglish,
                        onClick = { previewCategory = SmartCleanerEngine.CleanerCategory.EXPIRED_OTP },
                        extraFooter = {
                            CleanerInlineChipStrip(
                                options = listOf(1 to (if (isEnglish) "1h+" else "۱ ساعت+"), 24 to (if (isEnglish) "24h+" else "۲۴ ساعت+"), 72 to (if (isEnglish) "3d+" else "۳ روز+")),
                                selected = otpHoursFilter, onSelect = { otpHoursFilter = it }
                            )
                        }
                    )

                    CleanerCategoryCard(
                        icon = Icons.Default.Campaign, iconTint = Color(0xFFF59E0B),
                        title = if (isEnglish) SmartCleanerEngine.CleanerCategory.PROMO_ADS.titleEn else SmartCleanerEngine.CleanerCategory.PROMO_ADS.titleFa,
                        subtitle = if (isEnglish) SmartCleanerEngine.CleanerCategory.PROMO_ADS.descEn else SmartCleanerEngine.CleanerCategory.PROMO_ADS.descFa,
                        count = curReport?.promoAds?.size ?: 0, isEnglish = isEnglish,
                        onClick = { previewCategory = SmartCleanerEngine.CleanerCategory.PROMO_ADS }
                    )

                    CleanerCategoryCard(
                        icon = Icons.Default.PersonOff, iconTint = Color(0xFFA78BFA),
                        title = if (isEnglish) SmartCleanerEngine.CleanerCategory.UNKNOWN_OLD.titleEn else SmartCleanerEngine.CleanerCategory.UNKNOWN_OLD.titleFa,
                        subtitle = if (isEnglish) SmartCleanerEngine.CleanerCategory.UNKNOWN_OLD.descEn else SmartCleanerEngine.CleanerCategory.UNKNOWN_OLD.descFa,
                        count = curReport?.unknownOld?.size ?: 0, isEnglish = isEnglish,
                        onClick = { previewCategory = SmartCleanerEngine.CleanerCategory.UNKNOWN_OLD }
                    )

                    CleanerCategoryCard(
                        icon = Icons.Default.History, iconTint = Color(0xFFFB7185),
                        title = if (isEnglish) SmartCleanerEngine.CleanerCategory.OLD_MESSAGES.titleEn else SmartCleanerEngine.CleanerCategory.OLD_MESSAGES.titleFa,
                        subtitle = if (isEnglish) SmartCleanerEngine.CleanerCategory.OLD_MESSAGES.descEn else SmartCleanerEngine.CleanerCategory.OLD_MESSAGES.descFa,
                        count = curReport?.oldMessages?.size ?: 0, isEnglish = isEnglish,
                        onClick = { previewCategory = SmartCleanerEngine.CleanerCategory.OLD_MESSAGES },
                        extraFooter = {
                            CleanerInlineChipStrip(
                                options = listOf(30 to (if (isEnglish) "1 mo+" else "۱ ماه+"), 90 to (if (isEnglish) "3 mo+" else "۳ ماه+"), 180 to (if (isEnglish) "6 mo+" else "۶ ماه+"), 365 to (if (isEnglish) "1 yr+" else "۱ سال+")),
                                selected = oldDaysFilter, onSelect = { oldDaysFilter = it }
                            )
                        }
                    )

                    CleanerCategoryCard(
                        icon = Icons.Default.ErrorOutline, iconTint = Color(0xFFEF4444),
                        title = if (isEnglish) SmartCleanerEngine.CleanerCategory.FAILED_SMS.titleEn else SmartCleanerEngine.CleanerCategory.FAILED_SMS.titleFa,
                        subtitle = if (isEnglish) SmartCleanerEngine.CleanerCategory.FAILED_SMS.descEn else SmartCleanerEngine.CleanerCategory.FAILED_SMS.descFa,
                        count = curReport?.failedSms?.size ?: 0, isEnglish = isEnglish,
                        onClick = { previewCategory = SmartCleanerEngine.CleanerCategory.FAILED_SMS }
                    )

                    CleanerCategoryCard(
                        icon = Icons.Default.Block, iconTint = Color(0xFFEC4899),
                        title = if (isEnglish) "Quarantined Spam Folder" else "تخلیه پیام‌های قرنطینه اسپم",
                        subtitle = if (isEnglish) "Empty all blocked & quarantined spam messages at once" else "پاک‌سازی یک‌جای پیامک‌های اسپم مسدودشده در قرنطینه",
                        count = quarantinedCount, isEnglish = isEnglish,
                        onClick = { if (quarantinedCount > 0) showClearQuarantineConfirm = true }
                    )

                    BeuiSettingsSectionHeader(if (isEnglish) "Clean by Custom Keyword" else "پاک‌سازی بر اساس کلیدواژه دلخواه")
                    BeuiSettingsGroup {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = keywordQuery, onValueChange = { keywordQuery = it },
                                    placeholder = { Text(if (isEnglish) "e.g. discount, lottery, code..." else "مثلاً: تخفیف، قرعه‌کشی، جشنواره...") },
                                    singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)
                                )
                                Button(
                                    enabled = keywordQuery.isNotBlank(),
                                    onClick = {
                                        SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                        viewModel.scanForSmartCleaner(otpHoursFilter, oldDaysFilter, keywordQuery)
                                        previewCategory = SmartCleanerEngine.CleanerCategory.KEYWORD_MATCH
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                                ) { Icon(Icons.Default.Search, null, tint = onAccent, modifier = Modifier.size(20.dp)) }
                            }
                            Text(
                                text = if (isEnglish) "Finds all messages containing your phrase so you can preview & delete them safely."
                                else "تمام پیامک‌های حاوی کلمه واردشده را پیدا می‌کند تا قبل از حذف آن‌ها را بررسی کنید.",
                                color = BeuiSettingsTokens.secondaryInk(), fontSize = 11.5.sp
                            )
                        }
                    }
                }
            }

            1 -> {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isEnglish) "Keep your inbox tidy automatically and 100% offline. Auto-cleaned OTPs are moved to Trash first so you can still restore them if needed."
                        else "صندوق پیامک را به‌صورت کاملاً آفلاین و خودکار تمیز نگه دارید. رمزهای پویای پاک‌شده ابتدا به سطل زباله منتقل می‌شوند تا در صورت نیاز قابل بازگردانی باشند.",
                        color = BeuiSettingsTokens.secondaryInk(), fontSize = 13.sp, lineHeight = 19.sp
                    )
                    BeuiSettingsSectionHeader(if (isEnglish) "Auto-Clean Expired OTPs" else "حذف خودکار رمزهای پویا")
                    BeuiSettingsGroup {
                        BeuiToggleRow(
                            icon = Icons.Default.AutoDelete,
                            title = if (isEnglish) "Auto-Clean OTP Codes" else "حذف خودکار رمزهای پویا و کد تایید",
                            subtitle = if (isEnglish) "Automatically clears old OTP codes while keeping starred & bank receipts safe"
                            else "پاک‌سازی خودکار کدهای تایید قدیمی بدون دست زدن به پیام‌های ستاره‌دار و رسیدهای بانکی",
                            checked = settings.autoCleanOtpEnabled
                        ) { enabled -> viewModel.updateSettings { it.copy(autoCleanOtpEnabled = enabled) } }
                        if (settings.autoCleanOtpEnabled) {
                            BeuiRowDivider(indented = false)
                            BeuiChipRow(
                                title = if (isEnglish) "Clean OTPs Older Than" else "حذف رمزهای پویای قدیمی‌تر از",
                                options = listOf(1 to (if (isEnglish) "1 Hour" else "۱ ساعت"), 24 to (if (isEnglish) "24 Hours" else "۲۴ ساعت"), 72 to (if (isEnglish) "3 Days" else "۳ روز")),
                                selected = settings.autoCleanOtpHours
                            ) { h -> viewModel.updateSettings { it.copy(autoCleanOtpHours = h) } }
                        }
                    }
                    BeuiSettingsSectionHeader(if (isEnglish) "Quarantine & Trash Retention" else "نگهداری قرنطینه و سطل زباله")
                    BeuiSettingsGroup {
                        BeuiChipRow(
                            title = if (isEnglish) "Auto-Empty Spam Quarantine" else "تخلیه خودکار قرنطینه اسپم",
                            options = listOf(0 to (if (isEnglish) "Off" else "خاموش"), 7 to (if (isEnglish) "After 7 Days" else "بعد از ۷ روز"), 30 to (if (isEnglish) "After 30 Days" else "بعد از ۳۰ روز")),
                            selected = settings.autoCleanQuarantineDays
                        ) { days -> viewModel.updateSettings { it.copy(autoCleanQuarantineDays = days) } }
                        BeuiRowDivider(indented = false)
                        BeuiChipRow(
                            title = if (isEnglish) "Trash Recovery Window" else "مدت نگهداری پیام‌ها در سطل زباله",
                            options = listOf(7 to (if (isEnglish) "7 Days" else "۷ روز"), 30 to (if (isEnglish) "30 Days" else "۳۰ روز")),
                            selected = settings.trashRetentionDays
                        ) { days -> viewModel.updateSettings { it.copy(trashRetentionDays = days) } }
                    }
                    Button(
                        onClick = {
                            SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                            viewModel.runAutoCleanNow { affected ->
                                Toast.makeText(
                                    context,
                                    if (affected > 0) (if (isEnglish) "Auto-clean processed $affected items" else "$affected مورد به‌صورت خودکار پاک‌سازی شد")
                                    else (if (isEnglish) "Nothing due for auto-clean right now" else "موردی برای پاک‌سازی خودکار وجود نداشت"),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, null, tint = onAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isEnglish) "Run Auto-Clean Now" else "اجرای پاک‌سازی خودکار همین الان", color = onAccent, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            else -> {
                if (trashedItems.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(32.dp)) {
                            Icon(Icons.Default.DeleteOutline, null, tint = accent.copy(alpha = 0.65f), modifier = Modifier.size(56.dp))
                            Text(if (isEnglish) "Trash is empty" else "سطل زباله خالی است", color = BeuiSettingsTokens.primaryInk(), fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (isEnglish) "Messages deleted through Smart Cleaner stay here for ${settings.trashRetentionDays} days so you can restore them anytime."
                                else "پیام‌هایی که از طریق پاک‌سازی هوشمند حذف می‌شوند تا ${settings.trashRetentionDays} روز اینجا می‌مانند و با همان تاریخ اصلی قابل بازگردانی هستند.",
                                color = BeuiSettingsTokens.secondaryInk(), fontSize = 12.5.sp, textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item(key = "trash_toolbar") {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.restoreFromTrash(trashedItems) { restored ->
                                            SoundEffectsManager.play(context, AmessagesSound.STAR_POP)
                                            Toast.makeText(context, if (isEnglish) "Restored $restored messages to Inbox" else "$restored پیام با موفقیت به اینباکس بازگردانی شد", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp), border = BorderStroke(0.9.dp, Color(0xFF10B981).copy(alpha = 0.55f)), modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.RestoreFromTrash, null, tint = Color(0xFF10B981), modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(if (isEnglish) "Restore All" else "بازگردانی همه", color = Color(0xFF10B981), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = { showEmptyTrashConfirm = true },
                                    shape = RoundedCornerShape(14.dp), border = BorderStroke(0.9.dp, Color(0xFFEF4444).copy(alpha = 0.50f)), modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.DeleteForever, null, tint = Color(0xFFEF4444), modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(if (isEnglish) "Empty Trash" else "تخلیه کامل", color = Color(0xFFEF4444), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        items(trashedItems, key = { it.id }) { item ->
                            TrashSmsItemCard(
                                item = item, settings = settings, isEnglish = isEnglish,
                                onRestore = {
                                    viewModel.restoreFromTrash(listOf(item)) { okCount ->
                                        if (okCount > 0) {
                                            SoundEffectsManager.play(context, AmessagesSound.STAR_POP)
                                            Toast.makeText(context, if (isEnglish) "Message restored to Inbox" else "پیام به اینباکس بازگردانی شد", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                onDeleteForever = { viewModel.permanentlyDeleteTrashItem(item) }
                            )
                        }
                        item { Spacer(Modifier.height(24.dp)) }
                    }
                }
            }
        }
    }

    previewCategory?.let { cat ->
        val candidates = report?.itemsFor(cat) ?: emptyList()
        CleanerPreviewDeleteDialog(
            category = cat, candidates = candidates, settings = settings, isEnglish = isEnglish,
            onConfirmDelete = { chosen, moveToTrash ->
                viewModel.cleanSelectedCandidates(chosen, moveToTrash, otpHoursFilter, oldDaysFilter, keywordQuery) { deleted ->
                    SoundEffectsManager.play(context, AmessagesSound.STAR_POP)
                    Toast.makeText(
                        context,
                        if (moveToTrash) (if (isEnglish) "Moved $deleted messages to Trash" else "$deleted پیام به سطل زباله منتقل شد")
                        else (if (isEnglish) "Permanently deleted $deleted messages" else "$deleted پیام به‌طور کامل حذف شد"),
                        Toast.LENGTH_SHORT
                    ).show()
                    previewCategory = null
                }
            },
            onDismiss = { previewCategory = null }
        )
    }

    if (showClearQuarantineConfirm) {
        AlertDialog(
            onDismissRequest = { showClearQuarantineConfirm = false },
            title = { Text(if (isEnglish) "Empty Spam Quarantine?" else "تخلیه کامل قرنطینه اسپم؟") },
            text = { Text(if (isEnglish) "Delete all $quarantinedCount quarantined spam messages permanently?" else "آیا تمام $quarantinedCount پیامک قرنطینه‌شده اسپم حذف شوند؟") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearQuarantineConfirm = false
                        viewModel.clearQuarantineFromCleaner { n ->
                            Toast.makeText(context, if (isEnglish) "Cleared $n spam messages" else "$n پیامک اسپم پاک‌سازی شد", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) { Text(if (isEnglish) "Delete All" else "حذف همه", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { showClearQuarantineConfirm = false }) { Text(if (isEnglish) "Cancel" else "انصراف") } }
        )
    }

    if (showEmptyTrashConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptyTrashConfirm = false },
            title = { Text(if (isEnglish) "Empty Trash Permanently?" else "تخلیه دائمی سطل زباله؟") },
            text = { Text(if (isEnglish) "All ${trashedItems.size} messages in Trash will be permanently erased and cannot be restored." else "تمام ${trashedItems.size} پیام موجود در سطل زباله برای همیشه پاک می‌شوند و دیگر قابل بازگردانی نیستند.") },
            confirmButton = {
                Button(
                    onClick = {
                        showEmptyTrashConfirm = false
                        viewModel.emptyTrash { Toast.makeText(context, if (isEnglish) "Trash emptied" else "سطل زباله تخلیه شد", Toast.LENGTH_SHORT).show() }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) { Text(if (isEnglish) "Empty" else "تخلیه", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { showEmptyTrashConfirm = false }) { Text(if (isEnglish) "Cancel" else "انصراف") } }
        )
    }
}

@Composable
private fun CleanerCategoryCard(
    icon: ImageVector, iconTint: Color, title: String, subtitle: String, count: Int,
    isEnglish: Boolean, onClick: () -> Unit, extraFooter: (@Composable () -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(18.dp), color = BeuiSettingsTokens.cardBg(),
        border = BorderStroke(0.8.dp, if (count > 0) iconTint.copy(alpha = 0.30f) else BeuiSettingsTokens.cardBorder()),
        modifier = Modifier.fillMaxWidth().clickable(enabled = count > 0, onClick = onClick)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(iconTint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = iconTint, modifier = Modifier.size(21.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, color = BeuiSettingsTokens.primaryInk(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(subtitle, color = BeuiSettingsTokens.secondaryInk(), fontSize = 11.5.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Box(modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(if (count > 0) iconTint.copy(alpha = 0.16f) else BeuiSettingsTokens.iconBadgeBg()).padding(horizontal = 10.dp, vertical = 5.dp)) {
                    Text(if (count > 0) "$count" else (if (isEnglish) "Clean" else "پاک"), color = if (count > 0) iconTint else BeuiSettingsTokens.secondaryInk(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (extraFooter != null) extraFooter()
        }
    }
}

@Composable
private fun <T> CleanerInlineChipStrip(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val accent = LocalAppPaletteTokens.current.accent
    val onAccent = LocalAppPaletteTokens.current.onAccent
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (value, label) ->
            val isSel = value == selected
            Box(
                modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(if (isSel) accent else BeuiSettingsTokens.iconBadgeBg())
                    .border(0.7.dp, if (isSel) accent else BeuiSettingsTokens.cardBorder(), RoundedCornerShape(999.dp))
                    .clickable { onSelect(value) }.padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(label, color = if (isSel) onAccent else BeuiSettingsTokens.secondaryInk(), fontSize = 11.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun TrashSmsItemCard(item: TrashedSmsEntity, settings: AppSettings, isEnglish: Boolean, onRestore: () -> Unit, onDeleteForever: () -> Unit) {
    val dateLabel = remember(item.originalDate, settings.calendarType, settings.jalaliDayOffset, settings.language) {
        CalibratedDateFormatter.formatDayHeader(item.originalDate, settings.calendarType, settings.jalaliDayOffset, settings.language)
    }
    val daysLeft = remember(item.expiresAt) { TimeUnit.MILLISECONDS.toDays((item.expiresAt - System.currentTimeMillis()).coerceAtLeast(0L)).coerceAtLeast(1L) }
    val tagLabel = when (item.categoryTag) {
        "OTP" -> if (isEnglish) "OTP" else "رمز پویا"; "PROMO" -> if (isEnglish) "Promo" else "تبلیغات"
        "UNKNOWN" -> if (isEnglish) "Unknown" else "ناشناس"; "OLD" -> if (isEnglish) "Old" else "قدیمی"
        "KEYWORD" -> if (isEnglish) "Keyword" else "کلیدواژه"; "FAILED" -> if (isEnglish) "Failed" else "ناموفق"
        else -> if (isEnglish) "Deleted" else "حذف‌شده"
    }

    Surface(shape = RoundedCornerShape(16.dp), color = BeuiSettingsTokens.cardBg(), border = BorderStroke(0.8.dp, BeuiSettingsTokens.cardBorder()), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(item.displayName.ifBlank { item.address }, color = BeuiSettingsTokens.primaryInk(), fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(BeuiSettingsTokens.iconBadgeBg()).padding(horizontal = 8.dp, vertical = 3.dp)) {
                    Text(tagLabel, color = BeuiSettingsTokens.secondaryInk(), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Text(item.body, color = BeuiSettingsTokens.primaryInk().copy(alpha = 0.88f), fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (isEnglish) "$dateLabel · expires in ${daysLeft}d" else "$dateLabel · $daysLeft روز تا حذف دائم", color = BeuiSettingsTokens.secondaryInk(), fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onRestore, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Icon(Icons.Default.RestoreFromTrash, null, tint = Color(0xFF10B981), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isEnglish) "Restore" else "بازگردانی", color = Color(0xFF10B981), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDeleteForever, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Delete, null, tint = Color(0xFFEF4444).copy(alpha = 0.85f), modifier = Modifier.size(17.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CleanerPreviewDeleteDialog(
    category: SmartCleanerEngine.CleanerCategory,
    candidates: List<SmartCleanerEngine.CleanerCandidate>,
    settings: AppSettings,
    isEnglish: Boolean,
    onConfirmDelete: (selected: List<SmartCleanerEngine.CleanerCandidate>, moveToTrash: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalAppPaletteTokens.current.accent
    val onAccent = LocalAppPaletteTokens.current.onAccent
    val selectedIds = remember(candidates) { mutableStateListOf<Long>().apply { addAll(candidates.map { it.sms.id }) } }
    var moveToTrash by remember { mutableStateOf(true) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp), color = BeuiSettingsTokens.canvasBg(),
            border = BorderStroke(0.9.dp, BeuiSettingsTokens.cardBorder()),
            modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.84f)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (isEnglish) category.titleEn else category.titleFa, color = BeuiSettingsTokens.primaryInk(), fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (isEnglish) "${selectedIds.size} of ${candidates.size} selected for deletion" else "${selectedIds.size} از ${candidates.size} پیام برای حذف انتخاب شده", color = BeuiSettingsTokens.secondaryInk(), fontSize = 12.sp)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, null, tint = BeuiSettingsTokens.secondaryInk()) }
                }

                if (candidates.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(if (isEnglish) "No matching messages found." else "پیامی با این مشخصات پیدا نشد.", color = BeuiSettingsTokens.secondaryInk(), fontSize = 14.sp)
                    }
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { selectedIds.clear(); selectedIds.addAll(candidates.map { it.sms.id }) }) {
                            Text(if (isEnglish) "Select All" else "انتخاب همه", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        TextButton(onClick = { selectedIds.clear() }) {
                            Text(if (isEnglish) "Unselect All" else "لغو انتخاب همه", color = BeuiSettingsTokens.secondaryInk(), fontSize = 12.sp)
                        }
                    }

                    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BeuiSettingsTokens.cardBg()).border(0.7.dp, BeuiSettingsTokens.cardBorder(), RoundedCornerShape(16.dp))) {
                        items(candidates, key = { it.sms.id }) { cand ->
                            val isChecked = cand.sms.id in selectedIds
                            val dateStr = remember(cand.sms.date, settings.calendarType, settings.jalaliDayOffset, settings.language) {
                                CalibratedDateFormatter.formatListTimestamp(cand.sms.date, settings.calendarType, settings.jalaliDayOffset, settings.language)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    if (isChecked) selectedIds.remove(cand.sms.id) else selectedIds.add(cand.sms.id)
                                }.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { c ->
                                        if (c) { if (cand.sms.id !in selectedIds) selectedIds.add(cand.sms.id) }
                                        else selectedIds.remove(cand.sms.id)
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = accent, checkmarkColor = onAccent)
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(cand.displayName, color = BeuiSettingsTokens.primaryInk(), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                        Text(dateStr, color = BeuiSettingsTokens.secondaryInk(), fontSize = 10.5.sp)
                                    }
                                    Text(cand.sms.body, color = BeuiSettingsTokens.secondaryInk(), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            HorizontalDivider(color = BeuiSettingsTokens.cardBorder().copy(alpha = 0.45f))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BeuiSettingsTokens.cardBg()).border(0.7.dp, BeuiSettingsTokens.cardBorder(), RoundedCornerShape(14.dp))
                            .clickable { moveToTrash = !moveToTrash }.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isEnglish) "Move to Recoverable Trash (${settings.trashRetentionDays}d)" else "انتقال به سطل زباله (${settings.trashRetentionDays} روزه)", color = BeuiSettingsTokens.primaryInk(), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            Text(if (isEnglish) "You can restore these messages anytime from the Trash tab" else "هر زمان پشیمان شدید از تب سطل زباله قابل بازگردانی است", color = BeuiSettingsTokens.secondaryInk(), fontSize = 11.sp)
                        }
                        Switch(checked = moveToTrash, onCheckedChange = { moveToTrash = it })
                    }

                    if (selectedIds.isNotEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            BenchoSlideToConfirm(
                                label = if (isEnglish) "Slide to clean ${selectedIds.size} SMS" else "بکشید برای حذف ${selectedIds.size} پیام",
                                confirmedLabel = if (isEnglish) "Cleaning..." else "در حال پاک‌سازی...",
                                onConfirm = { onConfirmDelete(candidates.filter { it.sms.id in selectedIds }, moveToTrash) }
                            )
                        }
                    }
                }
            }
        }
    }
}
