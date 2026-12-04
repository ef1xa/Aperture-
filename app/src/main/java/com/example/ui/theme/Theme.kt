package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.example.data.AppThemeConfig
import com.example.data.CornerStyle
import com.example.data.DarkSurfaceStyle
import com.example.data.FontScaleOption
import com.example.data.ThemeColorMath
import com.example.data.ThemePalettePreset

private data class DarkSurfaceStops(
    val bgBase: Long,
    val lowestBase: Long,
    val lowBase: Long,
    val containerBase: Long,
    val highBase: Long,
    val highestBase: Long,
    val outlineVarBase: Long
)

fun buildApertureShapes(cornerStyle: CornerStyle): Shapes = Shapes(
    extraSmall = RoundedCornerShape(cornerStyle.extraSmallDp.dp),
    small = RoundedCornerShape(cornerStyle.smallDp.dp),
    medium = RoundedCornerShape(cornerStyle.mediumDp.dp),
    large = RoundedCornerShape(cornerStyle.largeDp.dp),
    extraLarge = RoundedCornerShape(cornerStyle.extraLargeDp.dp)
)

fun buildApertureTypography(fontScale: FontScaleOption): Typography {
    val factor = fontScale.multiplier
    if (factor == 1.0f) return ApertureTypography

    fun TextStyle.scaled(): TextStyle = copy(
        fontSize = fontSize * factor,
        lineHeight = lineHeight * factor
    )

    return Typography(
        displayLarge = ApertureTypography.displayLarge.scaled(),
        headlineMedium = ApertureTypography.headlineMedium.scaled(),
        titleLarge = ApertureTypography.titleLarge.scaled(),
        titleMedium = ApertureTypography.titleMedium.scaled(),
        titleSmall = ApertureTypography.titleSmall.scaled(),
        bodyLarge = ApertureTypography.bodyLarge.scaled(),
        bodyMedium = ApertureTypography.bodyMedium.scaled(),
        bodySmall = ApertureTypography.bodySmall.scaled(),
        labelLarge = ApertureTypography.labelLarge.scaled(),
        labelMedium = ApertureTypography.labelMedium.scaled(),
        labelSmall = ApertureTypography.labelSmall.scaled()
    )
}

