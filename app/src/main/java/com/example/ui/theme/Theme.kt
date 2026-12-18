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

private val LightColorScheme = lightColorScheme(
    primary = ForestTeal,
    onPrimary = Color.White,
    primaryContainer = SageTint,
    onPrimaryContainer = ForestTealDark,
    secondary = AmberGold,
    onSecondary = InkPrimary,
    secondaryContainer = AmberGoldSoft,
    onSecondaryContainer = PeachInk,
    tertiary = LavenderInk,
    onTertiary = Color.White,
    tertiaryContainer = LavenderTint,
    onTertiaryContainer = LavenderInk,
    background = CreamBackground,
    onBackground = InkPrimary,
    surface = CreamSurface,
    onSurface = InkPrimary,
    surfaceVariant = WarmLinen,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLow = CreamSurface,
    surfaceContainer = WarmLinen,
    surfaceContainerHigh = WarmLinenHigh,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant,
    error = CoralUrgent,
    onError = Color.White,
    errorContainer = CoralUrgentContainer,
    onErrorContainer = CoralUrgent
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = ForestTeal,
    onPrimaryContainer = SageTint,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = Color(0xFF453310),
    onSecondaryContainer = AmberGoldSoft,
    tertiary = Color(0xFFCFB8F5),
    onTertiary = Color(0xFF311B59),
    tertiaryContainer = Color(0xFF3B285C),
    onTertiaryContainer = LavenderTint,
    background = DarkBackground,
    onBackground = DarkInkPrimary,
    surface = DarkSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkInkSecondary,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceHigh,
    surfaceContainerHigh = Color(0xFF2B3E3C),
    outline = DarkOutline,
    outlineVariant = Color(0xFF263835),
    error = Color(0xFFFF897D),
    onError = Color(0xFF560A05),
    errorContainer = Color(0xFF6B1B15),
    onErrorContainer = CoralUrgentContainer
)

val OurHomeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun OurHomeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = OurHomeTypography,
        shapes = OurHomeShapes,
        content = content
    )
}
