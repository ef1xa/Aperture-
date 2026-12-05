package com.example.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RoundedCorner
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tonality
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppThemeConfig
import com.example.data.CornerStyle
import com.example.data.DarkSurfaceStyle
import com.example.data.FontScaleOption
import com.example.data.ThemeColorMath
import com.example.data.ThemeMode
import com.example.data.ThemePalettePreset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ThemeCustomizerOverlay(
    themeConfig: AppThemeConfig,
    onUpdateThemeConfig: (AppThemeConfig) -> Unit,
    onResetThemeConfig: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val initialHsl = remember(themeConfig.customSeedColorArgb) {
        ThemeColorMath.argbToHsl(themeConfig.customSeedColorArgb)
    }
    var hue by remember { mutableFloatStateOf(initialHsl.hue) }
    var saturation by remember { mutableFloatStateOf(initialHsl.saturation.coerceIn(0.20f, 1.0f)) }
    var lightness by remember { mutableFloatStateOf(initialHsl.lightness.coerceIn(0.22f, 0.72f)) }
    var hexInput by remember(themeConfig.customSeedColorArgb) {
        mutableStateOf(ThemeColorMath.formatHex(themeConfig.customSeedColorArgb))
    }

    LaunchedEffect(themeConfig.customSeedColorArgb) {
        val synced = ThemeColorMath.argbToHsl(themeConfig.customSeedColorArgb)
        hue = synced.hue
        saturation = synced.saturation.coerceIn(0.15f, 1.0f)
        lightness = synced.lightness.coerceIn(0.20f, 0.75f)
        hexInput = ThemeColorMath.formatHex(themeConfig.customSeedColorArgb)
    }

    val applyCustomHsl: (Float, Float, Float) -> Unit = { h, s, l ->
        val nextArgb = ThemeColorMath.hslToArgb(h, s, l)
        hexInput = ThemeColorMath.formatHex(nextArgb)
        onUpdateThemeConfig(
            themeConfig.copy(
                palettePreset = ThemePalettePreset.CUSTOM,
                customSeedColorArgb = nextArgb
            )
        )
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("theme_customizer_overlay"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("theme_studio_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.theme_studio_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = themeConfig.summaryLabel(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = onResetThemeConfig,
                        modifier = Modifier.testTag("theme_studio_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.theme_reset))
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Live Miniature Preview Card reflecting MaterialTheme dynamically
                ThemeLivePreviewCard(themeConfig = themeConfig)

                // Curated 5 Popular Themes one-tap selector
                ThemeOptionCard(
                    title = stringResource(R.string.popular_themes_title),
                    icon = Icons.Filled.Palette
                ) {
                    PopularThemesSettingsStrip(
                        currentThemeConfig = themeConfig,
                        onSelectTheme = { chosen ->
                            onUpdateThemeConfig(
                                chosen.config.copy(fontScale = themeConfig.fontScale)
                            )
                        }
                    )
                }

                // 1. Theme Mode (System / Light / Dark)
                ThemeOptionCard(
                    title = stringResource(R.string.theme_mode_title),
                    icon = Icons.Filled.BrightnessAuto
                ) {
                    ThemeModeSegmentedRow(
                        selectedMode = themeConfig.themeMode,
                        onSelectMode = { mode ->
                            onUpdateThemeConfig(themeConfig.copy(themeMode = mode))
                        }
                    )
                }

                // 2. Accent Palette & Full Custom Color Picker
                ThemeOptionCard(
                    title = stringResource(R.string.theme_palette_title),
                    icon = Icons.Filled.Palette
                ) {
                    ThemePalettePresetStrip(
                        selectedPreset = themeConfig.palettePreset,
                        customSeedArgb = themeConfig.customSeedColorArgb,
                        onSelectPreset = { preset ->
                            if (preset == ThemePalettePreset.CUSTOM) {
                                onUpdateThemeConfig(themeConfig.copy(palettePreset = ThemePalettePreset.CUSTOM))
                            } else {
                                onUpdateThemeConfig(
                                    themeConfig.copy(
                                        palettePreset = preset,
                                        customSeedColorArgb = preset.seedColorArgb
                                    )
                                )
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Colorize,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.theme_custom_color_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(ThemeColorMath.hslToArgb(hue, saturation, lightness)))
                                .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Curated quick custom swatches
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 2.dp)
                    ) {
                        ThemeColorMath.curatedCustomSwatches.forEach { argb ->
                            val isSelected = themeConfig.palettePreset == ThemePalettePreset.CUSTOM &&
                                (themeConfig.customSeedColorArgb and 0xFFFFFFL) == (argb and 0xFFFFFFL)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.3f),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        onUpdateThemeConfig(
                                            themeConfig.copy(
                                                palettePreset = ThemePalettePreset.CUSTOM,
                                                customSeedColorArgb = argb
                                            )
                                        )
                                    }
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = Color(ThemeColorMath.contrastTextArgb(argb)),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Rainbow Hue Slider
                    Text(
                        text = "Hue (${hue.toInt()}°)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFFFF3B30),
                                        Color(0xFFFFCC00),
                                        Color(0xFF34C759),
                                        Color(0xFF00C7BE),
                                        Color(0xFF007AFF),
                                        Color(0xFFAF52DE),
                                        Color(0xFFFF2D55),
                                        Color(0xFFFF3B30)
                                    )
                                )
                            )
                    )
                    Slider(
                        value = hue,
                        onValueChange = { nextHue ->
                            hue = nextHue
                            applyCustomHsl(nextHue, saturation, lightness)
                        },
                        valueRange = 0f..360f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(ThemeColorMath.hslToArgb(hue, 0.85f, 0.5f)),
                            activeTrackColor = Color.Transparent,
                            inactiveTrackColor = Color.Transparent
                        ),
                        modifier = Modifier.testTag("theme_hue_slider")
                    )

                    // Saturation Slider
                    Text(
                        text = "Vividness (${(saturation * 100).toInt()}%)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = saturation,
                        onValueChange = { nextSat ->
                            saturation = nextSat
                            applyCustomHsl(hue, nextSat, lightness)
                        },
                        valueRange = 0.15f..1.0f,
                        modifier = Modifier.testTag("theme_saturation_slider")
                    )

                    // Lightness Slider
                    Text(
                        text = "Tone brightness (${(lightness * 100).toInt()}%)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = lightness,
                        onValueChange = { nextLight ->
                            lightness = nextLight
                            applyCustomHsl(hue, saturation, nextLight)
                        },
                        valueRange = 0.20f..0.72f,
                        modifier = Modifier.testTag("theme_lightness_slider")
                    )

                    // Hex Color Code input
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { next ->
                            val filtered = next.uppercase().filter { it == '#' || it in '0'..'9' || it in 'A'..'F' }.take(7)
                            hexInput = filtered
                            val parsed = ThemeColorMath.parseHexColorOrNull(filtered)
                            if (parsed != null) {
                                onUpdateThemeConfig(
                                    themeConfig.copy(
                                        palettePreset = ThemePalettePreset.CUSTOM,
                                        customSeedColorArgb = parsed
                                    )
                                )
                            }
                        },
                        label = { Text("Hex color (#RRGGBB)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("theme_hex_input")
                    )
                }

                // 3. Dark Surface Style & Surface Tint
                ThemeOptionCard(
                    title = stringResource(R.string.theme_dark_surface_title),
                    icon = Icons.Filled.Tonality
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DarkSurfaceStyle.entries.forEach { style ->
                            val selected = themeConfig.darkSurfaceStyle == style
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onUpdateThemeConfig(themeConfig.copy(darkSurfaceStyle = style))
                                },
                                label = { Text(style.label) },
                                modifier = Modifier.testTag("theme_dark_surface_${style.name.lowercase()}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = themeConfig.darkSurfaceStyle.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onUpdateThemeConfig(themeConfig.copy(tintedSurfaces = !themeConfig.tintedSurfaces))
                            }
                            .padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.theme_tinted_surfaces_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.theme_tinted_surfaces_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = themeConfig.tintedSurfaces,
                            onCheckedChange = { checked ->
                                onUpdateThemeConfig(themeConfig.copy(tintedSurfaces = checked))
                            },
                            modifier = Modifier.testTag("theme_tinted_surfaces_switch")
                        )
                    }
                }

                // 4. Corner Roundness
                ThemeOptionCard(
                    title = stringResource(R.string.theme_corner_style_title),
                    icon = Icons.Filled.RoundedCorner
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CornerStyle.entries.forEach { corner ->
                            val selected = themeConfig.cornerStyle == corner
                            Surface(
                                onClick = {
                                    onUpdateThemeConfig(themeConfig.copy(cornerStyle = corner))
                                },
                                shape = RoundedCornerShape(corner.mediumDp.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = if (selected) {
                                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                } else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("theme_corner_${corner.name.lowercase()}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
                                ) {
                                    Text(
                                        text = corner.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Typography Size
                ThemeOptionCard(
                    title = stringResource(R.string.theme_font_scale_title),
                    icon = Icons.Filled.TextFields
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FontScaleOption.entries.forEach { font ->
                            val selected = themeConfig.fontScale == font
                            Surface(
                                onClick = {
                                    onUpdateThemeConfig(themeConfig.copy(fontScale = font))
                                },
                                shape = MaterialTheme.shapes.medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("theme_font_${font.name.lowercase()}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
                                ) {
                                    Text(
                                        text = font.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ThemeModeSegmentedRow(
    selectedMode: ThemeMode,
    onSelectMode: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ThemeMode.entries.forEach { mode ->
                val selected = mode == selectedMode
                val icon = when (mode) {
                    ThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                    ThemeMode.LIGHT -> Icons.Filled.LightMode
                    ThemeMode.DARK -> Icons.Filled.DarkMode
                }
                Surface(
                    onClick = { onSelectMode(mode) },
                    shape = RoundedCornerShape(50),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    contentColor = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("theme_mode_${mode.name.lowercase()}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ThemePalettePresetStrip(
    selectedPreset: ThemePalettePreset,
    customSeedArgb: Long,
    onSelectPreset: (ThemePalettePreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val presets = remember {
        ThemePalettePreset.entries.filter { preset ->
            preset != ThemePalettePreset.DYNAMIC || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        }
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 2.dp)
    ) {
        presets.forEach { preset ->
            val selected = preset == selectedPreset
            val swatchColor = when (preset) {
                ThemePalettePreset.DYNAMIC -> MaterialTheme.colorScheme.primary
                ThemePalettePreset.CUSTOM -> Color(customSeedArgb)
                else -> Color(preset.seedColorArgb)
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectPreset(preset) }
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("theme_preset_${preset.name.lowercase()}")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                            shape = CircleShape
                        )
                ) {
                    when {
                        selected -> Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = preset.label,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        preset == ThemePalettePreset.DYNAMIC -> Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = preset.label,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        preset == ThemePalettePreset.CUSTOM -> Icon(
                            imageVector = Icons.Filled.Colorize,
                            contentDescription = preset.label,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = preset.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ThemeLivePreviewCard(themeConfig: AppThemeConfig) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Aperture Preview",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Text(
                        text = themeConfig.themeMode.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) { index ->
                    val tileColor = when (index) {
                        0 -> MaterialTheme.colorScheme.primaryContainer
                        1 -> MaterialTheme.colorScheme.secondaryContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(tileColor)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Photo,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Photos",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Lock",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeOptionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}
