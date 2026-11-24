package com.greenchoice.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = DeepTeal,
    onPrimary = PureWhite,
    primaryContainer = RichMintTint,
    onPrimaryContainer = DeepTeal,
    secondary = DustyBlue,
    onSecondary = PureWhite,
    background = IceBlue,
    surface = PureWhite,
    onBackground = DarkText,
    onSurface = DarkText,
    surfaceVariant = IceBlue,
    onSurfaceVariant = SecondaryText,
    outline = BorderColor
)

private val DarkColorScheme = darkColorScheme(
    primary = RichMint,
    onPrimary = DeepTeal,
    primaryContainer = DeepTealDark,
    onPrimaryContainer = RichMint,
    secondary = DustyBlue,
    onSecondary = PureWhite,
    background = Color(0xFF141E22),
    surface = Color(0xFF1B282D),
    onBackground = IceBlue,
    onSurface = IceBlue,
    surfaceVariant = Color(0xFF24333A),
    onSurfaceVariant = DustyBlue,
    outline = Color(0xFF32454E)
)

@Composable
fun GreenChoiceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
