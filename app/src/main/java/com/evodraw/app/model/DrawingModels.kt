package com.evodraw.app.model

import androidx.annotation.StringRes
import com.evodraw.app.R
import com.evodraw.app.model.brush.BrushSpec

enum class BrushType(@StringRes val label: Int) {
    PEN(R.string.brush_pen),
    MARKER(R.string.brush_marker),
    CALLIGRAPHY(R.string.brush_calligraphy),
    SPRAY(R.string.brush_spray),
    DASHED(R.string.brush_dashed),
    GLOW(R.string.brush_glow),
    GRADIENT(R.string.brush_gradient),
    ERASER(R.string.brush_eraser)
}

enum class ShapeTool(@StringRes val label: Int) {
    FREEHAND(R.string.shape_freehand),
    LINE(R.string.shape_line),
    RECTANGLE(R.string.shape_rectangle),
    CIRCLE(R.string.shape_circle),
    POLYGON(R.string.shape_polygon),
    STAR(R.string.shape_star),
    ARROW(R.string.shape_arrow)
}

enum class CanvasPattern(@StringRes val label: Int) {
    SOLID(R.string.pattern_solid),
    DOT_GRID(R.string.pattern_dot_grid),
    SQUARE_GRID(R.string.pattern_grid),
    RULED(R.string.pattern_ruled)
}

enum class EvoThemePreset(@StringRes val label: Int, val isDark: Boolean) {
    STUDIO_LIGHT(R.string.theme_studio_light, false),
    MIDNIGHT_INK(R.string.theme_midnight_ink, true),
    SOLARIZED_PAPER(R.string.theme_solarized_paper, false),
    CYBER_NEON(R.string.theme_cyber_neon, true),
    PASTEL_BLOSSOM(R.string.theme_pastel_blossom, false),
    HIGH_CONTRAST(R.string.theme_high_contrast, true),
    FOREST(R.string.theme_forest, false),
    SUNSET(R.string.theme_sunset, true),
    BLUEPRINT(R.string.theme_blueprint, true),
    OCEAN(R.string.theme_ocean, false),
    LAVENDER(R.string.theme_lavender, false),
    MONO(R.string.theme_mono, false),
    EMBER(R.string.theme_ember, true),
    AURORA(R.string.theme_aurora, true),
    GRAPHITE(R.string.theme_graphite, true),
    AMBER_NOIR(R.string.theme_amber_noir, true)
}

enum class EvoFontOption(@StringRes val label: Int) {
    SANS(R.string.font_sans),
    SERIF(R.string.font_serif),
    MONO(R.string.font_mono),
    DISPLAY(R.string.font_display)
}

enum class WorkspaceQuickAction { UNDO, REDO, FIT_CANVAS, FLIP_CANVAS, LAYERS, COLOR, HIDE_INTERFACE }

enum class PrintScaleMode(@StringRes val label: Int) {
    FIT(R.string.print_scale_fit),
    FILL(R.string.print_scale_fill)
}

enum class PrintOrientationMode(@StringRes val label: Int) {
    PORTRAIT(R.string.print_orientation_portrait),
    LANDSCAPE(R.string.print_orientation_landscape)
}

enum class PrintColorOption(@StringRes val label: Int) {
    COLOR(R.string.print_color_color),
    MONOCHROME(R.string.print_color_monochrome)
}

/** Paper sizes for PDF/print output, in millimetres (portrait). */
enum class PrintPaperSize(@StringRes val label: Int, val widthMm: Float, val heightMm: Float) {
    A4(R.string.print_paper_a4, 210f, 297f),
    A5(R.string.print_paper_a5, 148f, 210f),
    LETTER(R.string.print_paper_letter, 215.9f, 279.4f),
    LEGAL(R.string.print_paper_legal, 215.9f, 355.6f),
    SQUARE(R.string.print_paper_square, 210f, 210f);

    /** Page dimensions in mm, swapped when printing landscape. */
    fun pageMm(landscape: Boolean): Pair<Float, Float> =
        if (landscape) heightMm to widthMm else widthMm to heightMm
}

data class PrintOptions(
    val scaleMode: PrintScaleMode = PrintScaleMode.FIT,
    val orientation: PrintOrientationMode = PrintOrientationMode.PORTRAIT,
    val colorMode: PrintColorOption = PrintColorOption.COLOR,
    val includeCanvasBackground: Boolean = true,
    val paperSize: PrintPaperSize = PrintPaperSize.A4
)

data class StrokePoint(
    val x: Float,
    val y: Float,
    // Stylus/touch pressure 0..1; 1f = no pressure info (mouse, legacy files). Optional in
    // the file format: points serialize as [x, y] or [x, y, pressure].
    val pressure: Float = 1f
)

