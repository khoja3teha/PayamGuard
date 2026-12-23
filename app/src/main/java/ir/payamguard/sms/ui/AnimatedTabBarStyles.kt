package ir.payamguard.sms.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * 6 expressive Tab Bar switching styles (plus classic Magnifying Dock) selectable from Settings:
 * 1. FLIP_3D         – 3D Flip (violet–cyan glowing reverse side)
 * 2. GLOW_TRAIL      – Glow Trail (luminous comet streaking to the new tab)
 * 3. PARTICLE_GATHER – Particle Gather (old icon bursts into particles that reform on the new tab)
 * 4. ELASTIC_STRING  – Elastic String (plucked luminous string above the bar with a riding bead)
 * 5. SEESAW_TILT     – Seesaw Tilt (whole bar tilts in 3D toward the tapped side then springs back)
 * 6. SLOT_REEL       – Slot Reel (tapped slot spins vertically like a reel and lands on its active icon)
 * 7. MAGNIFYING      – Classic Magnifying Dock
 */
enum class HomeTabBarStyle(
    val id: String,
    val titleEn: String,
    val titleFa: String,
    val descEn: String,
    val descFa: String
) {
    FLIP_3D(
        id = "FLIP_3D",
        titleEn = "3D Flip",
        titleFa = "چرخش سه‌بعدی",
        descEn = "The tapped icon flips over in 3D to a glowing violet–cyan side.",
        descFa = "آیکون لمس‌شده به صورت سه‌بعدی می‌چرخد و روی درخشان بنفش-فیروزه‌ای نمایان می‌شود."
    ),
    GLOW_TRAIL(
        id = "GLOW_TRAIL",
        titleEn = "Glow Trail",
        titleFa = "دنباله نوری",
        descEn = "A glowing comet streaks to the new tab, leaving a fading tail of light.",
        descFa = "یک شهاب نوری درخشان به سمت تب جدید حرکت می‌کند و دنباله‌ای محوشونده به جا می‌گذارد."
    ),
    PARTICLE_GATHER(
        id = "PARTICLE_GATHER",
        titleEn = "Particle Gather",
        titleFa = "تجمع ذرات",
        descEn = "The old icon bursts into particles that fly over and form the new icon.",
        descFa = "آیکون قبلی به ذرات نوری تبدیل می‌شود و با پرواز روی تب جدید شکل می‌گیرد."
    ),
    ELASTIC_STRING(
        id = "ELASTIC_STRING",
        titleEn = "Elastic String",
        titleFa = "ریسمان کشسان",
        descEn = "A string over the bar is plucked at the tapped tab. A bead rides it over.",
        descFa = "ریسمان نوری بالای نوار با لمس تب کشیده و مرتعش می‌شود و مهره درخشان روی آن می‌لغزد."
    ),
    SEESAW_TILT(
        id = "SEESAW_TILT",
        titleEn = "Seesaw Tilt",
        titleFa = "الاکلنگ سه‌بعدی",
        descEn = "The whole bar tilts in 3D toward the tapped side, then springs back.",
        descFa = "کل نوار تب به سمت تب لمس‌شده به صورت سه‌بعدی کج می‌شود و فنری برمی‌گردد."
    ),
    SLOT_REEL(
        id = "SLOT_REEL",
        titleEn = "Slot Reel",
        titleFa = "چرخ گردونه",
        descEn = "Each icon is a slot reel: the tapped one spins and lands on its active face.",
        descFa = "هر تب مثل یک گردونه عمودی می‌چرخد و روی آیکون فعال خود قفل می‌شود."
    ),
    MAGNIFYING(
        id = "MAGNIFYING",
        titleEn = "Magnifying Dock",
        titleFa = "داک ذره‌بینی",
        descEn = "Classic glass dock that magnifies icons smoothly under your finger.",
        descFa = "داک شیشه‌ای کلاسیک با افکت بزرگ‌نمایی نرم زیر انگشت."
    );

    companion object {
        fun fromId(raw: String?): HomeTabBarStyle =
            entries.firstOrNull { it.id == raw } ?: FLIP_3D
    }
}

private val VioletGlow = Color(0xFF7C3AED)
private val IndigoGlow = Color(0xFF6366F1)
private val CyanGlow = Color(0xFF38BDF8)
private val IceWhite = Color(0xFFE0F2FE)