fun buildCustomSeedColorScheme(
    themeConfig: AppThemeConfig,
    darkTheme: Boolean
): ColorScheme {
    val isMono = themeConfig.palettePreset == ThemePalettePreset.MONOCHROME
    val hsl = ThemeColorMath.argbToHsl(themeConfig.activeSeedArgb)
    val baseSat = if (isMono) 0.08f else hsl.saturation.coerceIn(0.25f, 0.92f)
    val secondaryHue = (hsl.hue + 28f) % 360f
    val tertiaryHue = (hsl.hue + 95f) % 360f
    val tintWeight = if (themeConfig.tintedSurfaces) 0.06f else 0f

    if (darkTheme) {
        val primaryArgb = ThemeColorMath.hslToArgb(hsl.hue, (baseSat * 0.92f).coerceAtMost(0.85f), 0.76f)
        val onPrimaryArgb = ThemeColorMath.hslToArgb(hsl.hue, baseSat, 0.16f)
        val primaryContainerArgb = ThemeColorMath.hslToArgb(hsl.hue, (baseSat * 0.85f).coerceAtMost(0.80f), 0.28f)
        val onPrimaryContainerArgb = ThemeColorMath.hslToArgb(hsl.hue, baseSat, 0.90f)

        val secondaryArgb = ThemeColorMath.hslToArgb(secondaryHue, (baseSat * 0.65f).coerceAtMost(0.70f), 0.76f)
        val onSecondaryArgb = ThemeColorMath.hslToArgb(secondaryHue, baseSat * 0.6f, 0.16f)
        val secondaryContainerArgb = ThemeColorMath.hslToArgb(secondaryHue, baseSat * 0.55f, 0.26f)
        val onSecondaryContainerArgb = ThemeColorMath.hslToArgb(secondaryHue, baseSat * 0.6f, 0.90f)

        val tertiaryArgb = ThemeColorMath.hslToArgb(tertiaryHue, (baseSat * 0.60f).coerceAtMost(0.68f), 0.74f)
        val onTertiaryArgb = ThemeColorMath.hslToArgb(tertiaryHue, baseSat * 0.6f, 0.16f)
        val tertiaryContainerArgb = ThemeColorMath.hslToArgb(tertiaryHue, baseSat * 0.55f, 0.26f)
        val onTertiaryContainerArgb = ThemeColorMath.hslToArgb(tertiaryHue, baseSat * 0.6f, 0.90f)

        val surfaceStops = when (themeConfig.darkSurfaceStyle) {
            DarkSurfaceStyle.AMOLED_BLACK -> DarkSurfaceStops(
                bgBase = 0xFF000000L,
                lowestBase = 0xFF000000L,
                lowBase = 0xFF0A0A0CL,
                containerBase = 0xFF121215L,
                highBase = 0xFF1B1C20L,
                highestBase = 0xFF25262BL,
                outlineVarBase = 0xFF2E3036L
            )
            DarkSurfaceStyle.MIDNIGHT -> DarkSurfaceStops(
                bgBase = 0xFF0C121CL,
                lowestBase = 0xFF080D15L,
                lowBase = 0xFF121A26L,
                containerBase = 0xFF17202EL,
                highBase = 0xFF1F2A3BL,
                highestBase = 0xFF283448L,
                outlineVarBase = 0xFF334157L
            )
            DarkSurfaceStyle.CHARCOAL -> DarkSurfaceStops(
                bgBase = 0xFF131314L,
                lowestBase = 0xFF0E0E0FL,
                lowBase = 0xFF1B1C1DL,
                containerBase = 0xFF1E1F20L,
                highBase = 0xFF282A2CL,
                highestBase = 0xFF333537L,
                outlineVarBase = 0xFF3C4043L
            )
        }

        val seedTint = primaryArgb
        val effectiveTint = when {
            themeConfig.darkSurfaceStyle == DarkSurfaceStyle.AMOLED_BLACK -> tintWeight * 0.35f
            else -> tintWeight
        }

        val bg = Color(if (themeConfig.darkSurfaceStyle == DarkSurfaceStyle.AMOLED_BLACK) 0xFF000000L else ThemeColorMath.mixArgb(surfaceStops.bgBase, seedTint, effectiveTint * 0.45f))
        val lowest = Color(if (themeConfig.darkSurfaceStyle == DarkSurfaceStyle.AMOLED_BLACK) 0xFF000000L else surfaceStops.lowestBase)
        val low = Color(ThemeColorMath.mixArgb(surfaceStops.lowBase, seedTint, effectiveTint * 0.6f))
        val container = Color(ThemeColorMath.mixArgb(surfaceStops.containerBase, seedTint, effectiveTint * 0.8f))
        val high = Color(ThemeColorMath.mixArgb(surfaceStops.highBase, seedTint, effectiveTint * 0.9f))
        val highest = Color(ThemeColorMath.mixArgb(surfaceStops.highestBase, seedTint, effectiveTint))
        val outlineVarBase = surfaceStops.outlineVarBase

        return darkColorScheme(
            primary = Color(primaryArgb),
            onPrimary = Color(onPrimaryArgb),
            primaryContainer = Color(primaryContainerArgb),
            onPrimaryContainer = Color(onPrimaryContainerArgb),
            secondary = Color(secondaryArgb),
            onSecondary = Color(onSecondaryArgb),
            secondaryContainer = Color(secondaryContainerArgb),
            onSecondaryContainer = Color(onSecondaryContainerArgb),
            tertiary = Color(tertiaryArgb),
            onTertiary = Color(onTertiaryArgb),
            tertiaryContainer = Color(tertiaryContainerArgb),
            onTertiaryContainer = Color(onTertiaryContainerArgb),
            background = bg,
            onBackground = PhotosDarkOnSurface,
            surface = bg,
            onSurface = PhotosDarkOnSurface,
            surfaceVariant = container,
            onSurfaceVariant = PhotosDarkOnSurfaceVariant,
            surfaceContainerLowest = lowest,
            surfaceContainerLow = low,
            surfaceContainer = container,
            surfaceContainerHigh = high,
            surfaceContainerHighest = highest,
            outline = PhotosDarkOutline,
            outlineVariant = Color(outlineVarBase)
        )
    } else {
        val primaryArgb = ThemeColorMath.hslToArgb(hsl.hue, baseSat, hsl.lightness.coerceIn(0.32f, 0.48f))
        val onPrimaryArgb = ThemeColorMath.contrastTextArgb(primaryArgb)
        val primaryContainerArgb = ThemeColorMath.hslToArgb(hsl.hue, (baseSat * 0.88f).coerceAtMost(0.90f), 0.90f)
        val onPrimaryContainerArgb = ThemeColorMath.hslToArgb(hsl.hue, baseSat, 0.14f)

        val secondaryArgb = ThemeColorMath.hslToArgb(secondaryHue, (baseSat * 0.72f).coerceAtMost(0.75f), 0.40f)
        val onSecondaryArgb = ThemeColorMath.contrastTextArgb(secondaryArgb)
        val secondaryContainerArgb = ThemeColorMath.hslToArgb(secondaryHue, (baseSat * 0.70f).coerceAtMost(0.80f), 0.91f)
        val onSecondaryContainerArgb = ThemeColorMath.hslToArgb(secondaryHue, baseSat * 0.7f, 0.15f)

        val tertiaryArgb = ThemeColorMath.hslToArgb(tertiaryHue, (baseSat * 0.65f).coerceAtMost(0.72f), 0.38f)
        val onTertiaryArgb = ThemeColorMath.contrastTextArgb(tertiaryArgb)
        val tertiaryContainerArgb = ThemeColorMath.hslToArgb(tertiaryHue, (baseSat * 0.65f).coerceAtMost(0.75f), 0.90f)
        val onTertiaryContainerArgb = ThemeColorMath.hslToArgb(tertiaryHue, baseSat * 0.65f, 0.15f)

        val bg = Color(ThemeColorMath.mixArgb(0xFFFFFFFFL, primaryArgb, tintWeight * 0.25f))
        val low = Color(ThemeColorMath.mixArgb(0xFFF7F8FAL, primaryArgb, tintWeight * 0.55f))
        val container = Color(ThemeColorMath.mixArgb(0xFFF0F2F5L, primaryArgb, tintWeight * 0.85f))
        val high = Color(ThemeColorMath.mixArgb(0xFFE9ECF0L, primaryArgb, tintWeight * 1.1f))
        val highest = Color(ThemeColorMath.mixArgb(0xFFE0E3E8L, primaryArgb, tintWeight * 1.3f))
        val outlineVar = Color(ThemeColorMath.mixArgb(0xFFDADEE3L, primaryArgb, tintWeight))

        return lightColorScheme(
            primary = Color(primaryArgb),
            onPrimary = Color(onPrimaryArgb),
            primaryContainer = Color(primaryContainerArgb),
            onPrimaryContainer = Color(onPrimaryContainerArgb),
            secondary = Color(secondaryArgb),
            onSecondary = Color(onSecondaryArgb),
            secondaryContainer = Color(secondaryContainerArgb),
            onSecondaryContainer = Color(onSecondaryContainerArgb),
            tertiary = Color(tertiaryArgb),
            onTertiary = Color(onTertiaryArgb),
            tertiaryContainer = Color(tertiaryContainerArgb),
            onTertiaryContainer = Color(onTertiaryContainerArgb),
            background = bg,
            onBackground = PhotosLightOnSurface,
            surface = bg,
            onSurface = PhotosLightOnSurface,
            surfaceVariant = container,
            onSurfaceVariant = PhotosLightOnSurfaceVariant,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = low,
            surfaceContainer = container,
            surfaceContainerHigh = high,
            surfaceContainerHighest = highest,
            outline = PhotosLightOutline,
            outlineVariant = outlineVar
        )
    }
}

