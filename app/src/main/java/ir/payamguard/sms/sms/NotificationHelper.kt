package ir.payamguard.sms.sms

import android.Manifest
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import ir.payamguard.sms.BubbleActivity
import ir.payamguard.sms.MainActivity
import ir.payamguard.sms.R
import ir.payamguard.sms.data.AppSettings
import ir.payamguard.sms.data.ContactPreferenceEntity
import ir.payamguard.sms.domain.OtpExtractor
import ir.payamguard.sms.domain.SpamFilterEngine
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

object NotificationHelper {
    const val CHANNEL_ID = "payamguard_sms_channel_v6"
    const val CHANNEL_ID_SHADE = "payamguard_sms_shade_v1"
    const val KEY_TEXT_REPLY = "key_payamguard_text_reply"

    private data class NotifMessageRecord(
        val text: String,
        val timestamp: Long,
        val isFromMe: Boolean
    )

    private val activeHistory = ConcurrentHashMap<Int, MutableList<NotifMessageRecord>>()

    private val avatarPalette = intArrayOf(
        AndroidColor.parseColor("#F97316"),
        AndroidColor.parseColor("#3B82F6"),
        AndroidColor.parseColor("#10B981"),
        AndroidColor.parseColor("#8B5CF6"),
        AndroidColor.parseColor("#EC4899"),
        AndroidColor.parseColor("#14B8A6"),
        AndroidColor.parseColor("#F59E0B"),
        AndroidColor.parseColor("#EF4444")
    )

