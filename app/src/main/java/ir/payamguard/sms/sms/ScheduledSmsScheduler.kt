package ir.payamguard.sms.sms

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import ir.payamguard.sms.SmsEventBus
import ir.payamguard.sms.data.PayamGuardDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object ScheduledSmsScheduler {
    const val ACTION_TRIGGER_SCHEDULED_SMS = "ir.amessages.sms.ACTION_TRIGGER_SCHEDULED_SMS"
    const val EXTRA_SCHEDULE_ID = "extra_schedule_id"

    private val processMutex = Mutex()

    fun canUseExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return try { am.canScheduleExactAlarms() } catch (_: Throwable) { false }
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        try {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {}
    }

    private fun buildAlarmPendingIntent(context: Context, scheduleId: Long): PendingIntent {
        val intent = Intent(context, ScheduledSmsAlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_SCHEDULED_SMS
            putExtra(EXTRA_SCHEDULE_ID, scheduleId)
        }
        val reqCode = ((scheduleId and 0x7FFFFFFFL).toInt()).let { if (it == 0) 9001 else it }
        return PendingIntent.getBroadcast(
            context, reqCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun scheduleAlarm(context: Context, scheduleId: Long, triggerAtMillis: Long) {
        if (scheduleId <= 0L) return
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildAlarmPendingIntent(context, scheduleId)
        val safeTrigger = triggerAtMillis.coerceAtLeast(System.currentTimeMillis() + 1_500L)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (canUseExactAlarms(context)) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pi)
                }
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, safeTrigger, pi)
            }
        } catch (_: SecurityException) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pi)
                } else {
                    am.set(AlarmManager.RTC_WAKEUP, safeTrigger, pi)
                }
            } catch (_: Throwable) {}
        } catch (_: Throwable) {}
    }

    fun cancelAlarm(context: Context, scheduleId: Long) {
        if (scheduleId <= 0L) return
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        try { am.cancel(buildAlarmPendingIntent(context, scheduleId)) } catch (_: Throwable) {}
    }

    suspend fun rescheduleAllPending(context: Context) {
        val db = PayamGuardDatabase.getInstance(context)
        val pending = db.scheduledSmsDao().getPending()
        val now = System.currentTimeMillis()
        for (item in pending) {
            if (item.scheduledAt > now + 5_000L) {
                scheduleAlarm(context, item.id, item.scheduledAt)
            }
        }
        processDueScheduledSms(context)
    }

    suspend fun processDueScheduledSms(context: Context): Int = processMutex.withLock {
        val db = PayamGuardDatabase.getInstance(context)
        val dao = db.scheduledSmsDao()
        val now = System.currentTimeMillis()
        val due = dao.getPending().filter { it.scheduledAt <= now + 5_000L }
        if (due.isEmpty()) return@withLock 0

        var sentCount = 0
        for ((idx, item) in due.withIndex()) {
            val fresh = dao.getById(item.id)
            if (fresh == null || fresh.status != "PENDING") continue
            val ok = DeviceSmsHelper.sendSms(
                context = context,
                destination = fresh.address,
                text = fresh.body,
                saveToSentDb = !fresh.deleteAfterSend
            )
            dao.updateStatus(fresh.id, if (ok) "SENT" else "FAILED")
            if (ok) sentCount++
            if (idx < due.lastIndex) delay(320L)
        }
        if (sentCount > 0) SmsEventBus.notifyRefresh()
        sentCount
    }
}

class ScheduledSmsAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    ScheduledSmsScheduler.ACTION_TRIGGER_SCHEDULED_SMS -> {
                        ScheduledSmsScheduler.processDueScheduledSms(context.applicationContext)
                    }
                    Intent.ACTION_BOOT_COMPLETED,
                    Intent.ACTION_MY_PACKAGE_REPLACED -> {
                        ScheduledSmsScheduler.rescheduleAllPending(context.applicationContext)
                    }
                }
            } catch (_: Throwable) {
            } finally {
                pendingResult.finish()
            }
        }
    }
}
