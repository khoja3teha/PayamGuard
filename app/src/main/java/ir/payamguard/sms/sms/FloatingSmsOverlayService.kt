package ir.payamguard.sms.sms

import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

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
    private var unreadCount: Int = 1
    private var activePopupStyle: String = "CLASSIC"
    private var activeMascotPosition: String = "TOP_CENTER" 

    private var lastBubbleX: Int = 24
    private var lastBubbleY: Int = 280
    private val mainHandler = Handler(Looper.getMainLooper())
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

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!NotificationHelper.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val addr = intent.getStringExtra(EXTRA_ADDRESS).orEmpty()
        val name = intent.getStringExtra(EXTRA_DISPLAY_NAME).orEmpty().ifBlank { addr }
        val body = intent.getStringExtra(EXTRA_BODY).orEmpty()
        val startAsBubble = intent.getBooleanExtra(EXTRA_START_AS_BUBBLE, false)

        if (addr.isBlank() && body.isBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (currentAddress.isNotBlank() && rootView != null) {
            unreadCount++
        } else {
            unreadCount = 1
        }
        currentAddress = addr
        currentDisplayName = name
        currentBody = body

        val currentSettings = SettingsPrefs(this).load()
        activePopupStyle = intent.getStringExtra(EXTRA_POPUP_STYLE)
            ?.takeIf { it.isNotBlank() }
            ?: currentSettings.popupStyle
        activeMascotPosition = intent.getStringExtra(EXTRA_MASCOT_POSITION)
            ?.takeIf { it.isNotBlank() }
            ?: currentSettings.popupMascotPosition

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


    private fun showMascotIslandPill(isEn: Boolean, positionMode: String) {
        val mood = detectMascotMood(currentBody)
        val isFloating = positionMode == "FLOATING"

        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(5), dp(12), dp(5))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor("#F50B0D12"))
                val strokeCol = when (mood) {
                    PopupMascotView.Mood.SUCCESS -> Color.parseColor("#6610B981")
                    PopupMascotView.Mood.ALERT -> Color.parseColor("#77F59E0B")
                    PopupMascotView.Mood.NORMAL -> Color.parseColor("#5538BDF8")
                }
                setStroke(dp(1), strokeCol)
            }
            elevation = dp(14).toFloat()
        }

        val mascotView = PopupMascotView(this).apply {
            this.mood = mood
            this.showCornerBadge = true
        }
        pill.addView(mascotView, LinearLayout.LayoutParams(dp(44), dp(36)))

        // When anchored around the selfie camera (TOP_CENTER), leave a clean dark center gap
        // so the punch-hole lens sits inside the black island without covering the mascot or text.
        if (positionMode == "TOP_CENTER") {
            pill.addView(View(this), LinearLayout.LayoutParams(dp(26), dp(1)))
        }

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
        }
        val hintTv = TextView(this).apply {
            val otp = OtpExtractor.extractOtp(currentBody)
            text = when {
                otp != null -> if (isEn) "OTP · $otp" else "رمز پویا · $otp"
                unreadCount > 1 -> if (isEn) "$unreadCount new messages" else "$unreadCount پیام جدید"
                else -> if (isEn) "Tap to read" else "برای مشاهده لمس کنید"
            }
            setTextColor(
                when (mood) {
                    PopupMascotView.Mood.SUCCESS -> Color.parseColor("#6EE7B7")
                    PopupMascotView.Mood.ALERT -> Color.parseColor("#FCD34D")
                    PopupMascotView.Mood.NORMAL -> Color.parseColor("#93C5FD")
                }
            )
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            maxLines = 1
            maxWidth = dp(132)
            ellipsize = TextUtils.TruncateAt.END
        }
        labelCol.addView(senderTv)
        labelCol.addView(hintTv)
        pill.addView(labelCol)

        if (unreadCount > 1) {
            val countPill = TextView(this).apply {
                text = if (unreadCount > 9) "9+" else unreadCount.toString()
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

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            when (positionMode) {
                "TOP_RIGHT" -> { gravity = Gravity.TOP or Gravity.END; x = dp(12); y = dp(36) }
                "TOP_LEFT" -> { gravity = Gravity.TOP or Gravity.START; x = dp(12); y = dp(36) }
                "FLOATING" -> { gravity = Gravity.TOP or Gravity.START; x = lastBubbleX; y = lastBubbleY }
                else -> { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; x = 0; y = dp(8) }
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
                    mascotView.triggerBounce()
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
                            removeCurrentView(); stopSelf()
                        } else if (!moved) {
                            isExpanded = true; renderCurrentState()
                        } else {
                            val screenW = resources.displayMetrics.widthPixels
                            params.x = if (params.x + pill.width / 2 < screenW / 2) dp(12) else (screenW - pill.width - dp(12)).coerceAtLeast(dp(12))
                            lastBubbleX = params.x
                            try { windowManager.updateViewLayout(pill, params) } catch (_: Throwable) {}
                            mainHandler.postDelayed(autoDismissRunnable, 20_000L)
                        }
                    } else {
                        val dy = event.rawY - initialTouchY
                        if (moved && dy < -dp(20)) {
                            pill.animate().translationY(-dp(48).toFloat()).alpha(0f).setDuration(170)
                                .withEndAction { removeCurrentView(); stopSelf() }.start()
                        } else {
                            isExpanded = true; renderCurrentState()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        pill.scaleX = 0.72f; pill.scaleY = 0.72f; pill.alpha = 0f
        try {
            windowManager.addView(pill, params)
            rootView = pill; layoutParams = params
            pill.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(240).start()
            mainHandler.postDelayed(autoDismissRunnable, 20_000L)
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun showMascotExpandedCard(isEn: Boolean, positionMode: String) {
        val mood = detectMascotMood(currentBody)
        val screenW = resources.displayMetrics.widthPixels
        val cardWidth = (screenW - dp(20)).coerceAtMost(dp(408))

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(26).toFloat()
                setColor(Color.parseColor("#FA0C0E13"))
                val borderCol = when (mood) {
                    PopupMascotView.Mood.SUCCESS -> Color.parseColor("#5510B981")
                    PopupMascotView.Mood.ALERT -> Color.parseColor("#66F59E0B")
                    PopupMascotView.Mood.NORMAL -> Color.parseColor("#3DFFFFFF")
                }
                setStroke(dp(1), borderCol)
            }
            elevation = dp(18).toFloat()
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val mascot = PopupMascotView(this).apply {
            this.mood = mood; this.showCornerBadge = true
            setOnClickListener { triggerBounce() }
        }
        header.addView(mascot, LinearLayout.LayoutParams(dp(56), dp(46)))

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), 0, dp(8), 0)
        }
        val nameTv = TextView(this).apply {
            text = currentDisplayName; setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f); typeface = Typeface.DEFAULT_BOLD
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        val statusTv = TextView(this).apply {
            text = when (mood) {
                PopupMascotView.Mood.SUCCESS -> if (isEn) "Verified / Bank Update" else "رمز پویا / خبر خوب بانکی"
                PopupMascotView.Mood.ALERT -> if (isEn) "Important Alert" else "پیام مهم / هشدار"
                PopupMascotView.Mood.NORMAL -> if (isEn) "New SMS · Quick Reply" else "پیامک جدید · پاسخ سریع"
            }
            setTextColor(
                when (mood) {
                    PopupMascotView.Mood.SUCCESS -> Color.parseColor("#6EE7B7")
                    PopupMascotView.Mood.ALERT -> Color.parseColor("#FCD34D")
                    PopupMascotView.Mood.NORMAL -> Color.parseColor("#93C5FD")
                }
            )
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f); maxLines = 1
        }
        titleCol.addView(nameTv); titleCol.addView(statusTv)
        header.addView(titleCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val collapseBtn = TextView(this).apply {
            text = "—"; setTextColor(Color.parseColor("#D4D4D8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f); typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22252E")) }
            setOnClickListener { isExpanded = false; renderCurrentState() }
        }
        header.addView(collapseBtn, LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(6) })

        val closeBtn = TextView(this).apply {
            text = "✕"; setTextColor(Color.parseColor("#E4E4E7"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f); gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22252E")) }
            setOnClickListener { stopSelf() }
        }
        header.addView(closeBtn, LinearLayout.LayoutParams(dp(32), dp(32)))
        card.addView(header, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        val bodyTv = TextView(this).apply {
            text = currentBody; setTextColor(Color.parseColor("#F4F4F5"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f); maxLines = 5; ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply { shape = GradientDrawable.RECTANGLE; cornerRadius = dp(16).toFloat(); setColor(Color.parseColor("#171A22")) }
        }
        card.addView(bodyTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(10); bottomMargin = dp(10)
        })

        val otp = OtpExtractor.extractOtp(currentBody)
        if (otp != null) {
            val otpBtn = TextView(this).apply {
                text = if (isEn) "Copy OTP · $otp" else "کپی رمز پویا · $otp"
                setTextColor(Color.parseColor("#052E16")); setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f); typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(14), dp(7), dp(14), dp(7))
                background = GradientDrawable().apply { shape = GradientDrawable.RECTANGLE; cornerRadius = dp(999).toFloat(); setColor(Color.parseColor("#34D399")) }
                setOnClickListener {
                    val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cb.setPrimaryClip(ClipData.newPlainText("OTP", otp))
                    Toast.makeText(this@FloatingSmsOverlayService, if (isEn) "Copied: $otp" else "کپی شد: $otp", Toast.LENGTH_SHORT).show()
                    stopSelf()
                }
            }
            card.addView(otpBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })
        }

        val replyRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(4), dp(6), dp(4))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE; cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor("#181B23")); setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
        }

        val replyInput = EditText(this).apply {
            hint = if (isEn) "Reply to $currentDisplayName..." else "پاسخ سریع..."
            setHintTextColor(Color.parseColor("#71717A")); setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f); background = null
            maxLines = 3; imeOptions = EditorInfo.IME_ACTION_SEND
            setPadding(dp(4), dp(8), dp(8), dp(8))
        }

        fun sendQuickReply() {
            val txt = replyInput.text?.toString()?.trim().orEmpty()
            if (txt.isBlank()) return
            serviceScope.launch(Dispatchers.IO) {
                val ok = DeviceSmsHelper.sendSms(this@FloatingSmsOverlayService, currentAddress, txt)
                if (ok) {
                    DeviceSmsHelper.markAddressAsRead(this@FloatingSmsOverlayService, currentAddress)
                    NotificationHelper.cancelNotificationForSender(this@FloatingSmsOverlayService, currentAddress)
                    SmsEventBus.notifyRefresh(currentAddress)
                }
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@FloatingSmsOverlayService,
                        if (ok) (if (isEn) "Message sent" else "پیام ارسال شد") else (if (isEn) "Send failed" else "ارسال ناموفق بود"),
                        Toast.LENGTH_SHORT
                    ).show()
                    if (ok) stopSelf()
                }
            }
        }

        replyInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) { sendQuickReply(); true } else false
        }

        val sendCircle = TextView(this).apply {
            text = "↑"; setTextColor(Color.parseColor("#0B0D12"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
            setOnClickListener { sendQuickReply() }
        }

        replyRow.addView(replyInput, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        replyRow.addView(sendCircle, LinearLayout.LayoutParams(dp(34), dp(34)))
        card.addView(replyRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        val actionsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(10), dp(4), 0)
        }
        val markReadTv = TextView(this).apply {
            text = if (isEn) "Mark as read" else "خوانده شد"
            setTextColor(Color.parseColor("#60A5FA")); setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f); typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(4), dp(4), dp(12), dp(4))
            setOnClickListener {
                serviceScope.launch(Dispatchers.IO) {
                    DeviceSmsHelper.markAddressAsRead(this@FloatingSmsOverlayService, currentAddress)
                    NotificationHelper.cancelNotificationForSender(this@FloatingSmsOverlayService, currentAddress)
                    SmsEventBus.notifyRefresh(currentAddress)
                    withContext(Dispatchers.Main) { stopSelf() }
                }
            }
        }
        val openChatTv = TextView(this).apply {
            text = if (isEn) "Open chat" else "باز کردن چت"
            setTextColor(Color.parseColor("#A1A1AA")); setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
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
        actionsRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        actionsRow.addView(openChatTv)
        card.addView(actionsRow)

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

        card.scaleX = 0.90f; card.scaleY = 0.86f; card.alpha = 0f
        try {
            windowManager.addView(card, params)
            rootView = card; layoutParams = params
            card.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(210).start()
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

    override fun onDestroy() {
        removeCurrentView()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_ADDRESS = "extra_overlay_address"
        const val EXTRA_DISPLAY_NAME = "extra_overlay_display_name"
        const val EXTRA_BODY = "extra_overlay_body"
        const val EXTRA_START_AS_BUBBLE = "extra_overlay_start_as_bubble"
        const val EXTRA_POPUP_STYLE = "extra_overlay_popup_style"
        const val EXTRA_MASCOT_POSITION = "extra_overlay_mascot_position"

        fun show(
            context: Context,
            address: String,
            displayName: String,
            body: String,
            startAsBubble: Boolean,
            popupStyle: String = "",
            mascotPosition: String = ""
        ) {
            try {
                val intent = Intent(context, FloatingSmsOverlayService::class.java).apply {
                    putExtra(EXTRA_ADDRESS, address)
                    putExtra(EXTRA_DISPLAY_NAME, displayName)
                    putExtra(EXTRA_BODY, body)
                    putExtra(EXTRA_START_AS_BUBBLE, startAsBubble)
                    if (popupStyle.isNotBlank()) putExtra(EXTRA_POPUP_STYLE, popupStyle)
                    if (mascotPosition.isNotBlank()) putExtra(EXTRA_MASCOT_POSITION, mascotPosition)
                }
                context.startService(intent)
            } catch (_: Throwable) {}
        }
    }
}
