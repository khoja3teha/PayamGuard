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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.payamguard.sms.data.AppSettings

val LocalIconSize = compositionLocalOf<Dp> { 24.dp }

private fun accentPalette(accent: String): Triple<Color, Color, Color> = when (accent) {
    "PEACH" -> Triple(Color(0xFFF5B895), Color(0xFF5C3A28), Color(0xFFFFEFE5))
    "OCEAN" -> Triple(Color(0xFF38BDF8), Color(0xFF0C4A6E), Color(0xFFE0F2FE))
    "VIOLET" -> Triple(Color(0xFFC084FC), Color(0xFF581C87), Color(0xFFF3E8FF))
    "AMBER" -> Triple(Color(0xFFFBBF24), Color(0xFF78350F), Color(0xFFFEF3C7))
    "ROSE" -> Triple(Color(0xFFFB7185), Color(0xFF881337), Color(0xFFFFE4E6))
    else -> Triple(Color(0xFF34D399), Color(0xFF064E3B), Color(0xFFD1FAE5))
}

fun resolveSentBubbleColor(key: String, fallbackPrimary: Color): Color = when (key) {
    "PEACH" -> Color(0xFFF5B895)
    "EMERALD" -> Color(0xFF34D399)
    "OCEAN" -> Color(0xFF38BDF8)
    "VIOLET" -> Color(0xFFC084FC)
    "ROSE" -> Color(0xFFFB7185)
    else -> fallbackPrimary
}

fun resolveReceivedBubbleColor(key: String, isDark: Boolean): Color = when (key) {
    "SLATE" -> if (isDark) Color(0xFF27303F) else Color(0xFFE2E8F0)
    "WARM_GRAY" -> if (isDark) Color(0xFF2B2623) else Color(0xFFEDE8E4)
    else -> if (isDark) Color(0xFF211D1B) else Color(0xFFF1F5F9)
}

private fun resolveFontFamily(name: String): FontFamily = when (name) {
    "SANS" -> FontFamily.SansSerif
    "SERIF" -> FontFamily.Serif
    "MONO" -> FontFamily.Monospace
    else -> FontFamily.Default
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
            onPrimary = Color(0xFF1C1410),
            primaryContainer = darkContainer,
            onPrimaryContainer = lightContainer,
            secondary = Color(0xFF38BDF8),
            background = if (isAmoled) Color.Black else Color(0xFF13110F),
            surface = if (isAmoled) Color(0xFF0A0A0A) else Color(0xFF1C1917),
            surfaceVariant = if (isAmoled) Color(0xFF18181B) else Color(0xFF2D2724),
            onBackground = Color(0xFFF8FAFC),
            onSurface = Color(0xFFF8FAFC),
            error = Color(0xFFF87171)
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color(0xFF1E293B),
            primaryContainer = lightContainer,
            onPrimaryContainer = darkContainer,
            secondary = Color(0xFF0284C7),
            background = Color(0xFFF8FAFC),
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
