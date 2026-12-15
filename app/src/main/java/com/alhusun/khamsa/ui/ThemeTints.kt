package com.alhusun.khamsa.ui

import androidx.compose.ui.graphics.Color
import kotlin.math.pow

/**
 * Background tints of «مصحف التفسير الموضوعي الملون»: 8 soft colours (pale blue, pink, cream, pale green, lavender,
 * peach, pale yellow, mint) cycling by segment order. «خفيف» is the default intensity, «متوسط» a little stronger.
 * Night mode uses deeper, desaturated versions. Every tint keeps the page text at a contrast of at least 4.5:1.
 */
object ThemeTints {
    val names = listOf("أزرق فاتح", "وردي", "كريمي", "أخضر فاتح", "بنفسجي فاتح", "خوخي", "أصفر فاتح", "نعناعي")

    private val lightSoft = listOf(0xFFE1EEF8, 0xFFFAE1E9, 0xFFF5EBD3, 0xFFE0F0DC, 0xFFE9E3F4, 0xFFFCE6D6, 0xFFFAF4CF, 0xFFD9F2EC)
    private val lightMedium = listOf(0xFFC9E0F3, 0xFFF5CBDA, 0xFFEEDDB6, 0xFFC9E6C3, 0xFFD8CFEE, 0xFFF8D2B8, 0xFFF4EAA9, 0xFFBFE8DE)
    private val darkSoft = listOf(0xFF1E3442, 0xFF3E2731, 0xFF3D3522, 0xFF223A29, 0xFF2F2A40, 0xFF402E24, 0xFF3A381F, 0xFF1F3B37)
    private val darkMedium = listOf(0xFF27475C, 0xFF553244, 0xFF54482B, 0xFF2C5035, 0xFF3F3858, 0xFF583D2E, 0xFF4F4C27, 0xFF285149)

    /** Tint of colour slot [index] (0..7). [medium] = «متوسط»; [dark] = night mode. */
    fun tint(index: Int, dark: Boolean, medium: Boolean): Color =
        Color((if (dark) (if (medium) darkMedium else darkSoft) else (if (medium) lightMedium else lightSoft))[Math.floorMod(index, 8)])

    /** Thin darker border for the legend's colour chip. */
    fun border(index: Int, dark: Boolean): Color {
        val t = tint(index, dark, medium = true)
        return if (dark) lerp(t, Color.White, 0.35f) else lerp(t, Color.Black, 0.25f)
    }

    private fun lerp(a: Color, b: Color, f: Float) = Color(a.red + (b.red - a.red) * f, a.green + (b.green - a.green) * f, a.blue + (b.blue - a.blue) * f, 1f)

    /** WCAG contrast ratio between two opaque colours. */
    fun contrast(a: Color, b: Color): Double {
        fun lum(c: Color): Double {
            fun ch(v: Float) = if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
            return 0.2126 * ch(c.red) + 0.7152 * ch(c.green) + 0.0722 * ch(c.blue)
        }
        val (x, y) = lum(a) to lum(b)
        return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
    }
}
