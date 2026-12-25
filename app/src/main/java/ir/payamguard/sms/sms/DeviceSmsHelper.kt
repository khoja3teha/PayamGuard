package ir.payamguard.sms.sms

import android.Manifest
import android.app.PendingIntent
import android.app.role.RoleManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.provider.Telephony
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import ir.payamguard.sms.data.ContactPreferenceEntity
import ir.payamguard.sms.domain.OtpExtractor
import ir.payamguard.sms.domain.SpamFilterEngine
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

data class SmsItem(
    val id: Long,
    val threadId: Long,
    val address: String,
    val body: String,
    val date: Long,
    val type: Int,
    val read: Boolean,
    val status: Int = Telephony.Sms.STATUS_NONE
)

data class ConversationSummary(
    val threadId: Long,
    val address: String,
    val normalizedAddress: String,
    val displayName: String,
    val avatarBitmap: Bitmap?,
    val lastMessage: String,
    val timestamp: Long,
    val unreadCount: Int,
    val isPinned: Boolean,
    val bubbleEnabled: Boolean,
    val isMuted: Boolean,
    val isArchived: Boolean
)

data class SmsAnalyticsStats(
    val totalMessages: Int = 0,
    val bankMessages: Int = 0,
    val contactsMessages: Int = 0,
    val unknownMessages: Int = 0,
    val dailyAdsAvg: Int = 0,
    val quarantinedTotal: Int = 0,
    val archivedCount: Int = 0,
    val blockedSendersCount: Int = 0,
    val dailyLast7: List<Int> = List(7) { 0 },
    val prev7DaysTotal: Int = 0
)

object DeviceSmsHelper {

    private val localDeliveryStatus = ConcurrentHashMap<Long, Int>()
    private val pendingReqCode = AtomicInteger(4000)

