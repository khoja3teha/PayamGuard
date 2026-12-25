package ir.payamguard.sms

import android.app.Activity
import android.app.Application
import android.os.Bundle
import ir.payamguard.sms.domain.SpamFilterEngine
import ir.payamguard.sms.sms.FloatingSmsOverlayService
import ir.payamguard.sms.sms.NotificationHelper
import ir.payamguard.sms.sms.ScheduledSmsScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.atomic.AtomicInteger

data class SmsRefreshEvent(
    val address: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * In-process event bus so BroadcastReceivers and PopupActivity immediately notify
 * open ViewModels to refresh conversations and active chat messages.
 */
object SmsEventBus {
    private val _events = MutableSharedFlow<SmsRefreshEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<SmsRefreshEvent> = _events.asSharedFlow()

    fun notifyRefresh(address: String? = null) {
        _events.tryEmit(SmsRefreshEvent(address = address))
    }
}

/**
 * Tracks whether the main Amessages app UI is currently in foreground and which
 * conversation (if any) the user is actively viewing.
 */
object AppStateTracker {
    private val foregroundActivities = AtomicInteger(0)

    @Volatile
    var activeChatNormalizedAddress: String? = null
        private set

    val isAppInForeground: Boolean
        get() = foregroundActivities.get() > 0

    fun isViewingChat(address: String): Boolean {
        if (!isAppInForeground) return false
        val active = activeChatNormalizedAddress ?: return false
        return active.equals(SpamFilterEngine.normalizePhone(address), ignoreCase = true)
    }

    fun setActiveChat(address: String?) {
        activeChatNormalizedAddress = address?.takeIf { it.isNotBlank() }
            ?.let { SpamFilterEngine.normalizePhone(it) }
    }

    fun onMainActivityStarted() {
        foregroundActivities.incrementAndGet()
    }

    fun onMainActivityStopped() {
        val current = foregroundActivities.decrementAndGet()
        if (current < 0) foregroundActivities.set(0)
    }
}

class PayamGuardApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannel(this)
        CoroutineScope(Dispatchers.IO).launch {
            try { ScheduledSmsScheduler.rescheduleAllPending(applicationContext) } catch (_: Throwable) {}
        }
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {
                if (activity is MainActivity || activity is BubbleActivity) {
                    AppStateTracker.onMainActivityStarted()
                }
            }
            override fun onActivityResumed(activity: Activity) {
                if (activity is MainActivity) {
                    NotificationHelper.cancelAllNotifications(activity)
                    FloatingSmsOverlayService.clearPendingQueue()
                }
            }
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {
                if (activity is MainActivity || activity is BubbleActivity) {
                    AppStateTracker.onMainActivityStopped()
                }
            }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }
}
