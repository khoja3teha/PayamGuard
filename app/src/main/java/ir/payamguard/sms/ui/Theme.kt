package ir.payamguard.sms.ui

import android.graphics.Typeface
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.payamguard.sms.data.AppSettings

val LocalIconSize = compositionLocalOf<Dp> { 24.dp }

data class AppColorPalette(
    val id: String,
    val nameEn: String,
    val nameFa: String,
    val shades: List<Color>, // 6 shades ordered darkest -> lightest
    val darkAccentIdx: Int = 3,
    val lightAccentIdx: Int = 2,
    val secondaryIdx: Int = 4
)

val appColorPalettes: List<AppColorPalette> = listOf(
    AppColorPalette(
        id = "DEFAULT",
        nameEn = "Classic Default",
        nameFa = "پیش‌فرض کلاسیک",
        shades = listOf(
            Color(0xFF0B0B0D), Color(0xFF1A1A1E), Color(0xFF2C2C32),
            Color(0xFF0A84FF), Color(0xFFF6B889), Color(0xFFF4F5F7)
        ),
        darkAccentIdx = 3, lightAccentIdx = 3, secondaryIdx = 4
    ),
    AppColorPalette(
        id = "GLACIER_BLUE",
        nameEn = "Glacier Blue",
        nameFa = "آبی یخچالی",
        shades = listOf(
            Color(0xFF0A1F44), Color(0xFF0D3E7C), Color(0xFF1579E6),
            Color(0xFF5BAFF9), Color(0xFFB9DEFF), Color(0xFFEAF6FF)
        ),
        darkAccentIdx = 3, lightAccentIdx = 2, secondaryIdx = 2
    ),
    AppColorPalette(
        id = "CHERRY_COLA",
        nameEn = "Cherry Cola",
        nameFa = "گیلاسی تیره",
        shades = listOf(
            Color(0xFF2B010B), Color(0xFF540012), Color(0xFF8F001A),
            Color(0xFFD4193C), Color(0xFFFF6B7A), Color(0xFFFFE7EA)
        ),
        darkAccentIdx = 4, lightAccentIdx = 3, secondaryIdx = 3
    ),
    AppColorPalette(
        id = "ROSE_BLOSSOM",
        nameEn = "Rose Blossom",
        nameFa = "شکوفه صورتی",
        shades = listOf(
            Color(0xFFFF5CA8), Color(0xFFFF7DB9), Color(0xFFFFA6D0),
            Color(0xFFFFC7E4), Color(0xFFFFE3F1), Color(0xFFFFF5FA)
        ),
        darkAccentIdx = 0, lightAccentIdx = 0, secondaryIdx = 1
    ),
    AppColorPalette(
        id = "MIDNIGHT_SLATE",
        nameEn = "Midnight Slate",
        nameFa = "سرمه‌ای شبانه",
        shades = listOf(
            Color(0xFF111522), Color(0xFF1E263B), Color(0xFF303D59),
            Color(0xFF536684), Color(0xFF98A9C4), Color(0xFFDCE3EF)
        ),
        darkAccentIdx = 4, lightAccentIdx = 2, secondaryIdx = 3
    ),
    AppColorPalette(
        id = "MINT_CHOCOLATE",
        nameEn = "Mint Chocolate",
        nameFa = "شکلات نعنایی",
        shades = listOf(
            Color(0xFF3B1F14), Color(0xFF6B3A24), Color(0xFFA67B5B),
            Color(0xFFB3E6C7), Color(0xFFD9F7E8), Color(0xFFF4FFF8)
        ),
        darkAccentIdx = 3, lightAccentIdx = 1, secondaryIdx = 2
    ),
    AppColorPalette(
        id = "TROPICAL_AQUA",
        nameEn = "Tropical Aqua",
        nameFa = "فیروزه‌ای استوایی",
        shades = listOf(
            Color(0xFF004D4D), Color(0xFF007E7A), Color(0xFF00B3A6),
            Color(0xFF34DCC7), Color(0xFFA6F4EA), Color(0xFFE8FFFB)
        ),
        darkAccentIdx = 3, lightAccentIdx = 1, secondaryIdx = 2
    ),
    AppColorPalette(
        id = "CHAMPAGNE_GOLD",
        nameEn = "Champagne Gold",
        nameFa = "طلایی شامپاینی",
        shades = listOf(
            Color(0xFF2E1A05), Color(0xFF5C3311), Color(0xFFA66B2E),
            Color(0xFFD1A450), Color(0xFFF2D7A4), Color(0xFFFFF5E1)
        ),
        darkAccentIdx = 3, lightAccentIdx = 2, secondaryIdx = 4
    ),
    AppColorPalette(
        id = "TEAL_OCEAN",
        nameEn = "Teal Ocean",
        nameFa = "اقیانوس کبود",
        shades = listOf(
            Color(0xFF062C30), Color(0xFF0B6B6E), Color(0xFF0FA3A8),
            Color(0xFF2ED4C7), Color(0xFF82ECE4), Color(0xFFD9FAF6)
        ),
        darkAccentIdx = 3, lightAccentIdx = 2, secondaryIdx = 4
    ),
    AppColorPalette(
        id = "SOFT_LAVENDER",
        nameEn = "Soft Lavender",
        nameFa = "اسطوخودوس لطیف",
        shades = listOf(
            Color(0xFFB79AFF), Color(0xFFC9AEFF), Color(0xFFD9C5FF),
            Color(0xFFE6D9FF), Color(0xFFF2ECFF), Color(0xFFFAF7FF)
        ),
        darkAccentIdx = 0, lightAccentIdx = 0, secondaryIdx = 1
    ),
    AppColorPalette(
        id = "WARM_APRICOT",
        nameEn = "Warm Apricot",
        nameFa = "زردآلویی گرم",
        shades = listOf(
            Color(0xFFFFB347), Color(0xFFFFC76B), Color(0xFFFFD895),
            Color(0xFFFFE4B3), Color(0xFFFFF2D9), Color(0xFFFFF9ED)
        ),
        darkAccentIdx = 0, lightAccentIdx = 0, secondaryIdx = 1
    ),
    AppColorPalette(
        id = "ESPRESSO_MOCHA",
        nameEn = "Espresso Mocha",
        nameFa = "موکا اسپرسو",
        shades = listOf(
            Color(0xFF211B1A), Color(0xFF382A28), Color(0xFF60433D),
            Color(0xFF916B60), Color(0xFFC1A094), Color(0xFFE8D8CE)
        ),
        darkAccentIdx = 4, lightAccentIdx = 2, secondaryIdx = 3
    ),
    AppColorPalette(
        id = "FOREST_OLIVE",
        nameEn = "Forest Olive",
        nameFa = "زیتونی جنگلی",
        shades = listOf(
            Color(0xFF17251F), Color(0xFF344B3A), Color(0xFF65745A),
            Color(0xFFA6A078), Color(0xFFD6C99A), Color(0xFFF1EBDD)
        ),
        darkAccentIdx = 4, lightAccentIdx = 1, secondaryIdx = 3
    ),
    AppColorPalette(
        id = "VELVET_PLUM",
        nameEn = "Velvet Plum",
        nameFa = "آلویی مخملی",
        shades = listOf(
            Color(0xFF1D1015), Color(0xFF421B29), Color(0xFF702B40),
            Color(0xFFA64C61), Color(0xFFD28B96), Color(0xFFF1DDE0)
        ),
        darkAccentIdx = 4, lightAccentIdx = 2, secondaryIdx = 3
    ),
    AppColorPalette(
        id = "NORDIC_BLUE",
        nameEn = "Nordic Blue Luxury",
        nameFa = "آبی نوردیک لوکس",
        shades = listOf(
            Color(0xFF0F172A), Color(0xFF1D4ED8), Color(0xFF3B82F6),
            Color(0xFF93C5FD), Color(0xFFDBEAFE), Color(0xFFF8FAFF)
        ),
        darkAccentIdx = 2, lightAccentIdx = 1, secondaryIdx = 3
    ),
    AppColorPalette(
        id = "MODERN_NEUTRAL",
        nameEn = "Modern Neutral Luxury",
        nameFa = "خنثی مدرن لوکس",
        shades = listOf(
            Color(0xFF111827), Color(0xFF374151), Color(0xFF6B7280),
            Color(0xFFD1D5DB), Color(0xFFE5E7EB), Color(0xFFF9FAFB)
        ),
        darkAccentIdx = 3, lightAccentIdx = 0, secondaryIdx = 2
    ),
    AppColorPalette(
        id = "TEAL_MINT",
        nameEn = "Teal Mint Luxury",
        nameFa = "نعنایی لوکس",
        shades = listOf(
            Color(0xFF0B3D3B), Color(0xFF115E59), Color(0xFF14B8A6),
            Color(0xFF5EEAD4), Color(0xFFCFFAFE), Color(0xFFF0FDFA)
        ),
        darkAccentIdx = 3, lightAccentIdx = 2, secondaryIdx = 2
    ),
    AppColorPalette(
        id = "BLUSH_PINK",
        nameEn = "Blush Pink Luxury",
        nameFa = "صورتی لوکس",
        shades = listOf(
            Color(0xFF9D174D), Color(0xFFDB2777), Color(0xFFF472B6),
            Color(0xFFFDA4AF), Color(0xFFFBCFE8), Color(0xFFFFF1F6)
        ),
        darkAccentIdx = 2, lightAccentIdx = 1, secondaryIdx = 3
    ),
    AppColorPalette(
        id = "ROYAL_VIOLET",
        nameEn = "Royal Violet Luxury",
        nameFa = "بنفش سلطنتی لوکس",
        shades = listOf(
            Color(0xFF4C1D95), Color(0xFF7C3AED), Color(0xFFA78BFA),
            Color(0xFFC4B5FD), Color(0xFFEDE9FE), Color(0xFFFAF5FF)
        ),
        darkAccentIdx = 2, lightAccentIdx = 1, secondaryIdx = 3
    ),
    AppColorPalette(
        id = "CRIMSON_ROSE",
        nameEn = "Crimson Rose Luxury",
        nameFa = "سرخ رز لوکس",
        shades = listOf(
            Color(0xFF7F1D1D), Color(0xFFDC2626), Color(0xFFF87171),
            Color(0xFFFCA5A5), Color(0xFFFEE2E2), Color(0xFFFFF5F5)
        ),
        darkAccentIdx = 2, lightAccentIdx = 1, secondaryIdx = 3
    ),
    AppColorPalette(
        id = "TOXIC_FALLOUT",
        nameEn = "Toxic Fallout",
        nameFa = "سبز لیمویی تیره",
        shades = listOf(
            Color(0xFF0F1F17), Color(0xFF263D20), Color(0xFF4B681F),
            Color(0xFF83A82D), Color(0xFFC5E66B), Color(0xFFF1FFD5)
        ),
        darkAccentIdx = 4, lightAccentIdx = 2, secondaryIdx = 3
    )
)

