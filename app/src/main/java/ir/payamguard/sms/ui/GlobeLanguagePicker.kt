package ir.payamguard.sms.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

enum class GlobeDialLayout {
    DOME,
    SIDE
}

data class GlobeLanguageCountry(
    val code: String,
    val langCode: String,
    val name: String,
    val regionLabelFa: String,
    val regionLabelEn: String,
    val lat: Float,
    val lng: Float
)

val AMESSAGES_GLOBE_LANGUAGES = listOf(
    GlobeLanguageCountry(
        code = "IR",
        langCode = "fa",
        name = "فارسی",
        regionLabelFa = "ایران",
        regionLabelEn = "Iran · Persian",
        lat = 32.43f,
        lng = 53.69f
    ),
    GlobeLanguageCountry(
        code = "US",
        langCode = "en",
        name = "English",
        regionLabelFa = "ایالات متحده",
        regionLabelEn = "United States",
        lat = 39.83f,
        lng = -98.58f
    )
)

private data class GlobeDot(
    val x: Float,
    val y: Float,
    val z: Float,
    val isLand: Boolean
)

private fun isApproxLand(lat: Float, lng: Float): Boolean {
    fun inEllipse(cLat: Float, cLng: Float, rLat: Float, rLng: Float): Boolean {
        val dLat = (lat - cLat) / rLat
        val dLng = (lng - cLng) / rLng
        return (dLat * dLat + dLng * dLng) <= 1f
    }
    if (inEllipse(45f, -100f, 19f, 30f)) return true
    if (inEllipse(60f, -125f, 11f, 24f)) return true
    if (inEllipse(23f, -101f, 9f, 9f)) return true
    if (inEllipse(72f, -42f, 10f, 17f)) return true
    if (inEllipse(-12f, -60f, 21f, 16f)) return true
    if (inEllipse(-36f, -66f, 16f, 7f)) return true
    if (inEllipse(50f, 14f, 12f, 22f)) return true
    if (inEllipse(62f, 18f, 8f, 13f)) return true
    if (inEllipse(54f, -2f, 5f, 4f)) return true
    if (inEllipse(16f, 14f, 17f, 25f)) return true
    if (inEllipse(-10f, 24f, 21f, 14f)) return true
    if (inEllipse(-20f, 46f, 6f, 3.5f)) return true
    if (inEllipse(32f, 53f, 8.5f, 11f)) return true
    if (inEllipse(24f, 45f, 10f, 11f)) return true
    if (inEllipse(39f, 35f, 4.5f, 9f)) return true
    if (inEllipse(52f, 88f, 18f, 48f)) return true
    if (inEllipse(34f, 104f, 14f, 22f)) return true
    if (inEllipse(21f, 79f, 12f, 9f)) return true
    if (inEllipse(14f, 103f, 8f, 8f)) return true
    if (inEllipse(36f, 138f, 6f, 4f)) return true
    if (inEllipse(-25f, 134f, 12f, 19f)) return true
    if (inEllipse(-3f, 118f, 6f, 18f)) return true
    return false
}

private val PRECOMPUTED_GLOBE_DOTS: List<GlobeDot> by lazy {
    val count = 680
    val goldenAngle = PI * (3.0 - sqrt(5.0))
    List(count) { i ->
        val y = 1.0 - (2.0 * (i + 0.5) / count.toDouble())
        val r = sqrt((1.0 - y * y).coerceAtLeast(0.0))
        val theta = goldenAngle * i
        val x = cos(theta) * r
        val z = sin(theta) * r
        val latDeg = (asin(y.coerceIn(-1.0, 1.0)) * 180.0 / PI).toFloat()
        val lngDeg = (atan2(z, x) * 180.0 / PI).toFloat()
        GlobeDot(
            x = x.toFloat(),
            y = y.toFloat(),
            z = z.toFloat(),
            isLand = isApproxLand(latDeg, lngDeg)
        )
    }
}

