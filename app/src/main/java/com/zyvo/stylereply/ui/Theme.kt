package com.zyvo.stylereply.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class DesignColors(
    val dark: Boolean,
    val bg: Color,
    val card: Color,
    val text1: Color,
    val text2: Color,
    val accent: Color,
    val onAccent: Color,
    val border: Color,
    val variantBg: Color,
    val greenBg: Color,
    val greenText: Color,
    val redBg: Color,
    val redText: Color
)

val LocalDesign = staticCompositionLocalOf { roseLight() }

fun roseLight() = DesignColors(
    dark = false, bg = Color(0xFFFDF7F4), card = Color.White,
    text1 = Color(0xFF2A2024), text2 = Color(0xFF9A858C),
    accent = Color(0xFFD81B60), onAccent = Color.White,
    border = Color(0xFFF0E4E8), variantBg = Color(0xFFFDF3F6),
    greenBg = Color(0xFFE5F6EC), greenText = Color(0xFF1B7A43),
    redBg = Color(0xFFFDEBEC), redText = Color(0xFFD93F4B)
)

fun roseDark() = DesignColors(
    dark = true, bg = Color(0xFF151014), card = Color(0xFF211A1F),
    text1 = Color(0xFFF5EDF1), text2 = Color(0xFFA99AA2),
    accent = Color(0xFFF472B6), onAccent = Color(0xFF22131C),
    border = Color(0xFF362B33), variantBg = Color(0xFF2A2028),
    greenBg = Color(0xFF173B2C), greenText = Color(0xFF5EE0A0),
    redBg = Color(0xFF3D2028), redText = Color(0xFFFF8A95)
)

fun velvet() = DesignColors(
    dark = true, bg = Color(0xFF121217), card = Color(0xFF1E1C24),
    text1 = Color(0xFFF2EFF4), text2 = Color(0xFF9E95AB),
    accent = Color(0xFFF472B6), onAccent = Color(0xFF18121A),
    border = Color(0xFF302C38), variantBg = Color(0xFF26222E),
    greenBg = Color(0xFF173B2C), greenText = Color(0xFF5EE0A0),
    redBg = Color(0xFF3D2028), redText = Color(0xFFFF8A95)
)

fun coralLight() = DesignColors(
    dark = false, bg = Color(0xFFF4F5F7), card = Color.White,
    text1 = Color(0xFF1A1A1A), text2 = Color(0xFF8A8A8E),
    accent = Color(0xFFFF5A5F), onAccent = Color.White,
    border = Color(0xFFE5E6EA), variantBg = Color(0xFFF7F7F9),
    greenBg = Color(0xFFE6F6EC), greenText = Color(0xFF1B7A43),
    redBg = Color(0xFFFDECEC), redText = Color(0xFFE0453A)
)

fun coralDark() = DesignColors(
    dark = true, bg = Color(0xFF121214), card = Color(0xFF1E1E20),
    text1 = Color(0xFFF2F2F4), text2 = Color(0xFF9A9AA0),
    accent = Color(0xFFFF7B7F), onAccent = Color(0xFF1E1213),
    border = Color(0xFF2E2E32), variantBg = Color(0xFF26262A),
    greenBg = Color(0xFF173B2C), greenText = Color(0xFF5EE0A0),
    redBg = Color(0xFF3D2028), redText = Color(0xFFFF8A95)
)

fun colorsFor(design: String, systemDark: Boolean): DesignColors = when (design) {
    "2" -> velvet()
    "3" -> if (systemDark) coralDark() else coralLight()
    else -> if (systemDark) roseDark() else roseLight()
}

@Composable
fun StyleReplyTheme(design: String, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val c = colorsFor(design, dark)
    val scheme = if (c.dark) {
        darkColorScheme(
            primary = c.accent, onPrimary = c.onAccent,
            surface = c.card, onSurface = c.text1,
            background = c.bg, onBackground = c.text1,
            outline = c.border
        )
    } else {
        lightColorScheme(
            primary = c.accent, onPrimary = c.onAccent,
            surface = c.card, onSurface = c.text1,
            background = c.bg, onBackground = c.text1,
            outline = c.border
        )
    }
    CompositionLocalProvider(LocalDesign provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