fun findColorPalette(id: String?): AppColorPalette =
    appColorPalettes.firstOrNull { it.id == id } ?: appColorPalettes.first()

data class ResolvedPaletteTokens(
    val paletteId: String,
    val isCustomPalette: Boolean,
    val isDark: Boolean,
    val canvasBg: Color,
    val headerBg: Color,
    val cardBg: Color,
    val chipBg: Color,
    val cardBorder: Color,
    val dividerColor: Color,
    val primaryInk: Color,
    val secondaryInk: Color,
    val chevronTint: Color,
    val accent: Color,
    val accentSecondary: Color,
    val onAccent: Color,
    val sentBubbleBg: Color,
    val recvBubbleBg: Color,
    val tabBarBg: Color
)

private val DefaultDarkTokens = ResolvedPaletteTokens(
    paletteId = "DEFAULT",
    isCustomPalette = false,
    isDark = true,
    canvasBg = Color(0xFF0B0B0D),
    headerBg = Color(0xFF121216),
    cardBg = Color(0xFF141417),
    chipBg = Color(0xFF1F1F24),
    cardBorder = Color.White.copy(alpha = 0.07f),
    dividerColor = Color.White.copy(alpha = 0.065f),
    primaryInk = Color(0xFFF4F4F5),
    secondaryInk = Color(0xFF8E8E93),
    chevronTint = Color(0xFF52525B),
    accent = Color(0xFF0A84FF),
    accentSecondary = Color(0xFF38BDF8),
    onAccent = Color.White,
    sentBubbleBg = Color(0xFFFFBE92),
    recvBubbleBg = Color(0xFF251E19),
    tabBarBg = Color(0xFF131420)
)

