package ir.payamguard.sms.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.Telephony
import ir.payamguard.sms.domain.SpamFilterEngine
import ir.payamguard.sms.sms.DeviceSmsHelper
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

data class BackupExportResult(
    val success: Boolean,
    val smsCount: Int = 0,
    val rulesCount: Int = 0,
    val quarantinedCount: Int = 0,
    val starredCount: Int = 0,
    val cardsCount: Int = 0,
    val bytesWritten: Long = 0L,
    val errorMessage: String? = null
)

data class BackupRestoreResult(
    val success: Boolean,
    val smsRestored: Int = 0,
    val smsSkippedDuplicates: Int = 0,
    val smsSkippedNotDefault: Boolean = false,
    val settingsRestored: Boolean = false,
    val rulesRestored: Int = 0,
    val quarantinedRestored: Int = 0,
    val starredRestored: Int = 0,
    val cardsRestored: Int = 0,
    val errorMessage: String? = null
)

data class BackupPreviewInfo(
    val valid: Boolean,
    val createdAt: Long = 0L,
    val appVersion: String = "",
    val smsCount: Int = 0,
    val hasSettings: Boolean = false,
    val rulesCount: Int = 0,
    val quarantinedCount: Int = 0,
    val starredCount: Int = 0,
    val cardsCount: Int = 0,
    val errorMessage: String? = null
)

object OfflineBackupManager {
    private const val FORMAT_TAG = "AMESSAGES_OFFLINE_BACKUP"
    private const val FORMAT_VERSION = 1