@Composable
fun AdaptiveHomeTabBar(
    styleId: String,
    items: List<MagnifyingDockItem>,
    activeKey: String,
    barOpacity: Float = 0.86f,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    when (HomeTabBarStyle.fromId(styleId)) {
        HomeTabBarStyle.MAGNIFYING -> MagnifyingDock(
            items = items,
            activeKey = activeKey,
            onSelect = onSelect,
            barOpacity = barOpacity,
            modifier = modifier
        )
        HomeTabBarStyle.FLIP_3D -> Flip3DTabBar(
            items = items,
            activeKey = activeKey,
            barOpacity = barOpacity,
            onSelect = onSelect,
            modifier = modifier
        )
        HomeTabBarStyle.GLOW_TRAIL -> GlowTrailTabBar(
            items = items,
            activeKey = activeKey,
            barOpacity = barOpacity,
            onSelect = onSelect,
            modifier = modifier
        )
        HomeTabBarStyle.PARTICLE_GATHER -> ParticleGatherTabBar(
            items = items,
            activeKey = activeKey,
            barOpacity = barOpacity,
            onSelect = onSelect,
            modifier = modifier
        )
        HomeTabBarStyle.ELASTIC_STRING -> ElasticStringTabBar(
            items = items,
            activeKey = activeKey,
            barOpacity = barOpacity,
            onSelect = onSelect,
            modifier = modifier
        )
        HomeTabBarStyle.SEESAW_TILT -> SeesawTiltTabBar(
            items = items,
            activeKey = activeKey,
            barOpacity = barOpacity,
            onSelect = onSelect,
            modifier = modifier
        )
        HomeTabBarStyle.SLOT_REEL -> SlotReelTabBar(
            items = items,
            activeKey = activeKey,
            barOpacity = barOpacity,
            onSelect = onSelect,
            modifier = modifier
        )
    }
}

@Composable
private fun rememberTabBarColors(barOpacity: Float): TabBarPalette {
    val tokens = LocalAppPaletteTokens.current
    val alpha = barOpacity.coerceIn(0.62f, 0.98f)
    val glowPrimary = if (tokens.isCustomPalette) tokens.accent else CyanGlow
    val glowSecondary = if (tokens.isCustomPalette) tokens.accentSecondary else VioletGlow
    val glowMid = if (tokens.isCustomPalette) tokens.accent else IndigoGlow
    return if (tokens.isDark) {
        TabBarPalette(
            isDark = true,
            barBg = tokens.tabBarBg.copy(alpha = alpha),
            barBorder = tokens.cardBorder,
            inactiveIcon = tokens.secondaryInk,
            activeIcon = tokens.primaryInk,
            slotFill = tokens.chipBg.copy(alpha = 0.85f),
            activeSlotBorder = glowPrimary.copy(alpha = 0.55f),
            glowPrimary = glowPrimary,
            glowSecondary = glowSecondary,
            glowMid = glowMid
        )
    } else {
        TabBarPalette(
            isDark = false,
            barBg = tokens.tabBarBg.copy(alpha = alpha),
            barBorder = tokens.cardBorder,
            inactiveIcon = tokens.secondaryInk,
            activeIcon = tokens.primaryInk,
            slotFill = tokens.chipBg,
            activeSlotBorder = glowPrimary.copy(alpha = 0.55f),
            glowPrimary = glowPrimary,
            glowSecondary = glowSecondary,
            glowMid = glowMid
        )
    }
}

private data class TabBarPalette(
    val isDark: Boolean,
    val barBg: Color,
    val barBorder: Color,
    val inactiveIcon: Color,
    val activeIcon: Color,
    val slotFill: Color,
    val activeSlotBorder: Color,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val glowMid: Color
)

/* ═══════════════════════════════════════════════════════════════════════════
   1. 3D FLIP — The tapped icon flips over in 3D to a glowing violet–cyan side
   ═══════════════════════════════════════════════════════════════════════════ */