val LocalAppPaletteTokens = compositionLocalOf { DefaultDarkTokens }

fun resolvePaletteTokens(
    settings: AppSettings,
    isDark: Boolean,
    isAmoled: Boolean
): ResolvedPaletteTokens {
    val pal = findColorPalette(settings.colorPalette)
    if (pal.id == "DEFAULT") {
        val acc = accentPalette(settings.accentColor)
        return if (isDark) {
            ResolvedPaletteTokens(
                paletteId = "DEFAULT",
                isCustomPalette = false,
                isDark = true,
                canvasBg = if (isAmoled) Color.Black else Color(0xFF0B0B0D),
                headerBg = if (isAmoled) Color(0xFF09090B) else Color(0xFF121216),
                cardBg = if (isAmoled) Color(0xFF0E0E11) else Color(0xFF141417),
                chipBg = if (isAmoled) Color(0xFF18181D) else Color(0xFF1F1F24),
                cardBorder = Color.White.copy(alpha = 0.07f),
                dividerColor = Color.White.copy(alpha = 0.065f),
                primaryInk = Color(0xFFF4F4F5),
                secondaryInk = Color(0xFF8E8E93),
                chevronTint = Color(0xFF52525B),
                accent = Color(0xFF0A84FF),
                accentSecondary = Color(0xFF38BDF8),
                onAccent = Color.White,
                sentBubbleBg = if (settings.sentBubbleColor == "PEACH") Color(0xFFFFBE92) else resolveSentBubbleColor(settings.sentBubbleColor, acc.primary),
                recvBubbleBg = Color(0xFF251E19),
                tabBarBg = Color(0xFF131420)
            )
        } else {
            ResolvedPaletteTokens(
                paletteId = "DEFAULT",
                isCustomPalette = false,
                isDark = false,
                canvasBg = Color(0xFFF3F4F6),
                headerBg = Color.White,
                cardBg = Color.White,
                chipBg = Color(0xFFF1F2F6),
                cardBorder = Color.Black.copy(alpha = 0.06f),
                dividerColor = Color.Black.copy(alpha = 0.06f),
                primaryInk = Color(0xFF111827),
                secondaryInk = Color(0xFF6B7280),
                chevronTint = Color(0xFF9CA3AF),
                accent = Color(0xFF0A84FF),
                accentSecondary = Color(0xFF6366F1),
                onAccent = Color.White,
                sentBubbleBg = resolveSentBubbleColor(settings.sentBubbleColor, acc.primary),
                recvBubbleBg = Color(0xFFF1F5F9),
                tabBarBg = Color.White
            )
        }
    }

    val s0 = pal.shades[0]
    val s1 = pal.shades[1]
    val s2 = pal.shades[2]
    val s3 = pal.shades[3]
    val s4 = pal.shades[4]
    val s5 = pal.shades[5]

    val s0IsPastel = s0.luminance() > 0.25f
    val s0IsMedium = !s0IsPastel && s0.luminance() > 0.07f

    return if (isDark) {
        val darkCanvas = when {
            isAmoled -> Color.Black
            s0IsPastel -> lerp(Color(0xFF0D0B12), s0, 0.14f)
            s0IsMedium -> lerp(Color(0xFF0B0A0F), s0, 0.36f)
            else -> lerp(Color(0xFF07080B), s0, 0.72f)
        }
        val darkHeader = when {
            isAmoled -> lerp(Color(0xFF0A0A0D), s0, if (s0IsPastel) 0.12f else 0.30f)
            s0IsPastel -> lerp(Color(0xFF14111B), s0, 0.19f)
            s0IsMedium -> lerp(Color(0xFF120F17), s0, 0.48f)
            else -> lerp(darkCanvas, s1, 0.28f)
        }
        val darkCard = when {
            isAmoled -> lerp(Color(0xFF101014), s0, if (s0IsPastel) 0.14f else 0.34f)
            s0IsPastel -> lerp(Color(0xFF181421), s0, 0.22f)
            s0IsMedium -> lerp(Color(0xFF16111B), s0, 0.54f)
            else -> lerp(darkCanvas, s1, 0.38f)
        }
        val darkChip = when {
            s0IsPastel -> lerp(Color(0xFF231D2E), s0, 0.26f)
            s0IsMedium -> lerp(darkCard, s1, 0.38f)
            else -> lerp(darkCard, s1, 0.56f)
        }
        val accentCol = pal.shades[pal.darkAccentIdx]
        val secondaryCol = pal.shades[pal.secondaryIdx]
        val onAcc = if (accentCol.luminance() > 0.52f) Color(0xFF101218) else Color.White

        ResolvedPaletteTokens(
            paletteId = pal.id,
            isCustomPalette = true,
            isDark = true,
            canvasBg = darkCanvas,
            headerBg = darkHeader,
            cardBg = darkCard,
            chipBg = darkChip,
            cardBorder = lerp(Color.White, s4, 0.45f).copy(alpha = 0.12f),
            dividerColor = lerp(Color.White, s4, 0.40f).copy(alpha = 0.085f),
            primaryInk = lerp(Color.White, s5, 0.35f),
            secondaryInk = lerp(Color(0xFF9CA3AF), s4, 0.42f),
            chevronTint = lerp(Color(0xFF6B7280), s3, 0.30f),
            accent = accentCol,
            accentSecondary = secondaryCol,
            onAccent = onAcc,
            sentBubbleBg = accentCol,
            recvBubbleBg = darkChip,
            tabBarBg = darkHeader
        )
    } else {
        val lightCanvas = lerp(Color(0xFFF9FAFB), s5, 0.85f)
        val lightHeader = lerp(Color.White, s5, 0.36f)
        val lightCard = lerp(Color.White, s5, 0.22f)
        val lightChip = lerp(s5, s4, 0.45f)
        val rawLightAccent = pal.shades[pal.lightAccentIdx]
        // Ensure light-mode accent is rich enough for white text / high contrast
        val accentCol = if (rawLightAccent.luminance() > 0.58f) {
            lerp(rawLightAccent, Color(0xFF1E1B2E), 0.28f)
        } else {
            rawLightAccent
        }
        val secondaryCol = pal.shades[pal.secondaryIdx]
        val onAcc = if (accentCol.luminance() > 0.55f) Color(0xFF111827) else Color.White
        val deepInk = if (s0IsPastel) lerp(Color(0xFF14121C), s0, 0.18f) else lerp(Color(0xFF0F172A), s0, 0.55f)
        val mutedInk = lerp(Color(0xFF6B7280), deepInk, 0.28f)

        ResolvedPaletteTokens(
            paletteId = pal.id,
            isCustomPalette = true,
            isDark = false,
            canvasBg = lightCanvas,
            headerBg = lightHeader,
            cardBg = lightCard,
            chipBg = lightChip,
            cardBorder = deepInk.copy(alpha = 0.09f),
            dividerColor = deepInk.copy(alpha = 0.08f),
            primaryInk = deepInk,
            secondaryInk = mutedInk,
            chevronTint = mutedInk.copy(alpha = 0.72f),
            accent = accentCol,
            accentSecondary = secondaryCol,
            onAccent = onAcc,
            sentBubbleBg = accentCol,
            recvBubbleBg = lightChip,
            tabBarBg = lightHeader
        )
    }
}