    fun suggestedBackupFileName(): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(Date())
        return "Amessages_Backup_$stamp.ambak"
    }

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        includeMessages: Boolean,
        includeSettingsAndData: Boolean,
        onProgress: (percent: Float, step: Int, totalSteps: Int, stageFa: String, stageEn: String) -> Unit = { _, _, _, _, _ -> }
    ): BackupExportResult {
        return try {
            onProgress(4f, 0, 4, "آماده‌سازی پایگاه داده...", "Preparing local archive...")
            val db = PayamGuardDatabase.getInstance(context)
            val root = JSONObject().apply {
                put("format", FORMAT_TAG)
                put("version", FORMAT_VERSION)
                put("appVersion", "2.0.9")
                put("createdAt", System.currentTimeMillis())
            }

            var smsCount = 0
            if (includeMessages && DeviceSmsHelper.hasReadSmsPermission(context)) {
                val smsArr = JSONArray()
                val projection = arrayOf(
                    Telephony.Sms.ADDRESS,
                    Telephony.Sms.BODY,
                    Telephony.Sms.DATE,
                    Telephony.Sms.TYPE,
                    Telephony.Sms.READ,
                    Telephony.Sms.SEEN,
                    Telephony.Sms.STATUS
                )
                context.contentResolver.query(
                    Telephony.Sms.CONTENT_URI,
                    projection,
                    null,
                    null,
                    "${Telephony.Sms.DATE} ASC"
                )?.use { c ->
                    val addrIdx = c.getColumnIndex(Telephony.Sms.ADDRESS)
                    val bodyIdx = c.getColumnIndex(Telephony.Sms.BODY)
                    val dateIdx = c.getColumnIndex(Telephony.Sms.DATE)
                    val typeIdx = c.getColumnIndex(Telephony.Sms.TYPE)
                    val readIdx = c.getColumnIndex(Telephony.Sms.READ)
                    val seenIdx = c.getColumnIndex(Telephony.Sms.SEEN)
                    val statusIdx = c.getColumnIndex(Telephony.Sms.STATUS)

                    val totalCursor = c.count.coerceAtLeast(1)
                    val reportStep = (totalCursor / 25).coerceAtLeast(1)
                    onProgress(8f, 0, 4, "خواندن پیامک‌ها (۰ / $totalCursor)...", "Reading SMS (0 / $totalCursor)...")
                    while (c.moveToNext()) {
                        val obj = JSONObject().apply {
                            put("a", if (addrIdx >= 0) c.getString(addrIdx) ?: "" else "")
                            put("b", if (bodyIdx >= 0) c.getString(bodyIdx) ?: "" else "")
                            put("d", if (dateIdx >= 0) c.getLong(dateIdx) else 0L)
                            put("t", if (typeIdx >= 0) c.getInt(typeIdx) else Telephony.Sms.MESSAGE_TYPE_INBOX)
                            put("r", if (readIdx >= 0) c.getInt(readIdx) else 1)
                            put("s", if (seenIdx >= 0) c.getInt(seenIdx) else 1)
                            put("st", if (statusIdx >= 0) c.getInt(statusIdx) else Telephony.Sms.STATUS_NONE)
                        }
                        smsArr.put(obj)
                        smsCount++
                        if (smsCount % reportStep == 0 || smsCount == totalCursor) {
                            val pct = 8f + (smsCount.toFloat() / totalCursor.toFloat()) * 42f
                            onProgress(pct, 0, 4, "خواندن پیامک‌ها ($smsCount / $totalCursor)...", "Reading SMS ($smsCount / $totalCursor)...")
                        }
                    }
                }
                root.put("messages", smsArr)
            }

            var rulesCount = 0
            var quarantinedCount = 0
            var starredCount = 0
            var cardsCount = 0

            onProgress(52f, 1, 4, "جمع‌آوری تنظیمات، قوانین و کارت‌ها...", "Packing settings, rules & cards...")
            if (includeSettingsAndData) {
                val settings = SettingsPrefs(context).load()
                root.put("settings", serializeSettings(settings))

                val rules = db.filterRuleDao().getAll()
                val rulesArr = JSONArray()
                rules.forEach { r ->
                    rulesArr.put(JSONObject().apply {
                        put("type", r.type)
                        put("pattern", r.pattern)
                        put("action", r.action)
                        put("createdAt", r.createdAt)
                    })
                }
                rulesCount = rules.size
                root.put("filterRules", rulesArr)

                val quarantined = db.quarantinedMessageDao().getAll()
                val qArr = JSONArray()
                quarantined.forEach { q ->
                    qArr.put(JSONObject().apply {
                        put("address", q.address)
                        put("body", q.body)
                        put("timestamp", q.timestamp)
                        put("reason", q.reason)
                        put("score", q.score)
                    })
                }
                quarantinedCount = quarantined.size
                root.put("quarantined", qArr)

                val prefs = db.contactPreferenceDao().getAll()
                val prefsArr = JSONArray()
                prefs.forEach { p ->
                    prefsArr.put(JSONObject().apply {
                        put("normalizedAddress", p.normalizedAddress)
                        put("isPinned", p.isPinned)
                        put("bubbleEnabled", p.bubbleEnabled)
                        put("isMuted", p.isMuted)
                        put("isArchived", p.isArchived)
                        put("notifOnlyMode", p.notifOnlyMode)
                        put("chatBubbleColor", p.chatBubbleColor)
                        put("groupMembers", p.groupMembers)
                    })
                }
                root.put("contactPrefs", prefsArr)

                val starred = db.starredMessageDao().getAll()
                val starArr = JSONArray()
                starred.forEach { s ->
                    starArr.put(JSONObject().apply {
                        put("messageKey", s.messageKey)
                        put("address", s.address)
                        put("body", s.body)
                        put("timestamp", s.timestamp)
                    })
                }
                starredCount = starred.size
                root.put("starred", starArr)

                val learned = db.learnedTokenDao().getAll()
                val learnArr = JSONArray()
                learned.forEach { l ->
                    learnArr.put(JSONObject().apply {
                        put("token", l.token)
                        put("spamCount", l.spamCount)
                        put("hamCount", l.hamCount)
                        put("updatedAt", l.updatedAt)
                    })
                }
                root.put("learnedTokens", learnArr)

                val cards = BankCardStore.loadCards(context)
                val cardsArr = JSONArray()
                cards.forEach { card ->
                    cardsArr.put(JSONObject().apply {
                        put("id", card.id)
                        put("bankName", card.bankName)
                        put("holderName", card.holderName)
                        put("cardNumber", card.cardNumber)
                        put("accountNumber", card.accountNumber)
                        put("shebaNumber", card.shebaNumber)
                        put("accentIndex", card.accentIndex)
                    })
                }
                cardsCount = cards.size
                root.put("bankCards", cardsArr)
            }

            onProgress(74f, 2, 4, "فشرده‌سازی فایل پشتیبان (.ambak)...", "Compressing .ambak archive...")
            val rawBytes = root.toString().toByteArray(Charsets.UTF_8)
            val compressedOut = ByteArrayOutputStream()
            GZIPOutputStream(compressedOut).use { gz ->
                gz.write(rawBytes)
            }
            val finalBytes = compressedOut.toByteArray()

            onProgress(90f, 3, 4, "ذخیره فایل روی حافظه گوشی...", "Writing backup file to storage...")
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(finalBytes)
                out.flush()
            } ?: return BackupExportResult(false, errorMessage = "امکان نوشتن در فایل انتخابی وجود نداشت")
            onProgress(100f, 4, 4, "نسخه پشتیبان آماده شد", "Backup completed")

            BackupExportResult(
                success = true,
                smsCount = smsCount,
                rulesCount = rulesCount,
                quarantinedCount = quarantinedCount,
                starredCount = starredCount,
                cardsCount = cardsCount,
                bytesWritten = finalBytes.size.toLong()
            )
        } catch (t: Throwable) {
            BackupExportResult(false, errorMessage = t.message ?: "خطا در تهیه فایل پشتیبان")
        }
    }

    private fun readJsonFromUri(context: Context, uri: Uri): JSONObject {
        val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("فایل قابل خواندن نیست")
        val text = if (raw.size >= 2 && raw[0] == 0x1f.toByte() && raw[1] == 0x8b.toByte()) {
            GZIPInputStream(raw.inputStream()).use { it.readBytes() }.toString(Charsets.UTF_8)
        } else {
            raw.toString(Charsets.UTF_8)
        }
        val obj = JSONObject(text)
        if (obj.optString("format") != FORMAT_TAG) {
            throw IllegalArgumentException("این فایل، نسخه پشتیبان معتبر Amessages نیست")
        }
        return obj
    }

    fun inspectUri(context: Context, uri: Uri): BackupPreviewInfo {
        return try {
            val root = readJsonFromUri(context, uri)
            BackupPreviewInfo(
                valid = true,
                createdAt = root.optLong("createdAt", 0L),
                appVersion = root.optString("appVersion", ""),
                smsCount = root.optJSONArray("messages")?.length() ?: 0,
                hasSettings = root.has("settings"),
                rulesCount = root.optJSONArray("filterRules")?.length() ?: 0,
                quarantinedCount = root.optJSONArray("quarantined")?.length() ?: 0,
                starredCount = root.optJSONArray("starred")?.length() ?: 0,
                cardsCount = root.optJSONArray("bankCards")?.length() ?: 0
            )
        } catch (t: Throwable) {
            BackupPreviewInfo(valid = false, errorMessage = t.message ?: "فایل نامعتبر است")
        }
    }

    suspend fun restoreFromUri(
        context: Context,
        uri: Uri,
        restoreMessages: Boolean,
        restoreSettingsAndData: Boolean,
        onProgress: (percent: Float, step: Int, totalSteps: Int, stageFa: String, stageEn: String) -> Unit = { _, _, _, _, _ -> }
    ): BackupRestoreResult {
        return try {
            onProgress(8f, 0, 4, "خواندن و بازگشایی فایل پشتیبان...", "Reading & decompressing backup...")
            val root = readJsonFromUri(context, uri)
            onProgress(18f, 1, 4, "بررسی پیامک‌ها و حذف تکراری‌ها...", "Checking & restoring SMS messages...")
            val db = PayamGuardDatabase.getInstance(context)

            var smsRestored = 0
            var smsSkippedDuplicates = 0
            var smsSkippedNotDefault = false

            if (restoreMessages && root.has("messages")) {
                val msgArr = root.optJSONArray("messages")
                if (msgArr != null && msgArr.length() > 0) {
                    if (!DeviceSmsHelper.isDefaultSmsApp(context)) {
                        smsSkippedNotDefault = true
                    } else {
                        val existingKeys = HashSet<String>(2048)
                        if (DeviceSmsHelper.hasReadSmsPermission(context)) {
                            context.contentResolver.query(
                                Telephony.Sms.CONTENT_URI,
                                arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.DATE, Telephony.Sms.BODY),
                                null,
                                null,
                                null
                            )?.use { c ->
                                val aIdx = c.getColumnIndex(Telephony.Sms.ADDRESS)
                                val dIdx = c.getColumnIndex(Telephony.Sms.DATE)
                                val bIdx = c.getColumnIndex(Telephony.Sms.BODY)
                                while (c.moveToNext()) {
                                    val a = if (aIdx >= 0) SpamFilterEngine.normalizePhone(c.getString(aIdx) ?: "") else ""
                                    val d = if (dIdx >= 0) c.getLong(dIdx) else 0L
                                    val bHash = if (bIdx >= 0) (c.getString(bIdx) ?: "").hashCode() else 0
                                    existingKeys.add("${a}_${d}_$bHash")
                                }
                            }
                        }

                        val totalToRestore = msgArr.length().coerceAtLeast(1)
                        val restoreStep = (totalToRestore / 25).coerceAtLeast(1)
                        for (i in 0 until msgArr.length()) {
                            if (i % restoreStep == 0 || i == msgArr.length() - 1) {
                                val pct = 20f + ((i + 1).toFloat() / totalToRestore.toFloat()) * 48f
                                onProgress(pct, 1, 4, "بازیابی پیامک‌ها (${i + 1} / $totalToRestore)...", "Restoring SMS (${i + 1} / $totalToRestore)...")
                            }
                            val m = msgArr.optJSONObject(i) ?: continue
                            val addr = m.optString("a")
                            val body = m.optString("b")
                            val date = m.optLong("d", System.currentTimeMillis())
                            val type = m.optInt("t", Telephony.Sms.MESSAGE_TYPE_INBOX)
                            val read = m.optInt("r", 1)
                            val seen = m.optInt("s", 1)
                            val status = m.optInt("st", Telephony.Sms.STATUS_NONE)
                            if (addr.isBlank() && body.isBlank()) continue

                            val dedupeKey = "${SpamFilterEngine.normalizePhone(addr)}_${date}_${body.hashCode()}"
                            if (!existingKeys.add(dedupeKey)) {
                                smsSkippedDuplicates++
                                continue
                            }

                            val values = ContentValues().apply {
                                put(Telephony.Sms.ADDRESS, addr)
                                put(Telephony.Sms.BODY, body)
                                put(Telephony.Sms.DATE, date)
                                put(Telephony.Sms.TYPE, type)
                                put(Telephony.Sms.READ, read)
                                put(Telephony.Sms.SEEN, seen)
                                put(Telephony.Sms.STATUS, status)
                            }
                            try {
                                val targetUri = if (type == Telephony.Sms.MESSAGE_TYPE_SENT) {
                                    Telephony.Sms.Sent.CONTENT_URI
                                } else {
                                    Telephony.Sms.CONTENT_URI
                                }
                                if (context.contentResolver.insert(targetUri, values) != null) {
                                    smsRestored++
                                }
                            } catch (_: Exception) {
                            }
                        }
                    }
                }
            }

            var settingsRestored = false
            var rulesRestored = 0
            var quarantinedRestored = 0
            var starredRestored = 0
            var cardsRestored = 0

            onProgress(72f, 2, 4, "بازیابی تنظیمات، قوانین و کارت‌ها...", "Restoring settings, rules & cards...")
            if (restoreSettingsAndData) {
                root.optJSONObject("settings")?.let { sObj ->
                    val current = SettingsPrefs(context).load()
                    val merged = deserializeSettings(sObj, current)
                    SettingsPrefs(context).save(merged)
                    settingsRestored = true
                }

                root.optJSONArray("filterRules")?.let { arr ->
                    val existing = db.filterRuleDao().getAll()
                        .map { "${it.type}|${SpamFilterEngine.normalizePhone(it.pattern)}" }
                        .toHashSet()
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val type = o.optString("type")
                        val pattern = o.optString("pattern")
                        val action = o.optString("action", "QUARANTINE")
                        val createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        if (type.isBlank() || pattern.isBlank()) continue
                        val key = "$type|${SpamFilterEngine.normalizePhone(pattern)}"
                        if (existing.add(key)) {
                            db.filterRuleDao().insert(FilterRuleEntity(type = type, pattern = pattern, action = action, createdAt = createdAt))
                            rulesRestored++
                        }
                    }
                }

                root.optJSONArray("quarantined")?.let { arr ->
                    val existing = db.quarantinedMessageDao().getAll()
                        .map { "${SpamFilterEngine.normalizePhone(it.address)}_${it.timestamp}_${it.body.hashCode()}" }
                        .toHashSet()
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val addr = o.optString("address")
                        val body = o.optString("body")
                        val ts = o.optLong("timestamp", System.currentTimeMillis())
                        val reason = o.optString("reason", "بازیابی‌شده از بکاپ")
                        val score = o.optInt("score", 90)
                        val key = "${SpamFilterEngine.normalizePhone(addr)}_${ts}_${body.hashCode()}"
                        if (existing.add(key)) {
                            db.quarantinedMessageDao().insert(
                                QuarantinedMessageEntity(
                                    address = addr,
                                    body = body,
                                    timestamp = ts,
                                    reason = reason,
                                    score = score
                                )
                            )
                            quarantinedRestored++
                        }
                    }
                }

                root.optJSONArray("contactPrefs")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val normAddr = o.optString("normalizedAddress")
                        if (normAddr.isBlank()) continue
                        db.contactPreferenceDao().upsert(
                            ContactPreferenceEntity(
                                normalizedAddress = SpamFilterEngine.normalizePhone(normAddr),
                                isPinned = o.optBoolean("isPinned", false),
                                bubbleEnabled = o.optBoolean("bubbleEnabled", false),
                                isMuted = o.optBoolean("isMuted", false),
                                isArchived = o.optBoolean("isArchived", false),
                                notifOnlyMode = o.optBoolean("notifOnlyMode", false),
                                chatBubbleColor = o.optString("chatBubbleColor", "DEFAULT"),
                                groupMembers = o.optString("groupMembers", "")
                            )
                        )
                    }
                }

                root.optJSONArray("starred")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val key = o.optString("messageKey")
                        val addr = o.optString("address")
                        val body = o.optString("body")
                        val ts = o.optLong("timestamp", 0L)
                        if (key.isBlank()) continue
                        db.starredMessageDao().upsert(StarredMessageEntity(key, addr, body, ts))
                        starredRestored++
                    }
                }

                root.optJSONArray("learnedTokens")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val token = o.optString("token")
                        if (token.isBlank()) continue
                        val existing = db.learnedTokenDao().getByToken(token)
                        db.learnedTokenDao().upsert(
                            LearnedTokenEntity(
                                token = token,
                                spamCount = maxOf(existing?.spamCount ?: 0, o.optInt("spamCount", 0)),
                                hamCount = maxOf(existing?.hamCount ?: 0, o.optInt("hamCount", 0)),
                                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                            )
                        )
                    }
                }

                root.optJSONArray("bankCards")?.let { arr ->
                    val currentCards = BankCardStore.loadCards(context).toMutableList()
                    val existingIds = currentCards.map { it.id }.toHashSet()
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() }
                        val bankName = o.optString("bankName")
                        if (bankName.isBlank()) continue
                        if (existingIds.add(id)) {
                            currentCards.add(
                                SavedBankCard(
                                    id = id,
                                    bankName = bankName,
                                    holderName = o.optString("holderName"),
                                    cardNumber = o.optString("cardNumber"),
                                    accountNumber = o.optString("accountNumber"),
                                    shebaNumber = o.optString("shebaNumber"),
                                    accentIndex = o.optInt("accentIndex", 0)
                                )
                            )
                            cardsRestored++
                        }
                    }
                    BankCardStore.saveCards(context, currentCards)
                }
            }

            onProgress(95f, 3, 4, "بروزرسانی صندوق پیام‌ها...", "Finalizing & refreshing inbox...")
            BackupRestoreResult(
                success = true,
                smsRestored = smsRestored,
                smsSkippedDuplicates = smsSkippedDuplicates,
                smsSkippedNotDefault = smsSkippedNotDefault,
                settingsRestored = settingsRestored,
                rulesRestored = rulesRestored,
                quarantinedRestored = quarantinedRestored,
                starredRestored = starredRestored,
                cardsRestored = cardsRestored
            )
        } catch (t: Throwable) {
            BackupRestoreResult(false, errorMessage = t.message ?: "خطا در بازیابی فایل پشتیبان")
        }
    }

    private fun serializeSettings(s: AppSettings): JSONObject = JSONObject().apply {
        put("smartFilterEnabled", s.smartFilterEnabled)
        put("protectContacts", s.protectContacts)
        put("protectOtpAndBank", s.protectOtpAndBank)
        put("blockAdPrefixes", s.blockAdPrefixes)
        put("language", s.language)
        put("themeMode", s.themeMode)
        put("accentColor", s.accentColor)
        put("colorPalette", s.colorPalette)
        put("fontFamily", s.fontFamily)
        put("fontScale", s.fontScale.toDouble())
        put("chatFontScale", s.chatFontScale.toDouble())
        put("tabBarOpacity", s.tabBarOpacity.toDouble())
        put("tabBarStyle", s.tabBarStyle)
        put("tabBarAutoCollapseOnScroll", s.tabBarAutoCollapseOnScroll)
        put("tabBarGlassMonochrome", s.tabBarGlassMonochrome)
        put("tabBarIconPack", s.tabBarIconPack)
        put("inboxSortOrder", s.inboxSortOrder)
        put("pinnedOrderCsv", s.pinnedOrderCsv)
        put("glassMarbleEnabled", s.glassMarbleEnabled)
        put("glassMarbleZoom", s.glassMarbleZoom.toDouble())
        put("glassMarbleSizeDp", s.glassMarbleSizeDp.toDouble())
        put("autoCleanOtpEnabled", s.autoCleanOtpEnabled)
        put("autoCleanOtpHours", s.autoCleanOtpHours)
        put("autoCleanQuarantineDays", s.autoCleanQuarantineDays)
        put("trashRetentionDays", s.trashRetentionDays)
        put("cleanerProtectBank", s.cleanerProtectBank)
        put("cleanerProtectContacts", s.cleanerProtectContacts)
        put("iconSizeDp", s.iconSizeDp.toDouble())
        put("bubbleCornerDp", s.bubbleCornerDp.toDouble())
        put("showInboxCardBorder", s.showInboxCardBorder)
        put("customAppTitle", s.customAppTitle)
        put("unreadBadgeSizeSp", s.unreadBadgeSizeSp.toDouble())
        put("unreadBadgeColor", s.unreadBadgeColor)
        put("calendarType", s.calendarType)
        put("jalaliDayOffset", s.jalaliDayOffset)
        put("chatBgMode", if (s.chatBgMode == "CUSTOM_IMAGE") "NONE" else s.chatBgMode)
        put("sentBubbleColor", s.sentBubbleColor)
        put("receivedBubbleColor", s.receivedBubbleColor)
        put("notificationsEnabled", s.notificationsEnabled)
        put("notificationSound", s.notificationSound)
        put("notificationVibrate", s.notificationVibrate)
        put("notificationPrivacyHideBody", s.notificationPrivacyHideBody)
        put("notificationShowOtpAction", s.notificationShowOtpAction)
        put("notificationDirectReplyEnabled", s.notificationDirectReplyEnabled)
        put("popupOnIncomingSms", s.popupOnIncomingSms)
        put("lockScreenNotifMode", s.lockScreenNotifMode)
        put("floatingBubbleIconEnabled", s.floatingBubbleIconEnabled)
        put("popupStyle", s.popupStyle)
        put("popupMascotPosition", s.popupMascotPosition)
        put("notifFilterMode", s.notifFilterMode)
        put("bubblesMode", s.bubblesMode)
        put("swipeRightAction", s.swipeRightAction)
        put("swipeLeftAction", s.swipeLeftAction)
        put("archiveOnTopPull", s.archiveOnTopPull)
        put("safeLinkPreviewEnabled", s.safeLinkPreviewEnabled)
        put("inboxPrivacyBlurPreview", s.inboxPrivacyBlurPreview)
        put("voiceTypingLanguage", s.voiceTypingLanguage)
        put("voiceTypingAutoSpace", s.voiceTypingAutoSpace)
        put("voiceOrbEnabled", s.voiceOrbEnabled)
        put("voiceRingStyle", s.voiceRingStyle)
        put("voiceBeamVariant", s.voiceBeamVariant)
        put("voicePositionEnabled", s.voicePositionEnabled)
        put("borderBeamEnabled", s.borderBeamEnabled)
        put("borderBeamVariant", s.borderBeamVariant)
        put("borderBeamStyle", s.borderBeamStyle)
        put("innerGlowEnabled", s.innerGlowEnabled)
        put("innerGlowStyle", s.innerGlowStyle)
        put("botAvatarType", s.botAvatarType)
        put("filterProfile", s.filterProfile)
        put("defaultSpamAction", s.defaultSpamAction)
        put("ruleBlockUnknownLinks", s.ruleBlockUnknownLinks)
        put("ruleBlockAlphaSenders", s.ruleBlockAlphaSenders)
        put("selfLearningEnabled", s.selfLearningEnabled)
        put("soundEffectsEnabled", s.soundEffectsEnabled)
        put("soundEffectsVolume", s.soundEffectsVolume.toDouble())
        put("soundSendReceiveEnabled", s.soundSendReceiveEnabled)
        put("soundUiClicksEnabled", s.soundUiClicksEnabled)
        put("soundRespectSilentMode", s.soundRespectSilentMode)
        put("platenTypeMode", s.platenTypeMode)
        put("platenLampOn", s.platenLampOn)
        put("platenSoundsEnabled", s.platenSoundsEnabled)
        put("platenMechanicalKeyboard", s.platenMechanicalKeyboard)
        put("profileAvatarEnabled", s.profileAvatarEnabled)
        put("profileAvatarShowInHome", s.profileAvatarShowInHome)
        put("profileAvatarShowInDrawer", s.profileAvatarShowInDrawer)
        put("profileAvatarCharacter", s.profileAvatarCharacter)
        put("profileAvatarFeeling", s.profileAvatarFeeling)
        put("profileAvatarActivity", s.profileAvatarActivity)
        put("profileAvatarColor", s.profileAvatarColor)
        put("profileDisplayName", s.profileDisplayName)
        put("profileAvatarAutoMood", s.profileAvatarAutoMood)
        put("profileAvatarAutoMoodFromBank", s.profileAvatarAutoMoodFromBank)
        put("profileAvatarAutoMoodFromChat", s.profileAvatarAutoMoodFromChat)
    }

    private fun deserializeSettings(o: JSONObject, fallback: AppSettings): AppSettings = fallback.copy(
        smartFilterEnabled = o.optBoolean("smartFilterEnabled", fallback.smartFilterEnabled),
        protectContacts = o.optBoolean("protectContacts", fallback.protectContacts),
        protectOtpAndBank = o.optBoolean("protectOtpAndBank", fallback.protectOtpAndBank),
        blockAdPrefixes = o.optBoolean("blockAdPrefixes", fallback.blockAdPrefixes),
        language = o.optString("language", fallback.language),
        themeMode = o.optString("themeMode", fallback.themeMode),
        accentColor = o.optString("accentColor", fallback.accentColor),
        colorPalette = o.optString("colorPalette", fallback.colorPalette),
        fontFamily = o.optString("fontFamily", fallback.fontFamily),
        fontScale = o.optDouble("fontScale", fallback.fontScale.toDouble()).toFloat(),
        chatFontScale = o.optDouble("chatFontScale", fallback.chatFontScale.toDouble()).toFloat(),
        tabBarOpacity = o.optDouble("tabBarOpacity", fallback.tabBarOpacity.toDouble()).toFloat(),
        tabBarStyle = o.optString("tabBarStyle", fallback.tabBarStyle),
        tabBarAutoCollapseOnScroll = o.optBoolean("tabBarAutoCollapseOnScroll", fallback.tabBarAutoCollapseOnScroll),
        tabBarGlassMonochrome = o.optBoolean("tabBarGlassMonochrome", fallback.tabBarGlassMonochrome),
        tabBarIconPack = o.optString("tabBarIconPack", fallback.tabBarIconPack),
        inboxSortOrder = o.optString("inboxSortOrder", fallback.inboxSortOrder),
        pinnedOrderCsv = o.optString("pinnedOrderCsv", fallback.pinnedOrderCsv),
        glassMarbleEnabled = o.optBoolean("glassMarbleEnabled", fallback.glassMarbleEnabled),
        glassMarbleZoom = o.optDouble("glassMarbleZoom", fallback.glassMarbleZoom.toDouble()).toFloat(),
        glassMarbleSizeDp = o.optDouble("glassMarbleSizeDp", fallback.glassMarbleSizeDp.toDouble()).toFloat(),
        autoCleanOtpEnabled = o.optBoolean("autoCleanOtpEnabled", fallback.autoCleanOtpEnabled),
        autoCleanOtpHours = o.optInt("autoCleanOtpHours", fallback.autoCleanOtpHours),
        autoCleanQuarantineDays = o.optInt("autoCleanQuarantineDays", fallback.autoCleanQuarantineDays),
        trashRetentionDays = o.optInt("trashRetentionDays", fallback.trashRetentionDays),
        cleanerProtectBank = o.optBoolean("cleanerProtectBank", fallback.cleanerProtectBank),
        cleanerProtectContacts = o.optBoolean("cleanerProtectContacts", fallback.cleanerProtectContacts),
        iconSizeDp = o.optDouble("iconSizeDp", fallback.iconSizeDp.toDouble()).toFloat(),
        bubbleCornerDp = o.optDouble("bubbleCornerDp", fallback.bubbleCornerDp.toDouble()).toFloat(),
        showInboxCardBorder = o.optBoolean("showInboxCardBorder", fallback.showInboxCardBorder),
        customAppTitle = o.optString("customAppTitle", fallback.customAppTitle),
        unreadBadgeSizeSp = o.optDouble("unreadBadgeSizeSp", fallback.unreadBadgeSizeSp.toDouble()).toFloat(),
        unreadBadgeColor = o.optString("unreadBadgeColor", fallback.unreadBadgeColor),
        calendarType = o.optString("calendarType", fallback.calendarType),
        jalaliDayOffset = o.optInt("jalaliDayOffset", fallback.jalaliDayOffset),
        chatBgMode = o.optString("chatBgMode", fallback.chatBgMode),
        sentBubbleColor = o.optString("sentBubbleColor", fallback.sentBubbleColor),
        receivedBubbleColor = o.optString("receivedBubbleColor", fallback.receivedBubbleColor),
        notificationsEnabled = o.optBoolean("notificationsEnabled", fallback.notificationsEnabled),
        notificationSound = o.optBoolean("notificationSound", fallback.notificationSound),
        notificationVibrate = o.optBoolean("notificationVibrate", fallback.notificationVibrate),
        notificationPrivacyHideBody = o.optBoolean("notificationPrivacyHideBody", fallback.notificationPrivacyHideBody),
        notificationShowOtpAction = o.optBoolean("notificationShowOtpAction", fallback.notificationShowOtpAction),
        notificationDirectReplyEnabled = o.optBoolean("notificationDirectReplyEnabled", fallback.notificationDirectReplyEnabled),
        popupOnIncomingSms = o.optBoolean("popupOnIncomingSms", fallback.popupOnIncomingSms),
        lockScreenNotifMode = o.optString("lockScreenNotifMode", fallback.lockScreenNotifMode),
        floatingBubbleIconEnabled = o.optBoolean("floatingBubbleIconEnabled", fallback.floatingBubbleIconEnabled),
        popupStyle = o.optString("popupStyle", fallback.popupStyle),
        popupMascotPosition = o.optString("popupMascotPosition", fallback.popupMascotPosition),
        notifFilterMode = o.optString("notifFilterMode", fallback.notifFilterMode),
        bubblesMode = o.optString("bubblesMode", fallback.bubblesMode),
        swipeRightAction = o.optString("swipeRightAction", fallback.swipeRightAction),
        swipeLeftAction = o.optString("swipeLeftAction", fallback.swipeLeftAction),
        archiveOnTopPull = o.optBoolean("archiveOnTopPull", fallback.archiveOnTopPull),
        safeLinkPreviewEnabled = o.optBoolean("safeLinkPreviewEnabled", fallback.safeLinkPreviewEnabled),
        inboxPrivacyBlurPreview = o.optBoolean("inboxPrivacyBlurPreview", fallback.inboxPrivacyBlurPreview),
        voiceTypingLanguage = o.optString("voiceTypingLanguage", fallback.voiceTypingLanguage),
        voiceTypingAutoSpace = o.optBoolean("voiceTypingAutoSpace", fallback.voiceTypingAutoSpace),
        voiceOrbEnabled = o.optBoolean("voiceOrbEnabled", fallback.voiceOrbEnabled),
        voiceRingStyle = o.optString("voiceRingStyle", fallback.voiceRingStyle),
        voiceBeamVariant = o.optString("voiceBeamVariant", fallback.voiceBeamVariant),
        voicePositionEnabled = o.optBoolean("voicePositionEnabled", fallback.voicePositionEnabled),
        borderBeamEnabled = o.optBoolean("borderBeamEnabled", fallback.borderBeamEnabled),
        borderBeamVariant = o.optString("borderBeamVariant", fallback.borderBeamVariant),
        borderBeamStyle = o.optString("borderBeamStyle", fallback.borderBeamStyle),
        innerGlowEnabled = o.optBoolean("innerGlowEnabled", fallback.innerGlowEnabled),
        innerGlowStyle = o.optString("innerGlowStyle", fallback.innerGlowStyle),
        botAvatarType = o.optString("botAvatarType", fallback.botAvatarType),
        filterProfile = o.optString("filterProfile", fallback.filterProfile),
        defaultSpamAction = o.optString("defaultSpamAction", fallback.defaultSpamAction),
        ruleBlockUnknownLinks = o.optBoolean("ruleBlockUnknownLinks", fallback.ruleBlockUnknownLinks),
        ruleBlockAlphaSenders = o.optBoolean("ruleBlockAlphaSenders", fallback.ruleBlockAlphaSenders),
        selfLearningEnabled = o.optBoolean("selfLearningEnabled", fallback.selfLearningEnabled),
        soundEffectsEnabled = o.optBoolean("soundEffectsEnabled", fallback.soundEffectsEnabled),
        soundEffectsVolume = o.optDouble("soundEffectsVolume", fallback.soundEffectsVolume.toDouble()).toFloat(),
        soundSendReceiveEnabled = o.optBoolean("soundSendReceiveEnabled", fallback.soundSendReceiveEnabled),
        soundUiClicksEnabled = o.optBoolean("soundUiClicksEnabled", fallback.soundUiClicksEnabled),
        soundRespectSilentMode = o.optBoolean("soundRespectSilentMode", fallback.soundRespectSilentMode),
        platenTypeMode = o.optBoolean("platenTypeMode", fallback.platenTypeMode),
        platenLampOn = o.optBoolean("platenLampOn", fallback.platenLampOn),
        platenSoundsEnabled = o.optBoolean("platenSoundsEnabled", fallback.platenSoundsEnabled),
        platenMechanicalKeyboard = o.optBoolean("platenMechanicalKeyboard", fallback.platenMechanicalKeyboard),
        profileAvatarEnabled = o.optBoolean("profileAvatarEnabled", fallback.profileAvatarEnabled),
        profileAvatarShowInHome = o.optBoolean("profileAvatarShowInHome", fallback.profileAvatarShowInHome),
        profileAvatarShowInDrawer = o.optBoolean("profileAvatarShowInDrawer", fallback.profileAvatarShowInDrawer),
        profileAvatarCharacter = o.optString("profileAvatarCharacter", fallback.profileAvatarCharacter),
        profileAvatarFeeling = o.optString("profileAvatarFeeling", fallback.profileAvatarFeeling),
        profileAvatarActivity = o.optString("profileAvatarActivity", fallback.profileAvatarActivity),
        profileAvatarColor = o.optString("profileAvatarColor", fallback.profileAvatarColor),
        profileDisplayName = o.optString("profileDisplayName", fallback.profileDisplayName),
        profileAvatarAutoMood = o.optBoolean("profileAvatarAutoMood", fallback.profileAvatarAutoMood),
        profileAvatarAutoMoodFromBank = o.optBoolean("profileAvatarAutoMoodFromBank", fallback.profileAvatarAutoMoodFromBank),
        profileAvatarAutoMoodFromChat = o.optBoolean("profileAvatarAutoMoodFromChat", fallback.profileAvatarAutoMoodFromChat)
    )
}
