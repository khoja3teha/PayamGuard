package ir.payamguard.sms.sms

import android.app.KeyguardManager
import android.app.Service
import android.os.PowerManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import ir.payamguard.sms.MainActivity
import ir.payamguard.sms.SmsEventBus
import ir.payamguard.sms.data.SettingsPrefs
import ir.payamguard.sms.domain.OtpExtractor
import ir.payamguard.sms.ui.AmessagesSound
import ir.payamguard.sms.ui.SoundEffectsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot

/**
 * True non-intrusive WindowManager floating overlay (TYPE_APPLICATION_OVERLAY) for incoming SMS:
 * - Floats directly over movies, games, or any other app WITHOUT pausing or leaving the current app.
 * - Supports both Expanded Quick-Reply Popup Card and Collapsed Draggable Floating Chat-Head Icon.
 * - Allows instant inline SMS reply, OTP 1-tap copy, Mark as Read, or Minimize to floating icon.
 */
class FloatingSmsOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager

    private var rootView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var dismissView: View? = null
    private var dismissCircle: TextView? = null
    private var isOverDismissZone: Boolean = false
    private var isExpanded: Boolean = true

    private var currentAddress: String = ""
    private var currentDisplayName: String = ""
    private var currentBody: String = ""
    private var currentTimestamp: Long = 0L
    private var unreadCount: Int = 1
    private var currentQueueIndex: Int = 0
    private var onLiveQueueUpdate: (() -> Unit)? = null
    private var activePopupStyle: String = "CLASSIC"
    private var activeMascotPosition: String = "TOP_CENTER"

    private var lastBubbleX: Int = 24
    private var lastBubbleY: Int = 280
    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingMascotRunnable: Runnable? = null
    private var sleepyRunnable: Runnable? = null
    private val autoDismissRunnable = Runnable {
        if (!isExpanded) {
            removeCurrentView()
            stopSelf()
        }
    }

    private val avatarColors = intArrayOf(
        Color.parseColor("#0A84FF"),
        Color.parseColor("#F97316"),
        Color.parseColor("#10B981"),
        Color.parseColor("#8B5CF6"),
        Color.parseColor("#EC4899"),
        Color.parseColor("#14B8A6")
    )

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    private fun syncCurrentFieldsFromQueue() {
        if (pendingQueue.isEmpty()) {
            unreadCount = 0
            currentQueueIndex = 0
            return
        }
        currentQueueIndex = currentQueueIndex.coerceIn(0, pendingQueue.lastIndex)
        val item = pendingQueue[currentQueueIndex]
        currentAddress = item.address
        currentDisplayName = item.displayName
        currentBody = item.body
        currentTimestamp = item.timestamp
        unreadCount = pendingQueue.size
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!NotificationHelper.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val currentSettings = SettingsPrefs(this).load()
        val isEn = currentSettings.language == "en"
        activePopupStyle = intent.getStringExtra(EXTRA_POPUP_STYLE)
            ?.takeIf { it.isNotBlank() }
            ?: currentSettings.popupStyle
        activeMascotPosition = intent.getStringExtra(EXTRA_MASCOT_POSITION)
            ?.takeIf { it.isNotBlank() }
            ?: currentSettings.popupMascotPosition

        val startAsBubble = intent.getBooleanExtra(EXTRA_START_AS_BUBBLE, false)
        val isDemoStack = intent.getBooleanExtra(EXTRA_DEMO_STACK, false)

        if (!isDemoStack) {
            val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (keyguard?.isKeyguardLocked == true || powerManager?.isInteractive == false) {
                if (pendingQueue.isEmpty()) stopSelf()
                return START_NOT_STICKY
            }
        }

        if (isDemoStack) {
            pendingQueue.clear()
            val now = System.currentTimeMillis()
            if (isEn) {
                pendingQueue.add(
                    OverlaySmsItem(
                        uid = nextUid++,
                        address = "Amessages",
                        displayName = "Amessages Demo",
                        body = "Swipe left/right to flip between 3 messages, type a reply, or drag this card into my mouth to eat & delete it!",
                        timestamp = now,
                        isTest = true
                    )
                )
                pendingQueue.add(
                    OverlaySmsItem(
                        uid = nextUid++,
                        address = "Amessages",
                        displayName = "Bank OTP",
                        body = "Verification code: 48291. Tap Copy OTP or swipe to check the next alert.",
                        timestamp = now - 35_000L,
                        isTest = true
                    )
                )
                pendingQueue.add(
                    OverlaySmsItem(
                        uid = nextUid++,
                        address = "Amessages",
                        displayName = "Bank Alert",
                        body = "Withdrawal alert: 2,500,000 IRR from card **4821. Tap Mark Read or feed me to delete!",
                        timestamp = now - 90_000L,
                        isTest = true
                    )
                )
            } else {
                pendingQueue.add(
                    OverlaySmsItem(
                        uid = nextUid++,
                        address = "Amessages",
                        displayName = "تست Amessages",
                        body = "کارت را به چپ و راست بکشید تا بین ۳ پیام ورق بزنید؛ با «خوانده شد» یا «خوردن و حذف» خودکار می‌رود سراغ پیام بعدی!",
                        timestamp = now,
                        isTest = true
                    )
                )
                pendingQueue.add(
                    OverlaySmsItem(
                        uid = nextUid++,
                        address = "Amessages",
                        displayName = "بانک ملی (تست)",
                        body = "ورود به بام · رمز پویا: 48291 (تست حالت پیام بانکی و کپی سریع رمز)",
                        timestamp = now - 35_000L,
                        isTest = true
                    )
                )
                pendingQueue.add(
                    OverlaySmsItem(
                        uid = nextUid++,
                        address = "Amessages",
                        displayName = "هشدار بانکی (تست)",
                        body = "برداشت از حساب به مبلغ ۲,۵۰۰,۰۰۰ ریال. برای تست حذف، پیام را نگه دارید و بکشید توی دهن آواتار!",
                        timestamp = now - 90_000L,
                        isTest = true
                    )
                )
            }
            currentQueueIndex = 0
            syncCurrentFieldsFromQueue()
            isExpanded = if (activePopupStyle == "MASCOT_ISLAND") false else !startAsBubble
            renderCurrentState()
            return START_NOT_STICKY
        }

        val addr = intent.getStringExtra(EXTRA_ADDRESS).orEmpty()
        val name = intent.getStringExtra(EXTRA_DISPLAY_NAME).orEmpty().ifBlank { addr }
        val body = intent.getStringExtra(EXTRA_BODY).orEmpty()
        val msgTs = intent.getLongExtra(EXTRA_TIMESTAMP, System.currentTimeMillis())

        if (addr.isBlank() && body.isBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }

        // Prune test items and stale items older than 12 hours
        val now = System.currentTimeMillis()
        pendingQueue.removeAll { it.isTest || (now - it.timestamp) > 12L * 3_600_000L }

        // Avoid duplicate insertion for identical SMS delivered rapidly
        val isDuplicate = pendingQueue.any {
            it.address == addr && it.body == body && abs(it.timestamp - msgTs) < 5_000L
        }
        val wasAlreadyExpandedMascot = rootView != null && isExpanded && activePopupStyle == "MASCOT_ISLAND"

        if (!isDuplicate) {
            pendingQueue.add(
                0,
                OverlaySmsItem(
                    uid = nextUid++,
                    address = addr,
                    displayName = name,
                    body = body,
                    timestamp = msgTs,
                    isTest = addr == "Amessages"
                )
            )
            if (pendingQueue.size > 20) {
                pendingQueue.subList(20, pendingQueue.size).clear()
            }
            if (wasAlreadyExpandedMascot) {
                // Keep user's active card uninterrupted while updating the page counter live
                currentQueueIndex = (currentQueueIndex + 1).coerceIn(0, pendingQueue.lastIndex)
            } else {
                currentQueueIndex = 0
            }
        }

        syncCurrentFieldsFromQueue()

        if (wasAlreadyExpandedMascot && onLiveQueueUpdate != null) {
            onLiveQueueUpdate?.invoke()
            return START_NOT_STICKY
        }

        isExpanded = if (activePopupStyle == "MASCOT_ISLAND") {
            false
        } else {
            !startAsBubble
        }
        renderCurrentState()
        return START_NOT_STICKY
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private fun overlayWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun hideDismissTarget() {
        dismissView?.let { v ->
            try {
                windowManager.removeView(v)
            } catch (_: Throwable) {}
        }
        dismissView = null
        dismissCircle = null
        isOverDismissZone = false
    }

    private fun showDismissTarget() {
        if (dismissView != null) return
        val circleSize = dp(62)
        val wrapper = FrameLayout(this)
        val xCircle = TextView(this).apply {
            text = "✕"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC1E1E24"))
                setStroke(dp(2), Color.parseColor("#E6FFFFFF"))
            }
            elevation = dp(10).toFloat()
        }
        wrapper.addView(xCircle, FrameLayout.LayoutParams(circleSize, circleSize, Gravity.CENTER))
        val dParams = WindowManager.LayoutParams(
            dp(86),
            dp(86),
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(44)
        }
        try {
            windowManager.addView(wrapper, dParams)
            dismissView = wrapper
            dismissCircle = xCircle
            isOverDismissZone = false
        } catch (_: Throwable) {}
    }

    private fun updateDismissHover(rawX: Float, rawY: Float): Boolean {
        val dm = resources.displayMetrics
        val targetX = dm.widthPixels / 2f
        val targetY = dm.heightPixels - dp(87).toFloat()
        val dx = rawX - targetX
        val dy = rawY - targetY
        val over = (dx * dx + dy * dy) <= (dp(76) * dp(76)).toFloat()
        if (over != isOverDismissZone) {
            isOverDismissZone = over
            dismissCircle?.let { c ->
                c.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (over) Color.parseColor("#EF4444") else Color.parseColor("#CC1E1E24"))
                    setStroke(dp(2), Color.WHITE)
                }
                c.animate()
                    .scaleX(if (over) 1.22f else 1.0f)
                    .scaleY(if (over) 1.22f else 1.0f)
                    .setDuration(120)
                    .start()
            }
        }
        return over
    }

    private fun removeCurrentView() {
        mainHandler.removeCallbacks(autoDismissRunnable)
        pendingMascotRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingMascotRunnable = null
        sleepyRunnable?.let { mainHandler.removeCallbacks(it) }
        sleepyRunnable = null
        onLiveQueueUpdate = null
        hideDismissTarget()
        rootView?.let { v ->
            try {
                windowManager.removeView(v)
            } catch (_: Throwable) {}
        }
        rootView = null
        layoutParams = null
    }

    private fun detectMascotMood(body: String): PopupMascotView.Mood {
        val lower = OtpExtractor.normalizeDigits(body).lowercase()
        val hasAlert = listOf("برداشت", "ناکافی", "مسدود", "جریمه", "هشدار", "اخطار", "قسط", "ناموفق", "alert", "urgent").any { lower.contains(it) }
        if (hasAlert) return PopupMascotView.Mood.ALERT
        val hasOtp = OtpExtractor.extractOtp(body) != null
        val hasDeposit = listOf("واریز", "حقوق", "پاداش", "بستانکار", "افزایش موجودی", "deposit", "credited").any { lower.contains(it) }
        if (hasOtp || hasDeposit) return PopupMascotView.Mood.SUCCESS
        return PopupMascotView.Mood.NORMAL
    }

    private fun renderCurrentState() {
        removeCurrentView()
        val settings = SettingsPrefs(this).load()
        val isEn = settings.language == "en"
        if (activePopupStyle == "MASCOT_ISLAND") {
            if (isExpanded) {
                showMascotExpandedCard(isEn, activeMascotPosition)
            } else {
                showMascotIslandPill(isEn, activeMascotPosition)
            }
        } else {
            if (isExpanded) {
                showExpandedPopup(isEn)
            } else {
                showFloatingBubbleIcon()
            }
        }
    }

    private fun showFloatingBubbleIcon() {
        val sizePx = dp(60)
        val container = FrameLayout(this)

        val seed = abs(currentDisplayName.ifBlank { currentAddress }.hashCode())
        val bgColor = avatarColors[seed % avatarColors.size]

        val circle = TextView(this).apply {
            text = currentDisplayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "✉"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(bgColor)
                setStroke(dp(2), Color.parseColor("#E6FFFFFF"))
            }
            elevation = dp(8).toFloat()
        }
        container.addView(circle, FrameLayout.LayoutParams(sizePx, sizePx).apply {
            topMargin = dp(4)
            marginEnd = dp(4)
        })

        // Unread red badge on top-right
        val badge = TextView(this).apply {
            text = if (unreadCount > 9) "9+" else unreadCount.toString()
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#EF4444"))
                setStroke(dp(1), Color.WHITE)
            }
            elevation = dp(10).toFloat()
        }
        container.addView(badge, FrameLayout.LayoutParams(dp(22), dp(22), Gravity.TOP or Gravity.END))

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = lastBubbleX
            y = lastBubbleY
        }

        // Smooth drag + tap to expand
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) {
                        if (!moved) {
                            moved = true
                            showDismissTarget()
                        }
                    }
                    params.x = initialX + dx
                    params.y = initialY + dy
                    lastBubbleX = params.x
                    lastBubbleY = params.y
                    try {
                        windowManager.updateViewLayout(container, params)
                    } catch (_: Throwable) {}
                    if (moved) {
                        updateDismissHover(event.rawX, event.rawY)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dropToDismiss = moved && updateDismissHover(event.rawX, event.rawY)
                    hideDismissTarget()
                    if (dropToDismiss) {
                        removeCurrentView()
                        stopSelf()
                    } else if (!moved) {
                        isExpanded = true
                        renderCurrentState()
                    } else {
                        // Snap smoothly to nearest horizontal screen edge
                        val screenW = resources.displayMetrics.widthPixels
                        params.x = if (params.x + sizePx / 2 < screenW / 2) dp(12) else screenW - sizePx - dp(16)
                        lastBubbleX = params.x
                        try {
                            windowManager.updateViewLayout(container, params)
                        } catch (_: Throwable) {}
                    }
                    true
                }
                else -> false
            }
        }

        try {
            windowManager.addView(container, params)
            rootView = container
            layoutParams = params
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun showExpandedPopup(isEn: Boolean) {
        val screenW = resources.displayMetrics.widthPixels
        val cardWidth = (screenW - dp(24)).coerceAtMost(dp(400))

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(Color.parseColor("#F218181B"))
                setStroke(dp(1), Color.parseColor("#2EFFFFFF"))
            }
            elevation = dp(12).toFloat()
        }

        // 1. Header Row: Avatar + Sender Name + Minimize (to Floating Icon) + Close
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val seed = abs(currentDisplayName.ifBlank { currentAddress }.hashCode())
        val avatarView = TextView(this).apply {
            text = currentDisplayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(avatarColors[seed % avatarColors.size])
            }
        }
        header.addView(avatarView, LinearLayout.LayoutParams(dp(38), dp(38)))

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), 0, dp(8), 0)
        }
        val nameTv = TextView(this).apply {
            text = currentDisplayName
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val subTv = TextView(this).apply {
            text = if (isEn) "SMS · Quick Reply" else "پیامک جدید · پاسخ سریع"
            setTextColor(Color.parseColor("#A1A1AA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            maxLines = 1
        }
        titleCol.addView(nameTv)
        titleCol.addView(subTv)
        header.addView(titleCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        // Minimize to Floating Icon button
        val minimizeBtn = TextView(this).apply {
            text = "●"
            setTextColor(Color.parseColor("#60A5FA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2A2A30"))
            }
            setOnClickListener {
                isExpanded = false
                renderCurrentState()
            }
        }
        header.addView(minimizeBtn, LinearLayout.LayoutParams(dp(32), dp(32)).apply {
            marginEnd = dp(6)
        })

        // Close button
        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#E4E4E7"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2A2A30"))
            }
            setOnClickListener { stopSelf() }
        }
        header.addView(closeBtn, LinearLayout.LayoutParams(dp(32), dp(32)))
        card.addView(header, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        // 2. Message Body
        val bodyTv = TextView(this).apply {
            text = currentBody
            setTextColor(Color.parseColor("#F4F4F5"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            maxLines = 4
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(10), 0, dp(10))
        }
        card.addView(bodyTv)

        // Optional 1-tap Copy OTP pill
        val otp = OtpExtractor.extractOtp(currentBody)
        if (otp != null) {
            val otpBtn = TextView(this).apply {
                text = if (isEn) "Copy OTP · $otp" else "کپی کد · $otp"
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(12), dp(6), dp(12), dp(6))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(12).toFloat()
                    setColor(Color.parseColor("#253852"))
                }
                setOnClickListener {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("OTP", otp))
                    Toast.makeText(
                        this@FloatingSmsOverlayService,
                        if (isEn) "Copied $otp" else "کد $otp کپی شد",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            card.addView(otpBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8)
            })
        }

        // 3. Inline Quick Reply Input + Send button
        val replyRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(4), dp(6), dp(4))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(Color.parseColor("#26262B"))
                setStroke(dp(1), Color.parseColor("#1FFFFFFF"))
            }
        }

        val replyInput = EditText(this).apply {
            hint = if (isEn) "Reply without leaving app..." else "پاسخ سریع بدون خروج از برنامه..."
            setHintTextColor(Color.parseColor("#8E8E93"))
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            background = null
            maxLines = 3
            imeOptions = EditorInfo.IME_ACTION_SEND
            setPadding(dp(6), dp(8), dp(6), dp(8))
        }

        fun sendReplyNow() {
            val txt = replyInput.text?.toString()?.trim().orEmpty()
            if (txt.isEmpty()) return
            replyInput.setText("")
            val targetAddr = currentAddress
            serviceScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    val sent = DeviceSmsHelper.sendSms(this@FloatingSmsOverlayService, targetAddr, txt)
                    if (sent) {
                        DeviceSmsHelper.markAddressAsRead(this@FloatingSmsOverlayService, targetAddr)
                        NotificationHelper.cancelNotificationForSender(this@FloatingSmsOverlayService, targetAddr)
                        SmsEventBus.notifyRefresh(targetAddr)
                    }
                    sent
                }
                Toast.makeText(
                    this@FloatingSmsOverlayService,
                    if (ok) (if (isEn) "Reply sent" else "پاسخ ارسال شد")
                    else (if (isEn) "Failed to send" else "ارسال ناموفق بود"),
                    Toast.LENGTH_SHORT
                ).show()
                if (ok) stopSelf()
            }
        }

        replyInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendReplyNow()
                true
            } else false
        }

        val sendBtn = TextView(this).apply {
            text = "➤"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#0A84FF"))
            }
            setOnClickListener { sendReplyNow() }
        }

        replyRow.addView(replyInput, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        replyRow.addView(sendBtn, LinearLayout.LayoutParams(dp(38), dp(38)))
        card.addView(replyRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        // 4. Subtle Quick Actions Row (Mark as Read | Minimize to Icon | Open App)
        val actionsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(10), dp(4), 0)
        }

        val markReadTv = TextView(this).apply {
            text = if (isEn) "Mark read" else "خوانده شد"
            setTextColor(Color.parseColor("#A1A1AA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(dp(6), dp(4), dp(12), dp(4))
            setOnClickListener {
                val targetAddr = currentAddress
                serviceScope.launch {
                    withContext(Dispatchers.IO) {
                        DeviceSmsHelper.markAddressAsRead(this@FloatingSmsOverlayService, targetAddr)
                        NotificationHelper.cancelNotificationForSender(this@FloatingSmsOverlayService, targetAddr)
                        SmsEventBus.notifyRefresh(targetAddr)
                    }
                    stopSelf()
                }
            }
        }
        val toBubbleTv = TextView(this).apply {
            text = if (isEn) "Floating icon" else "آیکون شناور"
            setTextColor(Color.parseColor("#60A5FA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(dp(8), dp(4), dp(12), dp(4))
            setOnClickListener {
                isExpanded = false
                renderCurrentState()
            }
        }
        val openChatTv = TextView(this).apply {
            text = if (isEn) "Open chat" else "باز کردن چت"
            setTextColor(Color.parseColor("#A1A1AA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(dp(8), dp(4), dp(4), dp(4))
            setOnClickListener {
                val open = Intent(this@FloatingSmsOverlayService, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("extra_open_address", currentAddress)
                    putExtra("extra_open_name", currentDisplayName)
                }
                startActivity(open)
                stopSelf()
            }
        }

        actionsRow.addView(markReadTv)
        actionsRow.addView(toBubbleTv)
        actionsRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        actionsRow.addView(openChatTv)
        card.addView(actionsRow)

        val params = WindowManager.LayoutParams(
            cardWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(48)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        try {
            windowManager.addView(card, params)
            rootView = card
            layoutParams = params
            replyInput.setOnFocusChangeListener { v, hasFocus ->
                if (hasFocus) {
                    val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT)
                }
            }
        } catch (_: Exception) {
            stopSelf()
        }
    }


    private data class TopCutoutInfo(
        val hasTopCutout: Boolean,
        val knownNoCutout: Boolean,
        val rect: Rect,
        val screenWidth: Int,
        val isCentered: Boolean,
        val isOnLeft: Boolean,
        val isOnRight: Boolean
    )

    private fun resolveTopCutoutInfo(): TopCutoutInfo {
        val screenW = resources.displayMetrics.widthPixels
        var detectedRect: Rect? = null
        var liveChecked = false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val cutout = windowManager.currentWindowMetrics.windowInsets.displayCutout
                if (cutout != null) {
                    liveChecked = true
                    val topRect = cutout.boundingRectTop
                    if (!topRect.isEmpty) {
                        detectedRect = Rect(topRect)
                    }
                }
            } catch (_: Throwable) {}
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                @Suppress("DEPRECATION")
                val cutout = windowManager.defaultDisplay?.cutout
                if (cutout != null) {
                    liveChecked = true
                    val topRect = cutout.boundingRectTop
                    if (!topRect.isEmpty) {
                        detectedRect = Rect(topRect)
                    }
                }
            } catch (_: Throwable) {}
        }

        if (detectedRect != null) {
            saveCutoutRectToPrefs(this, detectedRect, screenW)
        } else {
            val prefs = getSharedPreferences(CUTOUT_PREFS_NAME, Context.MODE_PRIVATE)
            if (prefs.getBoolean(KEY_CUTOUT_CHECKED, false) && prefs.getInt(KEY_CUTOUT_SCREEN_W, 0) == screenW) {
                liveChecked = true
                val l = prefs.getInt(KEY_CUTOUT_LEFT, 0)
                val t = prefs.getInt(KEY_CUTOUT_TOP, 0)
                val r = prefs.getInt(KEY_CUTOUT_RIGHT, 0)
                val b = prefs.getInt(KEY_CUTOUT_BOTTOM, 0)
                if (r > l && b > t) {
                    detectedRect = Rect(l, t, r, b)
                }
            }
        }

        val rect = detectedRect ?: Rect()
        val hasCutout = !rect.isEmpty
        val centerX = (rect.left + rect.right) / 2
        val centered = hasCutout && abs(centerX - screenW / 2) <= (screenW * 0.14f).toInt()
        val onLeft = hasCutout && !centered && centerX < screenW / 2
        val onRight = hasCutout && !centered && centerX > screenW / 2

        return TopCutoutInfo(
            hasTopCutout = hasCutout,
            knownNoCutout = liveChecked && !hasCutout,
            rect = rect,
            screenWidth = screenW,
            isCentered = centered,
            isOnLeft = onLeft,
            isOnRight = onRight
        )
    }

    private fun showMascotIslandPill(isEn: Boolean, positionMode: String) {
        if (pendingQueue.isEmpty()) {
            stopSelf()
            return
        }
        syncCurrentFieldsFromQueue()
        val mood = detectMascotMood(currentBody)
        val isFloating = positionMode == "FLOATING"
        val totalQueued = pendingQueue.size
        val otp = OtpExtractor.extractOtp(currentBody)
        val cutout = resolveTopCutoutInfo()
        val screenW = resources.displayMetrics.widthPixels

        // When positioned around the selfie camera (TOP_CENTER) on any punch-hole/notch phone
        // (such as Poco X6 Pro), build a symmetric 3-zone wide Dynamic Island:
        //   [ Left Wing: Mascot + Badge ]  [ Pure Black Camera Dead-Zone ]  [ Right Wing: Sender + Hint ]
        // Because Left Wing width == Right Wing width and the pill centers on the physical camera lens,
        // NOT A SINGLE PIXEL of text or mascot can ever fall behind the punch-hole camera!
        val useSplitCutoutIsland = (positionMode == "TOP_CENTER") && (cutout.isCentered || !cutout.knownNoCutout)

        val strokeCol = when (mood) {
            PopupMascotView.Mood.SUCCESS -> Color.parseColor("#6610B981")
            PopupMascotView.Mood.ALERT -> Color.parseColor("#77F59E0B")
            PopupMascotView.Mood.NORMAL -> Color.parseColor("#5538BDF8")
        }
        val accentTextCol = when (mood) {
            PopupMascotView.Mood.SUCCESS -> Color.parseColor("#6EE7B7")
            PopupMascotView.Mood.ALERT -> Color.parseColor("#FCD34D")
            PopupMascotView.Mood.NORMAL -> Color.parseColor("#93C5FD")
        }

        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            // Force physical LTR so Left Wing -> Camera Dead-Zone -> Right Wing always matches hardware coordinates
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor("#FA06070A"))
                setStroke(dp(1), strokeCol)
            }
            elevation = dp(14).toFloat()
        }

        val mascotView = PopupMascotView(this).apply {
            this.mood = mood
            this.showCornerBadge = true
            this.action = PopupMascotView.Action.WAVING_HELLO
        }

        val settleWave = Runnable {
            if (mascotView.action == PopupMascotView.Action.WAVING_HELLO) {
                mascotView.action = PopupMascotView.Action.IDLE
            }
        }
        pendingMascotRunnable = settleWave
        mainHandler.postDelayed(settleWave, 2400L)

        var cameraDeadZoneView: View? = null
        var computedPillWidth = WindowManager.LayoutParams.WRAP_CONTENT
        var computedPillX = 0
        var computedPillY = dp(8)

        if (useSplitCutoutIsland) {
            val deadZoneW = if (cutout.isCentered) {
                maxOf(cutout.rect.width() + dp(18), dp(44))
            } else {
                dp(44)
            }
            val cutoutCenterX = if (cutout.isCentered) {
                (cutout.rect.left + cutout.rect.right) / 2
            } else {
                screenW / 2
            }
            val availHalfW = minOf(cutoutCenterX, screenW - cutoutCenterX) - dp(8)
            val padSide = dp(10)
            val wingW = (availHalfW - deadZoneW / 2 - padSide).coerceIn(dp(96), dp(142))
            computedPillWidth = padSide * 2 + wingW * 2 + deadZoneW
            computedPillX = (cutoutCenterX - computedPillWidth / 2)
                .coerceIn(dp(6), (screenW - computedPillWidth - dp(6)).coerceAtLeast(dp(6)))

            // Vertically hug & wrap the physical selfie camera lens smoothly
            computedPillY = dp(4)
            val minIslandH = if (cutout.isCentered) {
                maxOf(dp(44), cutout.rect.bottom - computedPillY + dp(8))
            } else {
                dp(46)
            }
            pill.minimumHeight = minIslandH
            pill.setPadding(padSide, dp(4), padSide, dp(4))

            // ── LEFT WING (strictly left of the camera punch-hole) ──
            val leftWing = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                layoutDirection = View.LAYOUT_DIRECTION_LTR
            }
            leftWing.addView(mascotView, LinearLayout.LayoutParams(dp(46), dp(38)))

            val statusChipText = when {
                totalQueued > 1 -> if (isEn) "$totalQueued msgs" else "$totalQueued پیام"
                otp != null -> if (isEn) "OTP" else "رمز پویا"
                mood == PopupMascotView.Mood.ALERT -> if (isEn) "Alert" else "هشدار"
                mood == PopupMascotView.Mood.SUCCESS -> if (isEn) "Bank" else "بانکی"
                else -> if (isEn) "New" else "پیام جدید"
            }
            val statusChipBg = when {
                totalQueued > 1 -> Color.parseColor("#DC2626")
                mood == PopupMascotView.Mood.SUCCESS -> Color.parseColor("#2410B981")
                mood == PopupMascotView.Mood.ALERT -> Color.parseColor("#29F59E0B")
                else -> Color.parseColor("#2438BDF8")
            }
            val statusChipFg = if (totalQueued > 1) Color.WHITE else accentTextCol

            val leftChipTv = TextView(this).apply {
                text = statusChipText
                setTextColor(statusChipFg)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(8), dp(3), dp(8), dp(3))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(999).toFloat()
                    setColor(statusChipBg)
                }
            }
            leftWing.addView(
                leftChipTv,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = dp(4)
                    marginEnd = dp(4)
                }
            )
            pill.addView(leftWing, LinearLayout.LayoutParams(wingW, LinearLayout.LayoutParams.WRAP_CONTENT))

            // ── CENTER DEAD-ZONE (pure black bridge directly over the selfie camera lens) ──
            val deadZone = View(this)
            cameraDeadZoneView = deadZone
            pill.addView(deadZone, LinearLayout.LayoutParams(deadZoneW, dp(1)))

            // ── RIGHT WING (strictly right of the camera punch-hole: 100% readable text) ──
            val rightWing = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(4), 0, dp(4), 0)
            }
            val textGravity = if (isEn) Gravity.START else Gravity.END
            val textAlign = if (isEn) View.TEXT_ALIGNMENT_VIEW_START else View.TEXT_ALIGNMENT_VIEW_END

            val senderTv = TextView(this).apply {
                text = currentDisplayName
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f)
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = textGravity
                textAlignment = textAlign
            }
            val hintTv = TextView(this).apply {
                text = when {
                    otp != null -> if (isEn) "Code: $otp" else "کد: $otp"
                    totalQueued > 1 -> if (isEn) "Tap to flip" else "لمس و ورق زدن"
                    else -> if (isEn) "Tap to read" else "لمس برای پاسخ"
                }
                setTextColor(accentTextCol)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.2f)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = textGravity
                textAlignment = textAlign
            }
            rightWing.addView(senderTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            rightWing.addView(hintTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            pill.addView(rightWing, LinearLayout.LayoutParams(wingW, LinearLayout.LayoutParams.WRAP_CONTENT))
        } else {
            // Standard compact pill for TOP_LEFT, TOP_RIGHT, FLOATING, or confirmed notchless/off-center screens
            pill.setPadding(dp(10), dp(5), dp(12), dp(5))
            pill.addView(mascotView, LinearLayout.LayoutParams(dp(48), dp(40)))

            val labelCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(6), 0, dp(4), 0)
            }
            val senderTv = TextView(this).apply {
                text = currentDisplayName
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 1
                maxWidth = dp(132)
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.START
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            }
            val hintTv = TextView(this).apply {
                text = when {
                    otp != null && totalQueued <= 1 -> if (isEn) "OTP · $otp" else "رمز پویا · $otp"
                    totalQueued > 1 -> if (isEn) "$totalQueued messages · tap to flip" else "$totalQueued پیام جدید · لمس برای ورق زدن"
                    else -> if (isEn) "Tap to read & reply" else "لمس برای خواندن و پاسخ"
                }
                setTextColor(accentTextCol)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                maxLines = 1
                maxWidth = dp(142)
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.START
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            }
            labelCol.addView(senderTv)
            labelCol.addView(hintTv)
            pill.addView(labelCol)

            if (totalQueued > 1) {
                val countPill = TextView(this).apply {
                    text = if (totalQueued > 9) "9+" else totalQueued.toString()
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#EF4444"))
                    }
                }
                pill.addView(countPill, LinearLayout.LayoutParams(dp(20), dp(20)).apply {
                    marginStart = dp(4)
                })
            }
        }

        val params = WindowManager.LayoutParams(
            computedPillWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            when {
                useSplitCutoutIsland -> {
                    gravity = Gravity.TOP or Gravity.START
                    x = computedPillX
                    y = computedPillY
                }
                positionMode == "TOP_RIGHT" -> {
                    gravity = Gravity.TOP or Gravity.END
                    x = dp(12)
                    y = if (cutout.isOnRight) maxOf(dp(36), cutout.rect.bottom + dp(8)) else dp(36)
                }
                positionMode == "TOP_LEFT" -> {
                    gravity = Gravity.TOP or Gravity.START
                    x = dp(12)
                    y = if (cutout.isOnLeft) maxOf(dp(36), cutout.rect.bottom + dp(8)) else dp(36)
                }
                positionMode == "FLOATING" -> {
                    gravity = Gravity.TOP or Gravity.START
                    x = lastBubbleX
                    y = lastBubbleY
                }
                else -> {
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    x = 0
                    y = dp(8)
                }
            }
        }

        // Capture & refine exact DisplayCutout insets live when attached on Android 9+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pill.setOnApplyWindowInsetsListener { v, insets ->
                cacheDisplayCutout(this@FloatingSmsOverlayService, insets, screenW)
                val dz = cameraDeadZoneView
                if (useSplitCutoutIsland && dz != null) {
                    val topRect = extractTopCutoutRect(insets)
                    if (!topRect.isEmpty) {
                        val neededDeadZone = maxOf(topRect.width() + dp(18), dp(44))
                        val curLp = dz.layoutParams
                        if (curLp != null && neededDeadZone > curLp.width + dp(2)) {
                            curLp.width = neededDeadZone
                            dz.layoutParams = curLp
                        }
                        val minH = maxOf(dp(44), topRect.bottom - computedPillY + dp(8))
                        if (pill.minimumHeight < minH) {
                            pill.minimumHeight = minH
                        }
                    }
                }
                v.onApplyWindowInsets(insets)
            }
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        pill.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    mainHandler.removeCallbacks(autoDismissRunnable)
                    initialX = params.x; initialY = params.y
                    initialTouchX = event.rawX; initialTouchY = event.rawY
                    moved = false
                    mascotView.triggerBounce(0.9f)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (isFloating) {
                        if (abs(dx) > dp(6) || abs(dy) > dp(6)) {
                            if (!moved) { moved = true; showDismissTarget() }
                        }
                        params.x = initialX + dx; params.y = initialY + dy
                        lastBubbleX = params.x; lastBubbleY = params.y
                        try { windowManager.updateViewLayout(pill, params) } catch (_: Throwable) {}
                        if (moved) updateDismissHover(event.rawX, event.rawY)
                    } else {
                        if (abs(dy) > dp(14) || abs(dx) > dp(24)) moved = true
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (isFloating) {
                        val dropToDismiss = moved && updateDismissHover(event.rawX, event.rawY)
                        hideDismissTarget()
                        if (dropToDismiss) {
                            clearPendingQueue()
                            removeCurrentView()
                            stopSelf()
                        } else if (!moved) {
                            SoundEffectsManager.play(this@FloatingSmsOverlayService, AmessagesSound.TAP_SOFT)
                            isExpanded = true
                            renderCurrentState()
                        } else {
                            params.x = if (params.x + pill.width / 2 < screenW / 2) dp(12) else (screenW - pill.width - dp(12)).coerceAtLeast(dp(12))
                            lastBubbleX = params.x
                            try { windowManager.updateViewLayout(pill, params) } catch (_: Throwable) {}
                            mainHandler.postDelayed(autoDismissRunnable, 22_000L)
                        }
                    } else {
                        val dy = event.rawY - initialTouchY
                        if (moved && dy < -dp(20)) {
                            mascotView.action = PopupMascotView.Action.WAVING_BYE
                            pill.animate()
                                .translationY(-dp(54).toFloat())
                                .scaleX(0.70f)
                                .scaleY(0.70f)
                                .alpha(0f)
                                .setDuration(240)
                                .withEndAction {
                                    removeCurrentView()
                                    stopSelf()
                                }
                                .start()
                        } else {
                            SoundEffectsManager.play(this@FloatingSmsOverlayService, AmessagesSound.TAP_SOFT)
                            isExpanded = true
                            renderCurrentState()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        pill.scaleX = 0.65f
        pill.scaleY = 0.55f
        pill.translationY = -dp(18).toFloat()
        pill.alpha = 0f
        try {
            windowManager.addView(pill, params)
            rootView = pill; layoutParams = params
            pill.animate()
                .scaleX(1f)
                .scaleY(1f)
                .translationY(0f)
                .alpha(1f)
                .setDuration(300)
                .setInterpolator(OvershootInterpolator(1.25f))
                .start()
            mainHandler.postDelayed(autoDismissRunnable, 22_000L)
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun showMascotExpandedCard(isEn: Boolean, positionMode: String) {
        if (pendingQueue.isEmpty()) {
            stopSelf()
            return
        }
        syncCurrentFieldsFromQueue()

        val screenW = resources.displayMetrics.widthPixels
        val cardWidth = (screenW - dp(20)).coerceAtMost(dp(408))

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding(dp(16), dp(14), dp(16), dp(14))
            elevation = dp(18).toFloat()
        }

        fun applyCardMoodBorder(mood: PopupMascotView.Mood) {
            card.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(28).toFloat()
                setColor(Color.parseColor("#FA0B0D12"))
                val borderCol = when (mood) {
                    PopupMascotView.Mood.SUCCESS -> Color.parseColor("#5510B981")
                    PopupMascotView.Mood.ALERT -> Color.parseColor("#66F59E0B")
                    PopupMascotView.Mood.NORMAL -> Color.parseColor("#3DFFFFFF")
                }
                setStroke(dp(1), borderCol)
            }
        }

        var isActionBusy = false
        var pokeCount = 0
        var lastPokeMs = 0L
        var defaultStatusText = ""
        var defaultStatusColor = Color.parseColor("#93C5FD")

        // 1. Header Row: Animated Mascot + Aligned Sender/Status + Minimize + Close All (✕)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
        }

        val mascotHolder = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.TRANSPARENT)
            }
        }
        val mascot = PopupMascotView(this).apply {
            this.mood = detectMascotMood(currentBody)
            this.showCornerBadge = true
            this.action = PopupMascotView.Action.WAVING_HELLO
        }
        mascotHolder.addView(mascot, FrameLayout.LayoutParams(dp(70), dp(58), Gravity.CENTER))
        header.addView(mascotHolder, LinearLayout.LayoutParams(dp(72), dp(60)))

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.START
            setPadding(dp(8), 0, dp(8), 0)
        }
        val nameTv = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.START
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }
        val statusTv = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.START
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }
        titleCol.addView(nameTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        titleCol.addView(statusTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        header.addView(titleCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        fun scheduleSleepy() {
            sleepyRunnable?.let { mainHandler.removeCallbacks(it) }
            val r = Runnable {
                if (!isActionBusy && mascot.action == PopupMascotView.Action.IDLE) {
                    mascot.action = PopupMascotView.Action.SLEEPY
                    statusTv.text = if (isEn) "Getting sleepy... zZz" else "خوابش برد... zZz"
                    statusTv.setTextColor(Color.parseColor("#A5B4FC"))
                }
            }
            sleepyRunnable = r
            mainHandler.postDelayed(r, 16_000L)
        }

        fun wakeUpMascot() {
            if (mascot.action == PopupMascotView.Action.SLEEPY) {
                mascot.resetToIdle()
                statusTv.text = defaultStatusText
                statusTv.setTextColor(defaultStatusColor)
            }
            scheduleSleepy()
        }

        val settleInit = Runnable {
            if (!isActionBusy && mascot.action == PopupMascotView.Action.WAVING_HELLO) {
                mascot.action = PopupMascotView.Action.IDLE
            }
            scheduleSleepy()
        }
        pendingMascotRunnable = settleInit
        mainHandler.postDelayed(settleInit, 1500L)

        // Playful Poke Detector (1-2: boop, 3-5: annoyed, 6+: dizzy)
        mascotHolder.setOnClickListener {
            if (isActionBusy) return@setOnClickListener
            wakeUpMascot()
            val now = System.currentTimeMillis()
            if (now - lastPokeMs > 1800L) pokeCount = 0
            lastPokeMs = now
            pokeCount++
            mascotHolder.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            SoundEffectsManager.play(this@FloatingSmsOverlayService, AmessagesSound.MASCOT_POKE)
            pendingMascotRunnable?.let { mainHandler.removeCallbacks(it) }

            when {
                pokeCount >= 6 -> {
                    mascot.action = PopupMascotView.Action.DIZZY
                    statusTv.text = if (isEn) "Whoa... I'm dizzy! @" else "سرم گیج رفت! 😵‍💫"
                    statusTv.setTextColor(Color.parseColor("#C084FC"))
                    val recover = Runnable {
                        if (!isActionBusy) {
                            pokeCount = 0
                            mascot.resetToIdle()
                            statusTv.text = defaultStatusText
                            statusTv.setTextColor(defaultStatusColor)
                            scheduleSleepy()
                        }
                    }
                    pendingMascotRunnable = recover
                    mainHandler.postDelayed(recover, 2800L)
                }
                pokeCount >= 3 -> {
                    mascot.action = PopupMascotView.Action.ANNOYED
                    mascot.triggerBounce(1.1f)
                    statusTv.text = if (isEn) "Hey! Stop poking me!" else "هی! انقدر سیخونک نزن! 😤"
                    statusTv.setTextColor(Color.parseColor("#FCA5A5"))
                    val calm = Runnable {
                        if (!isActionBusy && mascot.action == PopupMascotView.Action.ANNOYED) {
                            mascot.resetToIdle()
                            statusTv.text = defaultStatusText
                            statusTv.setTextColor(defaultStatusColor)
                            scheduleSleepy()
                        }
                    }
                    pendingMascotRunnable = calm
                    mainHandler.postDelayed(calm, 1700L)
                }
                else -> mascot.triggerBounce(1.15f)
            }
        }

        fun dismissAllWithWaveBye() {
            if (isActionBusy) return
            isActionBusy = true
            clearPendingQueue()
            mascot.action = PopupMascotView.Action.WAVING_BYE
            card.animate()
                .translationY(-dp(44).toFloat())
                .scaleX(0.84f)
                .scaleY(0.78f)
                .alpha(0f)
                .setDuration(240)
                .withEndAction { stopSelf() }
                .start()
        }

        fun dismissFinalWithHappyJump(toastMsg: String) {
            isActionBusy = true
            clearPendingQueue()
            mascot.action = PopupMascotView.Action.HAPPY_JUMP
            SoundEffectsManager.play(this@FloatingSmsOverlayService, AmessagesSound.MASCOT_HAPPY_JUMP)
            statusTv.text = toastMsg
            statusTv.setTextColor(Color.parseColor("#6EE7B7"))
            val closeAfterJump = Runnable {
                card.animate()
                    .translationY(-dp(46).toFloat())
                    .scaleX(0.82f)
                    .scaleY(0.76f)
                    .alpha(0f)
                    .setDuration(230)
                    .withEndAction { stopSelf() }
                    .start()
            }
            pendingMascotRunnable = closeAfterJump
            mainHandler.postDelayed(closeAfterJump, 660L)
        }

        val collapseBtn = TextView(this).apply {
            text = "—"
            setTextColor(Color.parseColor("#D4D4D8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22252E")) }
            setOnClickListener {
                if (isActionBusy) return@setOnClickListener
                isExpanded = false
                renderCurrentState()
            }
        }
        header.addView(collapseBtn, LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(6) })

        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#E4E4E7"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22252E")) }
            setOnClickListener { dismissAllWithWaveBye() }
        }
        header.addView(closeBtn, LinearLayout.LayoutParams(dp(32), dp(32)))
        card.addView(header, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        // 2. Compact Multi-Message Flip Pager Bar (visible when > 1 unread incoming SMS are queued)
        val pagerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(3), dp(6), dp(3))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor("#141720"))
                setStroke(dp(1), Color.parseColor("#18FFFFFF"))
            }
        }
        val prevPageBtn = TextView(this).apply {
            text = "‹"
            setTextColor(Color.parseColor("#E4E4E7"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#202430")) }
        }
        val dotsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(8), 0, dp(8), 0)
        }
        val pageCounterTv = TextView(this).apply {
            setTextColor(Color.parseColor("#A1A1AA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(6), 0, dp(6), 0)
        }
        val nextPageBtn = TextView(this).apply {
            text = "›"
            setTextColor(Color.parseColor("#E4E4E7"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#202430")) }
        }
        pagerRow.addView(prevPageBtn, LinearLayout.LayoutParams(dp(26), dp(26)))
        pagerRow.addView(dotsContainer, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        pagerRow.addView(pageCounterTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        pagerRow.addView(nextPageBtn, LinearLayout.LayoutParams(dp(26), dp(26)))
        card.addView(pagerRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8)
        })

        // 3. Stacked Flip-able Message Deck Container
        val msgStackFrame = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
        }

        // Subtle back deck layers peeking behind the active message bubble when > 1 message
        val stackBackCard2 = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#0F1218"))
                setStroke(dp(1), Color.parseColor("#10FFFFFF"))
            }
        }
        val stackBackCard1 = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#13161E"))
                setStroke(dp(1), Color.parseColor("#16FFFFFF"))
            }
        }

        val msgBubbleContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(8))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#171A22"))
                setStroke(dp(1), Color.parseColor("#1EFFFFFF"))
            }
        }
        val bodyTv = TextView(this).apply {
            setTextColor(Color.parseColor("#F4F4F5"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            maxLines = 5
            ellipsize = TextUtils.TruncateAt.END
        }
        val dragHintTv = TextView(this).apply {
            setTextColor(Color.parseColor("#71717A"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setPadding(0, dp(6), 0, 0)
        }
        msgBubbleContainer.addView(bodyTv)
        msgBubbleContainer.addView(dragHintTv)

        msgStackFrame.addView(
            stackBackCard2,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(42), Gravity.BOTTOM).apply {
                marginStart = dp(16); marginEnd = dp(16); topMargin = dp(10)
            }
        )
        msgStackFrame.addView(
            stackBackCard1,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(48), Gravity.BOTTOM).apply {
                marginStart = dp(8); marginEnd = dp(8); topMargin = dp(5)
            }
        )
        msgStackFrame.addView(
            msgBubbleContainer,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8)
            }
        )
        card.addView(msgStackFrame, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8)
            bottomMargin = dp(6)
        })

        // 4. Optional 1-tap Copy OTP pill (updated dynamically per page!)
        val otpBtn = TextView(this).apply {
            setTextColor(Color.parseColor("#052E16"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(14), dp(7), dp(14), dp(7))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor("#34D399"))
            }
            visibility = View.GONE
        }
        card.addView(otpBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(8)
        })

        // 5. Sleek Bottom Quick-Reply Input Bar
        val replyRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(4), dp(6), dp(4))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor("#181B23"))
                setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
        }

        val replyInput = EditText(this).apply {
            setHintTextColor(Color.parseColor("#71717A"))
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            background = null
            maxLines = 3
            imeOptions = EditorInfo.IME_ACTION_SEND
            setPadding(dp(4), dp(8), dp(8), dp(8))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    if (!isActionBusy) {
                        wakeUpMascot()
                        if (!s.isNullOrEmpty()) {
                            mascot.triggerKeystrokePulse()
                            statusTv.text = if (isEn) "Listening to your reply..." else "داره پیامتو نگاه می‌کنه..."
                            statusTv.setTextColor(Color.parseColor("#93C5FD"))
                        } else {
                            mascot.resetToIdle()
                            statusTv.text = defaultStatusText
                            statusTv.setTextColor(defaultStatusColor)
                        }
                    }
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }

        // Helper: refresh pager strip dots & stack depth visual
        fun refreshPagerUi() {
            val total = pendingQueue.size
            val idx = currentQueueIndex.coerceIn(0, (total - 1).coerceAtLeast(0))
            pagerRow.visibility = if (total > 1) View.VISIBLE else View.GONE
            stackBackCard1.visibility = if (total > 1) View.VISIBLE else View.GONE
            stackBackCard2.visibility = if (total > 2) View.VISIBLE else View.GONE

            val lp = msgBubbleContainer.layoutParams as FrameLayout.LayoutParams
            lp.bottomMargin = if (total > 2) dp(10) else if (total > 1) dp(6) else 0
            msgBubbleContainer.layoutParams = lp

            if (total > 1) {
                pageCounterTv.text = if (isEn) "${idx + 1} / $total" else "${idx + 1} از $total"
                dotsContainer.removeAllViews()
                val visibleDots = total.coerceAtMost(7)
                for (d in 0 until visibleDots) {
                    val isSel = (d == idx) || (idx >= visibleDots && d == visibleDots - 1)
                    val dot = View(this).apply {
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = dp(99).toFloat()
                            setColor(if (isSel) Color.WHITE else Color.parseColor("#4B5563"))
                        }
                    }
                    dotsContainer.addView(
                        dot,
                        LinearLayout.LayoutParams(if (isSel) dp(16) else dp(6), dp(5)).apply {
                            marginStart = dp(2); marginEnd = dp(2)
                        }
                    )
                }
            }
        }

        // Helper: bind current queue item onto the card (optionally with crisp 3D card-flip transition!)
        fun bindCurrentMessage(flipDir: Int = 0) {
            if (pendingQueue.isEmpty()) {
                stopSelf()
                return
            }
            syncCurrentFieldsFromQueue()
            val item = pendingQueue[currentQueueIndex]
            val mood = detectMascotMood(item.body)

            fun applyDataToViews() {
                applyCardMoodBorder(mood)
                mascot.mood = mood
                if (!isActionBusy) mascot.resetToIdle()
                nameTv.text = item.displayName
                defaultStatusText = when (mood) {
                    PopupMascotView.Mood.SUCCESS -> if (isEn) "OTP / Good Bank News" else "رمز پویا / خبر خوب بانکی"
                    PopupMascotView.Mood.ALERT -> if (isEn) "Important Alert" else "پیام مهم / هشدار"
                    PopupMascotView.Mood.NORMAL -> if (isEn) "New SMS · Quick Reply" else "پیامک جدید · پاسخ سریع"
                }
                defaultStatusColor = when (mood) {
                    PopupMascotView.Mood.SUCCESS -> Color.parseColor("#6EE7B7")
                    PopupMascotView.Mood.ALERT -> Color.parseColor("#FCD34D")
                    PopupMascotView.Mood.NORMAL -> Color.parseColor("#93C5FD")
                }
                statusTv.text = defaultStatusText
                statusTv.setTextColor(defaultStatusColor)

                bodyTv.text = item.body
                dragHintTv.text = if (pendingQueue.size > 1) {
                    if (isEn) "Swipe ◀▶ to flip messages · Hold & drag up to mascot to eat"
                    else "ورق بزنید ◀▶ بین پیام‌ها · نگه دارید و بکشید توی دهنش تا حذف شه"
                } else {
                    if (isEn) "Hold & drag into mascot's mouth to eat & delete"
                    else "نگه دارید و بکشید توی دهن آواتار تا بخوره و حذف شه"
                }

                msgBubbleContainer.visibility = View.VISIBLE
                msgBubbleContainer.scaleX = 1f
                msgBubbleContainer.scaleY = 1f
                msgBubbleContainer.rotation = 0f
                msgBubbleContainer.alpha = 1f
                msgBubbleContainer.background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(16).toFloat()
                    setColor(Color.parseColor("#171A22"))
                    setStroke(dp(1), Color.parseColor("#1EFFFFFF"))
                }

                val otp = OtpExtractor.extractOtp(item.body)
                if (otp != null) {
                    otpBtn.visibility = View.VISIBLE
                    otpBtn.text = if (isEn) "Copy OTP · $otp" else "کپی رمز پویا · $otp"
                    otpBtn.setOnClickListener {
                        if (isActionBusy) return@setOnClickListener
                        val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText("OTP", otp))
                        Toast.makeText(
                            this@FloatingSmsOverlayService,
                            if (isEn) "Copied: $otp" else "کپی شد: $otp",
                            Toast.LENGTH_SHORT
                        ).show()
                        // Remove this OTP item from queue; if more messages remain, tuck neatly into the pill so user can paste!
                        if (currentQueueIndex in pendingQueue.indices) {
                            pendingQueue.removeAt(currentQueueIndex)
                        }
                        if (pendingQueue.isEmpty()) {
                            dismissFinalWithHappyJump(if (isEn) "OTP Copied!" else "کد کپی شد! ✨")
                        } else {
                            currentQueueIndex = currentQueueIndex.coerceIn(0, pendingQueue.lastIndex)
                            syncCurrentFieldsFromQueue()
                            isExpanded = false
                            renderCurrentState()
                        }
                    }
                } else {
                    otpBtn.visibility = View.GONE
                }

                replyInput.hint = if (isEn) "Reply to ${item.displayName}..." else "پاسخ سریع به ${item.displayName}..."
                refreshPagerUi()
                scheduleSleepy()
            }

            if (flipDir == 0) {
                msgBubbleContainer.translationX = 0f
                msgBubbleContainer.translationY = 0f
                msgBubbleContainer.rotationY = 0f
                applyDataToViews()
            } else {
                // Smooth card-turn animation: current card glides out with slight 3D turn, next flips in!
                val outX = if (flipDir > 0) -dp(95).toFloat() else dp(95).toFloat()
                val inX = -outX
                val outRotY = if (flipDir > 0) -14f else 14f
                msgBubbleContainer.animate().cancel()
                msgBubbleContainer.animate()
                    .translationX(outX)
                    .rotationY(outRotY)
                    .alpha(0f)
                    .setDuration(130)
                    .withEndAction {
                        applyDataToViews()
                        msgBubbleContainer.translationX = inX
                        msgBubbleContainer.translationY = 0f
                        msgBubbleContainer.rotationY = -outRotY
                        msgBubbleContainer.alpha = 0f
                        mascot.triggerBounce(0.65f)
                        msgBubbleContainer.animate()
                            .translationX(0f)
                            .rotationY(0f)
                            .alpha(1f)
                            .setDuration(190)
                            .setInterpolator(OvershootInterpolator(0.9f))
                            .start()
                    }
                    .start()
            }
        }

        fun flipBy(delta: Int) {
            if (isActionBusy || pendingQueue.size <= 1) return
            wakeUpMascot()
            val total = pendingQueue.size
            currentQueueIndex = ((currentQueueIndex + delta) % total + total) % total
            SoundEffectsManager.play(this@FloatingSmsOverlayService, AmessagesSound.TAP_SOFT)
            msgBubbleContainer.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            bindCurrentMessage(flipDir = if (delta >= 0) 1 else -1)
        }

        prevPageBtn.setOnClickListener { flipBy(-1) }
        nextPageBtn.setOnClickListener { flipBy(+1) }

        // Advance smoothly to next queued message after Read / Reply / Delete
        fun removeCurrentAndAdvance(celebrationText: String, delayMs: Long) {
            if (currentQueueIndex in pendingQueue.indices) {
                pendingQueue.removeAt(currentQueueIndex)
            }
            if (pendingQueue.isEmpty()) {
                dismissFinalWithHappyJump(celebrationText)
                return
            }
            currentQueueIndex = currentQueueIndex.coerceIn(0, pendingQueue.lastIndex)
            isActionBusy = true
            mascot.action = PopupMascotView.Action.HAPPY_JUMP
            SoundEffectsManager.play(this@FloatingSmsOverlayService, AmessagesSound.MASCOT_HAPPY_JUMP)
            statusTv.text = celebrationText
            statusTv.setTextColor(Color.parseColor("#6EE7B7"))

            val stepNext = Runnable {
                isActionBusy = false
                bindCurrentMessage(flipDir = 1)
            }
            pendingMascotRunnable = stepNext
            mainHandler.postDelayed(stepNext, delayMs)
        }

        fun updateMascotEatRing(active: Boolean, inEatZone: Boolean) {
            mascotHolder.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                if (active) {
                    setColor(if (inEatZone) Color.parseColor("#38FB7185") else Color.parseColor("#1DFB7185"))
                    setStroke(dp(if (inEatZone) 2 else 1), Color.parseColor(if (inEatZone) "#FB7185" else "#66FB7185"))
                } else {
                    setColor(Color.TRANSPARENT)
                }
            }
        }

        fun executeEatAndDeleteCurrent() {
            if (isActionBusy || pendingQueue.isEmpty()) return
            isActionBusy = true
            updateMascotEatRing(false, false)

            val victim = pendingQueue[currentQueueIndex]
            val mLoc = IntArray(2)
            val bLoc = IntArray(2)
            mascotHolder.getLocationOnScreen(mLoc)
            msgBubbleContainer.getLocationOnScreen(bLoc)
            val targetTx = msgBubbleContainer.translationX + ((mLoc[0] + mascotHolder.width / 2f) - (bLoc[0] + msgBubbleContainer.width / 2f))
            val targetTy = msgBubbleContainer.translationY + ((mLoc[1] + mascotHolder.height * 0.62f) - (bLoc[1] + msgBubbleContainer.height / 2f))

            mascot.setDragMouthTracking(1f, 0f, 0.25f)
            msgBubbleContainer.animate()
                .translationX(targetTx)
                .translationY(targetTy)
                .scaleX(0.10f)
                .scaleY(0.10f)
                .alpha(0f)
                .setDuration(190)
                .withEndAction {
                    msgBubbleContainer.visibility = View.INVISIBLE
                    mascot.targetMouthOpen = 0f
                    mascot.action = PopupMascotView.Action.CHEWING
                    mascotHolder.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    SoundEffectsManager.play(this@FloatingSmsOverlayService, AmessagesSound.MASCOT_CHOMP)
                    statusTv.text = if (isEn) "Nom nom nom! Deleted!" else "نوش جان! پیام حذف شد 😋"
                    statusTv.setTextColor(Color.parseColor("#FDBA74"))

                    // Remove current item from queue immediately
                    if (currentQueueIndex in pendingQueue.indices && pendingQueue[currentQueueIndex].uid == victim.uid) {
                        pendingQueue.removeAt(currentQueueIndex)
                    } else {
                        pendingQueue.removeAll { it.uid == victim.uid }
                    }
                    val hasMoreFromSameSender = pendingQueue.any { it.address == victim.address }

                    // Delete the exact SMS from system DB off the main thread
                    serviceScope.launch(Dispatchers.IO) {
                        val deleted = if (victim.isTest) {
                            true
                        } else {
                            val ok = DeviceSmsHelper.deleteLatestMessageMatching(
                                context = this@FloatingSmsOverlayService,
                                targetAddress = victim.address,
                                body = victim.body,
                                timestamp = victim.timestamp
                            )
                            if (!hasMoreFromSameSender) {
                                NotificationHelper.cancelNotificationForSender(this@FloatingSmsOverlayService, victim.address)
                            }
                            SmsEventBus.notifyRefresh(victim.address)
                            ok
                        }
                        withContext(Dispatchers.Main) {
                            if (!deleted && !victim.isTest) {
                                Toast.makeText(
                                    this@FloatingSmsOverlayService,
                                    if (isEn) "Could not delete SMS (set as default SMS app)" else "حذف پیام ممکن نشد",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }

                    val afterChew = Runnable {
                        if (pendingQueue.isNotEmpty()) {
                            // Smoothly present the next unread message!
                            currentQueueIndex = currentQueueIndex.coerceIn(0, pendingQueue.lastIndex)
                            isActionBusy = false
                            msgBubbleContainer.translationX = dp(90).toFloat()
                            msgBubbleContainer.translationY = 0f
                            msgBubbleContainer.scaleX = 0.94f
                            msgBubbleContainer.scaleY = 0.94f
                            msgBubbleContainer.rotation = 0f
                            msgBubbleContainer.rotationY = 12f
                            msgBubbleContainer.alpha = 0f
                            bindCurrentMessage(flipDir = 0)
                            msgBubbleContainer.translationX = dp(90).toFloat()
                            msgBubbleContainer.rotationY = 12f
                            msgBubbleContainer.alpha = 0f
                            mascot.triggerBounce(0.8f)
                            msgBubbleContainer.animate()
                                .translationX(0f)
                                .rotationY(0f)
                                .alpha(1f)
                                .setDuration(220)
                                .setInterpolator(OvershootInterpolator(0.95f))
                                .start()
                        } else {
                            mascot.action = PopupMascotView.Action.HAPPY_JUMP
                            mascot.triggerBounce(0.85f)
                            card.animate()
                                .translationY(-dp(46).toFloat())
                                .scaleX(0.82f)
                                .scaleY(0.76f)
                                .alpha(0f)
                                .setStartDelay(220)
                                .setDuration(240)
                                .withEndAction { stopSelf() }
                                .start()
                        }
                    }
                    pendingMascotRunnable = afterChew
                    mainHandler.postDelayed(afterChew, 760L)
                }
                .start()
        }

        // Dual-mode gesture handler on msgBubbleContainer:
        // - Horizontal swipe (when > 1 message): flips smoothly between queued messages
        // - Long-press (230ms) OR vertical pull-up: opens mascot mouth to eat & delete!
        var gestureMode = 0 // 0 = undecided, 1 = DRAG_EAT, 2 = SWIPE_FLIP
        var startRawX = 0f
        var startRawY = 0f
        var inEatZone = false

        val longPressEatTrigger = Runnable {
            if (!isActionBusy && gestureMode == 0) {
                gestureMode = 1
                wakeUpMascot()
                msgBubbleContainer.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                mascot.setDragMouthTracking(0.55f, 0f, 0.7f)
                updateMascotEatRing(true, false)
                statusTv.text = if (isEn) "Feed it into my mouth to delete!" else "بکشش تو دهنم تا بخورم و حذف شه! 😮"
                statusTv.setTextColor(Color.parseColor("#FDA4AF"))
                msgBubbleContainer.animate().scaleX(0.92f).scaleY(0.92f).setDuration(110).start()
            }
        }

        msgBubbleContainer.setOnTouchListener { v, event ->
            if (isActionBusy) return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    wakeUpMascot()
                    gestureMode = 0
                    inEatZone = false
                    startRawX = event.rawX
                    startRawY = event.rawY
                    mainHandler.postDelayed(longPressEatTrigger, 230L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - startRawX
                    val dy = event.rawY - startRawY

                    if (gestureMode == 0) {
                        when {
                            pendingQueue.size > 1 && abs(dx) > dp(16) && abs(dx) > abs(dy) * 1.15f -> {
                                mainHandler.removeCallbacks(longPressEatTrigger)
                                gestureMode = 2
                            }
                            dy < -dp(16) && abs(dy) > abs(dx) * 0.9f -> {
                                mainHandler.removeCallbacks(longPressEatTrigger)
                                longPressEatTrigger.run()
                            }
                        }
                    }

                    if (gestureMode == 2) {
                        // Horizontal page-flip drag with gentle 3D perspective turn
                        v.translationX = dx * 0.78f
                        v.rotationY = (dx / dp(22).toFloat()).coerceIn(-16f, 16f)
                        v.alpha = (1f - (abs(dx) / dp(260).toFloat())).coerceIn(0.45f, 1f)
                        mascot.lookTargetX = (dx / dp(110).toFloat()).coerceIn(-1f, 1f)
                    } else if (gestureMode == 1) {
                        v.translationX = dx * 0.85f
                        v.translationY = dy * 0.85f
                        v.rotation = (dx / dp(32).toFloat()).coerceIn(-10f, 10f)

                        val mLoc = IntArray(2)
                        mascotHolder.getLocationOnScreen(mLoc)
                        val mCx = mLoc[0] + mascotHolder.width / 2f
                        val mCy = mLoc[1] + mascotHolder.height * 0.58f
                        val distPx = hypot((event.rawX - mCx).toDouble(), (event.rawY - mCy).toDouble()).toFloat()
                        val proximity = (1f - (distPx / dp(210).toFloat())).coerceIn(0f, 1f)

                        val normLookX = ((event.rawX - mCx) / dp(140).toFloat()).coerceIn(-1f, 1f)
                        val normLookY = ((event.rawY - mCy) / dp(140).toFloat()).coerceIn(-1f, 1f)
                        mascot.setDragMouthTracking((0.32f + proximity * 0.68f).coerceIn(0.32f, 1f), normLookX, normLookY)

                        val nextScale = (0.92f - proximity * 0.42f).coerceIn(0.46f, 0.92f)
                        v.scaleX = nextScale
                        v.scaleY = nextScale

                        val nowInZone = distPx <= dp(74).toFloat()
                        if (nowInZone != inEatZone) {
                            inEatZone = nowInZone
                            updateMascotEatRing(true, inEatZone)
                            if (inEatZone) {
                                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                statusTv.text = if (isEn) "Release to eat & delete!" else "ولش کن تا بخورمش! 😮"
                                statusTv.setTextColor(Color.parseColor("#FB7185"))
                            } else {
                                statusTv.text = if (isEn) "Bring closer to mouth..." else "بیارش نزدیک‌تر به دهنم..."
                                statusTv.setTextColor(Color.parseColor("#FDA4AF"))
                            }
                            msgBubbleContainer.background = GradientDrawable().apply {
                                shape = GradientDrawable.RECTANGLE
                                cornerRadius = dp(16).toFloat()
                                setColor(if (inEatZone) Color.parseColor("#2A151B") else Color.parseColor("#171A22"))
                                setStroke(dp(1), if (inEatZone) Color.parseColor("#FB7185") else Color.parseColor("#33FFFFFF"))
                            }
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressEatTrigger)
                    val dx = event.rawX - startRawX
                    if (gestureMode == 2) {
                        mascot.lookTargetX = 0f
                        if (abs(dx) >= dp(52)) {
                            flipBy(if (dx < 0) +1 else -1)
                        } else {
                            v.animate()
                                .translationX(0f)
                                .rotationY(0f)
                                .alpha(1f)
                                .setDuration(180)
                                .setInterpolator(OvershootInterpolator(1.0f))
                                .start()
                        }
                    } else if (gestureMode == 1 && inEatZone) {
                        executeEatAndDeleteCurrent()
                    } else if (gestureMode == 1) {
                        inEatZone = false
                        updateMascotEatRing(false, false)
                        mascot.resetToIdle()
                        statusTv.text = defaultStatusText
                        statusTv.setTextColor(defaultStatusColor)
                        msgBubbleContainer.background = GradientDrawable().apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = dp(16).toFloat()
                            setColor(Color.parseColor("#171A22"))
                            setStroke(dp(1), Color.parseColor("#1EFFFFFF"))
                        }
                        v.animate()
                            .translationX(0f)
                            .translationY(0f)
                            .scaleX(1f)
                            .scaleY(1f)
                            .rotation(0f)
                            .setDuration(240)
                            .setInterpolator(OvershootInterpolator(1.1f))
                            .start()
                        scheduleSleepy()
                    }
                    gestureMode = 0
                    true
                }
                else -> false
            }
        }

        fun sendQuickReply() {
            if (isActionBusy || pendingQueue.isEmpty()) return
            val txt = replyInput.text?.toString()?.trim().orEmpty()
            if (txt.isBlank()) return
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(replyInput.windowToken, 0)

            val target = pendingQueue[currentQueueIndex]
            if (target.isTest) {
                replyInput.setText("")
                removeCurrentAndAdvance(
                    celebrationText = if (isEn) "Test reply sent! ✨" else "پاسخ تستی ارسال شد! ✨",
                    delayMs = 560L
                )
                return
            }

            isActionBusy = true
            val hasMoreFromSameSender = pendingQueue.count { it.address == target.address } > 1
            serviceScope.launch(Dispatchers.IO) {
                val ok = DeviceSmsHelper.sendSms(this@FloatingSmsOverlayService, target.address, txt)
                if (ok) {
                    DeviceSmsHelper.markMessageAsReadMatching(
                        context = this@FloatingSmsOverlayService,
                        targetAddress = target.address,
                        body = target.body,
                        timestamp = target.timestamp
                    )
                    if (!hasMoreFromSameSender) {
                        NotificationHelper.cancelNotificationForSender(this@FloatingSmsOverlayService, target.address)
                    }
                    SmsEventBus.notifyRefresh(target.address)
                }
                withContext(Dispatchers.Main) {
                    isActionBusy = false
                    if (ok) {
                        replyInput.setText("")
                        removeCurrentAndAdvance(
                            celebrationText = if (isEn) "Sent! ✨" else "ارسال شد! ✨",
                            delayMs = 560L
                        )
                    } else {
                        Toast.makeText(
                            this@FloatingSmsOverlayService,
                            if (isEn) "Send failed" else "ارسال ناموفق بود",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }

        replyInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) { sendQuickReply(); true } else false
        }

        val sendCircle = TextView(this).apply {
            text = "↑"
            setTextColor(Color.parseColor("#0B0D12"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
            setOnClickListener { sendQuickReply() }
        }

        replyRow.addView(replyInput, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        replyRow.addView(sendCircle, LinearLayout.LayoutParams(dp(34), dp(34)))
        card.addView(replyRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        // 6. Footer actions: Mark Read (advances to next!) · Eat & Delete (advances to next!) · Open Chat
        val actionsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(10), dp(4), 0)
        }
        val markReadTv = TextView(this).apply {
            text = if (isEn) "Mark read" else "خوانده شد"
            setTextColor(Color.parseColor("#60A5FA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(4), dp(4), dp(12), dp(4))
            setOnClickListener {
                if (isActionBusy || pendingQueue.isEmpty()) return@setOnClickListener
                val target = pendingQueue[currentQueueIndex]
                val hasMoreFromSameSender = pendingQueue.count { it.address == target.address } > 1
                serviceScope.launch(Dispatchers.IO) {
                    if (!target.isTest) {
                        DeviceSmsHelper.markMessageAsReadMatching(
                            context = this@FloatingSmsOverlayService,
                            targetAddress = target.address,
                            body = target.body,
                            timestamp = target.timestamp
                        )
                        if (!hasMoreFromSameSender) {
                            NotificationHelper.cancelNotificationForSender(this@FloatingSmsOverlayService, target.address)
                        }
                        SmsEventBus.notifyRefresh(target.address)
                    }
                    withContext(Dispatchers.Main) {
                        removeCurrentAndAdvance(
                            celebrationText = if (isEn) "Marked as read! ✓" else "خوانده شد! ✓",
                            delayMs = 460L
                        )
                    }
                }
            }
        }
        val eatDeleteTv = TextView(this).apply {
            text = if (isEn) "Eat & Delete" else "خوردن و حذف"
            setTextColor(Color.parseColor("#FB7185"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(6), dp(4), dp(10), dp(4))
            setOnClickListener { executeEatAndDeleteCurrent() }
        }
        val openChatTv = TextView(this).apply {
            text = if (isEn) "Open chat" else "باز کردن چت"
            setTextColor(Color.parseColor("#A1A1AA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(dp(8), dp(4), dp(4), dp(4))
            setOnClickListener {
                val target = pendingQueue.getOrNull(currentQueueIndex)
                val open = Intent(this@FloatingSmsOverlayService, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("extra_open_address", target?.address ?: currentAddress)
                    putExtra("extra_open_name", target?.displayName ?: currentDisplayName)
                }
                clearPendingQueue()
                startActivity(open)
                stopSelf()
            }
        }
        actionsRow.addView(markReadTv)
        actionsRow.addView(eatDeleteTv)
        actionsRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        actionsRow.addView(openChatTv)
        card.addView(actionsRow)

        // Register live queue callback so newly arriving SMS update the pager without losing user's active view
        onLiveQueueUpdate = {
            refreshPagerUi()
            mascot.triggerBounce(0.85f)
            dragHintTv.text = if (isEn) "New message arrived! Swipe ◀▶ to flip" else "پیام جدید رسید! ◀▶ ورق بزنید"
        }

        // Initial bind of current message
        bindCurrentMessage(flipDir = 0)

        val params = WindowManager.LayoutParams(
            cardWidth, WindowManager.LayoutParams.WRAP_CONTENT, overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = if (positionMode == "TOP_CENTER") dp(12) else dp(44)
            @Suppress("DEPRECATION")
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        card.scaleX = 0.88f
        card.scaleY = 0.82f
        card.translationY = -dp(16).toFloat()
        card.alpha = 0f
        try {
            windowManager.addView(card, params)
            rootView = card; layoutParams = params
            card.animate()
                .scaleX(1f)
                .scaleY(1f)
                .translationY(0f)
                .alpha(1f)
                .setDuration(260)
                .setInterpolator(OvershootInterpolator(1.08f))
                .start()
            replyInput.setOnFocusChangeListener { v, hasFocus ->
                if (hasFocus) {
                    wakeUpMascot()
                    mascot.action = PopupMascotView.Action.TYPING_LISTEN
                    mascot.lookTargetY = 0.72f
                    val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT)
                }
            }
        } catch (_: Exception) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        removeCurrentView()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CUTOUT_PREFS_NAME = "amessages_cutout_cache_v1"
        private const val KEY_CUTOUT_CHECKED = "checked"
        private const val KEY_CUTOUT_LEFT = "left"
        private const val KEY_CUTOUT_TOP = "top"
        private const val KEY_CUTOUT_RIGHT = "right"
        private const val KEY_CUTOUT_BOTTOM = "bottom"
        private const val KEY_CUTOUT_SCREEN_W = "screen_w"

        const val EXTRA_ADDRESS = "extra_overlay_address" 
        const val EXTRA_DISPLAY_NAME = "extra_overlay_display_name"
        const val EXTRA_BODY = "extra_overlay_body"
        const val EXTRA_START_AS_BUBBLE = "extra_overlay_start_as_bubble"
        const val EXTRA_POPUP_STYLE = "extra_overlay_popup_style"
        const val EXTRA_MASCOT_POSITION = "extra_overlay_mascot_position"
        const val EXTRA_TIMESTAMP = "extra_overlay_timestamp"
        const val EXTRA_DEMO_STACK = "extra_overlay_demo_stack"

        data class OverlaySmsItem(
            val uid: Long,
            val address: String,
            val displayName: String,
            val body: String,
            val timestamp: Long,
            val isTest: Boolean = false
        )

        private val pendingQueue = mutableListOf<OverlaySmsItem>()
        private var nextUid: Long = 1L


        private fun extractTopCutoutRect(insets: WindowInsets?): Rect {
            if (insets == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return Rect()
            val cutout = insets.displayCutout ?: return Rect()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val r = cutout.boundingRectTop
                if (!r.isEmpty) return Rect(r)
            }
            val safeTop = cutout.safeInsetTop
            if (safeTop > 0) {
                val topCandidate = cutout.boundingRects.firstOrNull { !it.isEmpty && it.top <= safeTop }
                if (topCandidate != null) return Rect(topCandidate)
            }
            return Rect()
        }

        private fun saveCutoutRectToPrefs(context: Context, rect: Rect, screenWidth: Int) {
            try {
                context.getSharedPreferences(CUTOUT_PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_CUTOUT_CHECKED, true)
                    .putInt(KEY_CUTOUT_LEFT, rect.left)
                    .putInt(KEY_CUTOUT_TOP, rect.top)
                    .putInt(KEY_CUTOUT_RIGHT, rect.right)
                    .putInt(KEY_CUTOUT_BOTTOM, rect.bottom)
                    .putInt(KEY_CUTOUT_SCREEN_W, screenWidth)
                    .apply()
            } catch (_: Throwable) {}
        }

        fun cacheDisplayCutout(context: Context, insets: WindowInsets?, screenWidth: Int) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || insets == null || screenWidth <= 0) return
            val rect = extractTopCutoutRect(insets)
            saveCutoutRectToPrefs(context, rect, screenWidth)
        }

        fun clearPendingQueue() {
            pendingQueue.clear()
        }

        fun show(
            context: Context,
            address: String,
            displayName: String,
            body: String,
            startAsBubble: Boolean,
            popupStyle: String = "",
            mascotPosition: String = "",
            timestamp: Long = System.currentTimeMillis()
        ) {
            try {
                val intent = Intent(context, FloatingSmsOverlayService::class.java).apply {
                    putExtra(EXTRA_ADDRESS, address)
                    putExtra(EXTRA_DISPLAY_NAME, displayName)
                    putExtra(EXTRA_BODY, body)
                    putExtra(EXTRA_START_AS_BUBBLE, startAsBubble)
                    putExtra(EXTRA_TIMESTAMP, timestamp)
                    if (popupStyle.isNotBlank()) putExtra(EXTRA_POPUP_STYLE, popupStyle)
                    if (mascotPosition.isNotBlank()) putExtra(EXTRA_MASCOT_POSITION, mascotPosition)
                }
                context.startService(intent)
            } catch (_: Throwable) {}
        }

        fun showDemoStack(
            context: Context,
            popupStyle: String,
            mascotPosition: String
        ) {
            try {
                val intent = Intent(context, FloatingSmsOverlayService::class.java).apply {
                    putExtra(EXTRA_DEMO_STACK, true)
                    putExtra(EXTRA_START_AS_BUBBLE, false)
                    putExtra(EXTRA_POPUP_STYLE, popupStyle)
                    putExtra(EXTRA_MASCOT_POSITION, mascotPosition)
                }
                context.startService(intent)
            } catch (_: Throwable) {}
        }
    }
}
