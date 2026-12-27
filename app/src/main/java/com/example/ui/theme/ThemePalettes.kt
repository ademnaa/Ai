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
    val lightBgTint: Color = Color(0xFFF6F2E8),
    val darkBg: Color = Color(0xFF071612)
)

object ThemePalettes {
    const val CUSTOM_ID = "custom"

    val presets: List<ThemePalettePreset> = listOf(
        ThemePalettePreset(
            id = "emerald",
            nameArabic = "النعناعي الزمردي",
            primaryLight = Color(0xFF0B7A58),
            primaryDark = Color(0xFF1FD193),
            secondaryLight = Color(0xFFB0883E),
            secondaryDark = Color(0xFFDFBE73),
            lightBgTint = Color(0xFFF6F2E8),
            darkBg = Color(0xFF071612)
        ),
        ThemePalettePreset(
            id = "royal_gold",
            nameArabic = "الذهبي الملكي",
            primaryLight = Color(0xFF8C6514),
            primaryDark = Color(0xFFEDBF5C),
            secondaryLight = Color(0xFF1F6F5C),
            secondaryDark = Color(0xFF39D29F),
            lightBgTint = Color(0xFFFCF8F0),
            darkBg = Color(0xFF12100B)
        ),
        ThemePalettePreset(
            id = "sapphire",
            nameArabic = "الأزرق الياقوتي",
            primaryLight = Color(0xFF164F94),
            primaryDark = Color(0xFF66A8FF),
            secondaryLight = Color(0xFFB08A3C),
            secondaryDark = Color(0xFFE2BE73),
            lightBgTint = Color(0xFFF6F8FC),
            darkBg = Color(0xFF0B111A)
        ),
        ThemePalettePreset(
            id = "amethyst",
            nameArabic = "البنفسجي الأندلسي",
            primaryLight = Color(0xFF69359C),
            primaryDark = Color(0xFFC29BFF),
            secondaryLight = Color(0xFFAE7E3E),
            secondaryDark = Color(0xFFE3BA7E),
            lightBgTint = Color(0xFFFAF6FC),
            darkBg = Color(0xFF110D18)
        ),
        ThemePalettePreset(
            id = "ruby",
            nameArabic = "المرجاني العقيقي",
            primaryLight = Color(0xFF9C2C40),
            primaryDark = Color(0xFFF46D75),
            secondaryLight = Color(0xFFB0863B),
            secondaryDark = Color(0xFFE5BF76),
            lightBgTint = Color(0xFFFCF6F6),
            darkBg = Color(0xFF170D10)
        ),
        ThemePalettePreset(
            id = "teal",
            nameArabic = "الفيروزي المغاربي",
            primaryLight = Color(0xFF0A6F82),
            primaryDark = Color(0xFF28B5BA),
            secondaryLight = Color(0xFFA87B3A),
            secondaryDark = Color(0xFFDDB776),
            lightBgTint = Color(0xFFF4FAFB),
            darkBg = Color(0xFF081417)
        ),
        ThemePalettePreset(
            id = "olive",
            nameArabic = "الزيتوني القدسي",
            primaryLight = Color(0xFF4A6B22),
            primaryDark = Color(0xFFA5D168),
            secondaryLight = Color(0xFFA88337),
            secondaryDark = Color(0xFFDDBB6E),
            lightBgTint = Color(0xFFF8FAF3),
            darkBg = Color(0xFF0F140B)
        ),
        ThemePalettePreset(
            id = "slate",
            nameArabic = "الرمادي الحريري",
            primaryLight = Color(0xFF394B59),
            primaryDark = Color(0xFF9EB5C7),
            secondaryLight = Color(0xFFB0883E),
            secondaryDark = Color(0xFFE0BA72),
            lightBgTint = Color(0xFFF6F7F8),
            darkBg = Color(0xFF0E1215)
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
                primaryDark = hslToColor(h, 0.74f, 0.62f),
                secondaryLight = hslToColor(goldHue, 0.56f, 0.42f),
                secondaryDark = hslToColor(goldHue, 0.68f, 0.68f),
                lightBgTint = hslToColor(h, 0.25f, 0.975f),
                darkBg = hslToColor(h, 0.40f, 0.06f)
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
