package ir.payamguard.sms.sms

import android.app.Activity
import android.app.KeyguardManager
import android.os.PowerManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Telephony
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import ir.payamguard.sms.AppStateTracker
import ir.payamguard.sms.IncomingSmsPopupActivity
import ir.payamguard.sms.SmsEventBus
import ir.payamguard.sms.data.ContactPreferenceEntity
import ir.payamguard.sms.data.PayamGuardDatabase
import ir.payamguard.sms.data.QuarantinedMessageEntity
import ir.payamguard.sms.data.SettingsPrefs
import ir.payamguard.sms.domain.SpamFilterEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return

        val address = messages.firstOrNull()?.displayOriginatingAddress ?: "ناشناس"
        val body = messages.joinToString(separator = "") { it.displayMessageBody ?: "" }
        val timestamp = messages.firstOrNull()?.timestampMillis ?: System.currentTimeMillis()

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = PayamGuardDatabase.getInstance(context)
                val rules = db.filterRuleDao().getAll()
                val learnedTokens = db.learnedTokenDao().getAll()
                val settings = SettingsPrefs(context).load()
                val contactName = DeviceContactsHelper.lookupContactName(context, address)
                val displayName = contactName ?: address
                val normAddr = SpamFilterEngine.normalizePhone(address)
                val contactPref = db.contactPreferenceDao().getByAddress(normAddr)

                val decision = SpamFilterEngine.evaluate(
                    address = address,
                    body = body,
                    isContact = contactName != null,
                    rules = rules,
                    settings = settings,
                    learnedTokens = learnedTokens
                )

                if (decision.isSpam) {
                    when (decision.action) {
                        "DELETE" -> { }
                        "ARCHIVE" -> {
                            DeviceSmsHelper.insertIncomingSmsToSystem(context, address, body, timestamp)
                            val curPref = contactPref ?: ContactPreferenceEntity(normAddr)
                            db.contactPreferenceDao().upsert(curPref.copy(isArchived = true))
                            SmsEventBus.notifyRefresh(address)
                        }
                        else -> {
                            db.quarantinedMessageDao().insert(
                                QuarantinedMessageEntity(
                                    address = address,
                                    body = body,
                                    timestamp = timestamp,
                                    reason = decision.reason,
                                    score = decision.score
                                )
                            )
                            SmsEventBus.notifyRefresh(address)
                        }
                    }
                } else {
                    DeviceSmsHelper.insertIncomingSmsToSystem(context, address, body, timestamp)
                    SmsEventBus.notifyRefresh(address)

                    val inForeground = AppStateTracker.isAppInForeground
                    if (!inForeground) {
                        NotificationHelper.showIncomingSmsNotification(
                            context = context,
                            sender = address,
                            displayName = displayName,
                            body = body,
                            settings = settings,
                            pref = contactPref,
                            timestamp = timestamp
                        )

                        val shouldNotify = NotificationHelper.shouldShowNotification(body, settings, contactPref)
                        val popupMode = NotificationHelper.resolveEffectivePopupMode(settings)
                        val wantsOverlay = popupMode == "MASCOT_ISLAND" || popupMode == "CLASSIC"
                        if (shouldNotify) {
                            val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                            val isLockedOrScreenOff = keyguard?.isKeyguardLocked == true || powerManager?.isInteractive == false
                            if (!isLockedOrScreenOff && wantsOverlay) {
                                if (NotificationHelper.canDrawOverlays(context)) {
                                    FloatingSmsOverlayService.show(
                                        context = context,
                                        address = address,
                                        displayName = displayName,
                                        body = body,
                                        startAsBubble = settings.floatingBubbleIconEnabled,
                                        popupStyle = popupMode,
                                        mascotPosition = settings.popupMascotPosition,
                                        timestamp = timestamp
                                    )
                                } else {
                                    launchIncomingPopup(context, address, displayName, body, timestamp)
                                }
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun launchIncomingPopup(
        context: Context,
        address: String,
        displayName: String,
        body: String,
        timestamp: Long
    ) {
        try {
            val popupIntent = Intent(context, IncomingSmsPopupActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                putExtra(IncomingSmsPopupActivity.EXTRA_ADDRESS, address)
                putExtra(IncomingSmsPopupActivity.EXTRA_DISPLAY_NAME, displayName)
                putExtra(IncomingSmsPopupActivity.EXTRA_BODY, body)
                putExtra(IncomingSmsPopupActivity.EXTRA_TIMESTAMP, timestamp)
            }
            context.startActivity(popupIntent)
        } catch (_: Throwable) {
        }
    }
}

class SmsStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val msgId = intent.getLongExtra(EXTRA_MESSAGE_ID, -1L)
        val address = intent.getStringExtra(EXTRA_ADDRESS)
        val deleteAfterSend = intent.getBooleanExtra(EXTRA_DELETE_AFTER_SEND, false)
        val bodyText = intent.getStringExtra(EXTRA_BODY).orEmpty()
        val code = resultCode
        val action = intent.action ?: return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_SMS_SENT -> {
                        if (deleteAfterSend) {
                            if (msgId > 0L) {
                                DeviceSmsHelper.deleteMessageById(context, msgId)
                            } else if (!address.isNullOrBlank() && bodyText.isNotBlank()) {
                                DeviceSmsHelper.deleteRecentSentMessageMatching(context, address, bodyText)
                            }
                            SmsEventBus.notifyRefresh(address)
                        } else if (code == Activity.RESULT_OK) {
                            DeviceSmsHelper.updateMessageDeliveryStatus(
                                context = context,
                                messageId = msgId,
                                newStatus = Telephony.Sms.STATUS_PENDING,
                                newType = Telephony.Sms.MESSAGE_TYPE_SENT
                            )
                        } else {
                            DeviceSmsHelper.updateMessageDeliveryStatus(
                                context = context,
                                messageId = msgId,
                                newStatus = Telephony.Sms.STATUS_FAILED,
                                newType = Telephony.Sms.MESSAGE_TYPE_FAILED
                            )
                        }
                        SmsEventBus.notifyRefresh(address)
                    }

                    ACTION_SMS_DELIVERED -> {
                        if (code == Activity.RESULT_OK) {
                            DeviceSmsHelper.updateMessageDeliveryStatus(
                                context = context,
                                messageId = msgId,
                                newStatus = Telephony.Sms.STATUS_COMPLETE
                            )
                        } else {
                            DeviceSmsHelper.updateMessageDeliveryStatus(
                                context = context,
                                messageId = msgId,
                                newStatus = Telephony.Sms.STATUS_FAILED
                            )
                        }
                        SmsEventBus.notifyRefresh(address)
                    }
                }
            } catch (_: Throwable) {
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_SMS_SENT = "ir.amessages.sms.ACTION_SMS_SENT"
        const val ACTION_SMS_DELIVERED = "ir.amessages.sms.ACTION_SMS_DELIVERED"
        const val EXTRA_MESSAGE_ID = "extra_sms_msg_id"
        const val EXTRA_ADDRESS = "extra_sms_address"
        const val EXTRA_DELETE_AFTER_SEND = "extra_sms_delete_after_send"
        const val EXTRA_BODY = "extra_sms_body"
    }
}

class MmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {}
}

class HeadlessSmsSendService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val text = intent?.getStringExtra(Intent.EXTRA_TEXT)
        val recipient = intent?.data?.schemeSpecificPart
        if (!recipient.isNullOrBlank() && !text.isNullOrBlank()) {
            DeviceSmsHelper.sendSms(this, recipient, text)
            SmsEventBus.notifyRefresh(recipient)
        }
        stopSelf(startId)
        return START_NOT_STICKY
    }
}

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val mainHandler = Handler(Looper.getMainLooper())
        when (intent.action) {
            ACTION_COPY_OTP -> {
                val otp = intent.getStringExtra(EXTRA_OTP) ?: return
                val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, -1)
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("OTP", otp))
                Toast.makeText(context, "کپی شد: $otp", Toast.LENGTH_SHORT).show()
                if (notifId != -1) {
                    NotificationHelper.clearHistory(notifId)
                    NotificationManagerCompat.from(context).cancel(notifId)
                }
            }

            ACTION_MARK_READ -> {
                val sender = intent.getStringExtra(EXTRA_SENDER) ?: return
                val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, -1)
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        DeviceSmsHelper.markAddressAsRead(context, sender)
                        SmsEventBus.notifyRefresh(sender)
                        if (notifId != -1) {
                            NotificationHelper.clearHistory(notifId)
                            NotificationManagerCompat.from(context).cancel(notifId)
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }

            ACTION_DIRECT_REPLY -> {
                val remoteInput = RemoteInput.getResultsFromIntent(intent) ?: return
                val replyText = remoteInput.getCharSequence(NotificationHelper.KEY_TEXT_REPLY)
                    ?.toString()
                    ?.trim()
                    .orEmpty()
                val sender = intent.getStringExtra(EXTRA_SENDER) ?: return
                val displayName = intent.getStringExtra(EXTRA_DISPLAY_NAME) ?: sender
                if (replyText.isBlank()) return

                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val settings = SettingsPrefs(context).load()
                        val db = PayamGuardDatabase.getInstance(context)
                        val pref = db.contactPreferenceDao().getByAddress(SpamFilterEngine.normalizePhone(sender))
                        val sent = DeviceSmsHelper.sendSms(context, sender, replyText)
                        if (sent) {
                            DeviceSmsHelper.markAddressAsRead(context, sender)
                            NotificationHelper.appendDirectReplyAndNotify(
                                context = context,
                                sender = sender,
                                displayName = displayName,
                                replyText = replyText,
                                settings = settings,
                                pref = pref
                            )
                            SmsEventBus.notifyRefresh(sender)
                        } else {
                            mainHandler.post {
                                Toast.makeText(
                                    context,
                                    if (settings.language == "en") "Failed to send SMS" else "ارسال پیامک ناموفق بود",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_COPY_OTP = "ir.amessages.sms.ACTION_COPY_OTP"
        const val ACTION_DIRECT_REPLY = "ir.amessages.sms.ACTION_DIRECT_REPLY"
        const val ACTION_MARK_READ = "ir.amessages.sms.ACTION_MARK_READ"
        const val EXTRA_OTP = "extra_otp"
        const val EXTRA_SENDER = "extra_sender"
        const val EXTRA_DISPLAY_NAME = "extra_display_name"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
    }
}
