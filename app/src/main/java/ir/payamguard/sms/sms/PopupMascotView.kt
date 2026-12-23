package ir.payamguard.sms.sms

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interactive 60fps Canvas Notch Companion inspired by playful notch-buddy mechanics:
 * - Smooth spring-physics squash & stretch on every jump, wave, poke, and chomp
 * - Eye tracking toward user drag/typing position
 * - Wide open hungry mouth when dragging an SMS toward it to eat & delete
 * - Rhythmic chewing/munching animation with crumb particles when swallowing a message
 * - Playful reactions: Wave Hello, Listen/Type, Happy Jump with sparkles, Annoyed on pokes,
 *   Dizzy with spiral eyes & orbiting stars on insistent pokes, Sleepy Zzz when idle, Wave Bye.
 */
class PopupMascotView(context: Context) : View(context) {

    enum class Mood {
        NORMAL,
        SUCCESS,
        ALERT
    }

    enum class Action {
        IDLE,
        WAVING_HELLO,
        TYPING_LISTEN,
        HAPPY_JUMP,
        MOUTH_OPEN_EAGER,
        CHEWING,
        ANNOYED,
        DIZZY,
        SLEEPY,
        WAVING_BYE
    }

    var mood: Mood = Mood.NORMAL
        set(value) {
            field = value
            invalidate()
        }

    var action: Action = Action.IDLE
        set(value) {
            if (field != value) {
                field = value
                actionStartMs = System.currentTimeMillis()
                invalidate()
            }
        }

    var showCornerBadge: Boolean = true
        set(value) {
            field = value
            invalidate()
        }

    // Target mouth openness (0f = closed, 1f = wide open hungry mouth)
    var targetMouthOpen: Float = 0f
    private var currentMouthOpen: Float = 0f

    // Normalized gaze target (-1f..+1f) for eye-tracking dragged SMS or typing input
    var lookTargetX: Float = 0f
    var lookTargetY: Float = 0f
    private var currentLookX: Float = 0f
    private var currentLookY: Float = 0f

