package ir.payamguard.sms.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.sharp.Archive
import androidx.compose.material.icons.sharp.Block
import androidx.compose.material.icons.sharp.Inbox
import androidx.compose.material.icons.sharp.MarkEmailUnread
import androidx.compose.material.icons.sharp.Star
import androidx.compose.material.icons.twotone.Archive
import androidx.compose.material.icons.twotone.Block
import androidx.compose.material.icons.twotone.Inbox
import androidx.compose.material.icons.twotone.MarkEmailUnread
import androidx.compose.material.icons.twotone.Star
import androidx.compose.material3.Icon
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
 * Floating Detached (03) Capsule Tab Bar Template powering all 7 selectable switching styles.
 */
enum class HomeTabBarStyle(
    val id: String,
    val titleEn: String,
    val titleFa: String,
    val descEn: String,
    val descFa: String
) {
    MINIMAL_PILL(
        id = "MINIMAL_PILL", titleEn = "Minimal Pill", titleFa = "مینیمال شناور (اینستاگرامی)",
        descEn = "Ultra-clean single-row floating capsule with soft gliding pill & crisp active/inactive icons.",
        descFa = "کپسول تک‌ردیفه فوق‌مینیمال و خلوت مشابه اینستاگرام با پس‌زمینه لغزنده نرم و نقطه خوانده‌نشده زنده."
    ),
    GLASS_DUAL_DOCK(
        id = "GLASS_DUAL_DOCK", titleEn = "Glass Dual Dock", titleFa = "داک شیشه‌ای دوردیفه",
        descEn = "Frosted two-row dock with sliding pill, New Message action & Sun/Moon theme switch.",
        descFa = "داک شیشه‌ای دوردیفه با کپسول لغزنده، دکمه پیام جدید، سوییچ تم خورشید/ماه و جمع‌شدن هوشمند حین اسکرول."
    ),
    FLIP_3D(
        id = "FLIP_3D", titleEn = "3D Flip", titleFa = "چرخش سه‌بعدی",
        descEn = "The tapped icon flips over in 3D to a glowing violet–cyan side.",
        descFa = "آیکون لمس‌شده به صورت سه‌بعدی می‌چرخد و روی درخشان بنفش-فیروزه‌ای نمایان می‌شود."
    ),
    GLOW_TRAIL(
        id = "GLOW_TRAIL", titleEn = "Glow Trail", titleFa = "دنباله نوری",
        descEn = "A glowing comet streaks to the new tab, leaving a fading tail of light.",
        descFa = "یک شهاب نوری درخشان به سمت تب جدید حرکت می‌کند و دنباله‌ای محوشونده به جا می‌گذارد."
    ),
    PARTICLE_GATHER(
        id = "PARTICLE_GATHER", titleEn = "Particle Gather", titleFa = "تجمع ذرات",
        descEn = "The old icon bursts into particles that fly over and form the new icon.",
        descFa = "آیکون قبلی به ذرات نوری تبدیل می‌شود و با پرواز روی تب جدید شکل می‌گیرد."
    ),
    ELASTIC_STRING(
        id = "ELASTIC_STRING", titleEn = "Elastic String", titleFa = "ریسمان کشسان",
        descEn = "A string over the bar is plucked at the tapped tab. A bead rides it over.",
        descFa = "ریسمان نوری بالای نوار با لمس تب کشیده و مرتعش می‌شود و مهره درخشان روی آن می‌لغزد."
    ),
    SEESAW_TILT(
        id = "SEESAW_TILT", titleEn = "Seesaw Tilt", titleFa = "الاکلنگ سه‌بعدی",
        descEn = "The whole bar tilts in 3D toward the tapped side, then springs back.",
        descFa = "کل نوار تب به سمت تب لمس‌شده به صورت سه‌بعدی کج می‌شود و فنری برمی‌گردد."
    ),
    SLOT_REEL(
        id = "SLOT_REEL", titleEn = "Slot Reel", titleFa = "چرخ گردونه",
        descEn = "Each icon is a slot reel: the tapped one spins and lands on its active face.",
        descFa = "هر تب مثل یک گردونه عمودی می‌چرخد و روی آیکون فعال خود قفل می‌شود."
    ),
    MAGNIFYING(
        id = "MAGNIFYING", titleEn = "Magnifying Dock", titleFa = "داک ذره‌بینی",
        descEn = "Floating detached glass dock that magnifies icons smoothly under your finger.",
        descFa = "داک شیشه‌ای شناور با افکت بزرگ‌نمایی نرم زیر انگشت."
    );

    companion object {
        fun fromId(raw: String?): HomeTabBarStyle =
            entries.firstOrNull { it.id == raw } ?: MINIMAL_PILL
    }
}