data class DrawStroke(
    val id: Long,
    val points: List<StrokePoint>,
    val colorArgb: Long,
    val strokeWidth: Float,
    val alpha: Float,
    val brushType: BrushType,
    val shapeTool: ShapeTool = ShapeTool.FREEHAND,
    val spraySeed: Int = 0,
    // Flood-fill result: the closed point loop is filled with colorArgb instead of stroked.
    // Optional in the file format ("filled": true), defaults to false.
    val filled: Boolean = false,
    // Gradient end color for BrushType.GRADIENT strokes; null = derive toward white.
    // Optional in the file format ("gradientColorArgb"), old readers simply ignore it.
    val gradientColorArgb: Long? = null,
    // v5+: id of the stamp-engine brush snapshot used by this stroke. Null means the stroke was
    // recorded by the legacy engine (every v1-v4 file) and keeps the frozen brushType rendering.
    val brushId: String? = null
)

data class UiCustomization(
    val themePreset: EvoThemePreset = EvoThemePreset.STUDIO_LIGHT,
    val fontOption: EvoFontOption = EvoFontOption.SANS,
    val useCustomAccent: Boolean = false,
    val customAccentArgb: Long = 0xFF5B5CE2L,
    val canvasBackgroundArgb: Long = 0xFFFFFFFFL,
    val canvasPattern: CanvasPattern = CanvasPattern.SOLID,
    val compactFloatingBars: Boolean = false,
    // Usability: bigger toolbar buttons/icons (34->48dp, 18->24dp = M3 minimum target)
    val largeTouchTargets: Boolean = false,
    val quickAccessActions: List<WorkspaceQuickAction> = DEFAULT_WORKSPACE_QUICK_ACTIONS,
    // UI text scale applied to the whole app typography (0.9 / 1.0 / 1.1)
    val textScale: Float = 1f,
    // Spacing of the canvas guide pattern in document px (24 dense / 48 default / 72 coarse)
    val guideSpacingPx: Float = 48f,
    // Snap strokes to the guide grid and shape angles to 15° increments
    val snapEnabled: Boolean = false,
    // Symmetry drawing mode (mirrored/rotated copies around the document center)
    val symmetryMode: SymmetryMode = SymmetryMode.NONE,
    // Freehand stroke smoothing (0 = off, 0.95 = max) and pressure response curve
    // exponent (1 = linear, >1 lighter mid-tones, <1 bolder)
    val strokeSmoothing: Float = 0.5f,
    val pressureCurveExponent: Float = 1f,
    // Onion skinning: ghost of the layer below the active one while drawing
    val onionSkinEnabled: Boolean = false,
    val onionSkinOpacity: Float = 0.35f,
    /** Opacity for newly created layers (0 = fully transparent). */
    val layerOpacity: Float = 1f
)

val DEFAULT_WORKSPACE_QUICK_ACTIONS = listOf(WorkspaceQuickAction.UNDO, WorkspaceQuickAction.REDO, WorkspaceQuickAction.FIT_CANVAS, WorkspaceQuickAction.FLIP_CANVAS, WorkspaceQuickAction.LAYERS, WorkspaceQuickAction.COLOR)

data class SoundAndTouchSettings(
    val drawingSoundsEnabled: Boolean = true,
    val touchSoundsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val touchRippleEnabled: Boolean = true,
    // Shake the device to undo the last action (accelerometer)
    val shakeToUndoEnabled: Boolean = false,
    val soundVolume: Float = 0.75f
)

data class TouchRippleEvent(
    val id: Long,
    val x: Float,
    val y: Float,
    val colorArgb: Long
)

/** Compositing mode used when a layer is drawn over the layers below it. */
enum class BlendMode(@StringRes val label: Int) {
    NORMAL(R.string.blend_mode_normal),
    MULTIPLY(R.string.blend_mode_multiply),
    SCREEN(R.string.blend_mode_screen),
    ADD(R.string.blend_mode_add),
    DARKEN(R.string.blend_mode_darken),
    LIGHTEN(R.string.blend_mode_lighten)
}

data class Layer(
    val id: Long,
    val name: String = "Layer",
    val visible: Boolean = true,
    val opacity: Float = 1f,
    val blendMode: BlendMode = BlendMode.NORMAL,
    val strokes: List<DrawStroke> = emptyList(),
    // Text stamps placed on this layer (optional in the file format, "texts" array)
    val texts: List<CanvasText> = emptyList()
)

data class EvoProjectData(
    val version: Int = 1,
    val canvasBackgroundArgb: Long,
    val canvasPattern: CanvasPattern,
    // Format v3+: layers (v1/v2 files carry a single implicit "strokes" list)
    val layers: List<Layer> = emptyList(),
    // Format v2+: canvas size in px the strokes were drawn on (0 = legacy v1 file, unknown size)
    val canvasWidth: Int = 0,
    val canvasHeight: Int = 0,
    // Format v3+: optional reference image, downscaled JPEG as base64
    val backgroundImageBase64: String? = null,
    // Format v5+: the brush snapshots this document references, embedded so the file stands alone
    val brushes: List<BrushSpec> = emptyList(),
    // Format v6+: where the reference image sits inside the document (move/scale/rotate)
    val imageTransform: ImageTransform = ImageTransform.IDENTITY
) {
    /** All strokes across all layers (convenience for v1/v2-style consumers). */
    val strokes: List<DrawStroke> get() = layers.flatMap { it.strokes }
}