    private var phase: Float = 0f
    private var tapBounce: Float = 0f
    private var typingKick: Float = 0f
    private var actionStartMs: Long = System.currentTimeMillis()

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val bodyRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#24000000")
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
    }
    private val blushPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#111318")
        style = Paint.Style.FILL
    }
    private val eyeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#111318")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val mouthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#14151B")
        style = Paint.Style.FILL
    }
    private val tonguePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FB7185")
        style = Paint.Style.FILL
    }
    private val handPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val zzzPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#B8D4F5")
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    private val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val badgeRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0D0F14")
        style = Paint.Style.STROKE
    }
    private val badgeSymbolPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val bodyRect = RectF()
    private val eyeRect = RectF()
    private val arcRect = RectF()
    private val mouthRect = RectF()
    private val tongueRect = RectF()
    private val checkPath = Path()
    private val spiralPath = Path()

    private val loopAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 3200L
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.RESTART
        interpolator = LinearInterpolator()
        addUpdateListener { anim ->
            phase = anim.animatedValue as Float
            if (tapBounce > 0.01f) tapBounce *= 0.84f else tapBounce = 0f
            if (typingKick > 0.01f) typingKick *= 0.78f else typingKick = 0f
            currentMouthOpen += (targetMouthOpen - currentMouthOpen) * 0.24f
            currentLookX += (lookTargetX - currentLookX) * 0.22f
            currentLookY += (lookTargetY - currentLookY) * 0.22f
            invalidate()
        }
    }

    fun triggerBounce(strength: Float = 1f) {
        tapBounce = strength.coerceIn(0.2f, 1.5f)
        invalidate()
    }

    fun triggerKeystrokePulse() {
        typingKick = 1f
        if (action == Action.IDLE || action == Action.SLEEPY || action == Action.WAVING_HELLO) {
            action = Action.TYPING_LISTEN
        }
        lookTargetX = 0f
        lookTargetY = 0.72f
        invalidate()
    }

    fun setDragMouthTracking(openness: Float, normX: Float, normY: Float) {
        action = Action.MOUTH_OPEN_EAGER
        targetMouthOpen = openness.coerceIn(0.25f, 1f)
        lookTargetX = normX.coerceIn(-1f, 1f)
        lookTargetY = normY.coerceIn(-1f, 1f)
        invalidate()
    }

    fun resetToIdle() {
        action = Action.IDLE
        targetMouthOpen = 0f
        lookTargetX = 0f
        lookTargetY = 0f
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!loopAnimator.isStarted) loopAnimator.start()
    }

    override fun onDetachedFromWindow() {
        loopAnimator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 2f || h <= 2f) return

        val now = System.currentTimeMillis()
        val elapsedSec = ((now - actionStartMs).coerceAtLeast(0L)) / 1000f
        val rad = phase * 2.0 * PI
        val slowSin = sin(rad).toFloat()
        val fastSin = sin(rad * 2.0).toFloat()
        val rapidSin = sin(rad * 5.0).toFloat()

        // Action kinematics: vertical jump, shake, head tilt, squash & stretch
        var offsetX = 0f
        var offsetY = slowSin * h * 0.04f - tapBounce * h * 0.09f
        var tiltDeg = 0f
        var scaleX = 1f + tapBounce * 0.08f
        var scaleY = 1f - tapBounce * 0.06f

        when (action) {
            Action.WAVING_HELLO -> {
                offsetY = -abs(fastSin) * h * 0.07f
                tiltDeg = sin(rad * 3.0).toFloat() * 7f
            }
            Action.WAVING_BYE -> {
                offsetY = -abs(fastSin) * h * 0.05f
                tiltDeg = sin(rad * 4.0).toFloat() * 10f
            }
            Action.TYPING_LISTEN -> {
                offsetY = slowSin * h * 0.025f - typingKick * h * 0.055f
                tiltDeg = 4.5f + typingKick * 3.5f
                scaleX = 1f + typingKick * 0.05f
                scaleY = 1f - typingKick * 0.04f
            }
            Action.HAPPY_JUMP -> {
                val jumpWave = abs(sin((elapsedSec * 7.2).toDouble()).toFloat())
                offsetY = -jumpWave * h * 0.17f
                scaleX = 1f + (1f - jumpWave) * 0.12f - jumpWave * 0.07f
                scaleY = 1f - (1f - jumpWave) * 0.09f + jumpWave * 0.12f
                tiltDeg = sin((elapsedSec * 7.2).toDouble()).toFloat() * 7f
            }
            Action.MOUTH_OPEN_EAGER -> {
                val eager = currentMouthOpen
                offsetY = -eager * h * 0.04f + slowSin * h * 0.02f
                scaleX = 1f + eager * 0.08f
                scaleY = 1f + eager * 0.10f
                tiltDeg = currentLookX * 8f
            }
            Action.CHEWING -> {
                val chomp = abs(sin((elapsedSec * 14.0).toDouble()).toFloat())
                offsetY = chomp * h * 0.045f
                scaleX = 1f + chomp * 0.13f
                scaleY = 1f - chomp * 0.10f
                tiltDeg = sin((elapsedSec * 14.0).toDouble()).toFloat() * 6f
            }
            Action.ANNOYED -> {
                offsetX = sin((elapsedSec * 36.0).toDouble()).toFloat() * w * 0.045f
                scaleX = 1.07f
                scaleY = 0.93f
                tiltDeg = sin((elapsedSec * 18.0).toDouble()).toFloat() * 5f
            }
            Action.DIZZY -> {
                offsetX = cos((elapsedSec * 9.0).toDouble()).toFloat() * w * 0.035f
                offsetY = sin((elapsedSec * 9.0).toDouble()).toFloat() * h * 0.035f
                tiltDeg = sin((elapsedSec * 7.5).toDouble()).toFloat() * 14f
            }
            Action.SLEEPY -> {
                val slowBreath = sin(rad * 0.5).toFloat()
                offsetY = h * 0.055f + slowBreath * h * 0.025f
                scaleX = 1f + slowBreath * 0.04f
                scaleY = 0.94f - slowBreath * 0.03f
                tiltDeg = -6f + slowBreath * 2f
            }
            Action.IDLE -> Unit
        }

        val cx = w * 0.5f + offsetX
        val cy = h * 0.54f + offsetY

        // 1. Ambient colored glow under the mascot
        val glowColor = when {
            action == Action.MOUTH_OPEN_EAGER -> Color.parseColor("#AAFB7185")
            action == Action.CHEWING -> Color.parseColor("#99F97316")
            action == Action.ANNOYED -> Color.parseColor("#AAEF4444")
            action == Action.DIZZY -> Color.parseColor("#99A855F7")
            action == Action.HAPPY_JUMP -> Color.parseColor("#AA10B981")
            action == Action.SLEEPY -> Color.parseColor("#666366F1")
            mood == Mood.SUCCESS -> Color.parseColor("#8810B981")
            mood == Mood.ALERT -> Color.parseColor("#99F59E0B")
            else -> Color.parseColor("#8038BDF8")
        }
        val glowRadius = (minOf(w, h) * (if (action == Action.MOUTH_OPEN_EAGER) 0.58f else 0.52f)).coerceAtLeast(4f)
        glowPaint.shader = RadialGradient(
            cx, cy + h * 0.05f, glowRadius,
            intArrayOf(glowColor, Color.TRANSPARENT),
            floatArrayOf(0.22f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy + h * 0.05f, glowRadius, glowPaint)

        // Apply head tilt + squash/stretch around mascot center
        canvas.save()
        canvas.rotate(tiltDeg, cx, cy)
        canvas.scale(scaleX, scaleY, cx, cy)

        val bodyW = w * 0.58f
        val bodyH = h * 0.48f
        val left = cx - bodyW * 0.5f
        val top = cy - bodyH * 0.5f
        val right = cx + bodyW * 0.5f
        val bottom = cy + bodyH * 0.5f
        val cornerR = bodyH * 0.44f

        // 2. Cute floating white dot-hands (animated per action!)
        val handR = (minOf(w, h) * 0.064f).coerceAtLeast(2.2f)
        val leftHandX: Float
        val rightHandX: Float
        val leftHandY: Float
        val rightHandY: Float

        when (action) {
            Action.WAVING_HELLO, Action.WAVING_BYE -> {
                val wave = sin(rad * 4.0).toFloat()
                leftHandX = left - handR * 1.35f
                leftHandY = cy + bodyH * 0.10f
                rightHandX = right + handR * 1.45f + wave * handR * 0.5f
                rightHandY = top - handR * 0.35f - abs(wave) * bodyH * 0.22f
            }
            Action.HAPPY_JUMP -> {
                leftHandX = left - handR * 1.3f
                rightHandX = right + handR * 1.3f
                leftHandY = top - handR * 0.4f
                rightHandY = top - handR * 0.4f
            }
            Action.MOUTH_OPEN_EAGER -> {
                // Both hands raised eagerly ready to catch the SMS!
                leftHandX = left - handR * 1.25f
                rightHandX = right + handR * 1.25f
                leftHandY = cy - bodyH * 0.16f - currentMouthOpen * bodyH * 0.20f
                rightHandY = cy - bodyH * 0.16f - currentMouthOpen * bodyH * 0.20f
            }
            Action.CHEWING -> {
                val pat = sin((elapsedSec * 14.0).toDouble()).toFloat() * handR * 0.65f
                leftHandX = left + handR * 0.2f
                rightHandX = right - handR * 0.2f
                leftHandY = cy + bodyH * 0.24f + pat
                rightHandY = cy + bodyH * 0.24f - pat
            }
            Action.TYPING_LISTEN -> {
                leftHandX = left - handR * 1.25f
                rightHandX = right + handR * 1.25f
                leftHandY = cy + bodyH * 0.14f - typingKick * handR * 1.2f
                rightHandY = cy + bodyH * 0.14f + typingKick * handR * 0.7f
            }
            Action.SLEEPY -> {
                leftHandX = left - handR * 0.9f
                rightHandX = right + handR * 0.9f
                leftHandY = bottom - handR * 0.5f
                rightHandY = bottom - handR * 0.5f
            }
            else -> {
                leftHandX = left - handR * 1.35f
                rightHandX = right + handR * 1.35f
                leftHandY = cy + bodyH * 0.06f + fastSin * h * 0.04f
                rightHandY = cy - bodyH * 0.05f - abs(fastSin) * h * 0.06f
            }
        }
        canvas.drawCircle(leftHandX, leftHandY, handR, handPaint)
        canvas.drawCircle(rightHandX, rightHandY, handR, handPaint)

        // 3. Soft White Squircle Body (tints slightly pinkish when annoyed!)
        bodyPaint.color = if (action == Action.ANNOYED) Color.parseColor("#FFE4E6") else Color.WHITE
        bodyRect.set(left, top, right, bottom)
        canvas.drawRoundRect(bodyRect, cornerR, cornerR, bodyPaint)
        canvas.drawRoundRect(bodyRect, cornerR, cornerR, bodyRimPaint)

        // Soft cheek blush for Happy, Annoyed, Chewing, or Eager
        if (action == Action.HAPPY_JUMP || action == Action.ANNOYED || action == Action.CHEWING || mood == Mood.SUCCESS) {
            blushPaint.color = if (action == Action.ANNOYED) Color.parseColor("#66EF4444") else Color.parseColor("#55FB7185")
            val blushR = bodyH * 0.13f
            canvas.drawCircle(cx - bodyW * 0.30f, cy + bodyH * 0.14f, blushR, blushPaint)
            canvas.drawCircle(cx + bodyW * 0.30f, cy + bodyH * 0.14f, blushR, blushPaint)
        }

        // 4. Expressive Eyes
        val blinkOpen = when {
            action == Action.HAPPY_JUMP || action == Action.CHEWING || action == Action.DIZZY || action == Action.SLEEPY || mood == Mood.SUCCESS -> 1f
            phase in 0.88f..0.92f -> 1f - ((phase - 0.88f) / 0.04f) * 0.88f
            phase in 0.92f..0.96f -> 0.12f + ((phase - 0.92f) / 0.04f) * 0.88f
            else -> 1f
        }.coerceIn(0.10f, 1f)

        val autoGazeX = if (action == Action.IDLE) sin(rad * 0.5).toFloat() * 0.25f else 0f
        val gx = (currentLookX + autoGazeX).coerceIn(-1f, 1f) * bodyW * 0.09f
        val gy = currentLookY.coerceIn(-1f, 1f) * bodyH * 0.09f

        val eyeSpacing = bodyW * 0.195f
        val eyeBaseY = when (action) {
            Action.MOUTH_OPEN_EAGER -> cy - bodyH * 0.13f
            Action.CHEWING -> cy - bodyH * 0.10f
            else -> cy - bodyH * 0.02f
        }
        val lx = cx - eyeSpacing + gx
        val rx = cx + eyeSpacing + gx
        val ey = eyeBaseY + gy

        when {
            action == Action.HAPPY_JUMP || (mood == Mood.SUCCESS && action == Action.IDLE) -> {
                // Joyful ^ ^ eyes
                val arcW = bodyW * 0.17f
                val arcH = bodyH * 0.22f
                eyeStrokePaint.strokeWidth = (bodyH * 0.105f).coerceAtLeast(2.2f)
                arcRect.set(lx - arcW / 2f, ey - arcH * 0.35f, lx + arcW / 2f, ey + arcH * 0.65f)
                canvas.drawArc(arcRect, 195f, 150f, false, eyeStrokePaint)
                arcRect.set(rx - arcW / 2f, ey - arcH * 0.35f, rx + arcW / 2f, ey + arcH * 0.65f)
                canvas.drawArc(arcRect, 195f, 150f, false, eyeStrokePaint)
            }
            action == Action.CHEWING -> {
                // Cute > < satisfied munching eyes!
                val s = bodyH * 0.12f
                eyeStrokePaint.strokeWidth = (bodyH * 0.095f).coerceAtLeast(2.0f)
                canvas.drawLine(lx - s, ey - s * 0.7f, lx + s * 0.5f, ey, eyeStrokePaint)
                canvas.drawLine(lx + s * 0.5f, ey, lx - s, ey + s * 0.7f, eyeStrokePaint)
                canvas.drawLine(rx + s, ey - s * 0.7f, rx - s * 0.5f, ey, eyeStrokePaint)
                canvas.drawLine(rx - s * 0.5f, ey, rx + s, ey + s * 0.7f, eyeStrokePaint)
            }
            action == Action.DIZZY -> {
                // Swirling animated spiral eyes (@ @)
                val maxR = bodyH * 0.15f
                val spinRad = elapsedSec * 9f
                eyeStrokePaint.strokeWidth = (bodyH * 0.07f).coerceAtLeast(1.7f)
                drawSpiralEye(canvas, lx, ey, maxR, spinRad)
                drawSpiralEye(canvas, rx, ey, maxR, -spinRad)
            }
            action == Action.SLEEPY -> {
                // Peaceful closed sleeping curved eyelids (u u)
                val arcW = bodyW * 0.16f
                val arcH = bodyH * 0.14f
                eyeStrokePaint.strokeWidth = (bodyH * 0.09f).coerceAtLeast(2.0f)
                arcRect.set(lx - arcW / 2f, ey - arcH * 0.5f, lx + arcW / 2f, ey + arcH * 0.5f)
                canvas.drawArc(arcRect, 15f, 150f, false, eyeStrokePaint)
                arcRect.set(rx - arcW / 2f, ey - arcH * 0.5f, rx + arcW / 2f, ey + arcH * 0.5f)
                canvas.drawArc(arcRect, 15f, 150f, false, eyeStrokePaint)
            }
            action == Action.ANNOYED -> {
                // Grumpy squinting eyes with angry inward eyebrows
                val ew = bodyW * 0.12f
                val eh = bodyH * 0.21f
                eyeRect.set(lx - ew / 2f, ey - eh / 2f + bodyH * 0.04f, lx + ew / 2f, ey + eh / 2f + bodyH * 0.04f)
                canvas.drawRoundRect(eyeRect, ew * 0.5f, ew * 0.5f, eyePaint)
                eyeRect.set(rx - ew / 2f, ey - eh / 2f + bodyH * 0.04f, rx + ew / 2f, ey + eh / 2f + bodyH * 0.04f)
                canvas.drawRoundRect(eyeRect, ew * 0.5f, ew * 0.5f, eyePaint)

                eyeStrokePaint.strokeWidth = (bodyH * 0.09f).coerceAtLeast(2.0f)
                canvas.drawLine(lx - ew * 0.8f, ey - eh * 0.7f, lx + ew * 0.7f, ey - eh * 0.25f, eyeStrokePaint)
                canvas.drawLine(rx + ew * 0.8f, ey - eh * 0.7f, rx - ew * 0.7f, ey - eh * 0.25f, eyeStrokePaint)
            }
            else -> {
                // Classic big expressive oval eyes (widening slightly when mouth is open or alert)
                val wideBoost = if (action == Action.MOUTH_OPEN_EAGER) 1.18f else if (mood == Mood.ALERT) 1.10f else 1f
                val ew = bodyW * 0.118f * wideBoost
                val eh = bodyH * 0.275f * wideBoost * blinkOpen
                val er = ew * 0.5f
                eyeRect.set(lx - ew / 2f, ey - eh / 2f, lx + ew / 2f, ey + eh / 2f)
                canvas.drawRoundRect(eyeRect, er, er, eyePaint)
                eyeRect.set(rx - ew / 2f, ey - eh / 2f, rx + ew / 2f, ey + eh / 2f)
                canvas.drawRoundRect(eyeRect, er, er, eyePaint)

                // Tiny eye catchlight dot when eagerly watching a dragged message!
                if (action == Action.MOUTH_OPEN_EAGER && blinkOpen > 0.6f) {
                    val shineR = (ew * 0.22f).coerceAtLeast(1.3f)
                    canvas.drawCircle(lx - ew * 0.15f, ey - eh * 0.22f, shineR, handPaint)
                    canvas.drawCircle(rx - ew * 0.15f, ey - eh * 0.22f, shineR, handPaint)
                }
            }
        }

        // 5. Expressive Mouth (Wide Open Hungry Mouth / Chewing / Annoyed Frown / Happy Smile)
        val mouthY = cy + bodyH * 0.17f
        when {
            action == Action.MOUTH_OPEN_EAGER || currentMouthOpen > 0.06f -> {
                val open = currentMouthOpen.coerceIn(0.08f, 1f)
                val mw = bodyW * (0.20f + 0.24f * open)
                val mh = bodyH * (0.14f + 0.28f * open)
                mouthRect.set(cx - mw / 2f, mouthY - mh * 0.42f, cx + mw / 2f, mouthY + mh * 0.58f)
                canvas.drawOval(mouthRect, mouthPaint)
                // Cute pink tongue peeking at the bottom of the open mouth
                if (open > 0.30f) {
                    val tw = mw * 0.56f
                    val th = mh * 0.36f
                    tongueRect.set(cx - tw / 2f, mouthRect.bottom - th * 0.92f, cx + tw / 2f, mouthRect.bottom - th * 0.08f)
                    canvas.drawOval(tongueRect, tonguePaint)
                }
            }
            action == Action.CHEWING -> {
                // Rhythmic munching mouth opening & closing!
                val munch = abs(sin((elapsedSec * 14.0).toDouble()).toFloat())
                val mw = bodyW * (0.16f + 0.14f * munch)
                val mh = bodyH * (0.07f + 0.18f * munch)
                mouthRect.set(cx - mw / 2f, mouthY - mh * 0.45f, cx + mw / 2f, mouthY + mh * 0.55f)
                canvas.drawOval(mouthRect, mouthPaint)
            }
            action == Action.ANNOYED -> {
                eyeStrokePaint.strokeWidth = (bodyH * 0.08f).coerceAtLeast(1.8f)
                val fw = bodyW * 0.16f
                arcRect.set(cx - fw / 2f, mouthY - bodyH * 0.02f, cx + fw / 2f, mouthY + bodyH * 0.14f)
                canvas.drawArc(arcRect, 200f, 140f, false, eyeStrokePaint)
            }
            action == Action.HAPPY_JUMP -> {
                val mw = bodyW * 0.22f
                val mh = bodyH * 0.16f
                mouthRect.set(cx - mw / 2f, mouthY - mh * 0.5f, cx + mw / 2f, mouthY + mh * 0.5f)
                canvas.drawArc(mouthRect, 0f, 180f, true, mouthPaint)
            }
        }

        // 6. Corner Status Badge (hidden during open-mouth eat/dizzy so expressions pop)
        if (showCornerBadge && action != Action.MOUTH_OPEN_EAGER && action != Action.CHEWING && action != Action.DIZZY) {
            val badgeR = (bodyH * 0.21f).coerceAtLeast(4.5f)
            val bx = left + badgeR * 0.55f
            val by = top + badgeR * 0.55f
            badgeBgPaint.color = when (mood) {
                Mood.SUCCESS -> Color.parseColor("#10B981")
                Mood.ALERT -> Color.parseColor("#F59E0B")
                Mood.NORMAL -> Color.parseColor("#3B82F6")
            }
            badgeRingPaint.strokeWidth = (badgeR * 0.26f).coerceAtLeast(1.4f)
            canvas.drawCircle(bx, by, badgeR, badgeBgPaint)
            canvas.drawCircle(bx, by, badgeR, badgeRingPaint)

            badgeSymbolPaint.strokeWidth = (badgeR * 0.32f).coerceAtLeast(1.5f)
            when (mood) {
                Mood.SUCCESS -> {
                    checkPath.reset()
                    checkPath.moveTo(bx - badgeR * 0.40f, by + badgeR * 0.02f)
                    checkPath.lineTo(bx - badgeR * 0.10f, by + badgeR * 0.34f)
                    checkPath.lineTo(bx + badgeR * 0.42f, by - badgeR * 0.28f)
                    canvas.drawPath(checkPath, badgeSymbolPaint)
                }
                Mood.ALERT -> {
                    canvas.drawLine(bx, by - badgeR * 0.42f, bx, by + badgeR * 0.08f, badgeSymbolPaint)
                    canvas.drawPoint(bx, by + badgeR * 0.38f, badgeSymbolPaint)
                }
                Mood.NORMAL -> {
                    canvas.drawCircle(bx, by, badgeR * 0.26f, handPaint)
                }
            }
        }

        canvas.restore()

        // 7. World-space Particle Effects (Sparkles on Happy Jump, Crumbs on Chewing, Orbiting Stars on Dizzy, Zzz on Sleepy)
        when (action) {
            Action.HAPPY_JUMP -> {
                val p = (elapsedSec % 0.7f) / 0.7f
                val alpha = ((1f - p) * 255).toInt().coerceIn(0, 255)
                sparklePaint.color = Color.argb(alpha, 110, 231, 183)
                for (i in 0 until 6) {
                    val ang = i * (PI / 3.0) + elapsedSec * 1.6
                    val dist = minOf(w, h) * (0.28f + p * 0.22f)
                    val sx = cx + cos(ang).toFloat() * dist
                    val sy = cy + sin(ang).toFloat() * dist * 0.8f
                    canvas.drawCircle(sx, sy, (2.8f * (1f - p * 0.5f)).coerceAtLeast(1.2f), sparklePaint)
                }
            }
            Action.CHEWING -> {
                val p = (elapsedSec % 0.45f) / 0.45f
                val alpha = ((1f - p) * 235).toInt().coerceIn(0, 255)
                sparklePaint.color = Color.argb(alpha, 251, 191, 36)
                for (i in 0 until 5) {
                    val dir = if (i % 2 == 0) 1f else -1f
                    val sx = cx + dir * (bodyW * 0.14f + p * bodyW * 0.30f * (0.6f + (i % 3) * 0.25f))
                    val sy = cy + bodyH * 0.15f - sin(p * PI).toFloat() * bodyH * 0.22f + p * bodyH * 0.26f
                    canvas.drawCircle(sx, sy, 2.5f, sparklePaint)
                }
            }
            Action.DIZZY -> {
                sparklePaint.color = Color.parseColor("#FDE047")
                for (i in 0 until 3) {
                    val ang = elapsedSec * 4.5 + i * (2.0 * PI / 3.0)
                    val sx = cx + cos(ang).toFloat() * bodyW * 0.44f
                    val sy = top - bodyH * 0.10f + sin(ang).toFloat() * bodyH * 0.10f
                    canvas.drawCircle(sx, sy, 3.0f, sparklePaint)
                }
            }
            Action.SLEEPY -> {
                val p = phase
                for (i in 0 until 2) {
                    val zp = (p + i * 0.5f) % 1f
                    val alpha = (sin(zp * PI).toFloat() * 210).toInt().coerceIn(0, 255)
                    zzzPaint.alpha = alpha
                    zzzPaint.textSize = (h * (0.14f + zp * 0.08f)).coerceAtLeast(9f)
                    val zx = right + w * 0.03f + zp * w * 0.08f
                    val zy = top + bodyH * 0.10f - zp * h * 0.26f
                    canvas.drawText(if (i == 0) "z" else "Z", zx, zy, zzzPaint)
                }
            }
            else -> Unit
        }
    }

    private fun drawSpiralEye(canvas: Canvas, cx: Float, cy: Float, maxR: Float, startAngle: Float) {
        spiralPath.reset()
        val steps = 22
        for (i in 0..steps) {
            val frac = i.toFloat() / steps.toFloat()
            val ang = startAngle + frac * (3.5 * PI).toFloat()
            val r = frac * maxR
            val px = cx + cos(ang.toDouble()).toFloat() * r
            val py = cy + sin(ang.toDouble()).toFloat() * r
            if (i == 0) spiralPath.moveTo(px, py) else spiralPath.lineTo(px, py)
        }
        canvas.drawPath(spiralPath, eyeStrokePaint)
    }
}
