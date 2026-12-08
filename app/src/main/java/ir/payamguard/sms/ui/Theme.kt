package ir.payamguard.sms.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.payamguard.sms.data.AppSettings

val LocalIconSize = compositionLocalOf<Dp> { 24.dp }

private fun accentPalette(accent: String): Triple<Color, Color, Color> = when (accent) {
    "PEACH" -> Triple(Color(0xFFF6B889), Color(0xFF563D2A), Color(0xFFF9DCC4))
    "OCEAN" -> Triple(Color(0xFF38BDF8), Color(0xFF0C4A6E), Color(0xFFE0F2FE))
    "VIOLET" -> Triple(Color(0xFFC084FC), Color(0xFF581C87), Color(0xFFF3E8FF))
    "AMBER" -> Triple(Color(0xFFFBBF24), Color(0xFF78350F), Color(0xFFFEF3C7))
    "ROSE" -> Triple(Color(0xFFFB7185), Color(0xFF881337), Color(0xFFFFE4E6))
    else -> Triple(Color(0xFF34D399), Color(0xFF064E3B), Color(0xFFD1FAE5))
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
    val (primary, darkContainer, lightContainer) = accentPalette(settings.accentColor)
    val isDark = when (settings.themeMode) {
        "LIGHT" -> false
        "DARK", "AMOLED" -> true
        else -> isSystemInDarkTheme()
    }
    val isAmoled = settings.themeMode == "AMOLED"

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF2B1708),
            primaryContainer = darkContainer,
            onPrimaryContainer = lightContainer,
            secondary = Color(0xFF38BDF8),
            background = if (isAmoled) Color.Black else Color(0xFF1F1B17),      // Header / outer warm dark
            surface = if (isAmoled) Color(0xFF0A0A0A) else Color(0xFF161310),   // Rounded sheet list surface
            surfaceVariant = if (isAmoled) Color(0xFF18181B) else Color(0xFF2B2520),
            onBackground = Color(0xFFEAE1D9),
            onSurface = Color(0xFFF5EFEA),
            error = Color(0xFFF87171)
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color(0xFF1E293B),
            primaryContainer = lightContainer,
            onPrimaryContainer = darkContainer,
            secondary = Color(0xFF0284C7),
            background = Color(0xFFF3F4F6),
            surface = Color.White,
            surfaceVariant = Color(0xFFE2E8F0),
            onBackground = Color(0xFF0F172A),
            onSurface = Color(0xFF0F172A),
            error = Color(0xFFDC2626)
        )
    }

    val typography = scaledTypography(resolveFontFamily(settings.fontFamily), settings.fontScale)

    CompositionLocalProvider(LocalIconSize provides settings.iconSizeDp.dp) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
