package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MecLightColorScheme = lightColorScheme(
    primary = MecRosePrimary,
    onPrimary = MecRoseOnPrimary,
    primaryContainer = MecRoseContainer,
    onPrimaryContainer = MecRoseOnContainer,
    secondary = MecBerrySecondary,
    onSecondary = MecBerryOnSecondary,
    secondaryContainer = MecBerryContainer,
    onSecondaryContainer = MecBerryOnContainer,
    tertiary = MecCoralTertiary,
    onTertiary = MecCoralOnTertiary,
    tertiaryContainer = MecCoralContainer,
    onTertiaryContainer = MecCoralOnContainer,
    background = MecPearlBackground,
    onBackground = MecInkPrimary,
    surface = MecPureWhite,
    onSurface = MecInkPrimary,
    surfaceVariant = MecBlushSurface,
    onSurfaceVariant = MecInkSecondary,
    surfaceContainerLowest = MecPureWhite,
    surfaceContainerLow = MecBlushSurfaceLow,
    surfaceContainer = MecBlushSurface,
    surfaceContainerHigh = MecBlushSurfaceHigh,
    outline = MecOutline,
    outlineVariant = MecOutlineVariant,
    error = StatusDanger,
    onError = MecPureWhite,
    errorContainer = StatusDangerContainer,
    onErrorContainer = StatusDanger
)

private val ColorOutlineDark = androidx.compose.ui.graphics.Color(0xFF5D3A48)

private val MecDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = MecCoralTertiary,
    onSecondary = MecPureWhite,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = DarkPrimary,
    onTertiary = DarkOnPrimary,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = ColorOutlineDark,
    outlineVariant = DarkSurfaceVariant
)

val MecHubShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun MecHubTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    // Defaulting to the signature crisp white-and-pink editorial palette requested by the user.
    val colorScheme = if (darkTheme) MecDarkColorScheme else MecLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MecHubTypography,
        shapes = MecHubShapes,
        content = content
    )
}