enum class HomeTabBarIconPack(
    val id: String,
    val titleEn: String,
    val titleFa: String,
    val descEn: String,
    val descFa: String
) {
    ADAPTIVE_MINIMAL("ADAPTIVE_MINIMAL", "Minimal Adaptive", "مینیمال هوشمند (اینستاگرامی)", "Crisp thin outline when inactive, bold solid fill when active", "آیکون خطی ظریف در حالت عادی و توپر واضح در حالت فعال (مشابه اینستاگرام)"),
    BLUEPRINT("BLUEPRINT", "Blueprint", "بلوپرینت فنی", "24×24 technical drafting keylines, diagonals & crisp 1px vectors", "طراحی فنی ۲۴×۲۴ با خطوط راهنما، دایره کلید و بردار ظریف (beUI Blueprint)"),
    METALLIC_GLASS("METALLIC_GLASS", "Metallic Glass", "شیشه متالیک", "Brushed metallic specular bevel with diagonal glass sheen", "حاشیه فلزی براق همراه با درخشش مورب شیشه‌ای"),
    GLASS("GLASS", "Glass", "شیشه‌ای مات", "Frosted translucent glass layers with soft top-left specular rim", "لایه‌های شیشه‌ای نیمه‌شفاف با انعکاس نور بالا-چپ"),
    DITHER("DITHER", "Dither", "دیتر پیکسلی", "Retro ordered halftone dot-matrix shading inside crisp silhouettes", "سایه‌زنی نقطه‌ای/پیکسلی کلاسیک داخل خطوط تمیز آیکون"),
    OUTLINE("OUTLINE", "Outline", "خطی مینیمال", "Pure geometric uniform stroke icons on the beUI 24×24 grid", "آیکون‌های خطی هندسی با ضخامت یکدست و مینیمال"),
    SOLID("SOLID", "Solid", "توپر خالص", "High-contrast filled silhouettes with crisp negative-space cuts", "آیکون‌های توپر با کنتراست بالا و برش‌های داخلی دقیق"),
    DUOTONE("DUOTONE", "Duotone", "دورنگ", "Soft translucent tinted body paired with crisp foreground strokes", "پس‌زمینه نیمه‌شفاف هماهنگ با خطوط اصلی پررنگ"),
    STICKER("STICKER", "Sticker", "استیکر", "Die-cut white vinyl outline with vibrant category fills", "استایل برچسب با حاشیه سفید ضخیم و رنگ‌بندی زنده"),
    CLAY("CLAY", "Clay", "خمیری سه‌بعدی", "Soft inflated 3D claymorphic volume with pillow highlights", "حجم سه‌بعدی نرم و خمیری با نورپردازی لطیف");

    companion object {
        fun fromId(raw: String?): HomeTabBarIconPack = when (raw) {
            "ROUNDED", "OUTLINED" -> OUTLINE
            "FILLED" -> SOLID
            "TWO_TONE" -> DUOTONE
            "SHARP" -> BLUEPRINT
            else -> entries.firstOrNull { it.id == raw } ?: ADAPTIVE_MINIMAL
        }
    }
}

fun buildHomeTabBarItems(
    iconPackId: String,
    isEnglish: Boolean
): List<MagnifyingDockItem> {
    val pack = HomeTabBarIconPack.fromId(iconPackId)
    val labelAll = if (isEnglish) "All" else "همه"
    val labelUnread = if (isEnglish) "Unread" else "خوانده‌نشده"
    val labelStarred = if (isEnglish) "Starred" else "ستاره‌دار"
    val labelSpam = if (isEnglish) "Spam" else "اسپم"
    val labelArchive = if (isEnglish) "Archive" else "آرشیو"
    return listOf(
        MagnifyingDockItem("ALL", labelAll, Icons.Rounded.Inbox, pack.id),
        MagnifyingDockItem("UNREAD", labelUnread, Icons.Rounded.MarkEmailUnread, pack.id),
        MagnifyingDockItem("STARRED", labelStarred, Icons.Rounded.Star, pack.id),
        MagnifyingDockItem("SPAM", labelSpam, Icons.Rounded.Block, pack.id),
        MagnifyingDockItem("ARCHIVE", labelArchive, Icons.Rounded.Archive, pack.id)
    )
}

private val VioletGlow = Color(0xFF7C3AED)
private val IndigoGlow = Color(0xFF6366F1)
private val CyanGlow = Color(0xFF38BDF8)
private val IceWhite = Color(0xFFE0F2FE)
private val FloatingCapsuleShape = RoundedCornerShape(34.dp)

@Composable
fun AdaptiveHomeTabBar(
    styleId: String,
    items: List<MagnifyingDockItem>,
    activeKey: String,
    barOpacity: Float = 0.86f,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = false,
    isEnglish: Boolean = false,
    isCollapsed: Boolean = false,
    monochromeGlass: Boolean = true,
    hasUnreadBadge: Boolean = false,
    onNewMessage: () -> Unit = {},
    onToggleTheme: () -> Unit = {},
    composeButtonModifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    when (HomeTabBarStyle.fromId(styleId)) {
        HomeTabBarStyle.MINIMAL_PILL -> MinimalPillTabBar(
            items = items,
            activeKey = activeKey,
            isDarkTheme = isDarkTheme,
            barOpacity = barOpacity,
            hasUnreadBadge = hasUnreadBadge,
            onSelect = onSelect,
            modifier = modifier
        )
        HomeTabBarStyle.GLASS_DUAL_DOCK -> GlassDualDockTabBar(
            items = items,
            activeKey = activeKey,
            isDarkTheme = isDarkTheme,
            isEnglish = isEnglish,
            barOpacity = barOpacity,
            isCollapsed = isCollapsed,
            monochromeStyle = monochromeGlass,
            onSelect = onSelect,
            onNewMessage = onNewMessage,
            onToggleTheme = onToggleTheme,
            composeButtonModifier = composeButtonModifier,
            modifier = modifier
        )
        HomeTabBarStyle.MAGNIFYING -> MagnifyingDock(items, activeKey, onSelect, barOpacity = barOpacity, modifier = modifier)
        HomeTabBarStyle.FLIP_3D -> Flip3DTabBar(items, activeKey, barOpacity, onSelect, modifier)
        HomeTabBarStyle.GLOW_TRAIL -> GlowTrailTabBar(items, activeKey, barOpacity, onSelect, modifier)
        HomeTabBarStyle.PARTICLE_GATHER -> ParticleGatherTabBar(items, activeKey, barOpacity, onSelect, modifier)
        HomeTabBarStyle.ELASTIC_STRING -> ElasticStringTabBar(items, activeKey, barOpacity, onSelect, modifier)
        HomeTabBarStyle.SEESAW_TILT -> SeesawTiltTabBar(items, activeKey, barOpacity, onSelect, modifier)
        HomeTabBarStyle.SLOT_REEL -> SlotReelTabBar(items, activeKey, barOpacity, onSelect, modifier)
    }
}