    fun isDefaultSmsApp(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            roleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true
        } else {
            Telephony.Sms.getDefaultSmsPackage(context) == context.packageName
        }
    }

    fun buildDefaultSmsIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS)
            }
        }
        return Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).apply {
            putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, context.packageName)
        }
    }

    fun hasReadSmsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED

    fun updateMessageDeliveryStatus(
        context: Context,
        messageId: Long,
        newStatus: Int,
        newType: Int? = null
    ) {
        if (messageId <= 0L) return
        localDeliveryStatus[messageId] = newStatus
        if (!isDefaultSmsApp(context)) return
        try {
            val values = ContentValues().apply {
                put(Telephony.Sms.STATUS, newStatus)
                if (newType != null) {
                    put(Telephony.Sms.TYPE, newType)
                }
            }
            context.contentResolver.update(
                Telephony.Sms.CONTENT_URI,
                values,
                "${Telephony.Sms._ID} = ?",
                arrayOf(messageId.toString())
            )
        } catch (_: Exception) {
        }
    }

    private fun resolveEffectiveStatus(msgId: Long, providerStatus: Int): Int {
        val local = localDeliveryStatus[msgId]
        if (local != null) {
            if (providerStatus == Telephony.Sms.STATUS_COMPLETE) return Telephony.Sms.STATUS_COMPLETE
            return local
        }
        return providerStatus
    }

    fun loadConversationsSplit(
        context: Context,
        blockedSenders: Set<String>,
        contactPrefs: Map<String, ContactPreferenceEntity>
    ): Pair<List<ConversationSummary>, List<ConversationSummary>> {
        if (!hasReadSmsPermission(context)) return emptyList<ConversationSummary>() to emptyList()
        val latestMap = linkedMapOf<String, SmsItem>()
        val unreadCounts = hashMapOf<String, Int>()

        try {
            val projection = arrayOf(
                Telephony.Sms._ID,
                Telephony.Sms.THREAD_ID,
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE,
                Telephony.Sms.READ,
                Telephony.Sms.STATUS
            )
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} DESC"
            )?.use { c ->
                val idIdx = c.getColumnIndexOrThrow(Telephony.Sms._ID)
                val threadIdx = c.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
                val addrIdx = c.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val bodyIdx = c.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val dateIdx = c.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val typeIdx = c.getColumnIndexOrThrow(Telephony.Sms.TYPE)
                val readIdx = c.getColumnIndexOrThrow(Telephony.Sms.READ)
                val statusIdx = c.getColumnIndex(Telephony.Sms.STATUS)

                var count = 0
                while (c.moveToNext() && count < 3000) {
                    val addr = c.getString(addrIdx) ?: "ناشناس"
                    val norm = SpamFilterEngine.normalizePhone(addr)
                    if (SpamFilterEngine.isSenderBlocked(addr, blockedSenders)) {
                        continue
                    }
                    val type = c.getInt(typeIdx)
                    val read = c.getInt(readIdx) == 1
                    if (!read && type == Telephony.Sms.MESSAGE_TYPE_INBOX) {
                        unreadCounts[norm] = (unreadCounts[norm] ?: 0) + 1
                    }
                    if (!latestMap.containsKey(norm)) {
                        val id = c.getLong(idIdx)
                        val rawStatus = if (statusIdx >= 0) c.getInt(statusIdx) else Telephony.Sms.STATUS_NONE
                        latestMap[norm] = SmsItem(
                            id = id,
                            threadId = c.getLong(threadIdx),
                            address = addr,
                            body = c.getString(bodyIdx) ?: "",
                            date = c.getLong(dateIdx),
                            type = type,
                            read = read,
                            status = resolveEffectiveStatus(id, rawStatus)
                        )
                    }
                    count++
                }
            }
        } catch (_: Exception) {
        }

        val inbox = mutableListOf<ConversationSummary>()
        val archived = mutableListOf<ConversationSummary>()
        for ((norm, latest) in latestMap) {
            val pref = contactPrefs[norm]
            val isArch = pref?.isArchived == true
            val cachedName = DeviceContactsHelper.getCachedName(norm) ?: latest.address
            val cachedPhoto = DeviceContactsHelper.getCachedPhoto(norm)
            val summary = ConversationSummary(
                threadId = latest.threadId,
                address = latest.address,
                normalizedAddress = norm,
                displayName = cachedName,
                avatarBitmap = cachedPhoto,
                lastMessage = latest.body,
                timestamp = latest.date,
                unreadCount = unreadCounts[norm] ?: 0,
                isPinned = pref?.isPinned == true,
                bubbleEnabled = pref?.bubbleEnabled == true,
                isMuted = pref?.isMuted == true,
                isArchived = isArch
            )
            if (isArch) archived.add(summary) else inbox.add(summary)
        }

        val comparator = compareByDescending<ConversationSummary> { it.isPinned }
            .thenByDescending { it.timestamp }
        inbox.sortWith(comparator)
        archived.sortWith(comparator)
        return inbox to archived
    }

    fun enrichConversationsWithContacts(
        context: Context,
        list: List<ConversationSummary>
    ): List<ConversationSummary> {
        if (list.isEmpty()) return list
        return list.map { conv ->
            val name = DeviceContactsHelper.getCachedName(conv.normalizedAddress) ?: conv.displayName
            val photo = conv.avatarBitmap ?: DeviceContactsHelper.decodeCachedPhotoIfAvailable(context, conv.normalizedAddress)
            if (name != conv.displayName || photo != conv.avatarBitmap) {
                conv.copy(displayName = name, avatarBitmap = photo)
            } else {
                conv
            }
        }
    }

    fun loadConversations(
        context: Context,
        blockedSenders: Set<String>,
        contactPrefs: Map<String, ContactPreferenceEntity>,
        archivedOnly: Boolean
    ): List<ConversationSummary> {
        if (!hasReadSmsPermission(context)) return emptyList()
        val map = linkedMapOf<String, MutableList<SmsItem>>()
        val contactNameCache = hashMapOf<String, String?>()
        val contactPhotoCache = hashMapOf<String, Bitmap?>()

        try {
            val projection = arrayOf(
                Telephony.Sms._ID,
                Telephony.Sms.THREAD_ID,
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE,
                Telephony.Sms.READ,
                Telephony.Sms.STATUS
            )
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} DESC"
            )?.use { c ->
                val idIdx = c.getColumnIndexOrThrow(Telephony.Sms._ID)
                val threadIdx = c.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
                val addrIdx = c.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val bodyIdx = c.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val dateIdx = c.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val typeIdx = c.getColumnIndexOrThrow(Telephony.Sms.TYPE)
                val readIdx = c.getColumnIndexOrThrow(Telephony.Sms.READ)
                val statusIdx = c.getColumnIndex(Telephony.Sms.STATUS)

                var count = 0
                while (c.moveToNext() && count < 3000) {
                    val addr = c.getString(addrIdx) ?: "ناشناس"
                    val norm = SpamFilterEngine.normalizePhone(addr)
                    if (SpamFilterEngine.isSenderBlocked(addr, blockedSenders)) {
                        continue
                    }
                    val id = c.getLong(idIdx)
                    val rawStatus = if (statusIdx >= 0) c.getInt(statusIdx) else Telephony.Sms.STATUS_NONE
                    val item = SmsItem(
                        id = id,
                        threadId = c.getLong(threadIdx),
                        address = addr,
                        body = c.getString(bodyIdx) ?: "",
                        date = c.getLong(dateIdx),
                        type = c.getInt(typeIdx),
                        read = c.getInt(readIdx) == 1,
                        status = resolveEffectiveStatus(id, rawStatus)
                    )
                    map.getOrPut(norm) { mutableListOf() }.add(item)
                    count++
                }
            }
        } catch (_: Exception) {
        }

        return map.entries.mapNotNull { (norm, list) ->
            val latest = list.firstOrNull() ?: return@mapNotNull null
            val pref = contactPrefs[norm]
            val isArch = pref?.isArchived == true
            if (isArch != archivedOnly) return@mapNotNull null

            val name = contactNameCache.getOrPut(latest.address) {
                DeviceContactsHelper.lookupContactName(context, latest.address)
            } ?: latest.address
            val photo = contactPhotoCache.getOrPut(latest.address) {
                DeviceContactsHelper.lookupContactPhoto(context, latest.address)
            }

            ConversationSummary(
                threadId = latest.threadId,
                address = latest.address,
                normalizedAddress = norm,
                displayName = name,
                avatarBitmap = photo,
                lastMessage = latest.body,
                timestamp = latest.date,
                unreadCount = list.count { !it.read && it.type == Telephony.Sms.MESSAGE_TYPE_INBOX },
                isPinned = pref?.isPinned == true,
                bubbleEnabled = pref?.bubbleEnabled == true,
                isMuted = pref?.isMuted == true,
                isArchived = isArch
            )
        }.sortedWith(
            compareByDescending<ConversationSummary> { it.isPinned }
                .thenByDescending { it.timestamp }
        )
    }

    fun loadMessagesForAddress(context: Context, targetAddress: String): List<SmsItem> {
        if (!hasReadSmsPermission(context)) return emptyList()
        val targetNorm = SpamFilterEngine.normalizePhone(targetAddress)
        val result = mutableListOf<SmsItem>()

        val digitsOnly = targetNorm.filter { it.isDigit() }
        val (selection, selectionArgs) = if (digitsOnly.length >= 7) {
            "${Telephony.Sms.ADDRESS} LIKE ?" to arrayOf("%${digitsOnly.takeLast(7)}")
        } else {
            null to null
        }

        try {
            val projection = arrayOf(
                Telephony.Sms._ID,
                Telephony.Sms.THREAD_ID,
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE,
                Telephony.Sms.READ,
                Telephony.Sms.STATUS
            )
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${Telephony.Sms.DATE} ASC"
            )?.use { c ->
                val idIdx = c.getColumnIndexOrThrow(Telephony.Sms._ID)
                val threadIdx = c.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
                val addrIdx = c.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val bodyIdx = c.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val dateIdx = c.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val typeIdx = c.getColumnIndexOrThrow(Telephony.Sms.TYPE)
                val readIdx = c.getColumnIndexOrThrow(Telephony.Sms.READ)
                val statusIdx = c.getColumnIndex(Telephony.Sms.STATUS)

                while (c.moveToNext()) {
                    val addr = c.getString(addrIdx) ?: continue
                    if (SpamFilterEngine.addressesMatch(addr, targetAddress)) {
                        val id = c.getLong(idIdx)
                        val rawStatus = if (statusIdx >= 0) c.getInt(statusIdx) else Telephony.Sms.STATUS_NONE
                        result.add(
                            SmsItem(
                                id = id,
                                threadId = c.getLong(threadIdx),
                                address = addr,
                                body = c.getString(bodyIdx) ?: "",
                                date = c.getLong(dateIdx),
                                type = c.getInt(typeIdx),
                                read = c.getInt(readIdx) == 1,
                                status = resolveEffectiveStatus(id, rawStatus)
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }
        return result
    }

    fun deleteMessageById(context: Context, messageId: Long): Boolean {
        if (!isDefaultSmsApp(context) || messageId <= 0) return false
        return try {
            context.contentResolver.delete(
                Telephony.Sms.CONTENT_URI,
                "${Telephony.Sms._ID} = ?",
                arrayOf(messageId.toString())
            ) > 0
        } catch (_: Exception) {
            false
        }
    }

    fun deleteThreadById(context: Context, threadId: Long): Boolean {
        if (!isDefaultSmsApp(context) || threadId <= 0) return false
        return try {
            context.contentResolver.delete(
                Telephony.Sms.CONTENT_URI,
                "${Telephony.Sms.THREAD_ID} = ?",
                arrayOf(threadId.toString())
            ) > 0
        } catch (_: Exception) {
            false
        }
    }


    fun deleteLatestMessageMatching(
        context: Context,
        targetAddress: String,
        body: String,
        timestamp: Long = 0L
    ): Boolean {
        if (!isDefaultSmsApp(context) || targetAddress.isBlank()) return false
        val msgs = loadMessagesForAddress(context, targetAddress)
        if (msgs.isEmpty()) return false
        val trimmedBody = body.trim()
        val exactMatch = msgs
            .asReversed()
            .firstOrNull { m ->
                m.body.trim() == trimmedBody &&
                    (timestamp <= 0L || kotlin.math.abs(m.date - timestamp) <= 120_000L)
            }
            ?: msgs.asReversed().firstOrNull { m -> m.body.trim() == trimmedBody }
            ?: msgs.lastOrNull()
        return if (exactMatch != null) deleteMessageById(context, exactMatch.id) else false
    }

    fun deleteMessagesByAddress(context: Context, targetAddress: String): Int {
        if (!isDefaultSmsApp(context) || targetAddress.isBlank()) return 0
        val msgs = loadMessagesForAddress(context, targetAddress)
        var deleted = 0
        for (m in msgs) {
            if (deleteMessageById(context, m.id)) deleted++
        }
        return deleted
    }

    fun markThreadAsRead(context: Context, threadId: Long) {
        if (!isDefaultSmsApp(context) || threadId <= 0) return
        try {
            val values = ContentValues().apply {
                put(Telephony.Sms.READ, 1)
                put(Telephony.Sms.SEEN, 1)
            }
            context.contentResolver.update(
                Telephony.Sms.CONTENT_URI,
                values,
                "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0",
                arrayOf(threadId.toString())
            )
        } catch (_: Exception) {
        }
    }


    fun markMessageAsReadMatching(
        context: Context,
        targetAddress: String,
        body: String,
        timestamp: Long = 0L
    ): Boolean {
        if (!isDefaultSmsApp(context) || targetAddress.isBlank()) return false
        return try {
            val msgs = loadMessagesForAddress(context, targetAddress)
            val trimmedBody = body.trim()
            val match = msgs
                .asReversed()
                .firstOrNull { m ->
                    !m.read && m.body.trim() == trimmedBody &&
                        (timestamp <= 0L || kotlin.math.abs(m.date - timestamp) <= 120_000L)
                }
                ?: msgs.asReversed().firstOrNull { m -> !m.read && m.body.trim() == trimmedBody }
            if (match != null) {
                val values = ContentValues().apply {
                    put(Telephony.Sms.READ, 1)
                    put(Telephony.Sms.SEEN, 1)
                }
                context.contentResolver.update(
                    Telephony.Sms.CONTENT_URI,
                    values,
                    "${Telephony.Sms._ID} = ?",
                    arrayOf(match.id.toString())
                ) > 0
            } else {
                markAddressAsRead(context, targetAddress)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    fun markAddressAsRead(context: Context, targetAddress: String) {
        if (!isDefaultSmsApp(context) || targetAddress.isBlank()) return
        try {
            val msgs = loadMessagesForAddress(context, targetAddress)
            val threadIds = msgs.filter { !it.read }.map { it.threadId }.distinct()
            if (threadIds.isNotEmpty()) {
                threadIds.forEach { tid -> markThreadAsRead(context, tid) }
            } else {
                val values = ContentValues().apply {
                    put(Telephony.Sms.READ, 1)
                    put(Telephony.Sms.SEEN, 1)
                }
                context.contentResolver.update(
                    Telephony.Sms.CONTENT_URI,
                    values,
                    "${Telephony.Sms.ADDRESS} = ? AND ${Telephony.Sms.READ} = 0",
                    arrayOf(targetAddress)
                )
            }
        } catch (_: Exception) {
        }
    }

    fun markAllThreadsAsRead(context: Context) {
        if (!isDefaultSmsApp(context)) return
        try {
            val values = ContentValues().apply {
                put(Telephony.Sms.READ, 1)
                put(Telephony.Sms.SEEN, 1)
            }
            context.contentResolver.update(
                Telephony.Sms.CONTENT_URI,
                values,
                "${Telephony.Sms.READ} = 0",
                null
            )
        } catch (_: Exception) {
        }
    }

    fun insertIncomingSmsToSystem(context: Context, address: String, body: String, timestamp: Long) {
        if (!isDefaultSmsApp(context)) return
        try {
            val values = ContentValues().apply {
                put(Telephony.Sms.ADDRESS, address)
                put(Telephony.Sms.BODY, body)
                put(Telephony.Sms.DATE, timestamp)
                put(Telephony.Sms.READ, 0)
                put(Telephony.Sms.SEEN, 0)
                put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
            }
            context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
        } catch (_: Exception) {
        }
    }

    fun restoreSmsToSystem(
        context: Context,
        address: String,
        body: String,
        originalDate: Long,
        smsType: Int,
        read: Boolean
    ): Boolean {
        if (!isDefaultSmsApp(context) || address.isBlank()) return false
        return try {
            val values = ContentValues().apply {
                put(Telephony.Sms.ADDRESS, address)
                put(Telephony.Sms.BODY, body)
                put(Telephony.Sms.DATE, originalDate)
                put(Telephony.Sms.READ, if (read) 1 else 0)
                put(Telephony.Sms.SEEN, 1)
                put(Telephony.Sms.TYPE, smsType)
            }
            val targetUri = when (smsType) {
                Telephony.Sms.MESSAGE_TYPE_SENT -> Telephony.Sms.Sent.CONTENT_URI
                Telephony.Sms.MESSAGE_TYPE_INBOX -> Telephony.Sms.Inbox.CONTENT_URI
                else -> Telephony.Sms.CONTENT_URI
            }
            context.contentResolver.insert(targetUri, values) != null
        } catch (_: Exception) {
            false
        }
    }

    fun loadAllMessagesForCleaning(context: Context, limit: Int = 4000): List<SmsItem> {
        return loadMessagesBetween(context, 0L, Long.MAX_VALUE, limit)
    }

    fun loadMessageById(context: Context, messageId: Long): SmsItem? {
        if (!hasReadSmsPermission(context) || messageId <= 0L) return null
        return try {
            val projection = arrayOf(
                Telephony.Sms._ID,
                Telephony.Sms.THREAD_ID,
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE,
                Telephony.Sms.READ,
                Telephony.Sms.STATUS
            )
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                "${Telephony.Sms._ID} = ?",
                arrayOf(messageId.toString()),
                null
            )?.use { c ->
                if (c.moveToFirst()) {
                    val id = c.getLong(0)
                    val rawStatus = c.getInt(7)
                    SmsItem(
                        id = id,
                        threadId = c.getLong(1),
                        address = c.getString(2) ?: "",
                        body = c.getString(3) ?: "",
                        date = c.getLong(4),
                        type = c.getInt(5),
                        read = c.getInt(6) == 1,
                        status = resolveEffectiveStatus(id, rawStatus)
                    )
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun deleteRecentSentMessageMatching(
        context: Context,
        targetAddress: String,
        body: String
    ): Boolean {
        if (!isDefaultSmsApp(context) || targetAddress.isBlank()) return false
        return try {
            val msgs = loadMessagesForAddress(context, targetAddress)
            val now = System.currentTimeMillis()
            val trimmed = body.trim()
            val match = msgs
                .asReversed()
                .firstOrNull { m ->
                    m.type == Telephony.Sms.MESSAGE_TYPE_SENT &&
                        m.body.trim() == trimmed &&
                        kotlin.math.abs(now - m.date) <= 180_000L
                }
            if (match != null) deleteMessageById(context, match.id) else false
        } catch (_: Exception) {
            false
        }
    }

    @Suppress("DEPRECATION")
    fun sendSms(
        context: Context,
        destination: String,
        text: String,
        saveToSentDb: Boolean = true
    ): Boolean {
        if (destination.isBlank() || text.isBlank()) return false
        return try {
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java) ?: SmsManager.getDefault()
            } else {
                SmsManager.getDefault()
            } ?: return false

            var insertedMsgId = -1L
            if (saveToSentDb && isDefaultSmsApp(context)) {
                val values = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, destination)
                    put(Telephony.Sms.BODY, text)
                    put(Telephony.Sms.DATE, System.currentTimeMillis())
                    put(Telephony.Sms.READ, 1)
                    put(Telephony.Sms.SEEN, 1)
                    put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                    put(Telephony.Sms.STATUS, Telephony.Sms.STATUS_PENDING)
                }
                val uri = context.contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, values)
                insertedMsgId = uri?.lastPathSegment?.toLongOrNull() ?: -1L
                if (insertedMsgId > 0L) {
                    localDeliveryStatus[insertedMsgId] = Telephony.Sms.STATUS_PENDING
                }
            }

            val reqBase = pendingReqCode.getAndAdd(4)
            val sentIntent = Intent(context, SmsStatusReceiver::class.java).apply {
                action = SmsStatusReceiver.ACTION_SMS_SENT
                putExtra(SmsStatusReceiver.EXTRA_MESSAGE_ID, insertedMsgId)
                putExtra(SmsStatusReceiver.EXTRA_ADDRESS, destination)
                putExtra(SmsStatusReceiver.EXTRA_DELETE_AFTER_SEND, !saveToSentDb)
                if (!saveToSentDb) putExtra(SmsStatusReceiver.EXTRA_BODY, text)
            }
            val deliveredIntent = Intent(context, SmsStatusReceiver::class.java).apply {
                action = SmsStatusReceiver.ACTION_SMS_DELIVERED
                putExtra(SmsStatusReceiver.EXTRA_MESSAGE_ID, insertedMsgId)
                putExtra(SmsStatusReceiver.EXTRA_ADDRESS, destination)
            }
            val sentPI = PendingIntent.getBroadcast(
                context,
                reqBase,
                sentIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val deliveredPI = PendingIntent.getBroadcast(
                context,
                reqBase + 1,
                deliveredIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val parts = smsManager.divideMessage(text)
            if (parts.size > 1) {
                val sentList = ArrayList<PendingIntent?>(parts.size)
                val deliveredList = ArrayList<PendingIntent?>(parts.size)
                for (i in parts.indices) {
                    sentList.add(if (i == parts.lastIndex) sentPI else null)
                    deliveredList.add(if (i == parts.lastIndex) deliveredPI else null)
                }
                smsManager.sendMultipartTextMessage(destination, null, parts, sentList, deliveredList)
            } else {
                smsManager.sendTextMessage(destination, null, text, sentPI, deliveredPI)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun computeSmsStats(
        context: Context,
        quarantinedCount: Int,
        quarantinedLast30DaysCount: Int,
        archivedCount: Int,
        blockedSendersCount: Int
    ): SmsAnalyticsStats {
        if (!hasReadSmsPermission(context)) {
            return SmsAnalyticsStats(
                quarantinedTotal = quarantinedCount,
                archivedCount = archivedCount,
                blockedSendersCount = blockedSendersCount
            )
        }
        var total = 0
        var exactTotalCount = 0
        var bank = 0
        var fromContacts = 0
        var fromUnknown = 0
        var recentAdLike = quarantinedLast30DaysCount
        var oldestRecentTs = System.currentTimeMillis()
        val nowMs = System.currentTimeMillis()
        val thirtyDaysAgo = nowMs - 30L * 86_400_000L
        val calToday = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val todayStartMs = calToday.timeInMillis
        val dailyBuckets = IntArray(7)
        var prev7Total = 0
        val contactCache = hashMapOf<String, Boolean>()

        try {
            val projection = arrayOf(
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE
            )
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} DESC"
            )?.use { c ->
                val addrIdx = c.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val bodyIdx = c.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val dateIdx = c.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val typeIdx = c.getColumnIndexOrThrow(Telephony.Sms.TYPE)

                exactTotalCount = c.count
                while (c.moveToNext() && total < 50000) {
                    val addr = c.getString(addrIdx) ?: ""
                    val body = c.getString(bodyIdx) ?: ""
                    val ts = c.getLong(dateIdx)
                    val type = c.getInt(typeIdx)
                    total++
                    val daysAgo = if (ts >= todayStartMs) 0 else (((todayStartMs - ts - 1L) / 86_400_000L).toInt() + 1)
                    if (daysAgo in 0..6) {
                        dailyBuckets[6 - daysAgo]++
                    } else if (daysAgo in 7..13) {
                        prev7Total++
                    }

                    val isBank = OtpExtractor.isBankOrOtpMessage(body)
                    if (isBank) bank++

                    val norm = SpamFilterEngine.normalizePhone(addr)
                    val isContact = contactCache.getOrPut(norm) {
                        DeviceContactsHelper.lookupContactName(context, addr) != null
                    }
                    if (isContact) {
                        fromContacts++
                    } else {
                        fromUnknown++
                        if (type == Telephony.Sms.MESSAGE_TYPE_INBOX && ts >= thirtyDaysAgo && !isBank) {
                            if (ts < oldestRecentTs) oldestRecentTs = ts
                            val lower = body.lowercase()
                            if (lower.contains("لغو") || lower.contains("تخفیف") || lower.contains("فروش") ||
                                lower.contains("جشنواره") || norm.startsWith("1000") || norm.startsWith("2000") ||
                                norm.startsWith("3000") || norm.startsWith("5000")
                            ) {
                                recentAdLike++
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }

        val spanDays = (((System.currentTimeMillis() - oldestRecentTs) / 86_400_000L).toInt()).coerceIn(1, 30)
        val dailyAds = if (recentAdLike > 0) ((recentAdLike.toFloat() / spanDays).toInt()).coerceAtLeast(1) else 0

        return SmsAnalyticsStats(
            totalMessages = maxOf(total, exactTotalCount),
            bankMessages = bank,
            contactsMessages = fromContacts,
            unknownMessages = fromUnknown,
            dailyAdsAvg = dailyAds,
            quarantinedTotal = quarantinedCount,
            archivedCount = archivedCount,
            blockedSendersCount = blockedSendersCount,
            dailyLast7 = dailyBuckets.toList(),
            prev7DaysTotal = prev7Total
        )
    }

    fun searchMessages(
        context: Context,
        query: String,
        limit: Int = 25
    ): List<SmsItem> {
        if (!hasReadSmsPermission(context)) return emptyList()
        val cleanQuery = SpamFilterEngine.normalizeForAntiSpam(query)
        if (cleanQuery.isBlank()) return emptyList()
        val results = mutableListOf<SmsItem>()

        try {
            val projection = arrayOf(
                Telephony.Sms._ID,
                Telephony.Sms.THREAD_ID,
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE,
                Telephony.Sms.READ,
                Telephony.Sms.STATUS
            )
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} DESC"
            )?.use { c ->
                val idIdx = c.getColumnIndexOrThrow(Telephony.Sms._ID)
                val threadIdx = c.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
                val addrIdx = c.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val bodyIdx = c.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val dateIdx = c.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val typeIdx = c.getColumnIndexOrThrow(Telephony.Sms.TYPE)
                val readIdx = c.getColumnIndexOrThrow(Telephony.Sms.READ)
                val statusIdx = c.getColumnIndex(Telephony.Sms.STATUS)

                var scanned = 0
                while (c.moveToNext() && scanned < 2500 && results.size < limit) {
                    scanned++
                    val addr = c.getString(addrIdx) ?: ""
                    val body = c.getString(bodyIdx) ?: ""
                    val normBody = SpamFilterEngine.normalizeForAntiSpam(body)
                    val normAddr = SpamFilterEngine.normalizePhone(addr)
                    val compactQuery = cleanQuery.replace(" ", "")
                    val compactBody = normBody.replace(" ", "")
                    if (normBody.contains(cleanQuery) ||
                        (compactQuery.length >= 3 && compactBody.contains(compactQuery)) ||
                        normAddr.contains(cleanQuery, ignoreCase = true)
                    ) {
                        val id = c.getLong(idIdx)
                        val rawStatus = if (statusIdx >= 0) c.getInt(statusIdx) else Telephony.Sms.STATUS_NONE
                        results.add(
                            SmsItem(
                                id = id,
                                threadId = c.getLong(threadIdx),
                                address = addr,
                                body = body,
                                date = c.getLong(dateIdx),
                                type = c.getInt(typeIdx),
                                read = c.getInt(readIdx) == 1,
                                status = resolveEffectiveStatus(id, rawStatus)
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }
        return results
    }

    fun loadMessagesSince(
        context: Context,
        sinceTimestamp: Long,
        limit: Int = 800
    ): List<SmsItem> = loadMessagesBetween(context, sinceTimestamp, Long.MAX_VALUE, limit)

    fun loadMessagesBetween(
        context: Context,
        startTimestamp: Long,
        endTimestamp: Long,
        limit: Int = 1000
    ): List<SmsItem> {
        if (!hasReadSmsPermission(context)) return emptyList()
        val results = mutableListOf<SmsItem>()
        try {
            val projection = arrayOf(
                Telephony.Sms._ID,
                Telephony.Sms.THREAD_ID,
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE,
                Telephony.Sms.READ,
                Telephony.Sms.STATUS
            )
            val (selection, args) = if (endTimestamp == Long.MAX_VALUE) {
                "${Telephony.Sms.DATE} >= ?" to arrayOf(startTimestamp.toString())
            } else {
                "${Telephony.Sms.DATE} >= ? AND ${Telephony.Sms.DATE} < ?" to
                    arrayOf(startTimestamp.toString(), endTimestamp.toString())
            }
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                selection,
                args,
                "${Telephony.Sms.DATE} DESC"
            )?.use { c ->
                val idIdx = c.getColumnIndexOrThrow(Telephony.Sms._ID)
                val threadIdx = c.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
                val addrIdx = c.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val bodyIdx = c.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val dateIdx = c.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val typeIdx = c.getColumnIndexOrThrow(Telephony.Sms.TYPE)
                val readIdx = c.getColumnIndexOrThrow(Telephony.Sms.READ)
                val statusIdx = c.getColumnIndex(Telephony.Sms.STATUS)

                while (c.moveToNext() && results.size < limit) {
                    val id = c.getLong(idIdx)
                    val rawStatus = if (statusIdx >= 0) c.getInt(statusIdx) else Telephony.Sms.STATUS_NONE
                    results.add(
                        SmsItem(
                            id = id,
                            threadId = c.getLong(threadIdx),
                            address = c.getString(addrIdx) ?: "",
                            body = c.getString(bodyIdx) ?: "",
                            date = c.getLong(dateIdx),
                            type = c.getInt(typeIdx),
                            read = c.getInt(readIdx) == 1,
                            status = resolveEffectiveStatus(id, rawStatus)
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return results
    }
}
