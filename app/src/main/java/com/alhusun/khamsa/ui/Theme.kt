package com.alhusun.khamsa.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.sp
import com.alhusun.khamsa.R

val Amiri = FontFamily(Font(R.font.amiri, FontWeight.Normal), Font(R.font.amiri_bold, FontWeight.Bold))
val Hafs = FontFamily(Font(R.font.uthmanic_hafs))
/** Amiri Quran (OFL) for the Tanzil-style texts of the tajweed and imla'i editions. */
val AmiriQuran = FontFamily(Font(R.font.amiri_quran))

/** Extra colors beyond Material roles. */
data class HusunColors(
    val gold: Color,
    val page: Color,
    val pageText: Color,
    val highlight: Color,
    val fortress: List<Color>,
    val done: Color,
    val missed: Color,
    val dark: Boolean,
)

val LocalHusunColors = staticCompositionLocalOf {
    HusunColors(Color(0xFFC9A227), Color(0xFFFFFBF0), Color(0xFF1A1A1A), Color(0x55E8C872), emptyList(), Color(0xFF2E7D5B), Color(0xFFC0504D), false)
}

private val LightScheme = lightColorScheme(
    primary = Color(0xFF14513F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDE8DC),
    onPrimaryContainer = Color(0xFF062A20),
    secondary = Color(0xFF8A6D1C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF6E7B8),
    onSecondaryContainer = Color(0xFF2E2300),
    tertiary = Color(0xFF2D5D7B),
    background = Color(0xFFF8F4EA),
    onBackground = Color(0xFF1C1B17),
    surface = Color(0xFFFFFCF5),
    onSurface = Color(0xFF1C1B17),
    surfaceVariant = Color(0xFFECE6D6),
    onSurfaceVariant = Color(0xFF4B4639),
    outline = Color(0xFF8C8571),
    error = Color(0xFFB3261E),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF8FD3B6),
    onPrimary = Color(0xFF003828),
    primaryContainer = Color(0xFF1C4A3B),
    onPrimaryContainer = Color(0xFFCDE8DC),
    secondary = Color(0xFFE6C66B),
    onSecondary = Color(0xFF3A2E00),
    secondaryContainer = Color(0xFF4F410F),
    onSecondaryContainer = Color(0xFFF6E7B8),
    tertiary = Color(0xFF9CCBEA),
    background = Color(0xFF0F1513),
    onBackground = Color(0xFFE3E3DC),
    surface = Color(0xFF151C19),
    onSurface = Color(0xFFE3E3DC),
    surfaceVariant = Color(0xFF26302B),
    onSurfaceVariant = Color(0xFFC0C9C2),
    outline = Color(0xFF8A938D),
)

private fun typography(): Typography {
    val base = Typography()
    return base.copy(
        displaySmall = base.displaySmall.copy(fontFamily = Amiri, fontWeight = FontWeight.Bold),
        headlineMedium = base.headlineMedium.copy(fontFamily = Amiri, fontWeight = FontWeight.Bold),
        headlineSmall = base.headlineSmall.copy(fontFamily = Amiri, fontWeight = FontWeight.Bold),
        titleLarge = base.titleLarge.copy(fontFamily = Amiri, fontWeight = FontWeight.Bold, fontSize = 24.sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 17.sp),
        bodyLarge = base.bodyLarge.copy(fontSize = 17.sp, lineHeight = 26.sp),
        bodyMedium = base.bodyMedium.copy(fontSize = 15.sp, lineHeight = 23.sp),
        labelLarge = base.labelLarge.copy(fontSize = 15.sp),
    )
}

@Composable
fun HusunTheme(themeSetting: Int, content: @Composable () -> Unit) {
    val dark = when (themeSetting) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    val colors = if (dark) HusunColors(
        gold = Color(0xFFE6C66B), page = Color(0xFF121816), pageText = Color(0xFFE9E4D4), highlight = Color(0x5543A47F),
        fortress = listOf(Color(0xFF6FB7D6), Color(0xFFE6C66B), Color(0xFFD99A7E), Color(0xFF9AD0A8), Color(0xFFC6A6E8)),
        done = Color(0xFF5FBF8F), missed = Color(0xFFE07A73), dark = true,
    ) else HusunColors(
        gold = Color(0xFFC9A227), page = Color(0xFFFFFBF0), pageText = Color(0xFF1A1A1A), highlight = Color(0x66E8C872),
        fortress = listOf(Color(0xFF2D6E8E), Color(0xFFA67C00), Color(0xFFA0522D), Color(0xFF2E7D5B), Color(0xFF6A4C93)),
        done = Color(0xFF2E7D5B), missed = Color(0xFFC0504D), dark = false,
    )
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalHusunColors provides colors) {
        MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, typography = typography(), content = content)
    }
}

val QuranTextStyle = TextStyle(fontFamily = Hafs)