@Composable
private fun rememberTabBarColors(barOpacity: Float): TabBarPalette {
    val tokens = LocalAppPaletteTokens.current
    val alpha = barOpacity.coerceIn(0.68f, 0.98f)
    val glowPrimary = if (tokens.isCustomPalette) tokens.accent else CyanGlow
    val glowSecondary = if (tokens.isCustomPalette) tokens.accentSecondary else VioletGlow
    val glowMid = if (tokens.isCustomPalette) tokens.accent else IndigoGlow
    val activeAccent = if (tokens.isCustomPalette) tokens.accent else if (tokens.isDark) Color(0xFFA78BFA) else VioletGlow
    return if (tokens.isDark) {
        TabBarPalette(
            isDark = true, barBg = tokens.tabBarBg.copy(alpha = alpha), barBorder = Color.White.copy(alpha = 0.12f),
            inactiveIcon = tokens.secondaryInk.copy(alpha = 0.88f), activeIcon = activeAccent,
            slotFill = tokens.chipBg.copy(alpha = 0.85f), activeSlotBorder = activeAccent.copy(alpha = 0.55f),
            glowPrimary = glowPrimary, glowSecondary = glowSecondary, glowMid = glowMid,
            centerGradStart = if (tokens.isCustomPalette) tokens.accent else VioletGlow,
            centerGradEnd = if (tokens.isCustomPalette) tokens.accentSecondary else IndigoGlow
        )
    } else {
        TabBarPalette(
            isDark = false, barBg = tokens.tabBarBg.copy(alpha = alpha), barBorder = Color.Black.copy(alpha = 0.07f),
            inactiveIcon = Color(0xFF6B7280), activeIcon = activeAccent,
            slotFill = activeAccent.copy(alpha = 0.11f), activeSlotBorder = activeAccent.copy(alpha = 0.40f),
            glowPrimary = glowPrimary, glowSecondary = glowSecondary, glowMid = glowMid,
            centerGradStart = if (tokens.isCustomPalette) tokens.accent else VioletGlow,
            centerGradEnd = if (tokens.isCustomPalette) tokens.accentSecondary else IndigoGlow
        )
    }
}

private data class TabBarPalette(
    val isDark: Boolean, val barBg: Color, val barBorder: Color, val inactiveIcon: Color, val activeIcon: Color,
    val slotFill: Color, val activeSlotBorder: Color, val glowPrimary: Color, val glowSecondary: Color, val glowMid: Color,
    val centerGradStart: Color, val centerGradEnd: Color
)

@Composable
private fun DetachedTabLabel(text: String, isActive: Boolean, pal: TabBarPalette) {
    val labelCol by animateColorAsState(if (isActive) pal.activeIcon else pal.inactiveIcon, tween(200), label = "detached_tab_lbl_$text")
    Text(
        text = text, color = labelCol, fontSize = 10.sp, lineHeight = 12.sp,
        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
    )
}

