package ir.payamguard.sms.sms

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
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

object NotificationHelper {
    const val CHANNEL_ID = "payamguard_sms_channel_v4"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "پیامک‌های ورودی / Incoming SMS",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "اعلان پیامک‌های جدید، کپی سریع رمز پویا و حباب‌های گفتگو"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    setAllowBubbles(true)
                }
            }
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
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
                data = android.net.Uri.parse("package:${context.packageName}")
            }
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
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
        pref: ContactPreferenceEntity?
    ) {
        if (!shouldShowNotification(body, settings, pref)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannel(context)

        val notifId = (sender.hashCode() and 0x7FFFFFFF)
        val shortcutId = "sms_contact_$notifId"
        val iconCompat = IconCompat.createWithResource(context, R.mipmap.ic_launcher_round)

        val person = Person.Builder()
            .setName(displayName)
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

        val visibleBody = if (settings.notificationPrivacyHideBody) {
            if (settings.language == "en") "New message received" else "پیامک جدید دریافت شد"
        } else {
            body
        }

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
                .setPerson(person)
                .setIntent(Intent(context, MainActivity::class.java).setAction(Intent.ACTION_VIEW))
                .build()
            ShortcutManagerCompat.pushDynamicShortcut(context, shortcut)
        }

        val style = NotificationCompat.MessagingStyle(person)
            .addMessage(visibleBody, System.currentTimeMillis(), person)

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(displayName)
            .setContentText(visibleBody)
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPending)

        if (!settings.notificationSound) builder.setSilent(true)
        if (!settings.notificationVibrate) builder.setVibrate(longArrayOf(0L))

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

        if (settings.notificationShowOtpAction) {
            val otp = OtpExtractor.extractOtp(body)
            if (otp != null) {
                val copyIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                    action = NotificationActionReceiver.ACTION_COPY_OTP
                    putExtra(NotificationActionReceiver.EXTRA_OTP, otp)
                    putExtra(NotificationActionReceiver.EXTRA_NOTIF_ID, notifId)
                }
                val copyPending = PendingIntent.getBroadcast(
                    context, notifId + 1, copyIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val copyLabel = if (settings.language == "en") "Copy OTP $otp" else "کپی رمز $otp"
                builder.addAction(0, copyLabel, copyPending)
            }
        }

        NotificationManagerCompat.from(context).notify(notifId, builder.build())
    }
}
