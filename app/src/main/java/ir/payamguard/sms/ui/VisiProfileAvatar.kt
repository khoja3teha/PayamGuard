package ir.payamguard.sms.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.payamguard.sms.data.AppSettings
import ir.payamguard.sms.domain.AvatarAutoMoodEngine
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class VisiCharacter(
    val id: String,
    val titleEn: String,
    val titleFa: String
) {
    KEEPER("KEEPER", "Keeper", "نگهبان"),
    VISITOR("VISITOR", "Visitor", "مسافر"),
    SPROUT("SPROUT", "Sprout", "جوانه"),
    SENTINEL("SENTINEL", "Sentinel", "سنتینل"),
    LANTERN("LANTERN", "Lantern", "فانوس"),
    FLAME("FLAME", "Flame", "شعله"),
    WARDEN("WARDEN", "Warden", "محافظ");

    companion object {
        fun fromId(id: String?): VisiCharacter =
            entries.firstOrNull { it.id == id } ?: SPROUT
    }
}

enum class VisiFeeling(
    val id: String,
    val titleEn: String,
    val titleFa: String
) {
    CALM("CALM", "Calm", "آرام"),
    WARM("WARM", "Warm", "صمیمی"),
    CURIOUS("CURIOUS", "Curious", "کنجکاو"),
    UNSURE("UNSURE", "Unsure", "مردّد"),
    DELIGHTED("DELIGHTED", "Delighted", "ذوق‌زده"),
    STARTLED("STARTLED", "Startled", "متعجب"),
    ANGRY("ANGRY", "Angry", "عصبانی"),
    DEFLATED("DEFLATED", "Deflated", "خسته"),
    DOCILE("DOCILE", "Docile", "ملایم"),
    DISDAINFUL("DISDAINFUL", "Disdainful", "بی‌تفاوت"),
    NEUTRAL("NEUTRAL", "Neutral", "عادی");

    companion object {
        fun fromId(id: String?): VisiFeeling =
            entries.firstOrNull { it.id == id } ?: CALM
    }
}

enum class VisiActivity(
    val id: String,
    val titleEn: String,
    val titleFa: String
) {
    IDLE("IDLE", "Idle", "آرام"),
    LISTEN("LISTEN", "Listen", "گوش دادن"),
    THINK("THINK", "Think", "تفکر"),
    SPEAK("SPEAK", "Speak", "صحبت"),
    WORK("WORK", "Work", "کار");

    companion object {
        fun fromId(id: String?): VisiActivity =
            entries.firstOrNull { it.id == id } ?: IDLE
    }
}

enum class VisiColor(
    val id: String,
    val titleEn: String,
    val titleFa: String,
    val swatch: Color,
    val highlight: Color,
    val core: Color,
    val deep: Color
) {
    PERIWINKLE("PERIWINKLE", "Periwinkle", "آبی کهکشانی", Color(0xFF7B9CFF), Color(0xFFDBEAFE), Color(0xFF6386F8), Color(0xFF1D3B9E)),
    CYAN("CYAN", "Glacier", "فیروزه‌ای یخی", Color(0xFF47C7F7), Color(0xFFCFFAFE), Color(0xFF28B5F0), Color(0xFF0B5C88)),
    MINT("MINT", "Mint", "سبز نعنایی", Color(0xFF7CE8A2), Color(0xFFDCFCE7), Color(0xFF4CD687), Color(0xFF146347)),
    LEMON("LEMON", "Lemon", "لیمویی روشن", Color(0xFFF6E97E), Color(0xFFFEF9C3), Color(0xFFE7D455), Color(0xFF6F6A1A)),
    PEACH("PEACH", "Peach", "هلویی گرم", Color(0xFFFCA975), Color(0xFFFFEDD5), Color(0xFFF9874D), Color(0xFF9A3412)),
    CRIMSON("CRIMSON", "Crimson", "سرخ آتشین", Color(0xFFFB5B78), Color(0xFFFFE4E6), Color(0xFFEC355B), Color(0xFF881337)),
    MAGENTA("MAGENTA", "Magenta", "صورتی نئونی", Color(0xFFF067C4), Color(0xFFFCE7F3), Color(0xFFDB43B4), Color(0xFF701A75)),
    LAVENDER("LAVENDER", "Lavender", "بنفش اسطوخودوس", Color(0xFFB388FF), Color(0xFFEDE9FE), Color(0xFF9260F8), Color(0xFF4C1D95)),
    PEARL("PEARL", "Pearl", "مرواریدی سفید", Color(0xFFF1F5F9), Color(0xFFFFFFFF), Color(0xFFCBD5E1), Color(0xFF475569)),
    GOLD("GOLD", "Sunset", "طلایی گرم", Color(0xFFFBBF24), Color(0xFFFEF3C7), Color(0xFFF59E0B), Color(0xFF92400E));

    companion object {
        fun fromId(id: String?): VisiColor =
            entries.firstOrNull { it.id == id } ?: PERIWINKLE
    }
}

