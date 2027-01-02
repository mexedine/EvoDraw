package com.evodraw.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.evodraw.app.model.EvoFontOption
import com.evodraw.app.model.EvoThemePreset
import com.evodraw.app.model.UiCustomization

data class EvoThemeColors(
    val preset: EvoThemePreset,
    val accent: Color,
    val toolbarContainer: Color,
    val toolbarContent: Color,
    val chipSelectedContainer: Color,
    val chipSelectedContent: Color,
    val isDark: Boolean
)

val LocalEvoThemeColors = staticCompositionLocalOf {
    EvoThemeColors(
        preset = EvoThemePreset.STUDIO_LIGHT,
        accent = Color(0xFF5B5CE2),
        toolbarContainer = Color(0xF2FFFFFF),
        toolbarContent = Color(0xFF18181B),
        chipSelectedContainer = Color(0xFFE0E7FF),
        chipSelectedContent = Color(0xFF312E81),
        isDark = false
    )
}

fun presetDefaultAccent(preset: EvoThemePreset): Color = when (preset) {
    EvoThemePreset.STUDIO_LIGHT -> Color(0xFF4F46E5)
    EvoThemePreset.MIDNIGHT_INK -> Color(0xFF818CF8)
    EvoThemePreset.SOLARIZED_PAPER -> Color(0xFF268BD2)
    EvoThemePreset.CYBER_NEON -> Color(0xFF00E5FF)
    EvoThemePreset.PASTEL_BLOSSOM -> Color(0xFFDB2777)
    EvoThemePreset.HIGH_CONTRAST -> Color(0xFFFFD600)
    EvoThemePreset.FOREST -> Color(0xFF059669)
    EvoThemePreset.SUNSET -> Color(0xFFFB7185)
    EvoThemePreset.BLUEPRINT -> Color(0xFF60A5FA)
    EvoThemePreset.OCEAN -> Color(0xFF0E7490)
    EvoThemePreset.LAVENDER -> Color(0xFF7C3AED)
    EvoThemePreset.MONO -> Color(0xFF111827)
    EvoThemePreset.EMBER -> Color(0xFFFB923C)
    EvoThemePreset.AURORA -> Color(0xFF34D399)
    EvoThemePreset.GRAPHITE -> Color(0xFFA5B4FC)
    EvoThemePreset.AMBER_NOIR -> Color(0xFFFFB340)
}

