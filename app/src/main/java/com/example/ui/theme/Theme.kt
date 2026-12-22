package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val IbDataLightColorScheme = lightColorScheme(
    primary = Emerald900,
    onPrimary = PureWhite,
    primaryContainer = Emerald100,
    onPrimaryContainer = Emerald950,
    secondary = Gold500,
    onSecondary = Emerald950,
    secondaryContainer = Gold100,
    onSecondaryContainer = Gold700,
    tertiary = Emerald700,
    onTertiary = PureWhite,
    tertiaryContainer = Emerald50,
    onTertiaryContainer = Emerald900,
    background = IvorySurface,
    onBackground = SlateInk,
    surface = PureWhite,
    onSurface = SlateInk,
    surfaceVariant = MistSurface,
    onSurfaceVariant = MutedSlate,
    outline = BorderLight,
    outlineVariant = MistSurface,
    error = StatusFailedText,
    onError = PureWhite,
    errorContainer = StatusFailedBg,
    onErrorContainer = StatusFailedText
)

private val ColorErrorDark = androidx.compose.ui.graphics.Color(0xFFFCA5A5)

private val IbDataDarkColorScheme = darkColorScheme(
    primary = Emerald500,
    onPrimary = Emerald950,
    primaryContainer = Emerald800,
    onPrimaryContainer = Emerald50,
    secondary = Gold500,
    onSecondary = Emerald950,
    secondaryContainer = Gold700,
    onSecondaryContainer = Gold50,
    tertiary = Emerald600,
    onTertiary = PureWhite,
    tertiaryContainer = DarkElevated,
    onTertiaryContainer = Emerald100,
    background = DarkObsidian,
    onBackground = DarkTextPrimary,
    surface = DarkCard,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkElevated,
    onSurfaceVariant = DarkTextMuted,
    outline = DarkBorder,
    outlineVariant = DarkElevated,
    error = ColorErrorDark,
    onError = DarkObsidian,
    errorContainer = StatusFailedText,
    onErrorContainer = StatusFailedBg
)

val IbDataShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun IBDataTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) IbDataDarkColorScheme else IbDataLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = IbDataTypography,
        shapes = IbDataShapes,
        content = content
    )
}
