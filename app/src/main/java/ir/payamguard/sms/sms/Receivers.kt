package ir.payamguard.sms.sms

import android.app.Service
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.provider.Telephony
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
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
                        }
                    }
                } else {
                    DeviceSmsHelper.insertIncomingSmsToSystem(context, address, body, timestamp)
                    NotificationHelper.showIncomingSmsNotification(
                        context = context,
                        sender = address,
                        displayName = contactName ?: address,
                        body = body,
                        settings = settings,
                        pref = contactPref
                    )
                }
            } finally {
                pendingResult.finish()
            }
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
        }
        stopSelf(startId)
        return START_NOT_STICKY
    }
}

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_COPY_OTP) {
            val otp = intent.getStringExtra(EXTRA_OTP) ?: return
            val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, -1)
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("OTP", otp))
            Toast.makeText(context, "کپی شد: $otp", Toast.LENGTH_SHORT).show()
            if (notifId != -1) {
                NotificationManagerCompat.from(context).cancel(notifId)
            }
        }
    }

    companion object {
        const val ACTION_COPY_OTP = "ir.payamguard.sms.ACTION_COPY_OTP"
        const val EXTRA_OTP = "extra_otp"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
    }
}