internal fun buildColorScheme(preset: EvoThemePreset, accent: Color): Pair<ColorScheme, EvoThemeColors> {
    val onAccent = if (accent.luminanceApprox() > 0.55f) Color(0xFF111827) else Color.White
    val accentTint = accent.copy(alpha = if (preset.isDark) 0.24f else 0.16f)

    return when (preset) {
        EvoThemePreset.STUDIO_LIGHT -> {
            lightColorScheme(
                primary = accent,
                onPrimary = onAccent,
                primaryContainer = accentTint,
                onPrimaryContainer = Color(0xFF1E1B4B),
                secondary = Color(0xFF0EA5E9),
                background = Color(0xFFF3F4F6),
                onBackground = Color(0xFF111827),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF111827),
                surfaceVariant = Color(0xFFE5E7EB),
                onSurfaceVariant = Color(0xFF4B5563),
                outline = Color(0xFFD1D5DB)
            ) to EvoThemeColors(
                preset = preset,
                accent = accent,
                toolbarContainer = Color(0xF5FFFFFF),
                toolbarContent = Color(0xFF111827),
                chipSelectedContainer = accent.copy(alpha = 0.16f),
                chipSelectedContent = accent,
                isDark = false
            )
        }

        EvoThemePreset.MIDNIGHT_INK -> {
            darkColorScheme(
                primary = accent,
                onPrimary = onAccent,
                primaryContainer = accentTint,
                onPrimaryContainer = Color(0xFFE0E7FF),
                secondary = Color(0xFF38BDF8),
                background = Color(0xFF0F172A),
                onBackground = Color(0xFFF8FAFC),
                surface = Color(0xFF1E293B),
                onSurface = Color(0xFFF8FAFC),
                surfaceVariant = Color(0xFF334155),
                onSurfaceVariant = Color(0xFFCBD5E1),
                outline = Color(0xFF475569)
            ) to EvoThemeColors(
                preset = preset,
                accent = accent,
                toolbarContainer = Color(0xF21E293B),
                toolbarContent = Color(0xFFF8FAFC),
                chipSelectedContainer = accent.copy(alpha = 0.25f),
                chipSelectedContent = accent,
                isDark = true
            )
        }

        EvoThemePreset.SOLARIZED_PAPER -> {
            lightColorScheme(
                primary = accent,
                onPrimary = onAccent,
                primaryContainer = accentTint,
                onPrimaryContainer = Color(0xFF073642),
                secondary = Color(0xFF2AA198),
                background = Color(0xFFEEE8D5),
                onBackground = Color(0xFF073642),
                surface = Color(0xFFFDF6E3),
                onSurface = Color(0xFF073642),
                surfaceVariant = Color(0xFFE3DAC1),
                onSurfaceVariant = Color(0xFF586E75),
                outline = Color(0xFF93A1A1)
            ) to EvoThemeColors(
                preset = preset,
                accent = accent,
                toolbarContainer = Color(0xF5FDF6E3),
                toolbarContent = Color(0xFF073642),
                chipSelectedContainer = accent.copy(alpha = 0.18f),
                chipSelectedContent = accent,
                isDark = false
            )
        }

        EvoThemePreset.CYBER_NEON -> {
            darkColorScheme(
                primary = accent,
                onPrimary = onAccent,
                primaryContainer = accentTint,
                onPrimaryContainer = Color(0xFFECFEFF),
                secondary = Color(0xFFFF2E93),
                background = Color(0xFF090812),
                onBackground = Color(0xFFF0FDFA),
                surface = Color(0xFF141225),
                onSurface = Color(0xFFF0FDFA),
                surfaceVariant = Color(0xFF231F42),
                onSurfaceVariant = Color(0xFFA5B4FC),
                outline = Color(0xFF3B356B)
            ) to EvoThemeColors(
                preset = preset,
                accent = accent,
                toolbarContainer = Color(0xF0141225),
                toolbarContent = Color(0xFFF0FDFA),
                chipSelectedContainer = accent.copy(alpha = 0.25f),
                chipSelectedContent = accent,
                isDark = true
            )
        }

        EvoThemePreset.PASTEL_BLOSSOM -> {
            lightColorScheme(
                primary = accent,
                onPrimary = onAccent,
                primaryContainer = accentTint,
                onPrimaryContainer = Color(0xFF500724),
                secondary = Color(0xFFA855F7),
                background = Color(0xFFFDF2F8),
                onBackground = Color(0xFF3B0764),
                surface = Color(0xFFFFFBFE),
                onSurface = Color(0xFF3B0764),
                surfaceVariant = Color(0xFFFCE7F3),
                onSurfaceVariant = Color(0xFF701A75),
                outline = Color(0xFFF472B6)
            ) to EvoThemeColors(
                preset = preset,
                accent = accent,
                toolbarContainer = Color(0xF5FFF7FB),
                toolbarContent = Color(0xFF4A044E),
                chipSelectedContainer = accent.copy(alpha = 0.16f),
                chipSelectedContent = accent,
                isDark = false
            )
        }

        EvoThemePreset.HIGH_CONTRAST -> {
            darkColorScheme(
                primary = accent,
                onPrimary = onAccent,
                primaryContainer = accentTint,
                onPrimaryContainer = Color.White,
                secondary = Color(0xFF00FF85),
                background = Color.Black,
                onBackground = Color.White,
                surface = Color(0xFF121212),
                onSurface = Color.White,
                surfaceVariant = Color(0xFF262626),
                onSurfaceVariant = Color(0xFFE5E5E5),
                outline = Color.White
            ) to EvoThemeColors(
                preset = preset,
                accent = accent,
                toolbarContainer = Color(0xF80A0A0A),
                toolbarContent = Color.White,
                chipSelectedContainer = accent,
                chipSelectedContent = Color.Black,
                isDark = true
            )
        }

        EvoThemePreset.FOREST -> {
            lightColorScheme(
                primary = accent,
                onPrimary = onAccent,
                primaryContainer = accentTint,
                onPrimaryContainer = Color(0xFF064E3B),
                secondary = Color(0xFFA16207),
                background = Color(0xFFF0FDF4),
                onBackground = Color(0xFF052E16),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF052E16),
                surfaceVariant = Color(0xFFDCFCE7),
                onSurfaceVariant = Color(0xFF166534),
                outline = Color(0xFFBBF7D0)
            ) to EvoThemeColors(
                preset = preset,
                accent = accent,
                toolbarContainer = Color(0xF5FFFFFF),
                toolbarContent = Color(0xFF052E16),
                chipSelectedContainer = accent.copy(alpha = 0.16f),
                chipSelectedContent = accent,
                isDark = false
            )
        }

        EvoThemePreset.SUNSET -> {
            darkColorScheme(
                primary = accent,
                onPrimary = onAccent,
                primaryContainer = accentTint,
                onPrimaryContainer = Color(0xFF881337),
                secondary = Color(0xFFFBBF24),
                background = Color(0xFF1C0A14),
                onBackground = Color(0xFFFDF2F4),
                surface = Color(0xFF2E1220),
                onSurface = Color(0xFFFDF2F4),
                surfaceVariant = Color(0xFF4A1D2E),
                onSurfaceVariant = Color(0xFFF9A8B8),
                outline = Color(0xFF7C2D42)
            ) to EvoThemeColors(
                preset = preset,
                accent = accent,
                toolbarContainer = Color(0xF22E1220),
                toolbarContent = Color(0xFFFDF2F4),
                chipSelectedContainer = accent.copy(alpha = 0.25f),
                chipSelectedContent = accent,
                isDark = true
            )
        }

        EvoThemePreset.BLUEPRINT -> {
            darkColorScheme(
                primary = accent,
                onPrimary = onAccent,
                primaryContainer = accentTint,
                onPrimaryContainer = Color(0xFF082F49),
                secondary = Color(0xFF7DD3FC),
                background = Color(0xFF0B1E3A),
                onBackground = Color(0xFFE0F2FE),
                surface = Color(0xFF12294D),
                onSurface = Color(0xFFE0F2FE),
                surfaceVariant = Color(0xFF1D3A66),
                onSurfaceVariant = Color(0xFFBAE6FD),
                outline = Color(0xFF2C4E80)
            ) to EvoThemeColors(
                preset = preset,
                accent = accent,
                toolbarContainer = Color(0xF212294D),
                toolbarContent = Color(0xFFE0F2FE),
                chipSelectedContainer = accent.copy(alpha = 0.25f),
                chipSelectedContent = accent,
                isDark = true
            )
        }

        EvoThemePreset.OCEAN -> {
            lightColorScheme(
                primary = accent,
                onPrimary = Color.White,
                primaryContainer = accentTint,
                onPrimaryContainer = Color(0xFF083344),
                secondary = Color(0xFF0EA5E9),
                background = Color(0xFFF0F9FF),
                onBackground = Color(0xFF0C1B2A),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF0C1B2A),
                surfaceVariant = Color(0xFFE0F2FE),
                onSurfaceVariant = Color(0xFF33586E),
                outline = Color(0xFFBAE6FD)
            ) to EvoThemeColors(
                preset = preset,
                accent = accent,
                toolbarContainer = Color(0xF5FFFFFF),
                toolbarContent = Color(0xFF0C1B2A),
                chipSelectedContainer = accent.copy(alpha = 0.16f),
                chipSelectedContent = accent,
                isDark = false
            )
        }

        EvoThemePreset.LAVENDER -> {
            lightColorScheme(
                primary = accent,
                onPrimary = Color.White,
                primaryContainer = accentTint,
                onPrimaryContainer = Color(0xFF2E1065),
                secondary = Color(0xFFA78BFA),
                background = Color(0xFFF5F3FF),
                onBackground = Color(0xFF1E1B4B),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF1E1B4B),
                surfaceVariant = Color(0xFFEDE9FE),
                onSurfaceVariant = Color(0xFF5B21B6),
                outline = Color(0xFFDDD6FE)
            ) to EvoThemeColors(
                preset = preset,
                accent = accent,
                toolbarContainer = Color(0xF7FFFFFF),
                toolbarContent = Color(0xFF1E1B4B),
                chipSelectedContainer = accent.copy(alpha = 0.16f),
                chipSelectedContent = accent,
                isDark = false
            )
        }

        EvoThemePreset.MONO -> {
            lightColorScheme(
                primary = accent,
                onPrimary = Color.White,
                primaryContainer = accentTint,
                onPrimaryContainer = Color(0xFF111827),
                secondary = Color(0xFF6B7280),
                background = Color(0xFFFAFAFA),
                onBackground = Color(0xFF111827),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF111827),
                surfaceVariant = Color(0xFFF3F4F6),
                onSurfaceVariant = Color(0xFF4B5563),
                outline = Color(0xFFE5E7EB)
            ) to EvoThemeColors(
                preset = preset,
                accent = accent,
                toolbarContainer = Color(0xF5FFFFFF),
                toolbarContent = Color(0xFF111827),
                chipSelectedContainer = accent.copy(alpha = 0.12f),
                chipSelectedContent = accent,
                isDark = false
            )
        }

        EvoThemePreset.EMBER -> {
            darkColorScheme(
                primary = accent,
                onPrimary = Color(0xFF431407),
                primaryContainer = accentTint,
                onPrimaryContainer = Color(0xFFFFEDD5),
                secondary = Color(0xFFFDBA74),
                background = Color(0xFF191210),
                onBackground = Color(0xFFFAF0EA),
                surface = Color(0xFF241A15),
                onSurface = Color(0xFFFAF0EA),
                surfaceVariant = Color(0xFF3A2C24),
                onSurfaceVariant = Color(0xFFD6C2B8),
                outline = Color(0xFF5A4639)
            ) to EvoThemeColors(
                preset = preset,
                accent = accent,
                toolbarContainer = Color(0xF2241A15),
                toolbarContent = Color(0xFFFAF0EA),
                chipSelectedContainer = accent.copy(alpha = 0.25f),
                chipSelectedContent = accent,
                isDark = true
            )
        }

        EvoThemePreset.AURORA -> {
            darkColorScheme(
                primary = accent,
                onPrimary = Color(0xFF052E1B),
                primaryContainer = accentTint,
                onPrimaryContainer = Color(0xFFD1FAE5),
                secondary = Color(0xFF6EE7B7),
                background = Color(0xFF0A1410),
                onBackground = Color(0xFFECFDF5),
                surface = Color(0xFF12211B),
                onSurface = Color(0xFFECFDF5),
                surfaceVariant = Color(0xFF1E3A2F),
                onSurfaceVariant = Color(0xFFA7C9B7),
                outline = Color(0xFF2F5747)
            ) to EvoThemeColors(
                preset = preset,
                accent = accent,
                toolbarContainer = Color(0xF212211B),
                toolbarContent = Color(0xFFECFDF5),
                chipSelectedContainer = accent.copy(alpha = 0.25f),
                chipSelectedContent = accent,
                isDark = true
            )
        }

        EvoThemePreset.GRAPHITE -> {
            darkColorScheme(
                primary = accent,
                onPrimary = Color(0xFF111827),
                primaryContainer = accentTint,
                onPrimaryContainer = Color(0xFFE0E7FF),
                secondary = Color(0xFF9CA3AF),
                background = Color(0xFF111214),
                onBackground = Color(0xFFE5E7EB),
                surface = Color(0xFF1B1C1F),
                onSurface = Color(0xFFE5E7EB),
                surfaceVariant = Color(0xFF2A2C30),
                onSurfaceVariant = Color(0xFFB0B6C0),
                outline = Color(0xFF3F4247)
            ) to EvoThemeColors(
                preset = preset,
                accent = accent,
                toolbarContainer = Color(0xF21B1C1F),
                toolbarContent = Color(0xFFE5E7EB),
                chipSelectedContainer = accent.copy(alpha = 0.22f),
                chipSelectedContent = accent,
                isDark = true
            )
        }

        EvoThemePreset.AMBER_NOIR -> {
            darkColorScheme(
                primary = accent,
                onPrimary = Color(0xFF111111),
                primaryContainer = Color(0xFF3D2E12),
                onPrimaryContainer = accent,
                secondary = Color(0xFFBDBDBD),
                background = Color(0xFF101010),
                onBackground = Color(0xFFF0F0F0),
                surface = Color(0xFF181818),
                onSurface = Color(0xFFF0F0F0),
                surfaceVariant = Color(0xFF262626),
                onSurfaceVariant = Color(0xFFBDBDBD),
                outline = Color(0xFF3A3A3A),
                error = Color(0xFFFF8A80)
            ) to EvoThemeColors(
                preset = preset,
                accent = accent,
                toolbarContainer = Color(0xF2191919),
                toolbarContent = Color(0xFFF0F0F0),
                chipSelectedContainer = Color(0xFF3D2E12),
                chipSelectedContent = accent,
                isDark = true
            )
        }
    }
}