@Composable
private fun CenterDetachedHubCircle(
    isActive: Boolean, pal: TabBarPalette, modifier: Modifier = Modifier, content: @Composable () -> Unit
) {
    val hubScale by animateFloatAsState(if (isActive) 1.07f else 1f, spring(dampingRatio = 0.58f, stiffness = 360f), label = "center_hub_scale")
    Box(
        modifier = modifier
            .size(38.dp)
            .graphicsLayer { scaleX = hubScale; scaleY = hubScale }
            .shadow(if (isActive) 10.dp else 6.dp, CircleShape, ambientColor = pal.centerGradStart.copy(alpha = 0.55f), spotColor = pal.centerGradStart.copy(alpha = 0.65f))
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(pal.centerGradStart, pal.centerGradEnd)))
            .border(if (isActive) 1.4.dp else 0.8.dp, Color.White.copy(alpha = if (isActive) 0.55f else 0.24f), CircleShape),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun Flip3DTabBar(
    items: List<MagnifyingDockItem>, activeKey: String, barOpacity: Float, onSelect: (String) -> Unit, modifier: Modifier = Modifier
) {
    val pal = rememberTabBarColors(barOpacity)
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    val centerIdx = items.size / 2

    Box(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(if (pal.isDark) 22.dp else 16.dp, FloatingCapsuleShape, ambientColor = Color.Black.copy(alpha = if (pal.isDark) 0.55f else 0.22f), spotColor = pal.glowSecondary.copy(alpha = 0.28f))
                .clip(FloatingCapsuleShape)
                .background(pal.barBg)
                .border(1.dp, pal.barBorder, FloatingCapsuleShape)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, item ->
                val isActive = item.key == activeKey
                val isCenter = idx == centerIdx
                val rotY by animateFloatAsState(if (isActive) 180f else 0f, spring(dampingRatio = 0.62f, stiffness = 290f), label = "flip3d_rot_${item.key}")
                val showBackFace = rotY > 90f
                val midSpinBoost = sin((rotY.coerceIn(0f, 180f) / 180f) * PI).toFloat()
                val scale = 1f + 0.10f * midSpinBoost

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(remember { MutableInteractionSource() }, null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(item.key)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(modifier = Modifier.size(width = 44.dp, height = 36.dp), contentAlignment = Alignment.Center) {
                        if (showBackFace) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawCircle(
                                    brush = Brush.radialGradient(listOf(pal.glowPrimary.copy(alpha = 0.34f), pal.glowSecondary.copy(alpha = 0.16f), Color.Transparent), center, size.maxDimension * 0.72f),
                                    radius = size.maxDimension * 0.72f, center = center
                                )
                            }
                        }
                        val tileShape = if (isCenter) CircleShape else RoundedCornerShape(13.dp)
                        val tileSizeMod = if (isCenter) Modifier.size(38.dp) else Modifier.size(width = 40.dp, height = 34.dp)
                        Box(
                            modifier = tileSizeMod
                                .graphicsLayer { rotationY = rotY; scaleX = scale; scaleY = scale; cameraDistance = 12f * density }
                                .clip(tileShape)
                                .then(
                                    when {
                                        showBackFace -> Modifier.background(Brush.linearGradient(listOf(pal.glowSecondary, pal.glowMid, pal.glowPrimary))).border(1.dp, Color.White.copy(alpha = 0.40f), tileShape)
                                        isCenter -> Modifier.background(Brush.linearGradient(listOf(pal.centerGradStart, pal.centerGradEnd))).border(0.8.dp, Color.White.copy(alpha = 0.24f), tileShape)
                                        else -> Modifier.background(Color.Transparent)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            BeuiTabBarGlyph(
                                item = item,
                                tint = if (showBackFace || isCenter) Color.White else pal.inactiveIcon,
                                isSelected = isActive || showBackFace,
                                modifier = Modifier.size(22.dp).graphicsLayer { if (showBackFace) scaleX = -1f }
                            )
                        }
                    }
                    DetachedTabLabel(text = item.label, isActive = isActive, pal = pal)
                }
            }
        }
    }
}

