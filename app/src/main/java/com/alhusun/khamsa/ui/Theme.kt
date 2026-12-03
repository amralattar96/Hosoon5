package com.alhusun.khamsa.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alhusun.khamsa.R

// ------------------------------------------------------------------ design tokens (green · gold · cream)

/** The fixed palette, sampled from the reference screens. Every color in the UI derives from these. */
object HusunPalette {
    val Green = Color(0xFF0D4834)
    val GreenDark = Color(0xFF083423)
    val Gold = Color(0xFFC9A24A)
    val GoldLight = Color(0xFFE7C766)
    val Cream = Color(0xFFF9F8F3)
    val Card = Color(0xFFFFFFFF)
    val Text = Color(0xFF123B2F)
    val TextSecondary = Color(0xFF6B7A6F)
    /** Light tints of the five fortress icon circles (fortress 1..5), the same on every screen. */
    val FortressTints = listOf(Color(0xFFE3F0E8), Color(0xFFE8EAF6), Color(0xFFFDEBD3), Color(0xFFE0F2F1), Color(0xFFFCE4EC))
    val Danger = Color(0xFFC62828)
    val Success = Color(0xFF2E7D32)
    /** A finished fortress card leans to light green. */
    val DoneTint = Color(0xFFEEF6F0)

    // Night mode, derived from the same constants.
    val NightBackground = Color(0xFF0A211A)
    val NightSurface = Color(0xFF0E2A21)
    val NightCard = Color(0xFF133428)
    val NightText = Color(0xFFF2EAD6)
    val NightTextSecondary = Color(0xFFB8C2B3)
    val NightDanger = Color(0xFFEF9A9A)
    val NightSuccess = Color(0xFF8FD19E)
}

/** Cairo (Google Fonts, SIL OFL) for the whole interface. The Quran text keeps its Uthmani font. */
val Cairo = FontFamily(
    Font(R.font.cairo_regular, FontWeight.Normal),
    Font(R.font.cairo_semibold, FontWeight.SemiBold),
    Font(R.font.cairo_bold, FontWeight.Bold),
)
val Hafs = FontFamily(Font(R.font.uthmanic_hafs))
/** Amiri Quran (OFL) for the Tanzil-style texts of the tajweed and imla'i editions, and the Mushaf page ornaments. */
val AmiriQuran = FontFamily(Font(R.font.amiri_quran))
/** Sura banners and ornate ayah brackets inside the Mushaf page (part of the page, not the interface). */
val MushafOrnament = AmiriQuran

/** Extra colors beyond Material roles. */
data class HusunColors(
    val gold: Color,
    val page: Color,
    val pageText: Color,
    val highlight: Color,
    /** accent color per fortress (icons, small labels) */
    val fortress: List<Color>,
    val done: Color,
    val missed: Color,
    val dark: Boolean,
    /** icon-circle tint per fortress */
    val fortressTint: List<Color> = HusunPalette.FortressTints,
    val goldLight: Color = HusunPalette.GoldLight,
    val green: Color = HusunPalette.Green,
    val greenDark: Color = HusunPalette.GreenDark,
    val textSecondary: Color = HusunPalette.TextSecondary,
    val card: Color = HusunPalette.Card,
    val doneTint: Color = HusunPalette.DoneTint,
    /** "today" column / highlight rows (cream with a gold hint) */
    val todayTint: Color = Color(0xFFF6EED8),
)

val LightHusunColors = HusunColors(
    gold = HusunPalette.Gold, page = HusunPalette.Cream, pageText = Color(0xFF1A1A1A), highlight = HusunPalette.GoldLight.copy(alpha = 0.40f),
    fortress = List(5) { HusunPalette.Green }, done = HusunPalette.Success, missed = HusunPalette.Danger, dark = false,
)

val DarkHusunColors = HusunColors(
    gold = HusunPalette.Gold, page = HusunPalette.NightSurface, pageText = HusunPalette.NightText, highlight = HusunPalette.Gold.copy(alpha = 0.30f),
    fortress = List(5) { HusunPalette.GoldLight }, done = HusunPalette.NightSuccess, missed = HusunPalette.NightDanger, dark = true,
    fortressTint = HusunPalette.FortressTints.map { it.copy(alpha = 0.14f) },
    green = HusunPalette.NightCard, greenDark = HusunPalette.NightSurface,
    textSecondary = HusunPalette.NightTextSecondary, card = HusunPalette.NightCard,
    doneTint = Color(0xFF1A4232), todayTint = Color(0xFF2A3A22),
)

val LocalHusunColors = staticCompositionLocalOf { LightHusunColors }