private fun latLngToUnitVec(latDeg: Float, lngDeg: Float): Triple<Float, Float, Float> {
    val latRad = latDeg * PI / 180.0
    val lngRad = lngDeg * PI / 180.0
    val cosLat = cos(latRad)
    val x = (cosLat * cos(lngRad)).toFloat()
    val y = sin(latRad).toFloat()
    val z = (cosLat * sin(lngRad)).toFloat()
    return Triple(x, y, z)
}

private fun shortestDeltaDeg(fromDeg: Float, toDeg: Float): Float {
    var d = (toDeg - fromDeg) % 360f
    if (d > 180f) d -= 360f
    if (d < -180f) d += 360f
    return d
}

private fun formatGeoCoord(lat: Float, lng: Float): String {
    val latDir = if (lat >= 0f) "N" else "S"
    val lngDir = if (lng >= 0f) "E" else "W"
    return String.format(Locale.US, "%.1f°%s · %.1f°%s", abs(lat), latDir, abs(lng), lngDir)
}

@Composable
private fun GlobeDotCanvas(
    activeCountry: GlobeLanguageCountry,
    countries: List<GlobeLanguageCountry>,
    selectedLangCode: String,
    rotLngValue: Float,
    rotLatValue: Float,
    pinVal: Float,
    rippleProgress: Float,
    targetVec: Triple<Float, Float, Float>,
    accent: Color,
    landInk: Color,
    oceanInk: Color,
    rimInk: Color,
    isDark: Boolean,
    isDome: Boolean,
    sound: Boolean,
    onDragStartGlobe: () -> Unit,
    onDragStepGlobe: (deltaX: Float, deltaY: Float) -> Unit,
    onDragEndGlobe: () -> Unit,
    onDragCancelGlobe: () -> Unit,
    modifier: Modifier = Modifier
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .clipToBounds()
                .pointerInput(countries, selectedLangCode, sound) {
                    detectDragGestures(
                        onDragStart = { onDragStartGlobe() },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            onDragStepGlobe(dragAmount.x, dragAmount.y)
                        },
                        onDragEnd = { onDragEndGlobe() },
                        onDragCancel = { onDragCancelGlobe() }
                    )
                }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics {
                        contentDescription = activeCountry.name
                        role = Role.Image
                    }
            ) {
                val w = size.width
                val h = size.height
                if (w <= 4f || h <= 4f) return@Canvas

                val radius = if (isDome) {
                    minOf(w * 0.45f, h * 0.84f)
                } else {
                    minOf(w, h) * 0.44f
                }
                val cx = w * 0.5f
                val cy = if (isDome) h * 0.96f else h * 0.5f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = if (isDark) 0.14f else 0.10f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = radius * 1.18f
                    ),
                    radius = radius * 1.18f,
                    center = Offset(cx, cy)
                )

                drawCircle(
                    color = rimInk,
                    radius = radius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx())
                )

                val lngRad = rotLngValue * PI / 180.0
                val latRad = rotLatValue * PI / 180.0
                val cosLng = cos(lngRad).toFloat()
                val sinLng = sin(lngRad).toFloat()
                val cosLat = cos(latRad).toFloat()
                val sinLat = sin(latRad).toFloat()

                val safePinVal = pinVal.coerceIn(0f, 1.2f)
                val rippleAngle = rippleProgress * PI.toFloat()
                val rippleActive = rippleProgress > 0.01f && rippleProgress < 1.25f
                val baseDotR = (radius / 58f).coerceIn(1.25.dp.toPx(), 2.3.dp.toPx())

                fun projectPoint(px: Float, py: Float, pz: Float): Triple<Float, Float, Float> {
                    val x1 = -px * sinLng + pz * cosLng
                    val z1 = px * cosLng + pz * sinLng
                    val y2 = py * cosLat - z1 * sinLat
                    val z2 = py * sinLat + z1 * cosLat
                    return Triple(x1, y2, z2)
                }

                val (tx, ty, tz) = targetVec
                for (dot in PRECOMPUTED_GLOBE_DOTS) {
                    val (sx, sy, sz) = projectPoint(dot.x, dot.y, dot.z)
                    if (sz < -0.02f) continue

                    val screenX = cx + sx * radius
                    val screenY = cy - sy * radius
                    if (screenY > h + 4f) continue

                    val depthFade = ((sz + 0.02f) / 1.02f).coerceIn(0f, 1f)
                    val cosAng = (dot.x * tx + dot.y * ty + dot.z * tz).coerceIn(-1f, 1f)
                    val angDist = acos(cosAng)

                    val isTargetCluster = safePinVal > 0.25f && angDist < 0.27f
                    val rippleWave = if (rippleActive) {
                        val d = (angDist - rippleAngle) / 0.19f
                        (exp(-(d * d).toDouble()).toFloat() * (1f - (rippleProgress / 1.25f)).coerceIn(0f, 1f))
                    } else 0f

                    val highlightAmt = when {
                        isTargetCluster -> (0.85f * safePinVal.coerceAtMost(1f)).coerceAtLeast(rippleWave)
                        else -> rippleWave
                    }.coerceIn(0f, 1f)

                    if (dot.isLand || highlightAmt > 0.12f) {
                        val dotColor = lerp(landInk, accent, highlightAmt)
                        val alpha = (0.30f + 0.70f * depthFade).coerceIn(0.18f, 1f)
                        val r = baseDotR * (0.82f + 0.28f * depthFade + 0.35f * highlightAmt)
                        drawCircle(
                            color = dotColor.copy(alpha = alpha),
                            radius = r,
                            center = Offset(screenX, screenY)
                        )
                    } else {
                        val alpha = (0.06f + 0.14f * depthFade)
                        drawCircle(
                            color = oceanInk.copy(alpha = alpha),
                            radius = baseDotR * 0.56f,
                            center = Offset(screenX, screenY)
                        )
                    }
                }

                if (rippleActive) {
                    val (ptx, pty, ptz) = projectPoint(tx, ty, tz)
                    if (ptz > 0.1f) {
                        val pinScreenX = cx + ptx * radius
                        val pinScreenY = cy - pty * radius
                        val ringR = radius * rippleProgress * 0.85f
                        val ringAlpha = ((1f - rippleProgress / 1.25f).coerceIn(0f, 1f)) * 0.42f
                        drawCircle(
                            color = accent.copy(alpha = ringAlpha),
                            radius = ringR,
                            center = Offset(pinScreenX, pinScreenY),
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                    }
                }

                if (safePinVal > 0.04f) {
                    val (ptx, pty, ptz) = projectPoint(tx, ty, tz)
                    if (ptz > 0.05f) {
                        val pinX = cx + ptx * radius
                        val pinY = cy - pty * radius
                        val dropLift = (1f - safePinVal) * 20.dp.toPx()
                        val stemH = 12.dp.toPx() * safePinVal.coerceIn(0f, 1f)
                        val headY = pinY - stemH - dropLift

                        drawCircle(
                            color = accent.copy(alpha = 0.35f * safePinVal.coerceIn(0f, 1f)),
                            radius = 5.5.dp.toPx(),
                            center = Offset(pinX, pinY)
                        )
                        drawCircle(
                            color = accent.copy(alpha = safePinVal.coerceIn(0f, 1f)),
                            radius = 2.4.dp.toPx(),
                            center = Offset(pinX, pinY)
                        )
                        drawLine(
                            color = accent.copy(alpha = safePinVal.coerceIn(0f, 1f)),
                            start = Offset(pinX, pinY),
                            end = Offset(pinX, headY),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = accent.copy(alpha = safePinVal.coerceIn(0f, 1f)),
                            radius = 4.2.dp.toPx(),
                            center = Offset(pinX, headY)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.90f * safePinVal.coerceIn(0f, 1f)),
                            radius = 1.6.dp.toPx(),
                            center = Offset(pinX, headY)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlobeDialOptionPill(
    country: GlobeLanguageCountry,
    isSelected: Boolean,
    isDark: Boolean,
    isEnglishUi: Boolean,
    accent: Color,
    secondaryInk: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val textCol by animateColorAsState(
        targetValue = if (isSelected) BeuiSettingsTokens.primaryInk() else secondaryInk,
        animationSpec = tween(200),
        label = "glb_opt_ink"
    )
    val bgCol by animateColorAsState(
        targetValue = if (isSelected) accent.copy(alpha = if (isDark) 0.16f else 0.12f) else Color.Transparent,
        animationSpec = tween(200),
        label = "glb_opt_bg"
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgCol)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = "[",
            color = if (isSelected) accent else Color.Transparent,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = country.name,
                color = textCol,
                fontSize = 14.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isEnglishUi) country.regionLabelEn else country.regionLabelFa,
                color = if (isSelected) accent else secondaryInk.copy(alpha = 0.72f),
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = "]",
            color = if (isSelected) accent else Color.Transparent,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

@Composable
fun GlobeLanguageDial(
    selectedLangCode: String,
    onSelectLanguage: (String) -> Unit,
    modifier: Modifier = Modifier,
    countries: List<GlobeLanguageCountry> = AMESSAGES_GLOBE_LANGUAGES,
    layout: GlobeDialLayout = GlobeDialLayout.DOME,
    sound: Boolean = true,
    isEnglishUi: Boolean = false
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val isDark = BeuiSettingsTokens.isDark()
    val accent = LocalAppPaletteTokens.current.accent

    val activeIdx = remember(selectedLangCode, countries) {
        countries.indexOfFirst { it.langCode == selectedLangCode }.coerceAtLeast(0)
    }
    val activeCountry = countries[activeIdx]

    val rotLng = remember { Animatable(activeCountry.lng) }
    val rotLat = remember { Animatable(activeCountry.lat) }
    val pinDrop = remember { Animatable(1f) }
    val ripple = remember { Animatable(1.35f) }
    var isDraggingGlobe by remember { mutableStateOf(false) }
    var settleNonce by remember { mutableIntStateOf(0) }
    var lastDragCrossIdx by remember { mutableIntStateOf(activeIdx) }

    LaunchedEffect(activeCountry.code, settleNonce) {
        if (isDraggingGlobe) return@LaunchedEffect
        val targetLng = rotLng.value + shortestDeltaDeg(rotLng.value, activeCountry.lng)
        val targetLat = activeCountry.lat

        pinDrop.snapTo(0f)
        ripple.snapTo(0f)

        val rotJob1 = launch {
            rotLng.animateTo(
                targetValue = targetLng,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 175f)
            )
        }
        val rotJob2 = launch {
            rotLat.animateTo(
                targetValue = targetLat,
                animationSpec = spring(dampingRatio = 0.80f, stiffness = 190f)
            )
        }
        rotJob1.join()
        rotJob2.join()

        if (sound) {
            SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
        }
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        launch {
            pinDrop.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.56f, stiffness = 360f)
            )
        }
        launch {
            ripple.animateTo(
                targetValue = 1.35f,
                animationSpec = tween(durationMillis = 920, easing = FastOutSlowInEasing)
            )
        }
    }

    fun selectIndex(idx: Int) {
        val target = countries[idx.coerceIn(0, countries.lastIndex)]
        if (target.langCode != selectedLangCode) {
            if (sound) SoundEffectsManager.play(context, AmessagesSound.WHEEL_TICK)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSelectLanguage(target.langCode)
        } else {
            settleNonce++
        }
    }

    val landInk = if (isDark) Color(0xFFE5EAF5) else Color(0xFF1F2937)
    val oceanInk = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val rimInk = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)
    val stageBg = if (isDark) Color(0xFF0A0E17) else Color(0xFFF3F6FB)
    val secondaryInk = BeuiSettingsTokens.secondaryInk()

    val targetVec = remember(activeCountry.lat, activeCountry.lng) {
        latLngToUnitVec(activeCountry.lat, activeCountry.lng)
    }

    val onDragStartGlobe: () -> Unit = {
        isDraggingGlobe = true
        lastDragCrossIdx = countries.indexOfFirst { it.langCode == selectedLangCode }.coerceAtLeast(0)
        scope.launch { pinDrop.snapTo(0f) }
    }
    val onDragStepGlobe: (Float, Float) -> Unit = { dx, dy ->
        val speedFactor = (1f + (abs(dx) / 14f).coerceAtMost(2.2f))
        val nextLng = rotLng.value - dx * 0.52f * speedFactor
        val nextLat = (rotLat.value + dy * 0.28f).coerceIn(-65f, 65f)
        scope.launch {
            rotLng.snapTo(nextLng)
            rotLat.snapTo(nextLat)
        }
        val nearest = countries.indices.minByOrNull { idx ->
            abs(shortestDeltaDeg(nextLng, countries[idx].lng))
        } ?: 0
        if (nearest != lastDragCrossIdx) {
            lastDragCrossIdx = nearest
            if (sound) SoundEffectsManager.play(context, AmessagesSound.WHEEL_TICK)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    val onDragEndGlobe: () -> Unit = {
        isDraggingGlobe = false
        SoundEffectsManager.cancelPendingTicks()
        val nearest = countries.indices.minByOrNull { idx ->
            abs(shortestDeltaDeg(rotLng.value, countries[idx].lng))
        } ?: 0
        selectIndex(nearest)
    }
    val onDragCancelGlobe: () -> Unit = {
        isDraggingGlobe = false
        SoundEffectsManager.cancelPendingTicks()
        settleNonce++
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = stageBg,
        border = BorderStroke(
            0.9.dp,
            if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        if (layout == GlobeDialLayout.DOME) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    countries.forEachIndexed { idx, country ->
                        GlobeDialOptionPill(
                            country = country,
                            isSelected = idx == activeIdx,
                            isDark = isDark,
                            isEnglishUi = isEnglishUi,
                            accent = accent,
                            secondaryInk = secondaryInk,
                            onClick = { selectIndex(idx) }
                        )
                    }
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .padding(horizontal = 24.dp)
                ) {
                    val ticks = 21
                    val w = size.width
                    val h = size.height
                    for (i in 0 until ticks) {
                        val frac = i.toFloat() / (ticks - 1).toFloat()
                        val x = frac * w
                        val arch = sin(frac * PI).toFloat()
                        val yBase = h - arch * (h * 0.55f)
                        val isMajor = i == 4 || i == 10 || i == 16
                        val tickH = if (isMajor) 6.dp.toPx() else 3.2.dp.toPx()
                        drawLine(
                            color = if (isMajor) accent.copy(alpha = 0.55f) else oceanInk.copy(alpha = 0.30f),
                            start = Offset(x, yBase),
                            end = Offset(x, yBase - tickH),
                            strokeWidth = if (isMajor) 1.3.dp.toPx() else 0.9.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                GlobeDotCanvas(
                    activeCountry = activeCountry,
                    countries = countries,
                    selectedLangCode = selectedLangCode,
                    rotLngValue = rotLng.value,
                    rotLatValue = rotLat.value,
                    pinVal = pinDrop.value,
                    rippleProgress = ripple.value,
                    targetVec = targetVec,
                    accent = accent,
                    landInk = landInk,
                    oceanInk = oceanInk,
                    rimInk = rimInk,
                    isDark = isDark,
                    isDome = true,
                    sound = sound,
                    onDragStartGlobe = onDragStartGlobe,
                    onDragStepGlobe = onDragStepGlobe,
                    onDragEndGlobe = onDragEndGlobe,
                    onDragCancelGlobe = onDragCancelGlobe,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(142.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDark) Color.White.copy(alpha = 0.03f) else Color.Black.copy(alpha = 0.03f))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${activeCountry.code} · ${formatGeoCoord(activeCountry.lat, activeCountry.lng)}",
                        color = accent,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isEnglishUi) "Drag globe to spin" else "کره را بچرخانید",
                        color = secondaryInk,
                        fontSize = 10.5.sp
                    )
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlobeDotCanvas(
                        activeCountry = activeCountry,
                        countries = countries,
                        selectedLangCode = selectedLangCode,
                        rotLngValue = rotLng.value,
                        rotLatValue = rotLat.value,
                        pinVal = pinDrop.value,
                        rippleProgress = ripple.value,
                        targetVec = targetVec,
                        accent = accent,
                        landInk = landInk,
                        oceanInk = oceanInk,
                        rimInk = rimInk,
                        isDark = isDark,
                        isDome = false,
                        sound = sound,
                        onDragStartGlobe = onDragStartGlobe,
                        onDragStepGlobe = onDragStepGlobe,
                        onDragEndGlobe = onDragEndGlobe,
                        onDragCancelGlobe = onDragCancelGlobe,
                        modifier = Modifier.size(144.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        countries.forEachIndexed { idx, country ->
                            GlobeDialOptionPill(
                                country = country,
                                isSelected = idx == activeIdx,
                                isDark = isDark,
                                isEnglishUi = isEnglishUi,
                                accent = accent,
                                secondaryInk = secondaryInk,
                                onClick = { selectIndex(idx) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDark) Color.White.copy(alpha = 0.03f) else Color.Black.copy(alpha = 0.03f))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${activeCountry.code} · ${formatGeoCoord(activeCountry.lat, activeCountry.lng)}",
                        color = accent,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isEnglishUi) "Drag globe to spin" else "کره را بچرخانید",
                        color = secondaryInk,
                        fontSize = 10.5.sp
                    )
                }
            }
        }
    }
}