fun resolveEffectiveVisiFeeling(
    settings: AppSettings,
    autoMood: AvatarAutoMoodEngine.AutoMoodResult?
): VisiFeeling = if (settings.profileAvatarAutoMood && autoMood != null) {
    VisiFeeling.fromId(autoMood.feelingId)
} else {
    VisiFeeling.fromId(settings.profileAvatarFeeling)
}

fun resolveEffectiveVisiActivity(
    settings: AppSettings,
    autoMood: AvatarAutoMoodEngine.AutoMoodResult?
): VisiActivity = if (settings.profileAvatarAutoMood && autoMood != null) {
    VisiActivity.fromId(autoMood.activityId)
} else {
    VisiActivity.fromId(settings.profileAvatarActivity)
}

@Composable
fun VisiProfileAvatar(
    character: VisiCharacter,
    feeling: VisiFeeling,
    activity: VisiActivity,
    color: VisiColor,
    modifier: Modifier = Modifier,
    circularBackdrop: Boolean = true,
    backdropColor: Color = Color(0xFF0A0B10),
    showAmbientHalo: Boolean = true,
    tapBounceOffset: Float = 0f
) {
    val infinite = rememberInfiniteTransition(label = "visi_avatar_loop")

    val breathPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart),
        label = "visi_breath"
    )
    val fastPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(920, easing = LinearEasing), RepeatMode.Restart),
        label = "visi_fast"
    )
    val blinkCycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "visi_blink"
    )

    val stippleSeeds = remember {
        List(58) { i ->
            Triple(((i * 37 + 13) % 100) / 100f, ((i * 53 + 29) % 100) / 100f, 0.65f + (i % 3) * 0.35f)
        }
    }

    val shapeMod = if (circularBackdrop) modifier.clip(CircleShape).background(backdropColor) else modifier

    Canvas(modifier = shapeMod) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        val (hlCol, coreCol, deepCol) = resolveFeelingColors(color, feeling)
        val breathSin = sin(breathPhase.toDouble()).toFloat()
        val fastSin = sin(fastPhase.toDouble()).toFloat()
        val fastCos = cos(fastPhase.toDouble()).toFloat()

        val bobY = when {
            feeling == VisiFeeling.DEFLATED -> h * 0.045f + breathSin * h * 0.010f
            feeling == VisiFeeling.DELIGHTED -> -abs(fastSin) * h * 0.035f
            feeling == VisiFeeling.STARTLED -> -h * 0.025f + fastSin * h * 0.008f
            feeling == VisiFeeling.ANGRY -> fastSin * h * 0.008f
            activity == VisiActivity.SPEAK -> -abs(fastSin) * h * 0.022f
            activity == VisiActivity.WORK -> fastSin * h * 0.014f
            activity == VisiActivity.LISTEN -> breathSin * h * 0.012f
            else -> breathSin * h * 0.018f
        } - tapBounceOffset * h * 0.04f

        val shakeX = when {
            feeling == VisiFeeling.ANGRY -> fastCos * w * 0.011f
            feeling == VisiFeeling.STARTLED -> fastCos * w * 0.008f
            activity == VisiActivity.WORK -> fastCos * w * 0.006f
            else -> 0f
        }

        val headTiltDeg = when {
            feeling == VisiFeeling.CURIOUS -> -7.5f + breathSin * 2.5f
            feeling == VisiFeeling.UNSURE -> 5.5f + breathSin * 2.2f
            feeling == VisiFeeling.DEFLATED -> 4f
            feeling == VisiFeeling.WARM -> -3.5f + breathSin * 2f
            activity == VisiActivity.LISTEN -> -6f + breathSin * 1.8f
            activity == VisiActivity.THINK -> 5f + breathSin * 2f
            else -> breathSin * 2.0f
        }

        val gazeX = when {
            activity == VisiActivity.THINK -> sin(breathPhase.toDouble()).toFloat() * w * 0.032f
            feeling == VisiFeeling.DISDAINFUL -> w * 0.026f
            feeling == VisiFeeling.CURIOUS -> -w * 0.018f
            activity == VisiActivity.LISTEN -> -w * 0.015f
            else -> sin(breathPhase.toDouble() * 0.5).toFloat() * w * 0.008f
        }
        val gazeY = when {
            activity == VisiActivity.THINK -> -h * 0.022f
            feeling == VisiFeeling.DEFLATED -> h * 0.018f
            feeling == VisiFeeling.UNSURE -> h * 0.010f
            else -> 0f
        }

        val blinkOpen = when {
            feeling == VisiFeeling.WARM || feeling == VisiFeeling.DELIGHTED -> 1f
            blinkCycle in 0.91f..0.945f -> 1f - ((blinkCycle - 0.91f) / 0.035f) * 0.90f
            blinkCycle in 0.945f..0.98f -> 0.10f + ((blinkCycle - 0.945f) / 0.035f) * 0.90f
            else -> 1f
        }.coerceIn(0.08f, 1f)

        val cx = w * 0.5f + shakeX
        val baseCenterY = h * 0.54f + bobY

        if (showAmbientHalo) {
            val haloPulse = if (activity == VisiActivity.SPEAK) 0.34f + abs(fastSin) * 0.16f else 0.28f + (breathSin * 0.5f + 0.5f) * 0.08f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(coreCol.copy(alpha = haloPulse), deepCol.copy(alpha = haloPulse * 0.42f), Color.Transparent),
                    center = Offset(cx, baseCenterY - h * 0.04f),
                    radius = w * 0.54f
                ),
                radius = w * 0.54f,
                center = Offset(cx, baseCenterY - h * 0.04f)
            )
            if (activity == VisiActivity.LISTEN) {
                val ringP = (breathPhase / (2.0 * PI)).toFloat()
                drawCircle(
                    color = hlCol.copy(alpha = (1f - ringP) * 0.28f),
                    radius = w * (0.28f + ringP * 0.22f),
                    center = Offset(cx, baseCenterY - h * 0.08f),
                    style = Stroke(width = (w * 0.018f).coerceAtLeast(1.2f))
                )
            }
        }

        val bodyBrush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to hlCol.copy(alpha = 0.92f),
                0.30f to coreCol.copy(alpha = 0.94f),
                0.68f to deepCol.copy(alpha = 0.78f),
                0.92f to deepCol.copy(alpha = 0.22f),
                1.00f to Color.Transparent
            ),
            startY = baseCenterY - h * 0.06f,
            endY = h * 0.99f
        )

        val headBrush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to hlCol,
                0.42f to coreCol,
                0.85f to deepCol.copy(alpha = 0.96f),
                1.00f to deepCol.copy(alpha = 0.85f)
            ),
            center = Offset(cx - w * 0.07f, baseCenterY - h * 0.22f),
            radius = w * 0.38f
        )

        drawPath(path = buildTorsoPath(character, cx, baseCenterY, w, h), brush = bodyBrush)

        val grainAlphaBase = if (feeling == VisiFeeling.ANGRY || activity == VisiActivity.WORK) 0.28f else 0.14f
        val torsoTop = baseCenterY + h * 0.02f
        val torsoH = h * 0.40f
        val torsoHalfW = w * 0.28f
        for ((fx, fy, sz) in stippleSeeds) {
            val px = cx + (fx - 0.5f) * 2f * torsoHalfW * (0.72f + fy * 0.35f)
            val py = torsoTop + fy * torsoH
            val fade = (1f - fy).coerceIn(0f, 1f)
            val twinkle = 0.65f + 0.35f * sin((fastPhase + fx * 6f + fy * 4f).toDouble()).toFloat()
            drawCircle(
                color = lerp(hlCol, Color.White, 0.45f).copy(alpha = grainAlphaBase * fade * twinkle),
                radius = (w * 0.0085f * sz).coerceAtLeast(0.75f),
                center = Offset(px, py)
            )
        }

        val headCenterY = when (character) {
            VisiCharacter.VISITOR -> baseCenterY - h * 0.17f
            VisiCharacter.FLAME -> baseCenterY - h * 0.15f
            VisiCharacter.SENTINEL -> baseCenterY - h * 0.16f
            VisiCharacter.WARDEN -> baseCenterY - h * 0.11f
            VisiCharacter.KEEPER -> baseCenterY - h * 0.13f
            VisiCharacter.LANTERN -> baseCenterY - h * 0.16f
            VisiCharacter.SPROUT -> baseCenterY - h * 0.16f
        }

        rotate(degrees = headTiltDeg, pivot = Offset(cx, headCenterY)) {
            if (feeling == VisiFeeling.ANGRY || feeling == VisiFeeling.STARTLED) {
                drawCrownSpikes(
                    cx = cx,
                    headTopY = headCenterY - h * (if (character == VisiCharacter.FLAME) 0.21f else 0.17f),
                    w = w, h = h,
                    isAngry = feeling == VisiFeeling.ANGRY,
                    fastPhase = fastPhase,
                    spikeStartCol = hlCol,
                    spikeTipCol = if (feeling == VisiFeeling.ANGRY) Color(0xFFFFF59D) else Color.White
                )
            }

            drawPath(path = buildHeadPath(character, cx, headCenterY, w, h), brush = headBrush)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.36f), Color.Transparent),
                    center = Offset(cx - w * 0.08f, headCenterY - h * 0.10f),
                    radius = w * 0.19f
                ),
                radius = w * 0.19f,
                center = Offset(cx - w * 0.08f, headCenterY - h * 0.10f)
            )

            if (feeling == VisiFeeling.WARM || feeling == VisiFeeling.DELIGHTED) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFA86C).copy(alpha = 0.42f), Color.Transparent),
                        center = Offset(cx, headCenterY + h * 0.04f),
                        radius = w * 0.22f
                    ),
                    radius = w * 0.22f,
                    center = Offset(cx, headCenterY + h * 0.04f)
                )
            }

            val eyeSpacing = when (character) {
                VisiCharacter.VISITOR -> w * 0.072f
                VisiCharacter.FLAME -> w * 0.078f
                VisiCharacter.SENTINEL -> w * 0.115f
                else -> w * 0.092f
            }
            val eyeBaseY = headCenterY + h * 0.015f + gazeY
            val eyeCx = cx + gazeX
            val speakBoost = if (activity == VisiActivity.SPEAK) 1f + abs(fastSin) * 0.16f else 1f

            drawExpressiveEyes(
                character = character, feeling = feeling,
                eyeCx = eyeCx, eyeY = eyeBaseY, eyeSpacing = eyeSpacing,
                w = w, h = h, blinkOpen = blinkOpen, glowBoost = speakBoost, haloColor = hlCol
            )
        }

        if (activity == VisiActivity.THINK) {
            for (k in 0..2) {
                val a = breathPhase + k * 0.75f
                val dx = cx + w * (0.24f + k * 0.055f)
                val dy = headCenterY - h * (0.14f + k * 0.055f) + sin(a.toDouble()).toFloat() * h * 0.018f
                val r = (w * (0.018f + k * 0.006f)).coerceAtLeast(1.4f)
                drawCircle(color = hlCol.copy(alpha = 0.72f), radius = r, center = Offset(dx, dy))
            }
        }
    }
}

