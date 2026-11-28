package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal val DarkColorScheme = darkColorScheme(
    primary = EmeraldMintBright,
    onPrimary = Color(0xFF03291E),
    primaryContainer = EmeraldDarkContainer,
    onPrimaryContainer = EmeraldMintSoft,
    secondary = BrassGoldLight,
    onSecondary = Color(0xFF281D04),
    secondaryContainer = BrassGoldDarkContainer,
    onSecondaryContainer = BrassGoldSoft,
    tertiary = ForbiddenCoralDark,
    onTertiary = Color(0xFF3E0A07),
    tertiaryContainer = ForbiddenCoralDarkContainer,
    onTertiaryContainer = ForbiddenCoralSoft,
    background = ObsidianBg,
    onBackground = MistLight,
    surface = ObsidianSurface,
    onSurface = MistLight,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = MistMuted,
    outline = OutlineDark,
    outlineVariant = OutlineDark.copy(alpha = 0.5f)
)

internal val LightColorScheme = lightColorScheme(
    primary = EmeraldDeep,
    onPrimary = Color.White,
    primaryContainer = EmeraldMintSoft,
    onPrimaryContainer = EmeraldDeep,
    secondary = BrassGold,
    onSecondary = Color.White,
    secondaryContainer = BrassGoldSoft,
    onSecondaryContainer = Color(0xFF4A3506),
    tertiary = ForbiddenCoral,
    onTertiary = Color.White,
    tertiaryContainer = ForbiddenCoralSoft,
    onTertiaryContainer = Color(0xFF6B1B15),
    background = AlabasterBg,
    onBackground = InkDark,
    surface = AlabasterSurface,
    onSurface = InkDark,
    surfaceVariant = AlabasterSurfaceVariant,
    onSurfaceVariant = InkMuted,
    outline = OutlineWarm,
    outlineVariant = OutlineWarm.copy(alpha = 0.6f)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun WaktuIbadahTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
