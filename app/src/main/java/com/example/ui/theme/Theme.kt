package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Immutable
data class RecitationSemanticColors(
    val matchedWord: Color,
    val matchedBg: Color,
    val currentWordBg: Color,
    val currentUnderline: Color,
    val missedWord: Color,
    val missedBg: Color,
    val hintedWord: Color,
    val hintedBg: Color,
    val hiddenPill: Color,
    val hiddenPillBorder: Color,
    val cardBorder: Color,
    val activeCardBorder: Color
)

private val DefaultSemanticColors = RecitationSemanticColors(
    matchedWord = EmeraldPrimaryLight,
    matchedBg = EmeraldContainerLight.copy(alpha = 0.42f),
    currentWordBg = GoldContainerLight.copy(alpha = 0.85f),
    currentUnderline = GoldSecondaryLight,
    missedWord = TerracottaTertiaryLight,
    missedBg = TerracottaContainerLight.copy(alpha = 0.88f),
    hintedWord = GoldSecondaryLight,
    hintedBg = GoldContainerLight.copy(alpha = 0.9f),
    hiddenPill = Color(0xFFEAE3D5),
    hiddenPillBorder = Color(0xFFD7CEBC),
    cardBorder = HairlineBorderLight,
    activeCardBorder = EmeraldPrimaryLight.copy(alpha = 0.45f)
)

val LocalRecitationColors = staticCompositionLocalOf { DefaultSemanticColors }

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

private fun buildLightColorScheme(p: ThemePalettePreset): ColorScheme {
    val primaryContainer = lerp(Color.White, p.primaryLight, 0.16f)
    val onPrimaryContainer = lerp(Color.Black, p.primaryLight, 0.56f)
    val secondaryContainer = lerp(Color.White, p.secondaryLight, 0.18f)
    val onSecondaryContainer = lerp(Color.Black, p.secondaryLight, 0.52f)
    val onPrimary = if (p.primaryLight.luminance() > 0.48f) Color(0xFF101315) else Color.White
    val onSecondary = if (p.secondaryLight.luminance() > 0.5f) Color(0xFF101315) else Color.White
    val canvasBg = lerp(p.lightBgTint, p.primaryLight, 0.02f)
    val surfaceVariant = lerp(canvasBg, Color(0xFF1B2420), 0.06f)
    val surfaceHigh = lerp(canvasBg, Color(0xFF1B2420), 0.11f)
    val outline = lerp(canvasBg, Color(0xFF1B2420), 0.19f)
    val softInk = Color(0xFF111916)
    val mutedInk = Color(0xFF4F605A)

    return lightColorScheme(
        primary = p.primaryLight,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = p.secondaryLight,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = TerracottaTertiaryLight,
        onTertiary = OnTerracottaLight,
        tertiaryContainer = TerracottaContainerLight,
        onTertiaryContainer = OnTerracottaContainerLight,
        background = canvasBg,
        onBackground = softInk,
        surface = canvasBg,
        onSurface = softInk,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFFDFBF7),
        surfaceContainer = surfaceVariant,
        surfaceContainerHigh = surfaceHigh,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = mutedInk,
        outlineVariant = outline,
        outline = outline
    )
}

private fun buildDarkColorScheme(p: ThemePalettePreset): ColorScheme {
    val primaryContainer = lerp(p.darkBg, p.primaryDark, 0.22f)
    val onPrimaryContainer = lerp(Color.White, p.primaryDark, 0.35f)
    val secondaryContainer = lerp(p.darkBg, p.secondaryDark, 0.18f)
    val onSecondaryContainer = lerp(Color.White, p.secondaryDark, 0.28f)
    val onPrimary = if (p.primaryDark.luminance() > 0.42f) Color(0xFF042419) else Color.White
    val onSecondary = if (p.secondaryDark.luminance() > 0.45f) Color(0xFF261B06) else Color.White
    val canvasBg = p.darkBg
    val cardDark = lerp(canvasBg, Color(0xFF152C24), 0.62f)
    val variantDark = lerp(canvasBg, Color(0xFF1D3B31), 0.68f)
    val highDark = lerp(canvasBg, Color(0xFF264C3F), 0.72f)
    val borderDark = lerp(cardDark, p.primaryDark, 0.22f)

    return darkColorScheme(
        primary = p.primaryDark,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = p.secondaryDark,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = TerracottaTertiaryDark,
        onTertiary = OnTerracottaDark,
        tertiaryContainer = TerracottaContainerDark,
        onTertiaryContainer = OnTerracottaContainerDark,
        background = canvasBg,
        onBackground = Color(0xFFF2EDE2),
        surface = canvasBg,
        onSurface = Color(0xFFF2EDE2),
        surfaceContainerLowest = cardDark,
        surfaceContainerLow = cardDark,
        surfaceContainer = variantDark,
        surfaceContainerHigh = highDark,
        surfaceVariant = variantDark,
        onSurfaceVariant = Color(0xFF9BB2A7),
        outlineVariant = borderDark,
        outline = borderDark
    )
}

@Composable
fun WaRattilTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themeColorId: String = "emerald",
    customThemeHue: Float = 168f,
    content: @Composable () -> Unit
) {
    val palette = remember(themeColorId, customThemeHue) {
        ThemePalettes.resolve(themeColorId, customThemeHue)
    }
    val colorScheme = remember(palette, darkTheme) {
        if (darkTheme) buildDarkColorScheme(palette) else buildLightColorScheme(palette)
    }
    val semanticColors = remember(colorScheme, darkTheme) {
        RecitationSemanticColors(
            matchedWord = colorScheme.primary,
            matchedBg = colorScheme.primaryContainer.copy(alpha = if (darkTheme) 0.55f else 0.48f),
            currentWordBg = colorScheme.secondaryContainer.copy(alpha = if (darkTheme) 0.72f else 0.85f),
            currentUnderline = colorScheme.secondary,
            missedWord = colorScheme.tertiary,
            missedBg = colorScheme.tertiaryContainer.copy(alpha = 0.85f),
            hintedWord = colorScheme.secondary,
            hintedBg = colorScheme.secondaryContainer.copy(alpha = 0.85f),
            hiddenPill = if (darkTheme) Color(0xFF1A3129) else Color(0xFFEAE3D5),
            hiddenPillBorder = if (darkTheme) Color(0xFF2B4D41) else Color(0xFFD7CEBC),
            cardBorder = colorScheme.outlineVariant,
            activeCardBorder = colorScheme.primary.copy(alpha = 0.55f)
        )
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalRecitationColors provides semanticColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