private fun resolveFeelingColors(base: VisiColor, feeling: VisiFeeling): Triple<Color, Color, Color> = when (feeling) {
    VisiFeeling.ANGRY -> Triple(lerp(base.highlight, Color(0xFFFFD54F), 0.72f), lerp(base.core, Color(0xFFEF233C), 0.74f), lerp(base.deep, Color(0xFF7F0019), 0.78f))
    VisiFeeling.WARM -> Triple(lerp(base.highlight, Color(0xFFFFF1C1), 0.55f), lerp(base.core, Color(0xFFFB7185), 0.40f), lerp(base.deep, Color(0xFF9A3412), 0.35f))
    VisiFeeling.DELIGHTED -> Triple(lerp(base.highlight, Color(0xFFFFFFFF), 0.45f), lerp(base.core, Color(0xFFFDE047), 0.25f), base.deep)
    VisiFeeling.DEFLATED -> Triple(lerp(base.highlight, Color(0xFF94A3B8), 0.45f), lerp(base.core, Color(0xFF64748B), 0.42f), lerp(base.deep, Color(0xFF1E293B), 0.45f))
    VisiFeeling.UNSURE -> Triple(lerp(base.highlight, Color(0xFFD9F99D), 0.28f), lerp(base.core, Color(0xFF84CC16), 0.18f), base.deep)
    else -> Triple(base.highlight, base.core, base.deep)
}

