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
    primary = JadePrimary,
    onPrimary = JadeOnPrimary,
    primaryContainer = JadePrimaryContainer,
    onPrimaryContainer = JadeOnPrimaryContainer,
    secondary = VermilionSecondary,
    onSecondary = VermilionOnSecondary,
    secondaryContainer = VermilionContainer,
    onSecondaryContainer = VermilionOnContainer,
    tertiary = BrassTertiary,
    onTertiary = BrassOnTertiary,
    tertiaryContainer = BrassContainer,
    onTertiaryContainer = BrassOnContainer,
    background = ParchmentBackground,
    onBackground = InkOnBackground,
    surface = CreamSurface,
    onSurface = InkOnBackground,
    surfaceVariant = ParchmentSurfaceVariant,
    onSurfaceVariant = MutedInkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F4EC),
    surfaceContainer = Color(0xFFF2EDE3),
    surfaceContainerHigh = Color(0xFFECE6DA),
    surfaceContainerHighest = Color(0xFFE6DFD2),
    outline = HairlineOutline,
    outlineVariant = HairlineOutlineVariant,
    error = ErrorRed,
    errorContainer = ErrorContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = JadeDarkPrimary,
    onPrimary = JadeDarkOnPrimary,
    primaryContainer = JadeDarkPrimaryContainer,
    onPrimaryContainer = JadeDarkOnPrimaryContainer,
    secondary = VermilionDarkSecondary,
    onSecondary = VermilionDarkOnSecondary,
    secondaryContainer = VermilionDarkContainer,
    onSecondaryContainer = VermilionDarkOnContainer,
    tertiary = BrassDarkTertiary,
    onTertiary = BrassDarkOnTertiary,
    tertiaryContainer = BrassDarkContainer,
    onTertiaryContainer = BrassDarkOnContainer,
    background = PineDarkBackground,
    onBackground = PineDarkOnBackground,
    surface = PineDarkSurface,
    onSurface = PineDarkOnBackground,
    surfaceVariant = PineDarkSurfaceVariant,
    onSurfaceVariant = PineDarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF0C1210),
    surfaceContainerLow = Color(0xFF141D1A),
    surfaceContainer = Color(0xFF1A2521),
    surfaceContainerHigh = Color(0xFF212E29),
    surfaceContainerHighest = Color(0xFF2A3832),
    outline = PineDarkOutline,
    outlineVariant = PineDarkOutlineVariant
)

val TriKataShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TriKataTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = TriKataTypography,
        shapes = TriKataShapes,
        content = content
    )
}
