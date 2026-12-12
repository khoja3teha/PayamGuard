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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.payamguard.sms.data.AppSettings

val LocalIconSize = compositionLocalOf<Dp> { 24.dp }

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
    val palette = accentPalette(settings.accentColor)
    val isDark = when (settings.themeMode) {
        "LIGHT" -> false
        "DARK", "AMOLED" -> true
        else -> isSystemInDarkTheme()
    }
    val isAmoled = settings.themeMode == "AMOLED"

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = Color(0xFF1C130C),
            primaryContainer = palette.darkContainer,
            onPrimaryContainer = palette.lightContainer,
            secondary = palette.secondaryDark,
            tertiary = palette.tertiary,
            background = if (isAmoled) Color.Black else Color(0xFF1C1917),
            surface = if (isAmoled) Color(0xFF0A0A0A) else Color(0xFF151210),
            surfaceVariant = if (isAmoled) Color(0xFF18181B) else Color(0xFF28231E),
            onBackground = Color(0xFFEDE5DD),
            onSurface = Color(0xFFF6F1EC),
            outline = Color(0xFF524942),
            error = Color(0xFFF87171)
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = Color(0xFF0F172A),
            primaryContainer = palette.lightContainer,
            onPrimaryContainer = palette.darkContainer,
            secondary = palette.secondaryLight,
            tertiary = palette.tertiary,
            background = Color(0xFFF4F5F7),
            surface = Color.White,
            surfaceVariant = Color(0xFFE7ECF2),
            onBackground = Color(0xFF0F172A),
            onSurface = Color(0xFF0F172A),
            outline = Color(0xFFCBD5E1),
            error = Color(0xFFDC2626)
        )
    }

    // Comfortable native mobile baseline so text & icons never feel tiny ("desktop mode")
    val mobileFontScale = (settings.fontScale * 1.10f).coerceIn(0.95f, 1.48f)
    val mobileIconDp = (settings.iconSizeDp + 2f).coerceIn(24f, 34f).dp
    val typography = scaledTypography(resolveFontFamily(settings.fontFamily), mobileFontScale)

    CompositionLocalProvider(LocalIconSize provides mobileIconDp) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