private fun Color.luminanceApprox(): Float {
    return 0.299f * red + 0.587f * green + 0.114f * blue
}

fun buildEvoTypography(fontOption: EvoFontOption, textScale: Float = 1f): Typography {
    val scale = textScale.coerceIn(0.85f, 1.25f)
    val headingFamily = when (fontOption) {
        EvoFontOption.SANS -> FontFamily.SansSerif
        EvoFontOption.SERIF -> FontFamily.Serif
        EvoFontOption.MONO -> FontFamily.Monospace
        EvoFontOption.DISPLAY -> FontFamily.Cursive
    }
    val bodyFamily = when (fontOption) {
        EvoFontOption.DISPLAY -> FontFamily.SansSerif
        else -> headingFamily
    }
    val headingLetterSpacing = when (fontOption) {
        EvoFontOption.SANS -> (-0.2).sp
        EvoFontOption.SERIF -> 0.2.sp
        EvoFontOption.MONO -> (-0.3).sp
        EvoFontOption.DISPLAY -> 0.4.sp
    }
    val bodyLetterSpacing = when (fontOption) {
        EvoFontOption.MONO -> (-0.2).sp
        else -> 0.sp
    }

    return Typography(
        titleLarge = TextStyle(
            fontFamily = headingFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (22f * scale).sp,
            lineHeight = (28f * scale).sp,
            letterSpacing = headingLetterSpacing
        ),
        titleMedium = TextStyle(
            fontFamily = headingFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (17f * scale).sp,
            lineHeight = (22f * scale).sp,
            letterSpacing = headingLetterSpacing
        ),
        titleSmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (14f * scale).sp,
            lineHeight = (18f * scale).sp,
            letterSpacing = bodyLetterSpacing
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * scale).sp,
            lineHeight = (22f * scale).sp,
            letterSpacing = bodyLetterSpacing
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (13f * scale).sp,
            lineHeight = (18f * scale).sp,
            letterSpacing = bodyLetterSpacing
        ),
        labelLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (12f * scale).sp,
            lineHeight = (16f * scale).sp,
            letterSpacing = bodyLetterSpacing
        ),
        labelMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (11f * scale).sp,
            lineHeight = (14f * scale).sp,
            letterSpacing = bodyLetterSpacing
        ),
        labelSmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (10f * scale).sp,
            lineHeight = (12f * scale).sp,
            letterSpacing = bodyLetterSpacing
        )
    )
}

@Composable
fun EvoTheme(
    preset: EvoThemePreset = EvoThemePreset.STUDIO_LIGHT,
    accent: Color = Color(0xFF5B5CE2),
    fontOption: EvoFontOption = EvoFontOption.SANS,
    textScale: Float = 1f,
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val (colorScheme, evoColors) = buildColorScheme(preset, accent)
    val typography = buildEvoTypography(fontOption, textScale)
    CompositionLocalProvider(LocalEvoThemeColors provides evoColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}