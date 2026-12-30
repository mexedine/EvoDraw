package com.evodraw.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.evodraw.app.model.EvoFontOption
import com.evodraw.app.model.EvoThemePreset
import com.evodraw.app.model.UiCustomization
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EvoThemeTest {

    @Test
    fun everyPresetHasAnOpaqueUniqueDefaultAccent() {
        val accents = EvoThemePreset.entries.map { presetDefaultAccent(it) }
        assertEquals(EvoThemePreset.entries.size, accents.size)
        for (a in accents) {
            assertEquals(1f, a.alpha, 0.001f) // fully opaque accent
        }
        assertEquals(accents.size, accents.toSet().size) // all distinct
    }

    @Test
    fun everyPresetBuildsASchemeWithThatAccentAndMatchingDarkness() {
        for (preset in EvoThemePreset.entries) {
            val accent = presetDefaultAccent(preset)
            val (scheme, evoColors) = buildColorScheme(preset, accent)
            assertEquals(accent, scheme.primary)
            assertEquals(preset.isDark, evoColors.isDark)
            assertEquals(accent, evoColors.accent)
            // light presets must have a light background, dark presets a dark one
            val bgLum = 0.299f * scheme.background.red + 0.587f * scheme.background.green + 0.114f * scheme.background.blue
            if (preset.isDark) assertTrue("$preset should be dark", bgLum < 0.5f)
            else assertTrue("$preset should be light", bgLum >= 0.5f)
        }
    }

    @Test
    fun customAccentOverridesThePresetDefault() {
        // mirrors EvoDrawTheme's accent selection logic
        val custom = UiCustomization(useCustomAccent = true, customAccentArgb = 0xFF123456L)
        val accent = if (custom.useCustomAccent) Color(custom.customAccentArgb.toInt()) else presetDefaultAccent(custom.themePreset)
        assertEquals(Color(0xFF123456), accent)
    }

    @Test
    fun textScaleMultipliesTypographySizes() {
        val normal = buildEvoTypography(EvoFontOption.SANS, 1f)
        val large = buildEvoTypography(EvoFontOption.SANS, 1.1f)
        assertEquals(normal.titleLarge.fontSize.value * 1.1f, large.titleLarge.fontSize.value, 0.01f)
        assertEquals(normal.bodyLarge.lineHeight.value * 1.1f, large.bodyLarge.lineHeight.value, 0.01f)
        // scale is clamped
        val clamped = buildEvoTypography(EvoFontOption.SANS, 5f)
        assertEquals(20f * 1.25f, clamped.titleLarge.fontSize.value, 0.01f)
        assertEquals(20.sp.value, buildEvoTypography(EvoFontOption.SANS).titleLarge.fontSize.value, 0.01f)
    }

    @Test
    fun uiCustomizationHasSensibleUsabilityDefaults() {
        val ui = UiCustomization()
        assertEquals(false, ui.largeTouchTargets)
        assertEquals(1f, ui.textScale, 0.001f)
        assertEquals(48f, ui.guideSpacingPx, 0.001f)
        assertNotEquals(0, EvoThemePreset.entries.size)
    }
}