@Composable
private fun Flip3DTabBar(
    items: List<MagnifyingDockItem>,
    activeKey: String,
    barOpacity: Float,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = rememberTabBarColors(barOpacity)
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density

    Box(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .shadow(
                    elevation = if (pal.isDark) 20.dp else 12.dp,
                    shape = RoundedCornerShape(26.dp),
                    ambientColor = Color.Black.copy(alpha = 0.5f),
                    spotColor = pal.glowSecondary.copy(alpha = 0.25f)
                )
                .clip(RoundedCornerShape(26.dp))
                .background(pal.barBg)
                .border(1.dp, pal.barBorder, RoundedCornerShape(26.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val isActive = item.key == activeKey
                val rotY by animateFloatAsState(
                    targetValue = if (isActive) 180f else 0f,
                    animationSpec = spring(dampingRatio = 0.62f, stiffness = 290f),
                    label = "flip3d_rot_${item.key}"
                )
                val showBackFace = rotY > 90f
                val midSpinBoost = sin((rotY.coerceIn(0f, 180f) / 180f) * PI).toFloat()
                val scale = 1f + 0.10f * midSpinBoost

                Box(
                    modifier = Modifier
                        .size(width = 56.dp, height = 46.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(item.key)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    // Ambient violet-cyan glow behind the flipped active tile
                    if (showBackFace) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        pal.glowPrimary.copy(alpha = 0.36f),
                                        pal.glowSecondary.copy(alpha = 0.18f),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = size.maxDimension * 0.72f
                                ),
                                radius = size.maxDimension * 0.72f,
                                center = center
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = 42.dp)
                            .graphicsLayer {
                                rotationY = rotY
                                scaleX = scale
                                scaleY = scale
                                cameraDistance = 12f * density
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .then(
                                if (showBackFace) {
                                    Modifier
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(pal.glowSecondary, pal.glowMid, pal.glowPrimary)
                                            )
                                        )
                                        .border(
                                            1.dp,
                                            Color.White.copy(alpha = 0.36f),
                                            RoundedCornerShape(14.dp)
                                        )
                                } else {
                                    Modifier.background(Color.Transparent)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (showBackFace) Color.White else pal.inactiveIcon,
                            modifier = Modifier
                                .size(24.dp)
                                .graphicsLayer {
                                    // Un-mirror icon on the 180-degree back face
                                    if (showBackFace) scaleX = -1f
                                }
                        )
                    }
                }
            }
        }
    }
}

/* ═══════════════════════════════════════════════════════════════════════════
   2. GLOW TRAIL — A glowing comet streaks to the new tab with a fading tail
   ═══════════════════════════════════════════════════════════════════════════ */
