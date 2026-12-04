package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PhotosDarkColorScheme = darkColorScheme(
    primary = PhotosBluePrimaryDark,
    onPrimary = PhotosBlueOnPrimaryDark,
    primaryContainer = PhotosBlueContainerDark,
    onPrimaryContainer = PhotosBlueOnContainerDark,
    secondary = PhotosTealSecondaryDark,
    onSecondary = PhotosTealOnSecondaryDark,
    secondaryContainer = PhotosTealContainerDark,
    onSecondaryContainer = PhotosTealOnContainerDark,
    tertiary = PhotosGreenTertiaryDark,
    onTertiary = PhotosGreenOnTertiaryDark,
    tertiaryContainer = PhotosGreenContainerDark,
    onTertiaryContainer = PhotosGreenOnTertiaryContainerDark,
    background = PhotosDarkBackground,
    onBackground = PhotosDarkOnSurface,
    surface = PhotosDarkSurface,
    onSurface = PhotosDarkOnSurface,
    surfaceVariant = PhotosDarkSurfaceContainer,
    onSurfaceVariant = PhotosDarkOnSurfaceVariant,
    surfaceContainerLowest = PhotosDarkSurfaceContainerLowest,
    surfaceContainerLow = PhotosDarkSurfaceContainerLow,
    surfaceContainer = PhotosDarkSurfaceContainer,
    surfaceContainerHigh = PhotosDarkSurfaceContainerHigh,
    surfaceContainerHighest = PhotosDarkSurfaceContainerHighest,
    outline = PhotosDarkOutline,
    outlineVariant = PhotosDarkOutlineVariant
)

private val PhotosLightColorScheme = lightColorScheme(
    primary = PhotosBluePrimaryLight,
    onPrimary = PhotosBlueOnPrimaryLight,
    primaryContainer = PhotosBlueContainerLight,
    onPrimaryContainer = PhotosBlueOnContainerLight,
    secondary = PhotosTealSecondaryLight,
    onSecondary = PhotosTealOnSecondaryLight,
    secondaryContainer = PhotosTealContainerLight,
    onSecondaryContainer = PhotosTealOnContainerLight,
    tertiary = PhotosGreenTertiaryLight,
    onTertiary = PhotosGreenOnTertiaryLight,
    tertiaryContainer = PhotosGreenContainerLight,
    onTertiaryContainer = PhotosGreenOnTertiaryContainerLight,
    background = PhotosLightBackground,
    onBackground = PhotosLightOnSurface,
    surface = PhotosLightSurface,
    onSurface = PhotosLightOnSurface,
    surfaceVariant = PhotosLightSurfaceContainer,
    onSurfaceVariant = PhotosLightOnSurfaceVariant,
    surfaceContainerLowest = PhotosLightSurfaceContainerLowest,
    surfaceContainerLow = PhotosLightSurfaceContainerLow,
    surfaceContainer = PhotosLightSurfaceContainer,
    surfaceContainerHigh = PhotosLightSurfaceContainerHigh,
    surfaceContainerHighest = PhotosLightSurfaceContainerHighest,
    outline = PhotosLightOutline,
    outlineVariant = PhotosLightOutlineVariant
)

val ApertureShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ApertureTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) PhotosDarkColorScheme else PhotosLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ApertureTypography,
        shapes = ApertureShapes,
        content = content
    )
}
