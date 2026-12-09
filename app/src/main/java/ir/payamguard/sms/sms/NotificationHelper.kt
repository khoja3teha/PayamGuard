package ir.payamguard.sms.sms

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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

object NotificationHelper {
    const val CHANNEL_ID = "payamguard_sms_channel_v4"
    const val KEY_TEXT_REPLY = "key_payamguard_text_reply"

    private data class NotifMessageRecord(
        val text: String,
        val timestamp: Long,
        val isFromMe: Boolean
    )

    private val activeHistory = ConcurrentHashMap<Int, MutableList<NotifMessageRecord>>()

    fun notifIdForSender(sender: String): Int {
        val norm = SpamFilterEngine.normalizePhone(sender)
        return (norm.hashCode() and 0x7FFFFFFF).coerceAtLeast(100)
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "پیامک‌های ورودی / Incoming SMS",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "اعلان پیامک‌های جدید، پاسخ سریع در نوار اعلان، کپی رمز پویا و حباب‌های گفتگو"
                enableVibration(true)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    setAllowBubbles(true)
                }
            }
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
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

    /**
     * Called after the user sends a Direct Reply right from the notification shade.
     * Appends the user's reply to the MessagingStyle notification so Android confirms delivery smoothly.
     */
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
        val shortcutId = "sms_contact_$notifId"
        val iconCompat = IconCompat.createWithResource(context, R.mipmap.ic_launcher_round)

        val mePerson = Person.Builder()
            .setName(if (isEn) "You" else "شما")
            .setKey("payamguard_self_user")
            .build()

        val senderPerson = Person.Builder()
            .setName(displayName)
            .setKey(SpamFilterEngine.normalizePhone(sender))
            .setIcon(iconCompat)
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

        val shouldBubble = when (settings.bubblesMode) {
            "ALL" -> true
            "SELECTED" -> pref?.bubbleEnabled == true
            else -> false
        }

        if (shouldBubble && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val shortcut = ShortcutInfoCompat.Builder(context, shortcutId)
                .setShortLabel(displayName)
                .setLongLived(true)
                .setIcon(iconCompat)
                .setPerson(senderPerson)
                .setIntent(Intent(context, MainActivity::class.java).setAction(Intent.ACTION_VIEW))
                .build()
            ShortcutManagerCompat.pushDynamicShortcut(context, shortcut)
        }

        val style = NotificationCompat.MessagingStyle(mePerson)
            .setConversationTitle(displayName)
            .setGroupConversation(false)

        val historySnapshot = activeHistory[notifId]?.let { synchronized(it) { it.toList() } }.orEmpty()
        for (rec in historySnapshot) {
            style.addMessage(rec.text, rec.timestamp, if (rec.isFromMe) mePerson else senderPerson)
        }
        val latestVisible = historySnapshot.lastOrNull()?.text ?: latestRawBody

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(displayName)
            .setContentText(latestVisible)
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(
                if (settings.notificationPrivacyHideBody) NotificationCompat.VISIBILITY_PRIVATE
                else NotificationCompat.VISIBILITY_PUBLIC
            )
            .setAutoCancel(true)
            .setOnlyAlertOnce(silentUpdate)
            .setContentIntent(openPending)

        if (silentUpdate || !settings.notificationSound) builder.setSilent(true)
        if (!silentUpdate && !settings.notificationVibrate) builder.setVibrate(longArrayOf(0L))

        // 1. Inline Direct Reply action inside Notification Bar
        if (settings.notificationDirectReplyEnabled) {
            val replyLabel = if (isEn) "Reply" else "پاسخ"
            val replyHint = if (isEn) "Type a quick reply..." else "پاسخ خود را بنویسید..."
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
                .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
                .build()
            builder.addAction(replyAction)
        }

        // 2. Mark as Read action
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
                if (isEn) "Mark read" else "خوانده شد",
                markReadPending
            )
                .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_MARK_AS_READ)
                .setShowsUserInterface(false)
                .build()
            builder.addAction(markReadAction)
        }

        // 3. Copy OTP quick action
        if (!silentUpdate && settings.notificationShowOtpAction) {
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
                builder.addAction(0, copyLabel, copyPending)
            }
        }

        // 4. Bubbles metadata (Android 11+)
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
            val bubbleMeta = NotificationCompat.BubbleMetadata.Builder(bubblePending, iconCompat)
                .setDesiredHeight(560)
                .setAutoExpandBubble(false)
                .build()
            builder.setShortcutId(shortcutId)
            builder.setBubbleMetadata(bubbleMeta)
        }

        try {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        } catch (_: SecurityException) {
        }
    }
}