private val LightScheme = lightColorScheme(
    primary = HusunPalette.Green,
    onPrimary = HusunPalette.Cream,
    primaryContainer = HusunPalette.FortressTints[0],
    onPrimaryContainer = HusunPalette.GreenDark,
    // Selected chips, tonal buttons and indicators: primary green with cream text.
    secondary = HusunPalette.Gold,
    onSecondary = HusunPalette.GreenDark,
    secondaryContainer = HusunPalette.Green,
    onSecondaryContainer = HusunPalette.Cream,
    tertiary = HusunPalette.Gold,
    onTertiary = HusunPalette.GreenDark,
    tertiaryContainer = Color(0xFFF6EED8),
    onTertiaryContainer = HusunPalette.GreenDark,
    background = HusunPalette.Cream,
    onBackground = HusunPalette.Text,
    surface = HusunPalette.Card,
    onSurface = HusunPalette.Text,
    surfaceVariant = Color(0xFFF1EFE6),
    onSurfaceVariant = HusunPalette.TextSecondary,
    surfaceContainerLowest = HusunPalette.Card,
    surfaceContainerLow = HusunPalette.Card,
    surfaceContainer = HusunPalette.Card,
    surfaceContainerHigh = HusunPalette.Card,
    surfaceContainerHighest = Color(0xFFF1EFE6),
    surfaceTint = Color.Transparent,
    inverseSurface = HusunPalette.GreenDark,
    inverseOnSurface = HusunPalette.Cream,
    inversePrimary = HusunPalette.GoldLight,
    outline = HusunPalette.Gold,
    outlineVariant = Color(0xFFE6E0CC),
    error = HusunPalette.Danger,
    onError = Color.White,
    scrim = Color.Black,
)

private val DarkScheme = darkColorScheme(
    // The gold stays the same in night mode and becomes the action color on dark green.
    primary = HusunPalette.Gold,
    onPrimary = HusunPalette.GreenDark,
    primaryContainer = Color(0xFF1A4232),
    onPrimaryContainer = HusunPalette.NightText,
    secondary = HusunPalette.Gold,
    onSecondary = HusunPalette.GreenDark,
    secondaryContainer = HusunPalette.Gold,
    onSecondaryContainer = HusunPalette.GreenDark,
    tertiary = HusunPalette.GoldLight,
    onTertiary = HusunPalette.GreenDark,
    tertiaryContainer = Color(0xFF2A3A22),
    onTertiaryContainer = HusunPalette.NightText,
    background = HusunPalette.NightBackground,
    onBackground = HusunPalette.NightText,
    surface = HusunPalette.NightCard,
    onSurface = HusunPalette.NightText,
    surfaceVariant = HusunPalette.NightSurface,
    onSurfaceVariant = HusunPalette.NightTextSecondary,
    surfaceContainerLowest = HusunPalette.NightSurface,
    surfaceContainerLow = HusunPalette.NightCard,
    surfaceContainer = HusunPalette.NightCard,
    surfaceContainerHigh = HusunPalette.NightCard,
    surfaceContainerHighest = Color(0xFF1A4232),
    surfaceTint = Color.Transparent,
    inverseSurface = HusunPalette.NightText,
    inverseOnSurface = HusunPalette.GreenDark,
    inversePrimary = HusunPalette.Green,
    outline = HusunPalette.Gold,
    outlineVariant = Color(0xFF28473A),
    error = HusunPalette.NightDanger,
    onError = HusunPalette.GreenDark,
    scrim = Color.Black,
)

private fun typography(): Typography {
    val base = Typography()
    fun TextStyle.cairo(w: FontWeight = FontWeight.Normal) = copy(fontFamily = Cairo, fontWeight = w)
    return Typography(
        displayLarge = base.displayLarge.cairo(FontWeight.Bold),
        displayMedium = base.displayMedium.cairo(FontWeight.Bold),
        displaySmall = base.displaySmall.cairo(FontWeight.Bold).copy(fontSize = 32.sp),
        headlineLarge = base.headlineLarge.cairo(FontWeight.Bold),
        headlineMedium = base.headlineMedium.cairo(FontWeight.Bold).copy(fontSize = 26.sp),
        headlineSmall = base.headlineSmall.cairo(FontWeight.Bold).copy(fontSize = 22.sp),
        // Screen titles: Bold ~24sp. Card titles: SemiBold ~17sp. Secondary text: Regular ~14sp.
        titleLarge = base.titleLarge.cairo(FontWeight.Bold).copy(fontSize = 24.sp, lineHeight = 34.sp),
        titleMedium = base.titleMedium.cairo(FontWeight.SemiBold).copy(fontSize = 17.sp, lineHeight = 26.sp),
        titleSmall = base.titleSmall.cairo(FontWeight.SemiBold).copy(fontSize = 15.sp),
        bodyLarge = base.bodyLarge.cairo().copy(fontSize = 16.sp, lineHeight = 26.sp),
        bodyMedium = base.bodyMedium.cairo().copy(fontSize = 14.sp, lineHeight = 22.sp),
        bodySmall = base.bodySmall.cairo().copy(fontSize = 12.sp, lineHeight = 18.sp),
        labelLarge = base.labelLarge.cairo(FontWeight.Bold).copy(fontSize = 15.sp),
        labelMedium = base.labelMedium.cairo(FontWeight.SemiBold),
        labelSmall = base.labelSmall.cairo(FontWeight.SemiBold),
    )
}

/** Cards and fields ~24dp, chips and buttons fully rounded. */
private val HusunShapes = Shapes(
    extraSmall = RoundedCornerShape(24.dp),
    small = RoundedCornerShape(50),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun HusunTheme(themeSetting: Int, content: @Composable () -> Unit) {
    val dark = when (themeSetting) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalHusunColors provides if (dark) DarkHusunColors else LightHusunColors) {
        MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, typography = typography(), shapes = HusunShapes) {
            CompositionLocalProvider(androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.bodyLarge, content = content)
        }
    }
}

val QuranTextStyle = TextStyle(fontFamily = Hafs)