private data class AccentPaletteSpec(
    val primary: Color,
    val darkContainer: Color,
    val lightContainer: Color,
    val tertiary: Color,
    val secondaryDark: Color,
    val secondaryLight: Color
)

private fun accentPalette(accent: String): AccentPaletteSpec = when (accent) {
    "PEACH" -> AccentPaletteSpec(
        primary = Color(0xFFF6B889),
        darkContainer = Color(0xFF563D2A),
        lightContainer = Color(0xFFF9DCC4),
        tertiary = Color(0xFFF472B6),
        secondaryDark = Color(0xFF60A5FA),
        secondaryLight = Color(0xFF0284C7)
    )
    "OCEAN" -> AccentPaletteSpec(
        primary = Color(0xFF38BDF8),
        darkContainer = Color(0xFF0C4A6E),
        lightContainer = Color(0xFFE0F2FE),
        tertiary = Color(0xFF818CF8),
        secondaryDark = Color(0xFF2DD4BF),
        secondaryLight = Color(0xFF0D9488)
    )
    "VIOLET" -> AccentPaletteSpec(
        primary = Color(0xFFC084FC),
        darkContainer = Color(0xFF581C87),
        lightContainer = Color(0xFFF3E8FF),
        tertiary = Color(0xFFFB7185),
        secondaryDark = Color(0xFF38BDF8),
        secondaryLight = Color(0xFF4F46E5)
    )
    "AMBER" -> AccentPaletteSpec(
        primary = Color(0xFFFBBF24),
        darkContainer = Color(0xFF78350F),
        lightContainer = Color(0xFFFEF3C7),
        tertiary = Color(0xFFFB923C),
        secondaryDark = Color(0xFF34D399),
        secondaryLight = Color(0xFFD97706)
    )
    "ROSE" -> AccentPaletteSpec(
        primary = Color(0xFFFB7185),
        darkContainer = Color(0xFF881337),
        lightContainer = Color(0xFFFFE4E6),
        tertiary = Color(0xFFC084FC),
        secondaryDark = Color(0xFFFDBA74),
        secondaryLight = Color(0xFFE11D48)
    )
    else -> AccentPaletteSpec(
        primary = Color(0xFF34D399),
        darkContainer = Color(0xFF064E3B),
        lightContainer = Color(0xFFD1FAE5),
        tertiary = Color(0xFF38BDF8),
        secondaryDark = Color(0xFF2DD4BF),
        secondaryLight = Color(0xFF059669)
    )
}

