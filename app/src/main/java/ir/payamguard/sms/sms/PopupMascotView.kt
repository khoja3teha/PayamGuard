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
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Cute white rounded-squircle animated mascot View for the Dynamic-Island / Floating SMS Popup.
 */
class PopupMascotView(context: Context) : View(context) {

    enum class Mood {
        NORMAL,
        SUCCESS,
        ALERT
    }

    var mood: Mood = Mood.NORMAL
        set(value) {
            field = value
            invalidate()
        }

    var showCornerBadge: Boolean = true
        set(value) {
            field = value
            invalidate()
        }

    private var phase: Float = 0f
    private var tapBounce: Float = 0f

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
    private val bodyRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#24000000"); style = Paint.Style.STROKE; strokeWidth = 1.5f }
    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#111318"); style = Paint.Style.FILL }
    private val smilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#111318"); style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val handPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
    private val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val badgeRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0D0F14"); style = Paint.Style.STROKE }
    private val badgeSymbolPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }

    private val bodyRect = RectF()
    private val eyeRect = RectF()
    private val arcRect = RectF()
    private val checkPath = Path()

    private val loopAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 3200L
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.RESTART
        interpolator = LinearInterpolator()
        addUpdateListener { anim ->
            phase = anim.animatedValue as Float
            if (tapBounce > 0.01f) tapBounce *= 0.86f else tapBounce = 0f
            invalidate()
        }
    }

    fun triggerBounce() {
        tapBounce = 1f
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

        val rad = phase * 2.0 * PI
        val bobY = sin(rad).toFloat() * h * 0.045f - tapBounce * h * 0.08f
        val waveSin = sin(rad * 2.0).toFloat()
        val gazeX = sin(rad * 0.5).toFloat() * w * 0.025f

        val blinkOpen = when {
            mood == Mood.SUCCESS -> 1f
            phase in 0.88f..0.92f -> 1f - ((phase - 0.88f) / 0.04f) * 0.88f
            phase in 0.92f..0.96f -> 0.12f + ((phase - 0.92f) / 0.04f) * 0.88f
            else -> 1f
        }.coerceIn(0.10f, 1f)

        val cx = w * 0.5f
        val cy = h * 0.52f + bobY

        val glowColor = when (mood) {
            Mood.SUCCESS -> Color.parseColor("#8810B981")
            Mood.ALERT -> Color.parseColor("#99F59E0B")
            Mood.NORMAL -> Color.parseColor("#8038BDF8")
        }
        val glowRadius = (minOf(w, h) * 0.52f).coerceAtLeast(4f)
        glowPaint.shader = RadialGradient(cx, cy + h * 0.06f, glowRadius, intArrayOf(glowColor, Color.TRANSPARENT), floatArrayOf(0.20f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy + h * 0.06f, glowRadius, glowPaint)

        val bodyW = w * 0.62f
        val bodyH = h * 0.50f
        val handR = (minOf(w, h) * 0.068f).coerceAtLeast(2.2f)
        val leftHandX = cx - bodyW * 0.5f - handR * 1.35f
        val rightHandX = cx + bodyW * 0.5f + handR * 1.35f
        val leftHandY = cy + bodyH * 0.06f + waveSin * h * 0.055f
        val rightHandY = cy - bodyH * 0.08f - abs(waveSin) * h * 0.095f
        canvas.drawCircle(leftHandX, leftHandY, handR, handPaint)
        canvas.drawCircle(rightHandX, rightHandY, handR, handPaint)

        val left = cx - bodyW * 0.5f
        val top = cy - bodyH * 0.5f
        val right = cx + bodyW * 0.5f
        val bottom = cy + bodyH * 0.5f
        val cornerR = bodyH * 0.44f
        bodyRect.set(left, top, right, bottom)
        canvas.drawRoundRect(bodyRect, cornerR, cornerR, bodyPaint)
        canvas.drawRoundRect(bodyRect, cornerR, cornerR, bodyRimPaint)

        val eyeSpacing = bodyW * 0.19f
        val eyeY = cy + bodyH * 0.02f
        val eyeCx = cx + gazeX

        if (mood == Mood.SUCCESS) {
            val arcW = bodyW * 0.17f
            val arcH = bodyH * 0.22f
            smilePaint.strokeWidth = (bodyH * 0.11f).coerceAtLeast(2.2f)
            arcRect.set(eyeCx - eyeSpacing - arcW / 2f, eyeY - arcH * 0.35f, eyeCx - eyeSpacing + arcW / 2f, eyeY + arcH * 0.65f)
            canvas.drawArc(arcRect, 195f, 150f, false, smilePaint)
            arcRect.set(eyeCx + eyeSpacing - arcW / 2f, eyeY - arcH * 0.35f, eyeCx + eyeSpacing + arcW / 2f, eyeY + arcH * 0.65f)
            canvas.drawArc(arcRect, 195f, 150f, false, smilePaint)
        } else {
            val ew = bodyW * (if (mood == Mood.ALERT) 0.125f else 0.115f)
            val eh = bodyH * (if (mood == Mood.ALERT) 0.30f else 0.27f) * blinkOpen
            val er = ew * 0.5f
            eyeRect.set(eyeCx - eyeSpacing - ew / 2f, eyeY - eh / 2f, eyeCx - eyeSpacing + ew / 2f, eyeY + eh / 2f)
            canvas.drawRoundRect(eyeRect, er, er, eyePaint)
            eyeRect.set(eyeCx + eyeSpacing - ew / 2f, eyeY - eh / 2f, eyeCx + eyeSpacing + ew / 2f, eyeY + eh / 2f)
            canvas.drawRoundRect(eyeRect, er, er, eyePaint)
        }

        if (showCornerBadge) {
            val badgeR = (bodyH * 0.22f).coerceAtLeast(4.5f)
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
    }
}
