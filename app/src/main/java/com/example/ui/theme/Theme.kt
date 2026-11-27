package com.example.ui.theme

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
import androidx.compose.ui.unit.dp

@Immutable
data class BirrTapExtendedColors(
    val gold: Color,
    val goldGlow: Color,
    val emerald: Color,
    val emeraldContainer: Color,
    val crimson: Color,
    val cardElevated: Color,
    val subtleBorder: Color,
    val medalGold: Color,
    val medalSilver: Color,
    val medalBronze: Color,
)

val LocalBirrTapColors = staticCompositionLocalOf {
    BirrTapExtendedColors(
        gold = EthiopianGold,
        goldGlow = EthiopianGoldLight,
        emerald = HighlandEmerald,
        emeraldContainer = HighlandEmeraldContainer,
        crimson = AbyssinianCrimson,
        cardElevated = ObsidianSurfaceElevated,
        subtleBorder = ObsidianOutline,
        medalGold = MedalGold,
        medalSilver = MedalSilver,
        medalBronze = MedalBronze,
    )
}

private val BirrTapDarkColorScheme = darkColorScheme(
    primary = EthiopianGold,
    onPrimary = Color(0xFF1A1200),
    primaryContainer = Color(0xFF3E2D00),
    onPrimaryContainer = EthiopianGoldLight,
    secondary = HighlandEmerald,
    onSecondary = Color(0xFF002114),
    secondaryContainer = HighlandEmeraldContainer,
    onSecondaryContainer = Color(0xFF8EF5C9),
    tertiary = AbyssinianCrimson,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF471516),
    onTertiaryContainer = Color(0xFFFFB3B4),
    background = ObsidianBackground,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceElevated,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF232D36),
    error = AbyssinianCrimson,
    onError = Color.White,
)

private val BirrTapLightColorScheme = lightColorScheme(
    primary = EthiopianGoldDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFEAB0),
    onPrimaryContainer = Color(0xFF332200),
    secondary = HighlandEmeraldDark,
    onSecondary = Color.White,
    secondaryContainer = HighlandEmeraldLightContainer,
    onSecondaryContainer = Color(0xFF00331F),
    tertiary = AbyssinianCrimsonDark,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDAD9),
    onTertiaryContainer = Color(0xFF410004),
    background = ParchmentBackground,
    onBackground = ParchmentTextPrimary,
    surface = ParchmentSurface,
    onSurface = ParchmentTextPrimary,
    surfaceVariant = ParchmentSurfaceElevated,
    onSurfaceVariant = ParchmentTextSecondary,
    surfaceContainer = ParchmentSurface,
    surfaceContainerHigh = ParchmentSurfaceElevated,
    surfaceContainerHighest = ParchmentSurfaceHighest,
    outline = ParchmentOutline,
    outlineVariant = Color(0xFFE5DFD0),
    error = AbyssinianCrimsonDark,
    onError = Color.White,
)

private val BirrTapShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun BirrTapTheme(
    darkTheme: Boolean = true,
    isAmharic: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) BirrTapDarkColorScheme else BirrTapLightColorScheme
    val extendedColors = if (darkTheme) {
        BirrTapExtendedColors(
            gold = EthiopianGold,
            goldGlow = EthiopianGoldLight,
            emerald = HighlandEmerald,
            emeraldContainer = HighlandEmeraldContainer,
            crimson = AbyssinianCrimson,
            cardElevated = ObsidianSurfaceElevated,
            subtleBorder = ObsidianOutline,
            medalGold = MedalGold,
            medalSilver = MedalSilver,
            medalBronze = MedalBronze,
        )
    } else {
        BirrTapExtendedColors(
            gold = EthiopianGoldDark,
            goldGlow = EthiopianGold,
            emerald = HighlandEmeraldDark,
            emeraldContainer = HighlandEmeraldLightContainer,
            crimson = AbyssinianCrimsonDark,
            cardElevated = ParchmentSurfaceElevated,
            subtleBorder = ParchmentOutline,
            medalGold = Color(0xFFD49A00),
            medalSilver = Color(0xFF7D8B99),
            medalBronze = Color(0xFFA66321),
        )
    }

    CompositionLocalProvider(LocalBirrTapColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = birrTapTypography(isAmharic = isAmharic),
            shapes = BirrTapShapes,
            content = content,
        )
    }
}