fun resolveSentBubbleColor(key: String, fallbackPrimary: Color): Color = when (key) {
    "PEACH" -> Color(0xFFF6B889)
    "EMERALD" -> Color(0xFF34D399)
    "OCEAN" -> Color(0xFF38BDF8)
    "VIOLET" -> Color(0xFFC084FC)
    "ROSE" -> Color(0xFFFB7185)
    else -> fallbackPrimary
}

fun resolveReceivedBubbleColor(key: String, isDark: Boolean): Color = when (key) {
    "SLATE" -> if (isDark) Color(0xFF27303F) else Color(0xFFE2E8F0)
    "WARM_GRAY" -> if (isDark) Color(0xFF2B2623) else Color(0xFFEDE8E4)
    else -> if (isDark) Color(0xFF231F1C) else Color(0xFFF1F5F9)
}

data class AppFontOption(
    val id: String,
    val titleFa: String,
    val titleEn: String,
    val familyName: String,
    val style: Int = Typeface.NORMAL
)

val appFontOptions: List<AppFontOption> = listOf(
    AppFontOption("DEFAULT", "پیش‌فرض سیستم", "System Default", "sans-serif"),
    AppFontOption("VAZIRMATN", "وزیرمتن (Vazirmatn)", "Vazirmatn", "sans-serif"),
    AppFontOption("IRANSANS", "ایران‌سنس (IRANSans)", "IRANSans", "sans-serif-medium"),
    AppFontOption("SAHEL", "ساحل (Sahel)", "Sahel", "sans-serif-light"),
    AppFontOption("SHABNAM", "شبنم (Shabnam)", "Shabnam", "sans-serif"),
    AppFontOption("SAMIM", "صمیم (Samim)", "Samim", "sans-serif-condensed"),
    AppFontOption("YEKAN", "یکان (B Yekan)", "Yekan", "sans-serif-medium"),
    AppFontOption("NAZANIN", "نازنین (B Nazanin)", "Nazanin", "serif"),
    AppFontOption("MITRA", "میترا (B Mitra)", "Mitra", "serif"),
    AppFontOption("ESTEDAD", "استعداد (Estedad)", "Estedad", "sans-serif-light"),
    AppFontOption("LALEZAR", "لاله‌زار (Lalezar)", "Lalezar", "sans-serif-black"),
    AppFontOption("ROBOTO", "روبوتو (Roboto)", "Roboto", "sans-serif"),
    AppFontOption("ROBOTO_LIGHT", "روبوتو سبک (Roboto Light)", "Roboto Light", "sans-serif-light"),
    AppFontOption("ROBOTO_THIN", "روبوتو ظریف (Roboto Thin)", "Roboto Thin", "sans-serif-thin"),
    AppFontOption("ROBOTO_CONDENSED", "روبوتو فشرده (Condensed)", "Roboto Condensed", "sans-serif-condensed"),
    AppFontOption("ROBOTO_BLACK", "روبوتو ضخیم (Roboto Black)", "Roboto Black", "sans-serif-black"),
    AppFontOption("NOTO_SANS", "نوتو سنس (Noto Sans)", "Noto Sans", "sans-serif"),
    AppFontOption("NOTO_SERIF", "نوتو سریف (Noto Serif)", "Noto Serif", "serif"),
    AppFontOption("SANS", "مدرن (Sans Serif)", "Modern Sans", "sans-serif"),
    AppFontOption("SERIF", "کلاسیک (Serif)", "Classic Serif", "serif"),
    AppFontOption("MONO", "ماشین‌تحریر (Monospace)", "Monospace", "monospace"),
    AppFontOption("CASUAL", "صمیمی (Casual)", "Casual", "casual"),
    AppFontOption("CURSIVE", "دست‌نویس (Cursive)", "Cursive", "cursive")
)