private fun buildHeadPath(character: VisiCharacter, cx: Float, cy: Float, w: Float, h: Float): Path {
    val p = Path()
    when (character) {
        VisiCharacter.SPROUT -> { val rx = w * 0.215f; val ry = h * 0.205f; p.addOval(Rect(cx - rx, cy - ry, cx + rx, cy + ry)) }
        VisiCharacter.KEEPER -> { val rx = w * 0.235f; val ry = h * 0.185f; p.addOval(Rect(cx - rx, cy - ry, cx + rx, cy + ry)) }
        VisiCharacter.VISITOR -> {
            val rx = w * 0.155f; val ry = h * 0.225f
            p.addRoundRect(androidx.compose.ui.geometry.RoundRect(cx - rx, cy - ry, cx + rx, cy + ry, CornerRadius(rx, rx)))
        }
        VisiCharacter.SENTINEL -> {
            val rx = w * 0.235f; val ry = h * 0.165f
            p.addRoundRect(androidx.compose.ui.geometry.RoundRect(cx - rx, cy - ry, cx + rx, cy + ry, CornerRadius(w * 0.085f, w * 0.085f)))
        }
        VisiCharacter.LANTERN -> { val rx = w * 0.195f; val ry = h * 0.180f; p.addOval(Rect(cx - rx, cy - ry * 1.05f, cx + rx, cy + ry * 0.92f)) }
        VisiCharacter.FLAME -> {
            val rx = w * 0.205f; val topY = cy - h * 0.255f; val botY = cy + h * 0.175f
            p.moveTo(cx, topY)
            p.cubicTo(cx + rx * 0.90f, topY + h * 0.12f, cx + rx * 1.15f, botY - h * 0.05f, cx, botY)
            p.cubicTo(cx - rx * 1.15f, botY - h * 0.05f, cx - rx * 0.90f, topY + h * 0.12f, cx, topY)
            p.close()
        }
        VisiCharacter.WARDEN -> { val rx = w * 0.23f; val ry = h * 0.20f; p.addOval(Rect(cx - rx, cy - ry, cx + rx, cy + ry * 1.05f)) }
    }
    return p
}