@Composable
private fun GlowTrailTabBar(
    items: List<MagnifyingDockItem>, activeKey: String, barOpacity: Float, onSelect: (String) -> Unit, modifier: Modifier = Modifier
) {
    val pal = rememberTabBarColors(barOpacity)
    val haptic = LocalHapticFeedback.current
    val activeIdx = items.indexOfFirst { it.key == activeKey }.coerceAtLeast(0)
    val centerIdx = items.size / 2
    var barRootLeft by remember { mutableFloatStateOf(0f) }
    val slotCenters = remember { mutableStateMapOf<Int, Float>() }
    var prevIdx by remember { mutableIntStateOf(activeIdx) }
    val travel = remember { Animatable(1f) }

    LaunchedEffect(activeIdx) {
        if (prevIdx != activeIdx) {
            travel.snapTo(0f)
            travel.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
            prevIdx = activeIdx
        }
    }

    Box(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { barRootLeft = it.positionInRoot().x }
                .shadow(if (pal.isDark) 22.dp else 16.dp, FloatingCapsuleShape, ambientColor = Color.Black.copy(alpha = if (pal.isDark) 0.55f else 0.22f), spotColor = pal.glowPrimary.copy(alpha = 0.26f))
                .clip(FloatingCapsuleShape)
                .background(pal.barBg)
                .border(1.dp, pal.barBorder, FloatingCapsuleShape)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val endX = slotCenters[activeIdx] ?: (size.width / 2f)
                val startX = slotCenters[prevIdx] ?: endX
                val cy = size.height * 0.42f
                val p = travel.value
                val settleAlpha = ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)
                if (settleAlpha > 0.01f) {
                    drawCircle(Brush.radialGradient(listOf(pal.glowPrimary.copy(alpha = 0.30f * settleAlpha), pal.glowSecondary.copy(alpha = 0.14f * settleAlpha), Color.Transparent), Offset(endX, cy), 28.dp.toPx()), 28.dp.toPx(), Offset(endX, cy))
                    if (activeIdx != centerIdx) {
                        val boxW = 42.dp.toPx(); val boxH = 34.dp.toPx()
                        drawRoundRect(pal.glowMid.copy(alpha = 0.18f * settleAlpha), Offset(endX - boxW / 2f, cy - boxH / 2f), Size(boxW, boxH), CornerRadius(14.dp.toPx(), 14.dp.toPx()))
                    }
                }
                if (p < 0.995f && abs(endX - startX) > 1f) {
                    val headX = startX + (endX - startX) * p
                    val tailP = ((p - 0.34f) / 0.66f).coerceIn(0f, 1f)
                    val tailX = startX + (endX - startX) * (tailP * tailP)
                    val glowStrength = sin(p * PI).toFloat().coerceIn(0f, 1f)
                    val trailBrush = Brush.linearGradient(listOf(Color.Transparent, pal.glowSecondary.copy(alpha = 0.55f * glowStrength), pal.glowPrimary.copy(alpha = 0.92f * glowStrength), IceWhite.copy(alpha = glowStrength)), Offset(tailX, cy), Offset(headX, cy))
                    drawLine(trailBrush, Offset(tailX, cy), Offset(headX, cy), 12.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(trailBrush, Offset(tailX, cy), Offset(headX, cy), 3.8.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.95f * glowStrength), pal.glowPrimary.copy(alpha = 0.70f * glowStrength), pal.glowSecondary.copy(alpha = 0.22f * glowStrength), Color.Transparent), Offset(headX, cy), 20.dp.toPx()), 20.dp.toPx(), Offset(headX, cy))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { idx, item ->
                    val isActive = idx == activeIdx
                    val isCenter = idx == centerIdx
                    val iconTint by animateColorAsState(if (isCenter) Color.White else if (isActive) pal.activeIcon else pal.inactiveIcon, tween(220), label = "glow_tint_$idx")
                    val scale by animateFloatAsState(if (isActive) 1.12f else 1f, spring(dampingRatio = 0.58f, stiffness = 360f), label = "glow_scale_$idx")
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .onGloballyPositioned { coords -> slotCenters[idx] = (coords.positionInRoot().x - barRootLeft) + coords.size.width / 2f }
                            .clickable(remember { MutableInteractionSource() }, null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(item.key)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                            if (isCenter) {
                                CenterDetachedHubCircle(isActive = isActive, pal = pal) {
                                    BeuiTabBarGlyph(item = item, tint = Color.White, isSelected = isActive, modifier = Modifier.size(22.dp))
                                }
                            } else {
                                BeuiTabBarGlyph(item = item, tint = iconTint, isSelected = isActive, modifier = Modifier.size(22.dp).graphicsLayer { scaleX = scale; scaleY = scale })
                            }
                        }
                        DetachedTabLabel(text = item.label, isActive = isActive, pal = pal)
                    }
                }
            }
        }
    }
}

private data class TabParticleSpec(
    val angleRad: Float, val burstDist: Float, val arcY: Float, val delay: Float, val radiusDp: Float, val isCyan: Boolean
)

private val TabParticleSpecs: List<TabParticleSpec> = List(22) { i ->
    val frac = i / 22f
    TabParticleSpec((frac * 2.0 * PI + (i % 3) * 0.25).toFloat(), 16f + (i % 5) * 6.5f, (if (i % 2 == 0) -1f else 1f) * (10f + (i % 4) * 7f), (i % 6) * 0.045f, 1.6f + (i % 3) * 0.85f, i % 3 != 0)
}

