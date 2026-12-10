package ir.payamguard.sms.sms

import android.app.KeyguardManager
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
                        "DELETE" -> {
                            // Silently drop spam without storing or notifying
                        }
                        "ARCHIVE" -> {
                            DeviceSmsHelper.insertIncomingSmsToSystem(context, address, body, timestamp)
                            val curPref = contactPref ?: ContactPreferenceEntity(normAddr)
                            db.contactPreferenceDao().upsert(curPref.copy(isArchived = true))
                            SmsEventBus.notifyRefresh(address)
                        }
                        else -> { // "QUARANTINE"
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

                    val isViewingThisChat = AppStateTracker.isViewingChat(address)
                    if (!isViewingThisChat) {
                        NotificationHelper.showIncomingSmsNotification(
                            context = context,
                            sender = address,
                            displayName = displayName,
                            body = body,
                            settings = settings,
                            pref = contactPref,
                            timestamp = timestamp
                        )

                        // Show floating popup / draggable icon when user is outside the app
                        val outsideApp = !AppStateTracker.isAppInForeground
                        val shouldNotify = NotificationHelper.shouldShowNotification(body, settings, contactPref)
                        if (outsideApp && settings.popupOnIncomingSms && shouldNotify) {
                            val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                            val isLocked = keyguard?.isKeyguardLocked == true
                            if (!isLocked && NotificationHelper.canDrawOverlays(context)) {
                                // Non-intrusive WindowManager overlay: floats over movies/apps without pausing them
                                FloatingSmsOverlayService.show(
                                    context = context,
                                    address = address,
                                    displayName = displayName,
                                    body = body,
                                    startAsBubble = settings.floatingBubbleIconEnabled
                                )
                            } else if (!isLocked || settings.popupShowOnLockScreen) {
                                launchIncomingPopup(context, address, displayName, body, timestamp)
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
                // Prevent receiver crash from skipping pendingResult.finish()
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
        } catch (_: Exception) {
            // Gracefully fall back to heads-up notification if OS restricts background activity launch
        }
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
        const val ACTION_COPY_OTP = "ir.payamguard.sms.ACTION_COPY_OTP"
        const val ACTION_DIRECT_REPLY = "ir.payamguard.sms.ACTION_DIRECT_REPLY"
        const val ACTION_MARK_READ = "ir.payamguard.sms.ACTION_MARK_READ"
        const val EXTRA_OTP = "extra_otp"
        const val EXTRA_SENDER = "extra_sender"
        const val EXTRA_DISPLAY_NAME = "extra_display_name"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
    }
}