fun resolveFontFamily(name: String): FontFamily = when (name) {
    "DEFAULT" -> FontFamily.Default
    "SANS", "VAZIRMATN", "SHABNAM", "ROBOTO", "NOTO_SANS" -> FontFamily.SansSerif
    "SERIF", "NAZANIN", "MITRA", "NOTO_SERIF" -> FontFamily.Serif
    "MONO" -> FontFamily.Monospace
    "CURSIVE" -> FontFamily.Cursive
    else -> {
        val opt = appFontOptions.firstOrNull { it.id == name }
        if (opt != null) {
            try {
                FontFamily(Typeface.create(opt.familyName, opt.style))
            } catch (_: Exception) {
                FontFamily.Default
            }
        } else {
            FontFamily.Default
        }
    }
}

private fun scaledTypography(fontFamily: FontFamily, scale: Float): Typography {
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = fontFamily, fontSize = base.displayLarge.fontSize * scale),
        headlineMedium = base.headlineMedium.copy(fontFamily = fontFamily, fontSize = base.headlineMedium.fontSize * scale),
        titleLarge = base.titleLarge.copy(fontFamily = fontFamily, fontSize = base.titleLarge.fontSize * scale),
        titleMedium = base.titleMedium.copy(fontFamily = fontFamily, fontSize = base.titleMedium.fontSize * scale),
        titleSmall = base.titleSmall.copy(fontFamily = fontFamily, fontSize = base.titleSmall.fontSize * scale),
        bodyLarge = base.bodyLarge.copy(fontFamily = fontFamily, fontSize = base.bodyLarge.fontSize * scale),
        bodyMedium = base.bodyMedium.copy(fontFamily = fontFamily, fontSize = base.bodyMedium.fontSize * scale),
        bodySmall = base.bodySmall.copy(fontFamily = fontFamily, fontSize = base.bodySmall.fontSize * scale),
        labelLarge = base.labelLarge.copy(fontFamily = fontFamily, fontSize = base.labelLarge.fontSize * scale),
        labelMedium = base.labelMedium.copy(fontFamily = fontFamily, fontSize = base.labelMedium.fontSize * scale),
        labelSmall = base.labelSmall.copy(fontFamily = fontFamily, fontSize = base.labelSmall.fontSize * scale)
    )
}