@Composable
private fun ParticleGatherTabBar(
    items: List<MagnifyingDockItem>, activeKey: String, barOpacity: Float, onSelect: (String) -> Unit, modifier: Modifier = Modifier
) {
    val pal = rememberTabBarColors(barOpacity)
    val haptic = LocalHapticFeedback.current
    val activeIdx = items.indexOfFirst { it.key == activeKey }.coerceAtLeast(0)
    val centerIdx = items.size / 2
    var barRootLeft by remember { mutableFloatStateOf(0f) }
    val slotCenters = remember { mutableStateMapOf<Int, Float>() }
    var prevIdx by remember { mutableIntStateOf(activeIdx) }
    val gatherAnim = remember { Animatable(1f) }

    LaunchedEffect(activeIdx) {
        if (prevIdx != activeIdx) {
            gatherAnim.snapTo(0f)
            gatherAnim.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
            prevIdx = activeIdx
        }
    }

    Box(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { barRootLeft = it.positionInRoot().x }
                .shadow(if (pal.isDark) 22.dp else 16.dp, FloatingCapsuleShape, ambientColor = Color.Black.copy(alpha = if (pal.isDark) 0.55f else 0.22f), spotColor = pal.glowPrimary.copy(alpha = 0.24f))
                .clip(FloatingCapsuleShape)
                .background(pal.barBg)
                .border(1.dp, pal.barBorder, FloatingCapsuleShape)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val endX = slotCenters[activeIdx] ?: (size.width / 2f)
                val startX = slotCenters[prevIdx] ?: endX
                val cy = size.height * 0.42f
                val p = gatherAnim.value

                if (p > 0.65f && p < 0.995f) {
                    val rp = ((p - 0.65f) / 0.35f).coerceIn(0f, 1f)
                    drawCircle(pal.glowPrimary.copy(alpha = (1f - rp) * 0.45f), 8.dp.toPx() + rp * 18.dp.toPx(), Offset(endX, cy), style = Stroke(1.6.dp.toPx()))
                }
                if (p < 0.995f && abs(endX - startX) > 1f) {
                    for (spec in TabParticleSpecs) {
                        val t = ((p - spec.delay) / (1f - spec.delay)).coerceIn(0f, 1f)
                        if (t <= 0f || t >= 1f) continue
                        val burstX = startX + cos(spec.angleRad) * spec.burstDist
                        val burstY = cy + sin(spec.angleRad) * (spec.burstDist * 0.72f)
                        val px: Float; val py: Float
                        if (t < 0.28f) {
                            val bt = t / 0.28f; px = startX + (burstX - startX) * bt; py = cy + (burstY - cy) * bt
                        } else {
                            val ft = (t - 0.28f) / 0.72f; val inv = 1f - ft
                            px = inv * inv * burstX + 2f * inv * ft * ((burstX + endX) / 2f) + ft * ft * endX
                            py = inv * inv * burstY + 2f * inv * ft * (cy + spec.arcY) + ft * ft * cy
                        }
                        val alpha = sin(t * PI).toFloat().coerceIn(0f, 1f)
                        val rPx = spec.radiusDp.dp.toPx() * (0.65f + 0.55f * alpha)
                        val baseCol = if (spec.isCyan) pal.glowPrimary else pal.glowSecondary
                        drawCircle(baseCol.copy(alpha = alpha * 0.35f), rPx * 2.3f, Offset(px, py))
                        drawCircle(if (spec.isCyan) IceWhite.copy(alpha = alpha) else Color.White.copy(alpha = alpha), rPx, Offset(px, py))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { idx, item ->
                    val isActive = idx == activeIdx
                    val isCenter = idx == centerIdx
                    val isBursting = gatherAnim.value < 0.99f
                    val iconScale = when {
                        isActive && isBursting -> 0.65f + 0.45f * ((gatherAnim.value - 0.55f) / 0.45f).coerceIn(0f, 1f)
                        isActive -> 1.10f
                        else -> 1f
                    }
                    val iconAlpha = if (isActive && isBursting) 0.35f + 0.65f * ((gatherAnim.value - 0.45f) / 0.55f).coerceIn(0f, 1f) else 1f
                    val tint by animateColorAsState(if (isCenter) Color.White else if (isActive) pal.activeIcon else pal.inactiveIcon, tween(220), label = "particle_tint_$idx")

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .onGloballyPositioned { coords -> slotCenters[idx] = (coords.positionInRoot().x - barRootLeft) + coords.size.width / 2f }
                            .clickable(remember { MutableInteractionSource() }, null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(item.key)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                            if (isCenter) {
                                CenterDetachedHubCircle(isActive = isActive, pal = pal, modifier = Modifier.graphicsLayer { alpha = iconAlpha }) {
                                    BeuiTabBarGlyph(item = item, tint = Color.White, isSelected = isActive, modifier = Modifier.size(22.dp))
                                }
                            } else {
                                BeuiTabBarGlyph(item = item, tint = tint, isSelected = isActive, modifier = Modifier.size(22.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale; alpha = iconAlpha })
                            }
                        }
                        DetachedTabLabel(text = item.label, isActive = isActive, pal = pal)
                    }
                }
            }
        }
    }
}

