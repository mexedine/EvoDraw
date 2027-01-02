package com.evodraw.app.data

import android.content.Context
import androidx.compose.ui.unit.IntSize
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.EvoFontOption
import com.evodraw.app.model.EvoThemePreset
import com.evodraw.app.model.SoundAndTouchSettings
import com.evodraw.app.model.SymmetryMode
import com.evodraw.app.model.UiCustomization
import com.evodraw.app.model.WorkspaceQuickAction
import com.evodraw.app.model.DEFAULT_WORKSPACE_QUICK_ACTIONS

class PreferencesRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadUiCustomization(): UiCustomization {
        val presetName = prefs.getString(KEY_THEME_PRESET, EvoThemePreset.STUDIO_LIGHT.name)
        val fontName = prefs.getString(KEY_FONT_OPTION, EvoFontOption.SANS.name)
        val patternName = prefs.getString(KEY_CANVAS_PATTERN, CanvasPattern.SOLID.name)

        return UiCustomization(
            themePreset = enumValueOrDefault(presetName, EvoThemePreset.STUDIO_LIGHT),
            fontOption = enumValueOrDefault(fontName, EvoFontOption.SANS),
            useCustomAccent = prefs.getBoolean(KEY_USE_CUSTOM_ACCENT, false),
            customAccentArgb = prefs.getLong(KEY_CUSTOM_ACCENT, 0xFF5B5CE2L),
            canvasBackgroundArgb = prefs.getLong(KEY_CANVAS_BG, 0xFFFFFFFFL),
            canvasPattern = enumValueOrDefault(patternName, CanvasPattern.SOLID),
            compactFloatingBars = prefs.getBoolean(KEY_COMPACT_BARS, false),
            largeTouchTargets = prefs.getBoolean(KEY_LARGE_TOUCH, false),
            quickAccessActions = loadQuickAccessActions(),
            textScale = prefs.getFloat(KEY_TEXT_SCALE, 1f).coerceIn(0.85f, 1.25f),
            guideSpacingPx = prefs.getFloat(KEY_GUIDE_SPACING, 48f).coerceIn(16f, 96f),
            snapEnabled = prefs.getBoolean(KEY_SNAP, false),
            symmetryMode = enumValueOrDefault(prefs.getString(KEY_SYMMETRY, null), SymmetryMode.NONE),
            strokeSmoothing = prefs.getFloat(KEY_SMOOTHING, 0.5f).coerceIn(0f, 0.95f),
            pressureCurveExponent = prefs.getFloat(KEY_PRESSURE_CURVE, 1f).coerceIn(0.25f, 4f),
            onionSkinEnabled = prefs.getBoolean(KEY_ONION_SKIN, false),
            onionSkinOpacity = prefs.getFloat(KEY_ONION_OPACITY, 0.35f).coerceIn(0.05f, 0.9f),
            layerOpacity = prefs.getFloat(KEY_LAYER_OPACITY, 1f).coerceIn(0f, 1f)
        )
    }

    fun saveUiCustomization(ui: UiCustomization) {
        prefs.edit()
            .putString(KEY_THEME_PRESET, ui.themePreset.name)
            .putString(KEY_FONT_OPTION, ui.fontOption.name)
            .putBoolean(KEY_USE_CUSTOM_ACCENT, ui.useCustomAccent)
            .putLong(KEY_CUSTOM_ACCENT, ui.customAccentArgb)
            .putLong(KEY_CANVAS_BG, ui.canvasBackgroundArgb)
            .putString(KEY_CANVAS_PATTERN, ui.canvasPattern.name)
            .putBoolean(KEY_COMPACT_BARS, ui.compactFloatingBars)
            .putBoolean(KEY_LARGE_TOUCH, ui.largeTouchTargets)
            .putString(KEY_QUICK_ACCESS_ACTIONS, ui.quickAccessActions.distinct().take(7).joinToString(",") { it.name })
            .putFloat(KEY_TEXT_SCALE, ui.textScale)
            .putFloat(KEY_GUIDE_SPACING, ui.guideSpacingPx)
            .putBoolean(KEY_SNAP, ui.snapEnabled)
            .putString(KEY_SYMMETRY, ui.symmetryMode.name)
            .putFloat(KEY_SMOOTHING, ui.strokeSmoothing)
            .putFloat(KEY_PRESSURE_CURVE, ui.pressureCurveExponent)
            .putBoolean(KEY_ONION_SKIN, ui.onionSkinEnabled)
            .putFloat(KEY_ONION_OPACITY, ui.onionSkinOpacity)
            .putFloat(KEY_LAYER_OPACITY, ui.layerOpacity)
            .apply()
    }

    fun loadSoundAndTouchSettings(): SoundAndTouchSettings {
        return SoundAndTouchSettings(
            drawingSoundsEnabled = prefs.getBoolean(KEY_DRAW_SOUNDS, true),
            touchSoundsEnabled = prefs.getBoolean(KEY_TOUCH_SOUNDS, true),
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true),
            touchRippleEnabled = prefs.getBoolean(KEY_RIPPLE, true),
            shakeToUndoEnabled = prefs.getBoolean(KEY_SHAKE, false),
            soundVolume = prefs.getFloat(KEY_VOLUME, 0.75f).coerceIn(0f, 1f)
        )
    }

    fun saveSoundAndTouchSettings(settings: SoundAndTouchSettings) {
        prefs.edit()
            .putBoolean(KEY_DRAW_SOUNDS, settings.drawingSoundsEnabled)
            .putBoolean(KEY_TOUCH_SOUNDS, settings.touchSoundsEnabled)
            .putBoolean(KEY_HAPTICS, settings.hapticsEnabled)
            .putBoolean(KEY_RIPPLE, settings.touchRippleEnabled)
            .putBoolean(KEY_SHAKE, settings.shakeToUndoEnabled)
            .putFloat(KEY_VOLUME, settings.soundVolume)
            .apply()
    }

    fun loadDocumentSize(): IntSize {
        val w = prefs.getInt(KEY_DOC_WIDTH, DEFAULT_DOC_WIDTH)
        val h = prefs.getInt(KEY_DOC_HEIGHT, DEFAULT_DOC_HEIGHT)
        return IntSize(w.coerceIn(64, 8192), h.coerceIn(64, 8192))
    }

    fun saveDocumentSize(width: Int, height: Int) {
        prefs.edit()
            .putInt(KEY_DOC_WIDTH, width.coerceIn(64, 8192))
            .putInt(KEY_DOC_HEIGHT, height.coerceIn(64, 8192))
            .apply()
    }

    fun loadSeenOnboarding(): Boolean = prefs.getBoolean(KEY_SEEN_ONBOARDING, false)

    fun markSeenOnboarding() {
        prefs.edit().putBoolean(KEY_SEEN_ONBOARDING, true).apply()
    }

    fun loadRecentColors(): List<Long> {
        val raw = prefs.getString(KEY_RECENT_COLORS, null) ?: return DEFAULT_SWATCHES
        val parsed = raw.split(",").mapNotNull { it.trim().toLongOrNull() }
        return if (parsed.isEmpty()) DEFAULT_SWATCHES else parsed
    }

    fun saveRecentColors(colors: List<Long>) {
        prefs.edit()
            .putString(KEY_RECENT_COLORS, colors.take(8).joinToString(","))
            .apply()
    }

    // Recently used brushes (max 5, MRU order)
    fun loadFavoriteColors(): List<Long> =
        prefs.getString(KEY_FAVORITE_COLORS, null)
            ?.split(",")
            ?.mapNotNull { it.trim().toLongOrNull() }
            ?.distinct()
            ?.take(MAX_FAVORITE_ITEMS)
            ?: emptyList()

    fun saveFavoriteColors(colors: List<Long>) {
        prefs.edit()
            .putString(KEY_FAVORITE_COLORS, colors.distinct().take(MAX_FAVORITE_ITEMS).joinToString(","))
            .apply()
    }

    fun loadFavoriteBrushes(): List<String> =
        prefs.getString(KEY_FAVORITE_BRUSHES, null)
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?.distinct()
            ?.take(MAX_FAVORITE_ITEMS)
            ?: emptyList()

    fun saveFavoriteBrushes(brushIds: List<String>) {
        prefs.edit()
            .putString(
                KEY_FAVORITE_BRUSHES,
                brushIds.filter { it.isNotBlank() }.distinct().take(MAX_FAVORITE_ITEMS).joinToString(",")
            )
            .apply()
    }

    fun loadRecentBrushes(): List<String> {
        val raw = prefs.getString(KEY_RECENT_BRUSHES, null) ?: return emptyList()
        return raw.split(",").filter { it.isNotBlank() }.take(5)
    }

    fun addRecentBrush(brushId: String) {
        val current = loadRecentBrushes()
        val updated = (listOf(brushId) + current.filter { it != brushId }).take(5)
        prefs.edit()
            .putString(KEY_RECENT_BRUSHES, updated.joinToString(","))
            .apply()
    }

    private fun loadQuickAccessActions(): List<WorkspaceQuickAction> {
        val raw = prefs.getString(KEY_QUICK_ACCESS_ACTIONS, null) ?: return DEFAULT_WORKSPACE_QUICK_ACTIONS
        val parsed = raw.split(",").mapNotNull { runCatching { enumValueOf<WorkspaceQuickAction>(it) }.getOrNull() }.distinct().take(7)
        return if (parsed.size >= 3) parsed else DEFAULT_WORKSPACE_QUICK_ACTIONS
    }

    private inline fun <reified T : Enum<T>> enumValueOrDefault(name: String?, default: T): T {
        if (name == null) return default
        return try {
            enumValueOf<T>(name)
        } catch (_: IllegalArgumentException) {
            default
        }
    }

    companion object {
        private const val PREFS_NAME = "evodraw_prefs"
        private const val KEY_THEME_PRESET = "theme_preset"
        private const val KEY_FONT_OPTION = "font_option"
        private const val KEY_USE_CUSTOM_ACCENT = "use_custom_accent"
        private const val KEY_CUSTOM_ACCENT = "custom_accent"
        private const val KEY_CANVAS_BG = "canvas_bg"
        private const val KEY_CANVAS_PATTERN = "canvas_pattern"
        private const val KEY_COMPACT_BARS = "compact_bars"
        private const val KEY_LARGE_TOUCH = "large_touch_targets"
        private const val KEY_TEXT_SCALE = "text_scale"
        private const val KEY_GUIDE_SPACING = "guide_spacing_px"
        private const val KEY_DRAW_SOUNDS = "draw_sounds"
        private const val KEY_TOUCH_SOUNDS = "touch_sounds"
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_RIPPLE = "touch_ripple"
        private const val KEY_SHAKE = "shake_to_undo"
        private const val KEY_VOLUME = "sound_volume"
        private const val KEY_RECENT_COLORS = "recent_colors"
        private const val KEY_RECENT_BRUSHES = "recent_brushes"
        private const val KEY_QUICK_ACCESS_ACTIONS = "quick_access_actions"
        private const val KEY_FAVORITE_COLORS = "favorite_colors"
        private const val KEY_FAVORITE_BRUSHES = "favorite_brushes"
        private const val KEY_DOC_WIDTH = "doc_width"
        private const val KEY_DOC_HEIGHT = "doc_height"
        private const val KEY_SEEN_ONBOARDING = "seen_onboarding"
        private const val KEY_SNAP = "snap_enabled"
        private const val KEY_SYMMETRY = "symmetry_mode"
        private const val KEY_SMOOTHING = "stroke_smoothing"
        private const val KEY_PRESSURE_CURVE = "pressure_curve_exponent"
        private const val KEY_ONION_SKIN = "onion_skin_enabled"
        private const val KEY_ONION_OPACITY = "onion_skin_opacity"
        private const val KEY_LAYER_OPACITY = "layer_opacity"
        private const val MAX_FAVORITE_ITEMS = 24
        private const val DEFAULT_DOC_WIDTH = 1080
        private const val DEFAULT_DOC_HEIGHT = 1920

        val DEFAULT_SWATCHES = listOf(
            0xFF111827L,
            0xFFEF4444L,
            0xFFF59E0BL,
            0xFF10B981L,
            0xFF3B82F6L,
            0xFF8B5CF6L,
            0xFFEC4899L,
            0xFFFFFFFFL
        )
    }
}