    fun notifIdForSender(sender: String): Int {
        val norm = SpamFilterEngine.normalizePhone(sender)
        return (norm.hashCode() and 0x7FFFFFFF).coerceAtLeast(100)
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val headsUpChannel = NotificationChannel(
                CHANNEL_ID,
                "پیامک‌های ورودی (بنر سیستم) / Incoming SMS Banner",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "اعلان استاندارد سیستم همراه با بنر بالای صفحه، پاسخ سریع و کپی رمز پویا"
                enableVibration(true)
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    setAllowBubbles(true)
                }
            }
            // IMPORTANCE_DEFAULT channel: plays sound/vibration & sits cleanly in status bar/shade
            // WITHOUT firing Android/HyperOS's competing system Floating Notification banner!
            val shadeOnlyChannel = NotificationChannel(
                CHANNEL_ID_SHADE,
                "پیامک‌های ورودی (بدون بنر مزاحم) / Incoming SMS Shade",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "نمایش اعلان در نوار بالا همراه با صدا و لرزش بدون تداخل با پاپ‌آپ یا آواتار برنامه"
                enableVibration(true)
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    setAllowBubbles(false)
                }
            }
            val nm = context.getSystemService(NotificationManager::class.java)
            try { nm?.deleteNotificationChannel("payamguard_sms_channel_v5") } catch (_: Exception) {}
            nm?.createNotificationChannel(headsUpChannel)
            nm?.createNotificationChannel(shadeOnlyChannel)
        }
    }

    fun openSystemNotificationSettings(context: Context) {
        ensureChannel(context)
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL_ID)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun canDrawOverlays(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else {
            true
        }
    }

    fun openOverlayPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
            }
        }
    }

    fun cancelNotificationForSender(context: Context, sender: String) {
        val notifId = notifIdForSender(sender)
        activeHistory.remove(notifId)
        try {
            NotificationManagerCompat.from(context).cancel(notifId)
        } catch (_: Exception) {
        }
    }

    fun cancelAllNotifications(context: Context) {
        activeHistory.clear()
        try {
            NotificationManagerCompat.from(context).cancelAll()
        } catch (_: Exception) {
        }
    }

    fun clearHistory(notifId: Int) {
        activeHistory.remove(notifId)
    }

    fun shouldShowNotification(
        body: String,
        settings: AppSettings,
        pref: ContactPreferenceEntity?
    ): Boolean {
        if (!settings.notificationsEnabled) return false
        if (pref?.isMuted == true) return false
        return when (settings.notifFilterMode) {
            "NONE" -> false
            "BANK_ONLY" -> OtpExtractor.isBankOrOtpMessage(body) || pref?.notifOnlyMode == true
            "SELECTED_CONTACTS" -> pref?.notifOnlyMode == true
            else -> true
        }
    }

    private fun cropToCircle(source: Bitmap, size: Int): Bitmap {
        val scaled = Bitmap.createScaledBitmap(source, size, size, true)
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val radius = size / 2f
        canvas.drawCircle(radius, radius, radius, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(scaled, 0f, 0f, paint)
        return output
    }

    private fun createSenderAvatarBitmap(context: Context, sender: String, displayName: String): Bitmap {
        val size = 192
        try {
            val photo = DeviceContactsHelper.lookupContactPhoto(context, sender)
            if (photo != null) {
                return cropToCircle(photo, size)
            }
        } catch (_: Exception) {
        }

        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val seed = abs((displayName.ifBlank { sender }).hashCode())
        val bgColor = avatarPalette[seed % avatarPalette.size]
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            style = Paint.Style.FILL
        }
        val radius = size / 2f
        canvas.drawCircle(radius, radius, radius, bgPaint)

        val initial = displayName.trim().firstOrNull { !it.isWhitespace() }?.uppercaseChar()?.toString()
            ?: sender.trim().firstOrNull()?.toString()
            ?: "?"

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#18181B")
            textSize = 90f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bounds = Rect()
        textPaint.getTextBounds(initial, 0, initial.length, bounds)
        val cx = size / 2f
        val cy = size / 2f - (bounds.top + bounds.bottom) / 2f
        canvas.drawText(initial, cx, cy, textPaint)
        return bmp
    }

    fun resolveEffectivePopupMode(settings: AppSettings): String {
        return when (settings.popupStyle) {
            "MASCOT_ISLAND" -> if (settings.popupOnIncomingSms) "MASCOT_ISLAND" else "SHADE_ONLY"
            "CLASSIC" -> if (settings.popupOnIncomingSms) "CLASSIC" else "SHADE_ONLY"
            "SHADE_ONLY" -> "SHADE_ONLY"
            "SYSTEM_BANNER" -> "SYSTEM_BANNER"
            else -> if (settings.popupOnIncomingSms) "CLASSIC" else "SYSTEM_BANNER"
        }
    }

    fun showIncomingSmsNotification(
        context: Context,
        sender: String,
        displayName: String,
        body: String,
        settings: AppSettings,
        pref: ContactPreferenceEntity?,
        timestamp: Long = System.currentTimeMillis()
    ) {
        if (!shouldShowNotification(body, settings, pref)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannel(context)

        val notifId = notifIdForSender(sender)
        val visibleBody = if (settings.notificationPrivacyHideBody) {
            if (settings.language == "en") "New message received" else "پیامک جدید دریافت شد"
        } else {
            body
        }

        val list = activeHistory.getOrPut(notifId) { mutableListOf() }
        synchronized(list) {
            list.add(NotifMessageRecord(visibleBody, timestamp, isFromMe = false))
            while (list.size > 6) list.removeAt(0)
        }

        postMessagingNotification(
            context = context,
            notifId = notifId,
            sender = sender,
            displayName = displayName,
            latestRawBody = body,
            settings = settings,
            pref = pref,
            silentUpdate = false
        )
    }

    fun appendDirectReplyAndNotify(
        context: Context,
        sender: String,
        displayName: String,
        replyText: String,
        settings: AppSettings,
        pref: ContactPreferenceEntity?
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val notifId = notifIdForSender(sender)
        val list = activeHistory.getOrPut(notifId) { mutableListOf() }
        synchronized(list) {
            list.add(NotifMessageRecord(replyText, System.currentTimeMillis(), isFromMe = true))
            while (list.size > 6) list.removeAt(0)
        }

        postMessagingNotification(
            context = context,
            notifId = notifId,
            sender = sender,
            displayName = displayName,
            latestRawBody = replyText,
            settings = settings,
            pref = pref,
            silentUpdate = true
        )
    }

    private fun postMessagingNotification(
        context: Context,
        notifId: Int,
        sender: String,
        displayName: String,
        latestRawBody: String,
        settings: AppSettings,
        pref: ContactPreferenceEntity?,
        silentUpdate: Boolean
    ) {
        val isEn = settings.language == "en"
        val appTitle = settings.customAppTitle.ifBlank { "Amessages" }
        val shortcutId = "sms_contact_$notifId"
        val avatarBitmap = createSenderAvatarBitmap(context, sender, displayName)
        val avatarIcon = IconCompat.createWithBitmap(avatarBitmap)

        val mePerson = Person.Builder()
            .setName(if (isEn) "You" else "شما")
            .setKey("payamguard_self_user")
            .build()

        val senderPerson = Person.Builder()
            .setName(displayName)
            .setKey(SpamFilterEngine.normalizePhone(sender))
            .setIcon(avatarIcon)
            .setImportant(true)
            .build()

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("extra_open_address", sender)
            putExtra("extra_open_name", displayName)
        }
        val openPending = PendingIntent.getActivity(
            context, notifId, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val shortcut = ShortcutInfoCompat.Builder(context, shortcutId)
                    .setShortLabel(displayName.ifBlank { sender })
                    .setLongLived(true)
                    .setIcon(avatarIcon)
                    .setPerson(senderPerson)
                    .setIntent(
                        Intent(context, MainActivity::class.java).apply {
                            action = Intent.ACTION_VIEW
                            putExtra("extra_open_address", sender)
                            putExtra("extra_open_name", displayName)
                        }
                    )
                    .build()
                ShortcutManagerCompat.pushDynamicShortcut(context, shortcut)
            } catch (_: Exception) {
            }
        }

        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isDeviceLocked = keyguard?.isKeyguardLocked == true

        val effectivePopupMode = resolveEffectivePopupMode(settings)
        val overlayActiveNow = !isDeviceLocked &&
            (effectivePopupMode == "MASCOT_ISLAND" || effectivePopupMode == "CLASSIC") &&
            canDrawOverlays(context)
        val suppressSystemHeadsUp = !isDeviceLocked && (overlayActiveNow || effectivePopupMode == "SHADE_ONLY")
        val activeChannelId = if (suppressSystemHeadsUp) CHANNEL_ID_SHADE else CHANNEL_ID
        val activePriority = if (suppressSystemHeadsUp) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_HIGH

        val overlayPopupHandlesFloating = overlayActiveNow
        val shouldBubble = if (overlayPopupHandlesFloating || isDeviceLocked) {
            false
        } else {
            when (settings.bubblesMode) {
                "NONE" -> false
                "SELECTED" -> pref?.bubbleEnabled != false
                else -> true
            }
        }

        val historySnapshot = activeHistory[notifId]?.let { synchronized(it) { it.toList() } }.orEmpty()
        val latestVisible = historySnapshot.lastOrNull()?.text ?: latestRawBody
        val combinedBigText = if (historySnapshot.size > 1) {
            historySnapshot.joinToString("\n") { rec ->
                if (rec.isFromMe) "${if (isEn) "You" else "شما"}: ${rec.text}" else rec.text
            }
        } else {
            latestVisible
        }

        // Use BigTextStyle for single incoming messages (and when locked) so the lock-screen
        // expand chevron (v) ALWAYS expands smoothly to show the full text without unlocking
        // (fixes Xiaomi HyperOS / MIUI & Android 12-15 MessagingStyle+Bubble lock-screen expand bug).
        val useBigTextStyle = historySnapshot.size <= 1 || isDeviceLocked
        val activeStyle: NotificationCompat.Style = if (useBigTextStyle) {
            NotificationCompat.BigTextStyle()
                .setBigContentTitle(displayName)
                .bigText(combinedBigText)
        } else {
            NotificationCompat.MessagingStyle(mePerson)
                .setConversationTitle(null)
                .setGroupConversation(false)
                .also { ms ->
                    for (rec in historySnapshot) {
                        ms.addMessage(rec.text, rec.timestamp, if (rec.isFromMe) mePerson else senderPerson)
                    }
                }
        }

        val effectiveLockMode = if (settings.notificationPrivacyHideBody && settings.lockScreenNotifMode == "FULL") {
            "MINIMAL"
        } else {
            settings.lockScreenNotifMode
        }

        val builder = NotificationCompat.Builder(context, activeChannelId)
            .setSmallIcon(R.drawable.ic_stat_amessages)
            .setLargeIcon(avatarBitmap)
            .setContentTitle(displayName)
            .setContentText(latestVisible)
            .setStyle(activeStyle)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(activePriority)
            .setOngoing(false)
            .setAutoCancel(true)
            .setShowWhen(true)
            .setOnlyAlertOnce(silentUpdate)
            .setContentIntent(openPending)

        // Only attach conversation shortcut when unlocked / using MessagingStyle so OEM lock screens
        // don't suppress the native BigTextStyle expand chevron.
        if (!isDeviceLocked && !useBigTextStyle) {
            builder.setShortcutId(shortcutId)
        }

        if (silentUpdate || !settings.notificationSound) builder.setSilent(true)
        if (!silentUpdate && !settings.notificationVibrate) builder.setVibrate(longArrayOf(0L))

        val builtActions = mutableListOf<NotificationCompat.Action>()

        if (!silentUpdate) {
            val markReadIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_MARK_READ
                putExtra(NotificationActionReceiver.EXTRA_SENDER, sender)
                putExtra(NotificationActionReceiver.EXTRA_NOTIF_ID, notifId)
            }
            val markReadPending = PendingIntent.getBroadcast(
                context,
                notifId + 300,
                markReadIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val markReadAction = NotificationCompat.Action.Builder(
                android.R.drawable.checkbox_on_background,
                if (isEn) "Mark as read" else "خوانده شد",
                markReadPending
            )
                .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_MARK_AS_READ)
                .setShowsUserInterface(false)
                .setAuthenticationRequired(false)
                .build()
            builder.addAction(markReadAction)
            builtActions.add(markReadAction)
        }

        if (settings.notificationDirectReplyEnabled) {
            val replyLabel = if (isEn) "Reply" else "پاسخ"
            val replyHint = if (isEn) "Reply" else "پاسخ..."
            val remoteInput = RemoteInput.Builder(KEY_TEXT_REPLY)
                .setLabel(replyHint)
                .build()

            val replyIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_DIRECT_REPLY
                putExtra(NotificationActionReceiver.EXTRA_SENDER, sender)
                putExtra(NotificationActionReceiver.EXTRA_DISPLAY_NAME, displayName)
                putExtra(NotificationActionReceiver.EXTRA_NOTIF_ID, notifId)
            }
            val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_MUTABLE
            } else {
                0
            }
            val replyPending = PendingIntent.getBroadcast(
                context,
                notifId + 200,
                replyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag
            )
            val replyAction = NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_send,
                replyLabel,
                replyPending
            )
                .addRemoteInput(remoteInput)
                .setAllowGeneratedReplies(true)
                .setShowsUserInterface(false)
                .setAuthenticationRequired(false)
                .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
                .build()
            builder.addAction(replyAction)
            builtActions.add(replyAction)
        }

        if (!silentUpdate && settings.notificationShowOtpAction && effectiveLockMode == "FULL") {
            val otp = OtpExtractor.extractOtp(latestRawBody)
            if (otp != null) {
                val copyIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                    action = NotificationActionReceiver.ACTION_COPY_OTP
                    putExtra(NotificationActionReceiver.EXTRA_OTP, otp)
                    putExtra(NotificationActionReceiver.EXTRA_NOTIF_ID, notifId)
                }
                val copyPending = PendingIntent.getBroadcast(
                    context,
                    notifId + 1,
                    copyIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val copyLabel = if (isEn) "Copy OTP $otp" else "کپی رمز $otp"
                val copyAction = NotificationCompat.Action.Builder(0, copyLabel, copyPending)
                    .setShowsUserInterface(false)
                    .setAuthenticationRequired(false)
                    .build()
                builder.addAction(copyAction)
                builtActions.add(copyAction)
            }
        }

        when (effectiveLockMode) {
            "HIDDEN" -> {
                builder.setVisibility(NotificationCompat.VISIBILITY_SECRET)
            }
            "SENDER_ONLY" -> {
                val publicNotif = NotificationCompat.Builder(context, activeChannelId)
                    .setSmallIcon(R.drawable.ic_stat_amessages)
                    .setLargeIcon(avatarBitmap)
                    .setContentTitle(displayName)
                    .setContentText(if (isEn) "New message" else "پیام جدید دریافت شد")
                    .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                    .setOngoing(false)
                    .setAutoCancel(true)
                    .setShowWhen(true)
                    .build()
                builder.setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                builder.setPublicVersion(publicNotif)
            }
            "MINIMAL" -> {
                val publicNotif = NotificationCompat.Builder(context, activeChannelId)
                    .setSmallIcon(R.drawable.ic_stat_amessages)
                    .setContentTitle(appTitle)
                    .setContentText(if (isEn) "You have a new message" else "یک پیام جدید دریافت شد")
                    .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                    .setOngoing(false)
                    .setAutoCancel(true)
                    .setShowWhen(true)
                    .build()
                builder.setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                builder.setPublicVersion(publicNotif)
            }
            else -> {
                // FULL lock-screen mode: mark VISIBILITY_PUBLIC AND provide an expandable BigTextStyle
                // publicVersion with non-auth actions so even OEMs that render publicVersion on lock screen
                // expand smoothly when tapping the downward chevron (v).
                val expandablePublicBuilder = NotificationCompat.Builder(context, activeChannelId)
                    .setSmallIcon(R.drawable.ic_stat_amessages)
                    .setLargeIcon(avatarBitmap)
                    .setContentTitle(displayName)
                    .setContentText(latestVisible)
                    .setStyle(
                        NotificationCompat.BigTextStyle()
                            .setBigContentTitle(displayName)
                            .bigText(combinedBigText)
                    )
                    .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setOngoing(false)
                    .setAutoCancel(true)
                    .setShowWhen(true)
                for (act in builtActions) {
                    expandablePublicBuilder.addAction(act)
                }
                builder.setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                builder.setPublicVersion(expandablePublicBuilder.build())
            }
        }

        if (shouldBubble && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bubbleIntent = Intent(context, BubbleActivity::class.java).apply {
                putExtra("extra_address", sender)
                putExtra("extra_name", displayName)
            }
            val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val bubblePending = PendingIntent.getActivity(
                context, notifId + 100, bubbleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag
            )
            val bubbleMeta = NotificationCompat.BubbleMetadata.Builder(bubblePending, avatarIcon)
                .setDesiredHeight(600)
                .setAutoExpandBubble(false)
                .build()
            builder.setBubbleMetadata(bubbleMeta)
        }

        try {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        } catch (_: SecurityException) {
        }
    }
}