private fun buildTorsoPath(character: VisiCharacter, cx: Float, baseY: Float, w: Float, h: Float): Path {
    val p = Path()
    val bottomY = h * 1.02f
    when (character) {
        VisiCharacter.VISITOR -> {
            val topY = baseY + h * 0.02f; val topHalfW = w * 0.135f; val botHalfW = w * 0.225f
            p.moveTo(cx - topHalfW, topY + h * 0.04f); p.quadraticTo(cx, topY - h * 0.03f, cx + topHalfW, topY + h * 0.04f)
            p.lineTo(cx + botHalfW, bottomY); p.lineTo(cx - botHalfW, bottomY); p.close()
        }
        VisiCharacter.KEEPER -> {
            val topY = baseY - h * 0.01f; val shW = w * 0.34f
            p.moveTo(cx - shW, bottomY)
            p.cubicTo(cx - shW, topY + h * 0.02f, cx - w * 0.20f, topY - h * 0.03f, cx, topY - h * 0.03f)
            p.cubicTo(cx + w * 0.20f, topY - h * 0.03f, cx + shW, topY + h * 0.02f, cx + shW, bottomY); p.close()
        }
        VisiCharacter.SENTINEL -> {
            val topY = baseY; val shW = w * 0.345f
            p.addRoundRect(androidx.compose.ui.geometry.RoundRect(cx - shW, topY, cx + shW, bottomY + h * 0.10f, CornerRadius(w * 0.15f, w * 0.15f)))
        }
        VisiCharacter.WARDEN -> {
            val topY = baseY - h * 0.10f; val shW = w * 0.355f
            p.moveTo(cx - shW, bottomY)
            p.cubicTo(cx - shW * 1.02f, topY + h * 0.06f, cx - w * 0.21f, topY - h * 0.05f, cx, topY - h * 0.05f)
            p.cubicTo(cx + w * 0.21f, topY - h * 0.05f, cx + shW * 1.02f, topY + h * 0.06f, cx + shW, bottomY); p.close()
        }
        VisiCharacter.LANTERN -> {
            val topY = baseY + h * 0.04f; val shW = w * 0.26f
            p.moveTo(cx - shW * 0.72f, topY + h * 0.02f); p.quadraticTo(cx, topY - h * 0.04f, cx + shW * 0.72f, topY + h * 0.02f)
            p.cubicTo(cx + shW * 1.15f, topY + h * 0.14f, cx + shW * 1.05f, bottomY, cx + shW * 0.90f, bottomY)
            p.lineTo(cx - shW * 0.90f, bottomY)
            p.cubicTo(cx - shW * 1.05f, bottomY, cx - shW * 1.15f, topY + h * 0.14f, cx - shW * 0.72f, topY + h * 0.02f); p.close()
        }
        VisiCharacter.FLAME -> {
            val topY = baseY + h * 0.01f; val shW = w * 0.255f
            p.moveTo(cx - shW * 0.65f, topY + h * 0.02f); p.quadraticTo(cx, topY - h * 0.04f, cx + shW * 0.65f, topY + h * 0.02f)
            p.lineTo(cx + shW, bottomY); p.lineTo(cx - shW, bottomY); p.close()
        }
        VisiCharacter.SPROUT -> {
            val topY = baseY + h * 0.015f; val shW = w * 0.275f
            p.moveTo(cx - shW * 0.68f, topY + h * 0.03f); p.quadraticTo(cx, topY - h * 0.04f, cx + shW * 0.68f, topY + h * 0.03f)
            p.lineTo(cx + shW, bottomY); p.lineTo(cx - shW, bottomY); p.close()
        }
    }
    return p
}

private fun DrawScope.drawCrownSpikes(
    cx: Float, headTopY: Float, w: Float, h: Float, isAngry: Boolean,
    fastPhase: Float, spikeStartCol: Color, spikeTipCol: Color
) {
    val count = if (isAngry) 9 else 5
    val spread = w * (if (isAngry) 0.18f else 0.15f)
    val path = Path()
    path.moveTo(cx - spread, headTopY + h * 0.055f)
    for (i in 0 until count) {
        val frac = if (count == 1) 0.5f else i.toFloat() / (count - 1).toFloat()
        val xMid = cx - spread + frac * spread * 2f
        val xNext = cx - spread + ((i + 0.5f) / count) * spread * 2f
        val flicker = sin((fastPhase * 2f + i * 1.4f).toDouble()).toFloat()
        val heightFactor = 1f - abs(frac - 0.5f) * 0.9f
        val spikeH = h * (if (isAngry) 0.115f else 0.135f) * heightFactor + flicker * h * 0.016f
        path.lineTo(xMid, headTopY - spikeH)
        if (i < count - 1) path.lineTo(xNext, headTopY + h * 0.025f)
    }
    path.lineTo(cx + spread, headTopY + h * 0.055f)
    path.close()
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(spikeTipCol, spikeStartCol, spikeStartCol.copy(alpha = 0f)),
            startY = headTopY - h * 0.14f,
            endY = headTopY + h * 0.06f
        )
    )
}