@Composable
private fun GlowTrailTabBar(
    items: List<MagnifyingDockItem>,
    activeKey: String,
    barOpacity: Float,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = rememberTabBarColors(barOpacity)
    val haptic = LocalHapticFeedback.current
    val activeIdx = items.indexOfFirst { it.key == activeKey }.coerceAtLeast(0)

    var barRootLeft by remember { mutableFloatStateOf(0f) }
    val slotCenters = remember { mutableStateMapOf<Int, Float>() }

    var prevIdx by remember { mutableIntStateOf(activeIdx) }
    val travel = remember { Animatable(1f) }

    LaunchedEffect(activeIdx) {
        if (prevIdx != activeIdx) {
            travel.snapTo(0f)
            travel.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
            )
            prevIdx = activeIdx
        }
    }

    Box(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .onGloballyPositioned { barRootLeft = it.positionInRoot().x }
                .shadow(
                    elevation = if (pal.isDark) 20.dp else 12.dp,
                    shape = RoundedCornerShape(26.dp),
                    ambientColor = Color.Black.copy(alpha = 0.5f),
                    spotColor = pal.glowPrimary.copy(alpha = 0.25f)
                )
                .clip(RoundedCornerShape(26.dp))
                .background(pal.barBg)
                .border(1.dp, pal.barBorder, RoundedCornerShape(26.dp))
        ) {
            // Comet streak & ambient landing aura canvas
            Canvas(modifier = Modifier.matchParentSize()) {
                val endX = slotCenters[activeIdx] ?: (size.width / 2f)
                val startX = slotCenters[prevIdx] ?: endX
                val cy = size.height / 2f
                val p = travel.value

                // Settled soft glow & rounded pill at active tab
                val settleAlpha = ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)
                if (settleAlpha > 0.01f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                pal.glowPrimary.copy(alpha = 0.34f * settleAlpha),
                                pal.glowSecondary.copy(alpha = 0.16f * settleAlpha),
                                Color.Transparent
                            ),
                            center = Offset(endX, cy),
                            radius = 30.dp.toPx()
                        ),
                        radius = 30.dp.toPx(),
                        center = Offset(endX, cy)
                    )
                    val boxW = 46.dp.toPx()
                    val boxH = 40.dp.toPx()
                    drawRoundRect(
                        color = pal.glowMid.copy(alpha = 0.24f * settleAlpha),
                        topLeft = Offset(endX - boxW / 2f, cy - boxH / 2f),
                        size = Size(boxW, boxH),
                        cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                    )
                }

                // Active traveling comet streak
                if (p < 0.995f && abs(endX - startX) > 1f) {
                    val headX = startX + (endX - startX) * p
                    val tailP = ((p - 0.34f) / 0.66f).coerceIn(0f, 1f)
                    val tailX = startX + (endX - startX) * (tailP * tailP)
                    val glowStrength = sin(p * PI).toFloat().coerceIn(0f, 1f)

                    val trailBrush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            pal.glowSecondary.copy(alpha = 0.55f * glowStrength),
                            pal.glowPrimary.copy(alpha = 0.92f * glowStrength),
                            IceWhite.copy(alpha = glowStrength)
                        ),
                        start = Offset(tailX, cy),
                        end = Offset(headX, cy)
                    )

                    // Wide outer bloom tail
                    drawLine(
                        brush = trailBrush,
                        start = Offset(tailX, cy),
                        end = Offset(headX, cy),
                        strokeWidth = 14.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // Bright inner streak core
                    drawLine(
                        brush = trailBrush,
                        start = Offset(tailX, cy),
                        end = Offset(headX, cy),
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // Radiant comet head orb
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.95f * glowStrength),
                                pal.glowPrimary.copy(alpha = 0.70f * glowStrength),
                                pal.glowSecondary.copy(alpha = 0.22f * glowStrength),
                                Color.Transparent
                            ),
                            center = Offset(headX, cy),
                            radius = 22.dp.toPx()
                        ),
                        radius = 22.dp.toPx(),
                        center = Offset(headX, cy)
                    )
                }
            }

            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { idx, item ->
                    val isActive = idx == activeIdx
                    val iconTint by animateColorAsState(
                        targetValue = if (isActive) {
                            if (pal.isDark) IceWhite else pal.glowMid
                        } else pal.inactiveIcon,
                        animationSpec = tween(220),
                        label = "glow_tint_$idx"
                    )
                    val scale by animateFloatAsState(
                        targetValue = if (isActive) 1.12f else 1f,
                        animationSpec = spring(dampingRatio = 0.58f, stiffness = 360f),
                        label = "glow_scale_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 56.dp, height = 46.dp)
                            .onGloballyPositioned { coords ->
                                slotCenters[idx] = (coords.positionInRoot().x - barRootLeft) + coords.size.width / 2f
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(item.key)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = iconTint,
                            modifier = Modifier
                                .size(24.dp)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                }
                        )
                    }
                }
            }
        }
    }
}

/* ═══════════════════════════════════════════════════════════════════════════
   3. PARTICLE GATHER — Old icon bursts into particles that form the new icon
   ═══════════════════════════════════════════════════════════════════════════ */
private data class TabParticleSpec(
    val angleRad: Float,
    val burstDist: Float,
    val arcY: Float,
    val delay: Float,
    val radiusDp: Float,
    val isCyan: Boolean
)

private val TabParticleSpecs: List<TabParticleSpec> = List(22) { i ->
    val frac = i / 22f
    val angle = (frac * 2.0 * PI + (i % 3) * 0.25).toFloat()
    val dist = 16f + (i % 5) * 6.5f
    val arc = (if (i % 2 == 0) -1f else 1f) * (10f + (i % 4) * 7f)
    val delay = (i % 6) * 0.045f
    val radius = 1.6f + (i % 3) * 0.85f
    TabParticleSpec(angle, dist, arc, delay, radius, i % 3 != 0)
}

