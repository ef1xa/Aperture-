package com.example

import com.example.data.AppThemeConfig
import com.example.data.CornerStyle
import com.example.data.FontScaleOption
import com.example.data.ThemeColorMath
import com.example.data.ThemePalettePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ThemeConfigTest {

    @Test
    fun argbToHslAndBackPreservesColorClosely() {
        val samples = listOf(
            0xFF0B57D0L,
            0xFF1B6D43L,
            0xFFB84A27L,
            0xFF6750A4L,
            0xFFB3265AL,
            0xFF475569L
        )
        for (color in samples) {
            val hsl = ThemeColorMath.argbToHsl(color)
            val roundTrip = ThemeColorMath.hslToArgb(hsl.hue, hsl.saturation, hsl.lightness)
            val rDiff = abs(((color shr 16) and 0xFF) - ((roundTrip shr 16) and 0xFF))
            val gDiff = abs(((color shr 8) and 0xFF) - ((roundTrip shr 8) and 0xFF))
            val bDiff = abs((color and 0xFF) - (roundTrip and 0xFF))
            assertTrue("Red delta too large for ${ThemeColorMath.formatHex(color)}: $rDiff", rDiff <= 2)
            assertTrue("Green delta too large for ${ThemeColorMath.formatHex(color)}: $gDiff", gDiff <= 2)
            assertTrue("Blue delta too large for ${ThemeColorMath.formatHex(color)}: $bDiff", bDiff <= 2)
        }
    }

    @Test
    fun hexParseAndFormatRoundTripsValidColorsAndRejectsInvalidOnes() {
        assertEquals("#0B57D0", ThemeColorMath.formatHex(0xFF0B57D0L))
        assertEquals(0xFF0B57D0L, ThemeColorMath.parseHexColorOrNull("#0B57D0"))
        assertEquals(0xFF0B57D0L, ThemeColorMath.parseHexColorOrNull(" 0b57d0 "))
        assertNull(ThemeColorMath.parseHexColorOrNull("#12345"))
        assertNull(ThemeColorMath.parseHexColorOrNull("#GGGGGG"))
    }

    @Test
    fun contrastTextSelectsWhiteForDarkAndDarkForLight() {
        assertEquals(0xFFFFFFFFL, ThemeColorMath.contrastTextArgb(0xFF0B57D0L))
        assertEquals(0xFF111318L, ThemeColorMath.contrastTextArgb(0xFFF5F7FAL))
    }

    @Test
    fun mixArgbInterpolatesBetweenBaseAndTint() {
        val blended = ThemeColorMath.mixArgb(0xFF000000L, 0xFFFFFFFFL, 0.5f)
        val r = (blended shr 16) and 0xFF
        val g = (blended shr 8) and 0xFF
        val b = blended and 0xFF
        assertTrue(r in 127..128)
        assertTrue(g in 127..128)
        assertTrue(b in 127..128)
    }

    @Test
    fun appThemeConfigResolvesActiveSeedAndSummary() {
        val presetConfig = AppThemeConfig(
            palettePreset = ThemePalettePreset.FOREST_SAGE,
            cornerStyle = CornerStyle.CRISP,
            fontScale = FontScaleOption.LARGE
        )
        assertEquals(ThemePalettePreset.FOREST_SAGE.seedColorArgb, presetConfig.activeSeedArgb)
        assertEquals("Forest • Crisp • Large", presetConfig.summaryLabel())

        val customConfig = AppThemeConfig(
            palettePreset = ThemePalettePreset.CUSTOM,
            customSeedColorArgb = 0xFFC26401L
        )
        assertEquals(0xFFC26401L, customConfig.activeSeedArgb)
        assertTrue(customConfig.summaryLabel().startsWith("Custom #C26401"))
    }

    @Test
    fun defaultThemeConfig_followsPhoneSystemThemeAndDynamicColors() {
        val defaultConfig = AppThemeConfig()
        assertEquals(com.example.data.ThemeMode.SYSTEM, defaultConfig.themeMode)
        assertEquals(ThemePalettePreset.DYNAMIC, defaultConfig.palettePreset)
    }

    @Test
    fun popularThemeCatalog_providesFiveDistinctCuratedThemesAndMatchesAccurately() {
        val themes = com.example.data.PopularThemeCatalog.topFiveThemes
        assertEquals(5, themes.size)
        assertEquals(5, themes.map { it.id }.toSet().size)
        assertEquals(5, themes.map { it.config.palettePreset }.toSet().size)
        assertTrue(themes.any { it.config.themeMode == com.example.data.ThemeMode.DARK })
        assertTrue(themes.any { it.config.themeMode == com.example.data.ThemeMode.LIGHT })

        val first = themes.first().config
        assertTrue(com.example.data.PopularThemeCatalog.matches(first, first))
        assertTrue(!com.example.data.PopularThemeCatalog.matches(first, themes.last().config))
    }
}