@Composable
fun GlobeLanguagePickerDialog(
    currentLanguage: String,
    title: String,
    isEnglish: Boolean,
    soundEnabled: Boolean,
    onDismiss: () -> Unit,
    onConfirmLanguage: (String) -> Unit
) {
    val isDark = BeuiSettingsTokens.isDark()
    val accent = LocalAppPaletteTokens.current.accent
    val onAccent = LocalAppPaletteTokens.current.onAccent

    var pendingLang by remember(currentLanguage) { mutableStateOf(currentLanguage) }
    var dialLayout by remember { mutableStateOf(GlobeDialLayout.DOME) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = BeuiSettingsTokens.cardBg(),
            border = BorderStroke(
                0.9.dp,
                if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
            ),
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Public,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Text(
                            text = title,
                            color = BeuiSettingsTokens.primaryInk(),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f))
                            .border(
                                0.6.dp,
                                if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.07f),
                                CircleShape
                            )
                            .clickable {
                                dialLayout = if (dialLayout == GlobeDialLayout.DOME) GlobeDialLayout.SIDE else GlobeDialLayout.DOME
                            }
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (dialLayout == GlobeDialLayout.DOME) Icons.Default.ViewAgenda else Icons.Default.ViewSidebar,
                            contentDescription = null,
                            tint = BeuiSettingsTokens.secondaryInk(),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (dialLayout == GlobeDialLayout.DOME) {
                                if (isEnglish) "Dome" else "گنبدی"
                            } else {
                                if (isEnglish) "Side" else "کناری"
                            },
                            color = BeuiSettingsTokens.secondaryInk(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                GlobeLanguageDial(
                    selectedLangCode = pendingLang,
                    onSelectLanguage = { pendingLang = it },
                    layout = dialLayout,
                    sound = soundEnabled,
                    isEnglishUi = isEnglish
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = if (isEnglish) "Cancel" else "انصراف",
                            color = BeuiSettingsTokens.secondaryInk(),
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = { onConfirmLanguage(pendingLang) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = onAccent
                        )
                    ) {
                        Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isEnglish) "Apply" else "اعمال زبان",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp
                        )
                    }
                }
            }
        }
    }
}