@Composable
fun ApertureTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themeConfig: AppThemeConfig = AppThemeConfig(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = remember(themeConfig, darkTheme) {
        if (themeConfig.palettePreset == ThemePalettePreset.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val base = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (darkTheme && themeConfig.darkSurfaceStyle == DarkSurfaceStyle.AMOLED_BLACK) {
                base.copy(
                    background = Color.Black,
                    surface = Color.Black,
                    surfaceContainerLowest = Color.Black,
                    surfaceContainerLow = Color(0xFF0A0A0CL),
                    surfaceContainer = Color(0xFF121215L),
                    surfaceContainerHigh = Color(0xFF1B1C20L),
                    surfaceContainerHighest = Color(0xFF25262BL)
                )
            } else if (darkTheme && themeConfig.darkSurfaceStyle == DarkSurfaceStyle.MIDNIGHT) {
                base.copy(
                    background = Color(0xFF0C121CL),
                    surface = Color(0xFF0C121CL),
                    surfaceContainerLowest = Color(0xFF080D15L),
                    surfaceContainerLow = Color(0xFF121A26L),
                    surfaceContainer = Color(0xFF17202EL),
                    surfaceContainerHigh = Color(0xFF1F2A3BL),
                    surfaceContainerHighest = Color(0xFF283448L)
                )
            } else {
                base
            }
        } else {
            buildCustomSeedColorScheme(themeConfig = themeConfig, darkTheme = darkTheme)
        }
    }

    val shapes = remember(themeConfig.cornerStyle) {
        buildApertureShapes(themeConfig.cornerStyle)
    }
    val typography = remember(themeConfig.fontScale) {
        buildApertureTypography(themeConfig.fontScale)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = shapes,
        content = content
    )
}