@Composable
private fun ElasticStringTabBar(
    items: List<MagnifyingDockItem>, activeKey: String, barOpacity: Float, onSelect: (String) -> Unit, modifier: Modifier = Modifier
) {
    val pal = rememberTabBarColors(barOpacity)
    val haptic = LocalHapticFeedback.current
    val activeIdx = items.indexOfFirst { it.key == activeKey }.coerceAtLeast(0)
    val centerIdx = items.size / 2
    var barRootLeft by remember { mutableFloatStateOf(0f) }
    var barWidthPx by remember { mutableFloatStateOf(0f) }
    val slotCenters = remember { mutableStateMapOf<Int, Float>() }
    val beadX = remember { Animatable(-1f) }
    val pluckPhase = remember { Animatable(1f) }
    var pluckX by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(activeIdx, slotCenters[activeIdx]) {
        val targetX = slotCenters[activeIdx] ?: return@LaunchedEffect
        if (beadX.value < 0f) {
            beadX.snapTo(targetX); pluckX = targetX
        } else {
            pluckX = targetX
            launch { beadX.animateTo(targetX, spring(dampingRatio = 0.62f, stiffness = 310f)) }
            launch { pluckPhase.snapTo(0f); pluckPhase.animateTo(1f, tween(720)) }
        }
    }

    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.height(20.dp).fillMaxWidth()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = if (barWidthPx > 0f) barWidthPx else size.width
                val leftPad = ((size.width - w) / 2f).coerceAtLeast(0f)
                val inset = 26.dp.toPx()
                val startX = leftPad + inset
                val endX = (leftPad + w - inset).coerceAtLeast(startX + 10f)
                val baseY = size.height * 0.54f
                val curPluckX = (leftPad + pluckX).coerceIn(startX, endX)
                val curBeadX = (if (beadX.value >= 0f) leftPad + beadX.value else curPluckX).coerceIn(startX, endX)
                val ph = pluckPhase.value
                val amp = if (ph >= 0.99f) 0f else (sin(ph * 4.5 * PI) * exp(-ph * 3.6)).toFloat() * 13.dp.toPx()
                val stringPath = Path().apply { moveTo(startX, baseY); quadraticTo(curPluckX, baseY + amp, endX, baseY) }
                val stringBrush = Brush.horizontalGradient(listOf(pal.glowSecondary.copy(alpha = 0.45f), pal.glowPrimary.copy(alpha = 0.95f), pal.glowSecondary.copy(alpha = 0.45f)), startX, endX)
                drawPath(stringPath, stringBrush, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round), alpha = 0.28f)
                drawPath(stringPath, stringBrush, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
                val t = ((curBeadX - startX) / (endX - startX)).coerceIn(0f, 1f)
                val beadY = baseY + 2f * (1f - t) * t * amp
                drawCircle(Brush.radialGradient(listOf(pal.glowPrimary.copy(alpha = 0.65f), pal.glowSecondary.copy(alpha = 0.18f), Color.Transparent), Offset(curBeadX, beadY), 11.dp.toPx()), 11.dp.toPx(), Offset(curBeadX, beadY))
                drawCircle(IceWhite, 4.dp.toPx(), Offset(curBeadX, beadY))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coords -> barRootLeft = coords.positionInRoot().x; barWidthPx = coords.size.width.toFloat() }
                .shadow(if (pal.isDark) 22.dp else 16.dp, FloatingCapsuleShape, ambientColor = Color.Black.copy(alpha = if (pal.isDark) 0.55f else 0.22f), spotColor = pal.glowPrimary.copy(alpha = 0.24f))
                .clip(FloatingCapsuleShape)
                .background(pal.barBg)
                .border(1.dp, pal.barBorder, FloatingCapsuleShape)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, item ->
                val isActive = idx == activeIdx
                val isCenter = idx == centerIdx
                val tint by animateColorAsState(if (isCenter) Color.White else if (isActive) pal.activeIcon else pal.inactiveIcon, tween(200), label = "string_tint_$idx")
                val scale by animateFloatAsState(if (isActive) 1.12f else 1f, spring(dampingRatio = 0.56f, stiffness = 360f), label = "string_scale_$idx")
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .onGloballyPositioned { coords -> slotCenters[idx] = (coords.positionInRoot().x - barRootLeft) + coords.size.width / 2f }
                        .clickable(remember { MutableInteractionSource() }, null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(item.key)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                        if (isCenter) {
                            CenterDetachedHubCircle(isActive = isActive, pal = pal) {
                                BeuiTabBarGlyph(item = item, tint = Color.White, isSelected = isActive, modifier = Modifier.size(22.dp))
                            }
                        } else {
                            BeuiTabBarGlyph(item = item, tint = tint, isSelected = isActive, modifier = Modifier.size(22.dp).graphicsLayer { scaleX = scale; scaleY = scale })
                        }
                    }
                    DetachedTabLabel(text = item.label, isActive = isActive, pal = pal)
                }
            }
        }
    }
}

@Composable
private fun SeesawTiltTabBar(
    items: List<MagnifyingDockItem>, activeKey: String, barOpacity: Float, onSelect: (String) -> Unit, modifier: Modifier = Modifier
) {
    val pal = rememberTabBarColors(barOpacity)
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val activeIdx = items.indexOfFirst { it.key == activeKey }.coerceAtLeast(0)
    val centerIdx = items.size / 2
    var barRootLeft by remember { mutableFloatStateOf(0f) }
    var barWidthPx by remember { mutableFloatStateOf(1f) }
    val slotCenters = remember { mutableStateMapOf<Int, Float>() }
    val tiltImpulse = remember { Animatable(0f) }
    val pressDip = remember { Animatable(0f) }

    fun triggerTiltForIndex(idx: Int) {
        val center = slotCenters[idx] ?: (barWidthPx / 2f)
        val sideFactor = (((center / barWidthPx.coerceAtLeast(1f)) - 0.5f) * 2f).coerceIn(-1f, 1f)
        scope.launch { tiltImpulse.snapTo(sideFactor); tiltImpulse.animateTo(0f, spring(dampingRatio = 0.36f, stiffness = 220f)) }
        scope.launch { pressDip.snapTo(1f); pressDip.animateTo(0f, spring(dampingRatio = 0.50f, stiffness = 320f)) }
    }

    Box(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coords -> barRootLeft = coords.positionInRoot().x; barWidthPx = coords.size.width.toFloat().coerceAtLeast(1f) }
                .graphicsLayer { rotationZ = tiltImpulse.value * 5.2f; rotationY = tiltImpulse.value * 10f; rotationX = -pressDip.value * 6.5f; cameraDistance = 14f * density }
                .shadow(if (pal.isDark) 22.dp else 16.dp, FloatingCapsuleShape, ambientColor = Color.Black.copy(alpha = if (pal.isDark) 0.55f else 0.22f), spotColor = pal.glowMid.copy(alpha = 0.26f))
                .clip(FloatingCapsuleShape)
                .background(pal.barBg)
                .border(1.dp, pal.barBorder, FloatingCapsuleShape)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, item ->
                val isActive = idx == activeIdx
                val isCenter = idx == centerIdx
                val pillAlpha by animateFloatAsState(if (isActive) 1f else 0f, tween(220), label = "seesaw_pill_$idx")
                val tint by animateColorAsState(if (isCenter) Color.White else if (isActive) pal.activeIcon else pal.inactiveIcon, tween(200), label = "seesaw_tint_$idx")

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .onGloballyPositioned { coords -> slotCenters[idx] = (coords.positionInRoot().x - barRootLeft) + coords.size.width / 2f }
                        .clickable(remember { MutableInteractionSource() }, null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            triggerTiltForIndex(idx)
                            onSelect(item.key)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (isCenter) {
                        CenterDetachedHubCircle(isActive = isActive, pal = pal) {
                            BeuiTabBarGlyph(item = item, tint = Color.White, isSelected = isActive, modifier = Modifier.size(22.dp))
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(width = 42.dp, height = 36.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (pillAlpha > 0.01f) pal.slotFill.copy(alpha = pal.slotFill.alpha * pillAlpha) else Color.Transparent)
                                .border(if (isActive) 0.9.dp else 0.dp, if (isActive) pal.activeSlotBorder else Color.Transparent, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            BeuiTabBarGlyph(item = item, tint = tint, isSelected = isActive, modifier = Modifier.size(22.dp))
                        }
                    }
                    DetachedTabLabel(text = item.label, isActive = isActive, pal = pal)
                }
            }
        }
    }
}