private fun DrawScope.drawExpressiveEyes(
    character: VisiCharacter, feeling: VisiFeeling, eyeCx: Float, eyeY: Float,
    eyeSpacing: Float, w: Float, h: Float, blinkOpen: Float, glowBoost: Float, haloColor: Color
) {
    val lx = eyeCx - eyeSpacing
    val rx = eyeCx + eyeSpacing
    val baseR = w * 0.044f * glowBoost.coerceIn(0.95f, 1.15f)
    val haloR = baseR * 2.5f

    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.58f), haloColor.copy(alpha = 0.22f), Color.Transparent), Offset(lx, eyeY), haloR), haloR, Offset(lx, eyeY))
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.58f), haloColor.copy(alpha = 0.22f), Color.Transparent), Offset(rx, eyeY), haloR), haloR, Offset(rx, eyeY))

    when (feeling) {
        VisiFeeling.WARM, VisiFeeling.DELIGHTED -> {
            val strokeW = (w * 0.028f).coerceAtLeast(1.8f)
            val arcW = baseR * 2.15f
            val arcH = baseR * (if (feeling == VisiFeeling.DELIGHTED) 1.65f else 1.35f)
            drawArc(Color.White, 195f, 150f, false, Offset(lx - arcW / 2f, eyeY - arcH * 0.35f), Size(arcW, arcH), style = Stroke(strokeW, cap = StrokeCap.Round))
            drawArc(Color.White, 195f, 150f, false, Offset(rx - arcW / 2f, eyeY - arcH * 0.35f), Size(arcW, arcH), style = Stroke(strokeW, cap = StrokeCap.Round))
        }
        VisiFeeling.ANGRY -> {
            val ew = baseR * 2.2f; val eh = baseR * 1.45f * blinkOpen
            val leftEye = Path().apply {
                moveTo(lx - ew * 0.55f, eyeY - eh * 0.65f); lineTo(lx + ew * 0.55f, eyeY - eh * 0.05f)
                quadraticTo(lx + ew * 0.45f, eyeY + eh * 0.85f, lx - ew * 0.15f, eyeY + eh * 0.72f)
                quadraticTo(lx - ew * 0.65f, eyeY + eh * 0.40f, lx - ew * 0.55f, eyeY - eh * 0.65f); close()
            }
            val rightEye = Path().apply {
                moveTo(rx + ew * 0.55f, eyeY - eh * 0.65f); lineTo(rx - ew * 0.55f, eyeY - eh * 0.05f)
                quadraticTo(rx - ew * 0.45f, eyeY + eh * 0.85f, rx + ew * 0.15f, eyeY + eh * 0.72f)
                quadraticTo(rx + ew * 0.65f, eyeY + eh * 0.40f, rx + ew * 0.55f, eyeY - eh * 0.65f); close()
            }
            drawPath(leftEye, Color.White); drawPath(rightEye, Color.White)
        }
        VisiFeeling.UNSURE -> {
            val ew = baseR * 1.9f; val eh = baseR * 1.15f * blinkOpen
            rotate(-14f, Offset(lx, eyeY)) { drawRoundRect(Color.White, Offset(lx - ew / 2f, eyeY - eh / 2f), Size(ew, eh), CornerRadius(eh / 2f, eh / 2f)) }
            rotate(14f, Offset(rx, eyeY)) { drawRoundRect(Color.White, Offset(rx - ew / 2f, eyeY - eh / 2f), Size(ew, eh), CornerRadius(eh / 2f, eh / 2f)) }
        }
        VisiFeeling.STARTLED -> {
            val ew = baseR * 1.75f; val eh = baseR * 2.55f * blinkOpen
            drawOval(Color.White, Offset(lx - ew / 2f, eyeY - eh / 2f), Size(ew, eh))
            drawOval(Color.White, Offset(rx - ew / 2f, eyeY - eh / 2f), Size(ew, eh))
        }
        VisiFeeling.CURIOUS -> {
            val ewL = baseR * 2.15f; val ehL = baseR * 2.25f * blinkOpen
            val ewR = baseR * 1.60f; val ehR = baseR * 1.65f * blinkOpen
            drawOval(Color.White, Offset(lx - ewL / 2f, eyeY - ehL / 2f - h * 0.008f), Size(ewL, ehL))
            drawOval(Color.White, Offset(rx - ewR / 2f, eyeY - ehR / 2f + h * 0.005f), Size(ewR, ehR))
        }
        VisiFeeling.DEFLATED, VisiFeeling.DISDAINFUL -> {
            val ew = baseR * 2.05f; val eh = baseR * 0.82f * blinkOpen
            drawRoundRect(Color.White.copy(alpha = 0.92f), Offset(lx - ew / 2f, eyeY - eh / 2f), Size(ew, eh), CornerRadius(eh / 2f, eh / 2f))
            drawRoundRect(Color.White.copy(alpha = 0.92f), Offset(rx - ew / 2f, eyeY - eh / 2f), Size(ew, eh), CornerRadius(eh / 2f, eh / 2f))
        }
        VisiFeeling.DOCILE -> {
            val ew = baseR * 1.55f; val eh = baseR * 1.55f * blinkOpen
            drawOval(Color.White, Offset(lx - ew / 2f, eyeY - eh / 2f), Size(ew, eh))
            drawOval(Color.White, Offset(rx - ew / 2f, eyeY - eh / 2f), Size(ew, eh))
        }
        VisiFeeling.CALM, VisiFeeling.NEUTRAL -> {
            if (character == VisiCharacter.SENTINEL) {
                val ew = baseR * 2.25f; val eh = baseR * 1.25f * blinkOpen
                drawRoundRect(Color.White, Offset(lx - ew / 2f, eyeY - eh / 2f), Size(ew, eh), CornerRadius(eh / 2f, eh / 2f))
                drawRoundRect(Color.White, Offset(rx - ew / 2f, eyeY - eh / 2f), Size(ew, eh), CornerRadius(eh / 2f, eh / 2f))
            } else {
                val ew = baseR * 1.85f
                val eh = baseR * (if (character == VisiCharacter.VISITOR || character == VisiCharacter.FLAME) 2.15f else 1.85f) * blinkOpen
                drawOval(Color.White, Offset(lx - ew / 2f, eyeY - eh / 2f), Size(ew, eh))
                drawOval(Color.White, Offset(rx - ew / 2f, eyeY - eh / 2f), Size(ew, eh))
            }
        }
    }
}

