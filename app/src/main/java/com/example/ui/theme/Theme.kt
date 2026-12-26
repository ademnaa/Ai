package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimaryLight,
    onPrimary = OnEmeraldLight,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = OnEmeraldContainerLight,
    secondary = GoldSecondaryLight,
    onSecondary = OnGoldLight,
    secondaryContainer = GoldContainerLight,
    onSecondaryContainer = OnGoldContainerLight,
    tertiary = TerracottaTertiaryLight,
    onTertiary = OnTerracottaLight,
    tertiaryContainer = TerracottaContainerLight,
    onTertiaryContainer = OnTerracottaContainerLight,
    background = IvoryBackgroundLight,
    onBackground = InkOnSurfaceLight,
    surface = IvoryBackgroundLight,
    onSurface = InkOnSurfaceLight,
    surfaceContainerLow = ParchmentCardLight,
    surfaceContainer = WarmSurfaceVariantLight,
    surfaceVariant = WarmSurfaceVariantLight,
    onSurfaceVariant = MutedInkLight,
    outlineVariant = HairlineBorderLight,
    outline = HairlineBorderLight
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = OnEmeraldDark,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = OnEmeraldContainerDark,
    secondary = GoldSecondaryDark,
    onSecondary = OnGoldDark,
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = OnGoldContainerDark,
    tertiary = TerracottaTertiaryDark,
    onTertiary = OnTerracottaDark,
    tertiaryContainer = TerracottaContainerDark,
    onTertiaryContainer = OnTerracottaContainerDark,
    background = ObsidianBackgroundDark,
    onBackground = MoonlightInkDark,
    surface = ObsidianBackgroundDark,
    onSurface = MoonlightInkDark,
    surfaceContainerLow = EveningCardDark,
    surfaceContainer = EveningSurfaceVariantDark,
    surfaceVariant = EveningSurfaceVariantDark,
    onSurfaceVariant = MutedMoonlightDark,
    outlineVariant = HairlineBorderDark,
    outline = HairlineBorderDark
)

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

private val LightSemanticColors = RecitationSemanticColors(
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

private val DarkSemanticColors = RecitationSemanticColors(
    matchedWord = EmeraldPrimaryDark,
    matchedBg = EmeraldContainerDark.copy(alpha = 0.55f),
    currentWordBg = GoldContainerDark.copy(alpha = 0.72f),
    currentUnderline = GoldSecondaryDark,
    missedWord = TerracottaTertiaryDark,
    missedBg = TerracottaContainerDark.copy(alpha = 0.85f),
    hintedWord = GoldSecondaryDark,
    hintedBg = GoldContainerDark.copy(alpha = 0.85f),
    hiddenPill = Color(0xFF222A2E),
    hiddenPillBorder = Color(0xFF313C42),
    cardBorder = HairlineBorderDark,
    activeCardBorder = EmeraldPrimaryDark.copy(alpha = 0.55f)
)

val LocalRecitationColors = staticCompositionLocalOf { LightSemanticColors }

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun WaRattilTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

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