@Composable
private fun SlotReelTabBar(
    items: List<MagnifyingDockItem>, activeKey: String, barOpacity: Float, onSelect: (String) -> Unit, modifier: Modifier = Modifier
) {
    val pal = rememberTabBarColors(barOpacity)
    val haptic = LocalHapticFeedback.current
    val localDensity = LocalDensity.current
    val densityFactor = localDensity.density
    val slotHeightPx = with(localDensity) { 36.dp.toPx() }
    val activeIdx = items.indexOfFirst { it.key == activeKey }.coerceAtLeast(0)
    val centerIdx = items.size / 2

    Box(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(if (pal.isDark) 22.dp else 16.dp, FloatingCapsuleShape, ambientColor = Color.Black.copy(alpha = if (pal.isDark) 0.55f else 0.22f), spotColor = pal.glowPrimary.copy(alpha = 0.24f))
                .clip(FloatingCapsuleShape)
                .background(pal.barBg)
                .border(1.dp, pal.barBorder, FloatingCapsuleShape)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, item ->
                val isActive = idx == activeIdx
                val isCenter = idx == centerIdx
                val spinAnim = remember(item.key) { Animatable(1f) }
                LaunchedEffect(isActive) {
                    if (isActive) {
                        spinAnim.snapTo(0f)
                        spinAnim.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 210f))
                    }
                }
                val reelIcons = remember(items, idx) {
                    listOf(items[(idx + 1) % items.size].icon, items[(idx + 2) % items.size].icon, items[(idx + 3) % items.size].icon, item.icon)
                }
                val tint by animateColorAsState(if (isCenter) Color.White else if (isActive) pal.activeIcon else pal.inactiveIcon, tween(220), label = "reel_tint_$idx")

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(remember { MutableInteractionSource() }, null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(item.key)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    val slotShape = if (isCenter) CircleShape else RoundedCornerShape(13.dp)
                    val slotMod = if (isCenter) Modifier.size(38.dp) else Modifier.size(width = 42.dp, height = 36.dp)
                    Box(
                        modifier = slotMod
                            .clip(slotShape)
                            .then(
                                if (isCenter) {
                                    Modifier.background(Brush.linearGradient(listOf(pal.centerGradStart, pal.centerGradEnd)))
                                        .border(if (isActive) 1.4.dp else 0.8.dp, Color.White.copy(alpha = if (isActive) 0.55f else 0.24f), slotShape)
                                } else {
                                    Modifier.background(if (isActive) pal.slotFill else Color.Transparent)
                                        .border(if (isActive) 0.9.dp else 0.dp, if (isActive) pal.activeSlotBorder else Color.Transparent, slotShape)
                                }
                            )
                            .clipToBounds(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isActive && spinAnim.value < 0.995f) {
                            val currentPos = spinAnim.value * 3f
                            reelIcons.forEachIndexed { rIdx, iconVec ->
                                val deltaSlots = rIdx - currentPos
                                if (abs(deltaSlots) < 1.25f) {
                                    val reelItem = if (rIdx == 3) item else items.firstOrNull { it.icon == iconVec } ?: item
                                    BeuiTabBarGlyph(
                                        item = reelItem,
                                        tint = if (rIdx == 3) tint else if (isCenter) Color.White.copy(alpha = 0.78f) else pal.glowPrimary.copy(alpha = 0.75f),
                                        isSelected = rIdx == 3 && isActive,
                                        modifier = Modifier.size(22.dp).graphicsLayer {
                                            translationY = deltaSlots * slotHeightPx * 0.85f
                                            rotationX = -deltaSlots * 48f
                                            alpha = (1f - abs(deltaSlots)).coerceIn(0f, 1f)
                                            cameraDistance = 10f * densityFactor
                                        }
                                    )
                                }
                            }
                        } else {
                            BeuiTabBarGlyph(item = item, tint = tint, isSelected = isActive, modifier = Modifier.size(22.dp))
                        }
                    }
                    DetachedTabLabel(text = item.label, isActive = isActive, pal = pal)
                }
            }
        }
    }
}