@Composable
private fun ParticleGatherTabBar(
    items: List<MagnifyingDockItem>,
    activeKey: String,
    barOpacity: Float,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = rememberTabBarColors(barOpacity)
    val haptic = LocalHapticFeedback.current
    val activeIdx = items.indexOfFirst { it.key == activeKey }.coerceAtLeast(0)

    var barRootLeft by remember { mutableFloatStateOf(0f) }
    val slotCenters = remember { mutableStateMapOf<Int, Float>() }

    var prevIdx by remember { mutableIntStateOf(activeIdx) }
    val gatherAnim = remember { Animatable(1f) }

    LaunchedEffect(activeIdx) {
        if (prevIdx != activeIdx) {
            gatherAnim.snapTo(0f)
            gatherAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
            )
            prevIdx = activeIdx
        }
    }

    Box(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .onGloballyPositioned { barRootLeft = it.positionInRoot().x }
                .shadow(
                    elevation = if (pal.isDark) 20.dp else 12.dp,
                    shape = RoundedCornerShape(26.dp),
                    ambientColor = Color.Black.copy(alpha = 0.5f),
                    spotColor = pal.glowPrimary.copy(alpha = 0.22f)
                )
                .clip(RoundedCornerShape(26.dp))
                .background(pal.barBg)
                .border(1.dp, pal.barBorder, RoundedCornerShape(26.dp))
        ) {
            // Bursting & converging particles canvas
            Canvas(modifier = Modifier.matchParentSize()) {
                val endX = slotCenters[activeIdx] ?: (size.width / 2f)
                val startX = slotCenters[prevIdx] ?: endX
                val cy = size.height / 2f
                val p = gatherAnim.value

                // Subtle glowing arrival ring
                if (p > 0.65f && p < 0.995f) {
                    val rp = ((p - 0.65f) / 0.35f).coerceIn(0f, 1f)
                    drawCircle(
                        color = pal.glowPrimary.copy(alpha = (1f - rp) * 0.45f),
                        radius = (8.dp.toPx() + rp * 18.dp.toPx()),
                        center = Offset(endX, cy),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }

                // Flying particles
                if (p < 0.995f && abs(endX - startX) > 1f) {
                    for (spec in TabParticleSpecs) {
                        val t = ((p - spec.delay) / (1f - spec.delay)).coerceIn(0f, 1f)
                        if (t <= 0f || t >= 1f) continue

                        val burstX = startX + cos(spec.angleRad) * spec.burstDist
                        val burstY = cy + sin(spec.angleRad) * (spec.burstDist * 0.72f)

                        val px: Float
                        val py: Float
                        if (t < 0.28f) {
                            val bt = t / 0.28f
                            px = startX + (burstX - startX) * bt
                            py = cy + (burstY - cy) * bt
                        } else {
                            val ft = (t - 0.28f) / 0.72f
                            val inv = 1f - ft
                            val ctrlX = (burstX + endX) / 2f
                            val ctrlY = cy + spec.arcY
                            px = inv * inv * burstX + 2f * inv * ft * ctrlX + ft * ft * endX
                            py = inv * inv * burstY + 2f * inv * ft * ctrlY + ft * ft * cy
                        }

                        val alpha = sin(t * PI).toFloat().coerceIn(0f, 1f)
                        val rPx = spec.radiusDp.dp.toPx() * (0.65f + 0.55f * alpha)
                        val baseCol = if (spec.isCyan) pal.glowPrimary else Color.White

                        drawCircle(
                            color = baseCol.copy(alpha = alpha * 0.35f),
                            radius = rPx * 2.3f,
                            center = Offset(px, py)
                        )
                        drawCircle(
                            color = if (spec.isCyan) IceWhite.copy(alpha = alpha) else Color.White.copy(alpha = alpha),
                            radius = rPx,
                            center = Offset(px, py)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { idx, item ->
                    val isActive = idx == activeIdx
                    val isBursting = gatherAnim.value < 0.99f
                    val iconScale = when {
                        isActive && isBursting -> {
                            val formT = ((gatherAnim.value - 0.55f) / 0.45f).coerceIn(0f, 1f)
                            0.65f + 0.45f * formT
                        }
                        isActive -> 1.10f
                        else -> 1f
                    }
                    val iconAlpha = when {
                        isActive && isBursting -> (0.35f + 0.65f * ((gatherAnim.value - 0.45f) / 0.55f).coerceIn(0f, 1f))
                        else -> 1f
                    }
                    val tint by animateColorAsState(
                        targetValue = if (isActive) {
                            if (pal.isDark) Color.White else pal.glowMid
                        } else pal.inactiveIcon,
                        animationSpec = tween(220),
                        label = "particle_tint_$idx"
                    )

                    Box(
                        modifier = Modifier
                            .size(width = 56.dp, height = 46.dp)
                            .onGloballyPositioned { coords ->
                                slotCenters[idx] = (coords.positionInRoot().x - barRootLeft) + coords.size.width / 2f
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(item.key)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = tint,
                            modifier = Modifier
                                .size(24.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                    alpha = iconAlpha
                                }
                        )
                    }
                }
            }
        }
    }
}

/* ═══════════════════════════════════════════════════════════════════════════
   4. ELASTIC STRING — A string over the bar is plucked; a bead rides it over
   ═══════════════════════════════════════════════════════════════════════════ */
@Composable
private fun ElasticStringTabBar(
    items: List<MagnifyingDockItem>,
    activeKey: String,
    barOpacity: Float,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = rememberTabBarColors(barOpacity)
    val haptic = LocalHapticFeedback.current
    val activeIdx = items.indexOfFirst { it.key == activeKey }.coerceAtLeast(0)

    var barRootLeft by remember { mutableFloatStateOf(0f) }
    var barWidthPx by remember { mutableFloatStateOf(0f) }
    val slotCenters = remember { mutableStateMapOf<Int, Float>() }

    val beadX = remember { Animatable(-1f) }
    val pluckPhase = remember { Animatable(1f) }
    var pluckX by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(activeIdx, slotCenters[activeIdx]) {
        val targetX = slotCenters[activeIdx] ?: return@LaunchedEffect
        if (beadX.value < 0f) {
            beadX.snapTo(targetX)
            pluckX = targetX
        } else {
            pluckX = targetX
            launch {
                beadX.animateTo(
                    targetValue = targetX,
                    animationSpec = spring(dampingRatio = 0.62f, stiffness = 310f)
                )
            }
            launch {
                pluckPhase.snapTo(0f)
                pluckPhase.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 720)
                )
            }
        }
    }

    Column(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Elastic luminous string + riding bead right above the bar
        Box(
            modifier = Modifier
                .height(22.dp)
                .fillMaxWidth()
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = if (barWidthPx > 0f) barWidthPx else size.width
                val leftPad = ((size.width - w) / 2f).coerceAtLeast(0f)
                val inset = 22.dp.toPx()
                val startX = leftPad + inset
                val endX = (leftPad + w - inset).coerceAtLeast(startX + 10f)
                val baseY = size.height * 0.54f

                val curPluckX = (leftPad + pluckX).coerceIn(startX, endX)
                val curBeadX = (if (beadX.value >= 0f) leftPad + beadX.value else curPluckX).coerceIn(startX, endX)

                // Damped harmonic pluck oscillation
                val ph = pluckPhase.value
                val amp = if (ph >= 0.99f) 0f else {
                    (sin(ph * 4.5 * PI) * exp(-ph * 3.6)).toFloat() * 14.dp.toPx()
                }

                // Quadratic Bezier control point passes displacement smoothly at pluckX
                val stringPath = Path().apply {
                    moveTo(startX, baseY)
                    quadraticTo(curPluckX, baseY + amp, endX, baseY)
                }

                val stringBrush = Brush.horizontalGradient(
                    colors = listOf(
                        pal.glowSecondary.copy(alpha = 0.45f),
                        pal.glowPrimary.copy(alpha = 0.95f),
                        pal.glowSecondary.copy(alpha = 0.45f)
                    ),
                    startX = startX,
                    endX = endX
                )

                // Outer string glow
                drawPath(
                    path = stringPath,
                    brush = stringBrush,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                    alpha = 0.28f
                )
                // Crisp luminous string
                drawPath(
                    path = stringPath,
                    brush = stringBrush,
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )

                // Evaluate Y on the Bezier curve at bead's horizontal fraction so bead rides the string
                val t = ((curBeadX - startX) / (endX - startX)).coerceIn(0f, 1f)
                val beadY = baseY + 2f * (1f - t) * t * amp

                // Bead outer glow + crisp core
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            pal.glowPrimary.copy(alpha = 0.65f),
                            pal.glowSecondary.copy(alpha = 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(curBeadX, beadY),
                        radius = 12.dp.toPx()
                    ),
                    radius = 12.dp.toPx(),
                    center = Offset(curBeadX, beadY)
                )
                drawCircle(
                    color = IceWhite,
                    radius = 4.2.dp.toPx(),
                    center = Offset(curBeadX, beadY)
                )
            }
        }

        // Pill bar underneath the string
        Row(
            modifier = Modifier
                .onGloballyPositioned { coords ->
                    barRootLeft = coords.positionInRoot().x
                    barWidthPx = coords.size.width.toFloat()
                }
                .shadow(
                    elevation = if (pal.isDark) 20.dp else 12.dp,
                    shape = RoundedCornerShape(26.dp),
                    ambientColor = Color.Black.copy(alpha = 0.5f),
                    spotColor = pal.glowPrimary.copy(alpha = 0.22f)
                )
                .clip(RoundedCornerShape(26.dp))
                .background(pal.barBg)
                .border(1.dp, pal.barBorder, RoundedCornerShape(26.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, item ->
                val isActive = idx == activeIdx
                val tint by animateColorAsState(
                    targetValue = if (isActive) {
                        if (pal.isDark) Color.White else pal.glowMid
                    } else pal.inactiveIcon,
                    animationSpec = tween(200),
                    label = "string_tint_$idx"
                )
                val scale by animateFloatAsState(
                    targetValue = if (isActive) 1.12f else 1f,
                    animationSpec = spring(dampingRatio = 0.56f, stiffness = 360f),
                    label = "string_scale_$idx"
                )
                Box(
                    modifier = Modifier
                        .size(width = 56.dp, height = 46.dp)
                        .onGloballyPositioned { coords ->
                            slotCenters[idx] = (coords.positionInRoot().x - barRootLeft) + coords.size.width / 2f
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(item.key)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = tint,
                        modifier = Modifier
                            .size(24.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                    )
                }
            }
        }
    }
}

