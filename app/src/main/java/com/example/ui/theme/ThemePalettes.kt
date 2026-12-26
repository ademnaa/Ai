package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.abs

data class ThemePalettePreset(
    val id: String,
    val nameArabic: String,
    val primaryLight: Color,
    val primaryDark: Color,
    val secondaryLight: Color,
    val secondaryDark: Color,
    val lightBgTint: Color = Color(0xFFFAF7F2),
    val darkBg: Color = Color(0xFF0E1113)
)

object ThemePalettes {
    const val CUSTOM_ID = "custom"

    val presets: List<ThemePalettePreset> = listOf(
        ThemePalettePreset(
            id = "emerald",
            nameArabic = "زمردي إسلامي",
            primaryLight = Color(0xFF0B7A68),
            primaryDark = Color(0xFF1CC8A7),
            secondaryLight = Color(0xFFB0883E),
            secondaryDark = Color(0xFFE0BA72),
            lightBgTint = Color(0xFFFAF7F2),
            darkBg = Color(0xFF0E1113)
        ),
        ThemePalettePreset(
            id = "royal_gold",
            nameArabic = "ذهبي ملكي",
            primaryLight = Color(0xFF8C6514),
            primaryDark = Color(0xFFE5BE63),
            secondaryLight = Color(0xFF1F6F5C),
            secondaryDark = Color(0xFF4CC9AE),
            lightBgTint = Color(0xFFFCF8F0),
            darkBg = Color(0xFF12100C)
        ),
        ThemePalettePreset(
            id = "sapphire",
            nameArabic = "أزرق ياقوتي",
            primaryLight = Color(0xFF164F94),
            primaryDark = Color(0xFF6DAEFF),
            secondaryLight = Color(0xFFB08A3C),
            secondaryDark = Color(0xFFE2BE73),
            lightBgTint = Color(0xFFF6F8FC),
            darkBg = Color(0xFF0C1016)
        ),
        ThemePalettePreset(
            id = "amethyst",
            nameArabic = "بنفسجي أندلسي",
            primaryLight = Color(0xFF69359C),
            primaryDark = Color(0xFFC29BFF),
            secondaryLight = Color(0xFFAE7E3E),
            secondaryDark = Color(0xFFE3BA7E),
            lightBgTint = Color(0xFFFAF6FC),
            darkBg = Color(0xFF110D16)
        ),
        ThemePalettePreset(
            id = "ruby",
            nameArabic = "عنّابي عقيقي",
            primaryLight = Color(0xFF8E2438),
            primaryDark = Color(0xFFFF889C),
            secondaryLight = Color(0xFFB0863B),
            secondaryDark = Color(0xFFE5BF76),
            lightBgTint = Color(0xFFFCF6F6),
            darkBg = Color(0xFF150D10)
        ),
        ThemePalettePreset(
            id = "teal",
            nameArabic = "تركوازي مغاربي",
            primaryLight = Color(0xFF0A6F82),
            primaryDark = Color(0xFF4DD4EB),
            secondaryLight = Color(0xFFA87B3A),
            secondaryDark = Color(0xFFDDB776),
            lightBgTint = Color(0xFFF4FAFB),
            darkBg = Color(0xFF0B1214)
        ),
        ThemePalettePreset(
            id = "olive",
            nameArabic = "زيتوني قدسي",
            primaryLight = Color(0xFF4A6B22),
            primaryDark = Color(0xFFA5D168),
            secondaryLight = Color(0xFFA88337),
            secondaryDark = Color(0xFFDDBB6E),
            lightBgTint = Color(0xFFF8FAF3),
            darkBg = Color(0xFF10130C)
        ),
        ThemePalettePreset(
            id = "slate",
            nameArabic = "رمادي حريري",
            primaryLight = Color(0xFF394B59),
            primaryDark = Color(0xFF9EB5C7),
            secondaryLight = Color(0xFFB0883E),
            secondaryDark = Color(0xFFE0BA72),
            lightBgTint = Color(0xFFF6F7F8),
            darkBg = Color(0xFF0F1113)
        )
    )

    fun resolve(themeColorId: String, customHue: Float): ThemePalettePreset {
        if (themeColorId == CUSTOM_ID) {
            val h = ((customHue % 360f) + 360f) % 360f
            val goldHue = (h + 45f) % 360f
            return ThemePalettePreset(
                id = CUSTOM_ID,
                nameArabic = "لون مخصّص",
                primaryLight = hslToColor(h, 0.72f, 0.31f),
                primaryDark = hslToColor(h, 0.74f, 0.66f),
                secondaryLight = hslToColor(goldHue, 0.56f, 0.42f),
                secondaryDark = hslToColor(goldHue, 0.68f, 0.68f),
                lightBgTint = hslToColor(h, 0.25f, 0.975f),
                darkBg = hslToColor(h, 0.20f, 0.065f)
            )
        }
        return presets.firstOrNull { it.id == themeColorId } ?: presets.first()
    }

    fun hslToColor(h: Float, s: Float, l: Float): Color {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
            alpha = 1f
        )
    }
}
