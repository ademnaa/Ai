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
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private fun buildLightColorScheme(p: ThemePalettePreset): ColorScheme {
    val primaryContainer = lerp(Color.White, p.primaryLight, 0.16f)
    val onPrimaryContainer = lerp(Color.Black, p.primaryLight, 0.48f)
    val secondaryContainer = lerp(Color.White, p.secondaryLight, 0.18f)
    val onSecondaryContainer = lerp(Color.Black, p.secondaryLight, 0.45f)
    val onPrimary = if (p.primaryLight.luminance() > 0.48f) Color(0xFF141414) else Color.White
    val onSecondary = if (p.secondaryLight.luminance() > 0.5f) Color(0xFF141414) else Color.White
    val surfaceVariant = lerp(p.lightBgTint, p.primaryLight, 0.06f)
    val outline = lerp(p.lightBgTint, Color(0xFF424242), 0.14f)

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
        background = p.lightBgTint,
        onBackground = InkOnSurfaceLight,
        surface = p.lightBgTint,
        onSurface = InkOnSurfaceLight,
        surfaceContainerLow = Color.White,
        surfaceContainer = surfaceVariant,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = MutedInkLight,
        outlineVariant = outline,
        outline = outline
    )
}

private fun buildDarkColorScheme(p: ThemePalettePreset): ColorScheme {
    val primaryContainer = lerp(p.darkBg, p.primaryDark, 0.24f)
    val onPrimaryContainer = lerp(Color.White, p.primaryDark, 0.40f)
    val secondaryContainer = lerp(p.darkBg, p.secondaryDark, 0.22f)
    val onSecondaryContainer = lerp(Color.White, p.secondaryDark, 0.36f)
    val onPrimary = if (p.primaryDark.luminance() > 0.45f) Color(0xFF0A1412) else Color.White
    val onSecondary = if (p.secondaryDark.luminance() > 0.45f) Color(0xFF1C1406) else Color.White
    val cardDark = lerp(p.darkBg, Color.White, 0.055f)
    val variantDark = lerp(p.darkBg, p.primaryDark, 0.10f)
    val borderDark = lerp(p.darkBg, Color.White, 0.14f)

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
        background = p.darkBg,
        onBackground = MoonlightInkDark,
        surface = p.darkBg,
        onSurface = MoonlightInkDark,
        surfaceContainerLow = cardDark,
        surfaceContainer = variantDark,
        surfaceVariant = variantDark,
        onSurfaceVariant = MutedMoonlightDark,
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
            hiddenPill = if (darkTheme) Color(0xFF222A2E) else Color(0xFFEAE3D5),
            hiddenPillBorder = if (darkTheme) Color(0xFF313C42) else Color(0xFFD7CEBC),
            cardBorder = colorScheme.outlineVariant,
            activeCardBorder = colorScheme.primary.copy(alpha = 0.52f)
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