/* ═══════════════════════════════════════════════════════════════════════════
   5. SEESAW TILT — Whole bar tilts in 3D toward tapped side then springs back
   ═══════════════════════════════════════════════════════════════════════════ */
@Composable
private fun SeesawTiltTabBar(
    items: List<MagnifyingDockItem>,
    activeKey: String,
    barOpacity: Float,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = rememberTabBarColors(barOpacity)
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val activeIdx = items.indexOfFirst { it.key == activeKey }.coerceAtLeast(0)

    var barRootLeft by remember { mutableFloatStateOf(0f) }
    var barWidthPx by remember { mutableFloatStateOf(1f) }
    val slotCenters = remember { mutableStateMapOf<Int, Float>() }

    val tiltImpulse = remember { Animatable(0f) }
    val pressDip = remember { Animatable(0f) }

    fun triggerTiltForIndex(idx: Int) {
        val center = slotCenters[idx] ?: (barWidthPx / 2f)
        // Physical side in -1f (left) .. +1f (right) — works accurately in both RTL and LTR
        val sideFactor = (((center / barWidthPx.coerceAtLeast(1f)) - 0.5f) * 2f).coerceIn(-1f, 1f)
        scope.launch {
            tiltImpulse.snapTo(sideFactor)
            tiltImpulse.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.36f, stiffness = 220f)
            )
        }
        scope.launch {
            pressDip.snapTo(1f)
            pressDip.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.50f, stiffness = 320f)
            )
        }
    }

    Box(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .onGloballyPositioned { coords ->
                    barRootLeft = coords.positionInRoot().x
                    barWidthPx = coords.size.width.toFloat().coerceAtLeast(1f)
                }
                .graphicsLayer {
                    rotationZ = tiltImpulse.value * 5.8f
                    rotationY = tiltImpulse.value * 11f
                    rotationX = -pressDip.value * 7f
                    cameraDistance = 14f * density
                }
                .shadow(
                    elevation = if (pal.isDark) 20.dp else 12.dp,
                    shape = RoundedCornerShape(26.dp),
                    ambientColor = Color.Black.copy(alpha = 0.5f),
                    spotColor = pal.glowMid.copy(alpha = 0.24f)
                )
                .clip(RoundedCornerShape(26.dp))
                .background(pal.barBg)
                .border(1.dp, pal.barBorder, RoundedCornerShape(26.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, item ->
                val isActive = idx == activeIdx
                val pillAlpha by animateFloatAsState(
                    targetValue = if (isActive) 1f else 0f,
                    animationSpec = tween(220),
                    label = "seesaw_pill_$idx"
                )
                val tint by animateColorAsState(
                    targetValue = if (isActive) {
                        if (pal.isDark) Color.White else pal.glowMid
                    } else pal.inactiveIcon,
                    animationSpec = tween(200),
                    label = "seesaw_tint_$idx"
                )

                Box(
                    modifier = Modifier
                        .size(width = 56.dp, height = 46.dp)
                        .onGloballyPositioned { coords ->
                            slotCenters[idx] = (coords.positionInRoot().x - barRootLeft) + coords.size.width / 2f
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (pillAlpha > 0.01f) pal.slotFill.copy(alpha = pal.slotFill.alpha * pillAlpha)
                            else Color.Transparent
                        )
                        .border(
                            width = if (isActive) 1.dp else 0.dp,
                            color = if (isActive) pal.activeSlotBorder else Color.Transparent,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            triggerTiltForIndex(idx)
                            onSelect(item.key)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = tint,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

/* ═══════════════════════════════════════════════════════════════════════════
   6. SLOT REEL — Each icon is a vertical slot reel spinning onto its face
   ═══════════════════════════════════════════════════════════════════════════ */
@Composable
private fun SlotReelTabBar(
    items: List<MagnifyingDockItem>,
    activeKey: String,
    barOpacity: Float,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = rememberTabBarColors(barOpacity)
    val haptic = LocalHapticFeedback.current
    val localDensity = LocalDensity.current
    val densityFactor = localDensity.density
    val slotHeightPx = with(localDensity) { 44.dp.toPx() }
    val activeIdx = items.indexOfFirst { it.key == activeKey }.coerceAtLeast(0)

    Box(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .shadow(
                    elevation = if (pal.isDark) 20.dp else 12.dp,
                    shape = RoundedCornerShape(26.dp),
                    ambientColor = Color.Black.copy(alpha = 0.5f),
                    spotColor = pal.glowPrimary.copy(alpha = 0.22f)
                )
                .clip(RoundedCornerShape(26.dp))
                .background(pal.barBg)
                .border(1.dp, pal.barBorder, RoundedCornerShape(26.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, item ->
                val isActive = idx == activeIdx
                val spinAnim = remember(item.key) { Animatable(1f) }

                LaunchedEffect(isActive) {
                    if (isActive) {
                        spinAnim.snapTo(0f)
                        spinAnim.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.62f,
                                stiffness = 210f
                            )
                        )
                    }
                }

                // Reel icons sequence: 3 passing faces + final active face
                val reelIcons = remember(items, idx) {
                    listOf(
                        items[(idx + 1) % items.size].icon,
                        items[(idx + 2) % items.size].icon,
                        items[(idx + 3) % items.size].icon,
                        item.icon
                    )
                }

                val tint by animateColorAsState(
                    targetValue = if (isActive) {
                        if (pal.isDark) Color.White else pal.glowMid
                    } else pal.inactiveIcon,
                    animationSpec = tween(220),
                    label = "reel_tint_$idx"
                )

                Box(
                    modifier = Modifier
                        .size(width = 56.dp, height = 46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isActive) pal.slotFill else Color.Transparent
                        )
                        .border(
                            width = if (isActive) 1.dp else 0.7.dp,
                            color = if (isActive) pal.activeSlotBorder else pal.barBorder.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clipToBounds()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(item.key)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isActive && spinAnim.value < 0.995f) {
                        val travelSlots = 3f
                        val currentPos = spinAnim.value * travelSlots
                        reelIcons.forEachIndexed { rIdx, iconVec ->
                            val deltaSlots = rIdx - currentPos
                            if (abs(deltaSlots) < 1.25f) {
                                val alphaVal = (1f - abs(deltaSlots)).coerceIn(0f, 1f)
                                Icon(
                                    imageVector = iconVec,
                                    contentDescription = if (rIdx == 3) item.label else null,
                                    tint = if (rIdx == 3) tint else pal.glowPrimary.copy(alpha = 0.75f),
                                    modifier = Modifier
                                        .size(24.dp)
                                        .graphicsLayer {
                                            translationY = deltaSlots * slotHeightPx * 0.85f
                                            rotationX = -deltaSlots * 48f
                                            alpha = alphaVal
                                            cameraDistance = 10f * densityFactor
                                        }
                                )
                            }
                        }
                    } else {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = tint,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // Subtle top & bottom reel barrel shadows
                    if (isActive) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Black.copy(alpha = if (pal.isDark) 0.28f else 0.08f),
                                        0.24f to Color.Transparent,
                                        0.76f to Color.Transparent,
                                        1.0f to Color.Black.copy(alpha = if (pal.isDark) 0.28f else 0.08f)
                                    )
                                )
                        )
                    }
                }
            }
        }
    }
}