@Composable
fun PayamGuardTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val isDark = when (settings.themeMode) {
        "LIGHT" -> false
        "DARK", "AMOLED" -> true
        else -> isSystemInDarkTheme()
    }
    val isAmoled = settings.themeMode == "AMOLED"
    val tokens = resolvePaletteTokens(settings, isDark, isAmoled)
    val fallbackAccent = accentPalette(settings.accentColor)

    val colorScheme = if (isDark) {
        if (tokens.isCustomPalette) {
            darkColorScheme(
                primary = tokens.accent,
                onPrimary = tokens.onAccent,
                primaryContainer = tokens.chipBg,
                onPrimaryContainer = tokens.primaryInk,
                secondary = tokens.accentSecondary,
                tertiary = tokens.accentSecondary,
                background = tokens.canvasBg,
                surface = tokens.cardBg,
                surfaceVariant = tokens.chipBg,
                onBackground = tokens.primaryInk,
                onSurface = tokens.primaryInk,
                outline = tokens.cardBorder,
                error = Color(0xFFF87171)
            )
        } else {
            darkColorScheme(
                primary = fallbackAccent.primary,
                onPrimary = Color(0xFF1C130C),
                primaryContainer = fallbackAccent.darkContainer,
                onPrimaryContainer = fallbackAccent.lightContainer,
                secondary = fallbackAccent.secondaryDark,
                tertiary = fallbackAccent.tertiary,
                background = if (isAmoled) Color.Black else Color(0xFF1C1917),
                surface = if (isAmoled) Color(0xFF0A0A0A) else Color(0xFF151210),
                surfaceVariant = if (isAmoled) Color(0xFF18181B) else Color(0xFF28231E),
                onBackground = Color(0xFFEDE5DD),
                onSurface = Color(0xFFF6F1EC),
                outline = Color(0xFF524942),
                error = Color(0xFFF87171)
            )
        }
    } else {
        if (tokens.isCustomPalette) {
            lightColorScheme(
                primary = tokens.accent,
                onPrimary = tokens.onAccent,
                primaryContainer = tokens.chipBg,
                onPrimaryContainer = tokens.primaryInk,
                secondary = tokens.accentSecondary,
                tertiary = tokens.accentSecondary,
                background = tokens.canvasBg,
                surface = tokens.cardBg,
                surfaceVariant = tokens.chipBg,
                onBackground = tokens.primaryInk,
                onSurface = tokens.primaryInk,
                outline = tokens.cardBorder,
                error = Color(0xFFDC2626)
            )
        } else {
            lightColorScheme(
                primary = fallbackAccent.primary,
                onPrimary = Color(0xFF0F172A),
                primaryContainer = fallbackAccent.lightContainer,
                onPrimaryContainer = fallbackAccent.darkContainer,
                secondary = fallbackAccent.secondaryLight,
                tertiary = fallbackAccent.tertiary,
                background = Color(0xFFF4F5F7),
                surface = Color.White,
                surfaceVariant = Color(0xFFE7ECF2),
                onBackground = Color(0xFF0F172A),
                onSurface = Color(0xFF0F172A),
                outline = Color(0xFFCBD5E1),
                error = Color(0xFFDC2626)
            )
        }
    }

    val mobileFontScale = (settings.fontScale * 1.10f).coerceIn(0.95f, 1.48f)
    val mobileIconDp = (settings.iconSizeDp + 2f).coerceIn(24f, 34f).dp
    val typography = scaledTypography(resolveFontFamily(settings.fontFamily), mobileFontScale)

    CompositionLocalProvider(
        LocalIconSize provides mobileIconDp,
        LocalAppPaletteTokens provides tokens
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