@Composable
fun ProfileAvatarBadge(
    settings: AppSettings,
    fallbackInitial: String?,
    size: Dp,
    enabledForSlot: Boolean = true,
    autoMood: AvatarAutoMoodEngine.AutoMoodResult? = null,
    chipBg: Color = Color(0xFF1A1A1E),
    borderColor: Color = Color.White.copy(alpha = 0.14f),
    iconTint: Color = Color.White,
    modifier: Modifier = Modifier
) {
    val showVisi = settings.profileAvatarEnabled && enabledForSlot
    if (showVisi) {
        val character = VisiCharacter.fromId(settings.profileAvatarCharacter)
        val feeling = resolveEffectiveVisiFeeling(settings, autoMood)
        val activity = resolveEffectiveVisiActivity(settings, autoMood)
        val color = VisiColor.fromId(settings.profileAvatarColor)
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .border(1.1.dp, color.swatch.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            VisiProfileAvatar(
                character = character,
                feeling = feeling,
                activity = activity,
                color = color,
                circularBackdrop = true,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    if (fallbackInitial != null) {
                        Brush.linearGradient(
                            listOf(LocalAppPaletteTokens.current.accent, LocalAppPaletteTokens.current.accentSecondary)
                        )
                    } else {
                        Brush.linearGradient(listOf(chipBg, chipBg))
                    }
                )
                .border(1.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (fallbackInitial != null) {
                Text(text = fallbackInitial, color = Color.White, fontSize = (size.value * 0.39f).sp, fontWeight = FontWeight.Bold)
            } else {
                Icon(imageVector = Icons.Default.Person, contentDescription = "Profile", tint = iconTint, modifier = Modifier.size(size * 0.50f))
            }
        }
    }
}

@Composable
fun ProfileAvatarStudioStage(
    settings: AppSettings,
    autoMood: AvatarAutoMoodEngine.AutoMoodResult?,
    displayName: String,
    isEnglish: Boolean,
    onSelectCharacter: (VisiCharacter) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val character = VisiCharacter.fromId(settings.profileAvatarCharacter)
    val feeling = resolveEffectiveVisiFeeling(settings, autoMood)
    val activity = resolveEffectiveVisiActivity(settings, autoMood)
    val color = VisiColor.fromId(settings.profileAvatarColor)

    var showAllGallery by remember { mutableStateOf(false) }
    val bounceAnim = remember { Animatable(0f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF090A0F))
            .border(
                width = 1.dp,
                color = if (settings.profileAvatarEnabled) color.swatch.copy(alpha = 0.36f) else Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(24.dp)
            )
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (settings.profileAvatarEnabled) {
                            if (isEnglish) character.titleEn.uppercase() else "${character.titleFa} · ${character.titleEn}"
                        } else {
                            if (isEnglish) "AVATAR OFF" else "آواتار خاموش"
                        },
                        color = Color(0xFFF4F4F5), fontSize = 14.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (settings.profileAvatarEnabled) {
                            val modeTag = if (settings.profileAvatarAutoMood) (if (isEnglish) "Auto · " else "خودکار · ") else ""
                            if (isEnglish) "$modeTag${feeling.titleEn} · ${activity.titleEn}" else "$modeTag${feeling.titleFa} · ${activity.titleFa}"
                        } else {
                            if (isEnglish) "Showing classic profile badge" else "نمایش نشان کلاسیک پروفایل"
                        },
                        color = Color(0xFF9CA3AF), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }

                if (settings.profileAvatarEnabled) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (showAllGallery) color.swatch.copy(alpha = 0.24f) else Color(0xFF171923),
                        border = BorderStroke(0.8.dp, if (showAllGallery) color.swatch.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.12f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showAllGallery = !showAllGallery
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.GridView, null, tint = if (showAllGallery) color.highlight else Color(0xFFD4D4D8), modifier = Modifier.size(14.dp))
                            Text(
                                text = if (isEnglish) (if (showAllGallery) "Single View" else "Show All 7") else (if (showAllGallery) "نمای تکی" else "نمایش همه ۷"),
                                color = if (showAllGallery) color.highlight else Color(0xFFD4D4D8),
                                fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            if (!settings.profileAvatarEnabled) {
                val fallbackInit = displayName.trim().firstOrNull()?.uppercaseChar()?.toString()
                Box(modifier = Modifier.height(140.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ProfileAvatarBadge(settings = settings, fallbackInitial = fallbackInit, size = 86.dp, autoMood = autoMood)
                }
            } else if (showAllGallery) {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(VisiCharacter.entries.take(4), VisiCharacter.entries.drop(4)).forEach { rowChars ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                            rowChars.forEach { ch ->
                                val isSel = ch == character
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (isSel) color.swatch.copy(alpha = 0.14f) else Color(0xFF11131B))
                                        .border(if (isSel) 1.4.dp else 0.7.dp, if (isSel) color.swatch else Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                                        .clickable {
                                            SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectCharacter(ch)
                                        }
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    VisiProfileAvatar(ch, feeling, activity, color, circularBackdrop = false, modifier = Modifier.size(64.dp))
                                    Text(
                                        text = if (isEnglish) ch.titleEn else ch.titleFa,
                                        color = if (isSel) color.highlight else Color(0xFFA1A1AA),
                                        fontSize = 10.5.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(168.dp)
                        .clip(CircleShape)
                        .clickable {
                            SoundEffectsManager.play(context, AmessagesSound.STAR_POP)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch {
                                bounceAnim.snapTo(1f)
                                bounceAnim.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium))
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    VisiProfileAvatar(
                        character = character, feeling = feeling, activity = activity, color = color,
                        circularBackdrop = false, tapBounceOffset = bounceAnim.value, modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF13151E))
                        .border(0.7.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    ProfileAvatarBadge(
                        settings = settings,
                        fallbackInitial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString(),
                        size = 42.dp,
                        autoMood = autoMood
                    )
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = displayName.ifBlank { if (isEnglish) "Your Profile" else "پروفایل شما" },
                            color = Color(0xFFF4F4F5), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (settings.profileAvatarAutoMood && autoMood != null) {
                                Icon(Icons.Default.AutoAwesome, null, tint = color.highlight, modifier = Modifier.size(12.dp))
                            }
                            Text(
                                text = if (settings.profileAvatarAutoMood && autoMood != null) {
                                    if (isEnglish) "Auto · ${autoMood.reasonEn}" else "خودکار · ${autoMood.reasonFa}"
                                } else {
                                    if (isEnglish) "Live preview in header & menu" else "پیش‌نمایش زنده در هدر و منو"
                                },
                                color = if (settings.profileAvatarAutoMood && autoMood != null) color.highlight.copy(alpha = 0.90f) else Color(0xFF9CA3AF),
                                fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileCharacterPickerGrid(
    selectedCharacter: VisiCharacter,
    feeling: VisiFeeling,
    activity: VisiActivity,
    color: VisiColor,
    isEnglish: Boolean,
    onSelect: (VisiCharacter) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(VisiCharacter.entries.take(4), VisiCharacter.entries.drop(4)).forEach { rowItems ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { ch ->
                    val isSelected = ch == selectedCharacter
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(BeuiSettingsTokens.cardBg())
                            .border(if (isSelected) 1.8.dp else 0.8.dp, if (isSelected) color.swatch else BeuiSettingsTokens.cardBorder(), RoundedCornerShape(16.dp))
                            .clickable {
                                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(ch)
                            }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        VisiProfileAvatar(ch, feeling, activity, color, circularBackdrop = true, showAmbientHalo = isSelected, modifier = Modifier.size(48.dp))
                        Text(
                            text = if (isEnglish) ch.titleEn else ch.titleFa,
                            color = if (isSelected) BeuiSettingsTokens.primaryInk() else BeuiSettingsTokens.secondaryInk(),
                            fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                        )
                    }
                }
                if (rowItems.size == 3) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun ProfileColorSwatchStrip(
    selectedColor: VisiColor,
    onSelect: (VisiColor) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BeuiSettingsTokens.cardBg())
            .border(0.8.dp, BeuiSettingsTokens.cardBorder(), RoundedCornerShape(18.dp))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VisiColor.entries.forEach { vc ->
            val isSelected = vc == selectedColor
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(vc.highlight, vc.swatch, vc.deep)))
                    .border(if (isSelected) 2.5.dp else 1.dp, if (isSelected) BeuiSettingsTokens.primaryInk() else Color.White.copy(alpha = 0.22f), CircleShape)
                    .clickable {
                        SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(vc)
                    },
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(Icons.Default.Check, null, tint = Color(0xFF0F172A), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
