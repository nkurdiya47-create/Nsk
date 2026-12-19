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

private val PassportLightColorScheme = lightColorScheme(
    primary = MidnightNavy,
    onPrimary = Color.White,
    primaryContainer = NavyContainer,
    onPrimaryContainer = OnNavyContainer,
    secondary = AntiqueGold,
    onSecondary = Color.White,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = OnGoldContainer,
    tertiary = StampCrimson,
    onTertiary = Color.White,
    background = IvoryParchment,
    onBackground = InkDark,
    surface = PaperCream,
    onSurface = InkDark,
    surfaceVariant = SoftLinen,
    onSurfaceVariant = InkMuted,
    outline = WarmBorder,
    outlineVariant = Color(0xFFE8E0D1),
    error = ErrorRed,
    errorContainer = ErrorContainerLight
)

private val PassportDarkColorScheme = darkColorScheme(
    primary = BrightBrass,
    onPrimary = DeepPassportNavy,
    primaryContainer = DarkSurfaceHigh,
    onPrimaryContainer = DarkInk,
    secondary = Color(0xFF9FB5E0),
    onSecondary = DeepPassportNavy,
    secondaryContainer = Color(0xFF233252),
    onSecondaryContainer = DarkInk,
    tertiary = Color(0xFFE27D80),
    onTertiary = DeepPassportNavy,
    background = DarkCanvas,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkInkMuted,
    outline = DarkBorder,
    outlineVariant = Color(0xFF1F2D49)
)

val PassportShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun BuilderPassportTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) PassportDarkColorScheme else PassportLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = PassportShapes,
        content = content
    )
}
