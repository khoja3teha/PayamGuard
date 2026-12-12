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
import android.os.IBinder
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

    private var lastBubbleX: Int = 24
    private var lastBubbleY: Int = 280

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

        isExpanded = !startAsBubble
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
            } catch (_: Exception) {}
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
        } catch (_: Exception) {}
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
        hideDismissTarget()
        rootView?.let { v ->
            try {
                windowManager.removeView(v)
            } catch (_: Exception) {}
        }
        rootView = null
        layoutParams = null
    }

    private fun renderCurrentState() {
        removeCurrentView()
        val settings = SettingsPrefs(this).load()
        val isEn = settings.language == "en"
        if (isExpanded) {
            showExpandedPopup(isEn)
        } else {
            showFloatingBubbleIcon()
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
                    } catch (_: Exception) {}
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
                        } catch (_: Exception) {}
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

        fun show(
            context: Context,
            address: String,
            displayName: String,
            body: String,
            startAsBubble: Boolean
        ) {
            try {
                val intent = Intent(context, FloatingSmsOverlayService::class.java).apply {
                    putExtra(EXTRA_ADDRESS, address)
                    putExtra(EXTRA_DISPLAY_NAME, displayName)
                    putExtra(EXTRA_BODY, body)
                    putExtra(EXTRA_START_AS_BUBBLE, startAsBubble)
                }
                context.startService(intent)
            } catch (_: Exception) {}
        }
    }
}
