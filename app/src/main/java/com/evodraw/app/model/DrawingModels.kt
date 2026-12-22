package com.evodraw.app.model

enum class BrushType(val label: String) {
    PEN("Pen"),
    MARKER("Marker"),
    CALLIGRAPHY("Calligraphy"),
    SPRAY("Spray"),
    DASHED("Dashed"),
    GLOW("Glow"),
    ERASER("Eraser")
}

enum class ShapeTool(val label: String) {
    FREEHAND("Freehand"),
    LINE("Line"),
    RECTANGLE("Rectangle"),
    CIRCLE("Circle")
}

enum class CanvasPattern(val label: String) {
    SOLID("Solid"),
    DOT_GRID("Dot Grid"),
    SQUARE_GRID("Grid"),
    RULED("Ruled")
}

enum class EvoThemePreset(val label: String, val isDark: Boolean) {
    STUDIO_LIGHT("Studio Light", false),
    MIDNIGHT_INK("Midnight Ink", true),
    SOLARIZED_PAPER("Solarized Paper", false),
    CYBER_NEON("Cyber Neon", true),
    PASTEL_BLOSSOM("Pastel Blossom", false),
    HIGH_CONTRAST("High Contrast", true)
}

enum class EvoFontOption(val label: String) {
    SANS("Modern Sans"),
    SERIF("Classic Serif"),
    MONO("Studio Mono"),
    DISPLAY("Expressive")
}

enum class PrintScaleMode(val label: String) {
    FIT("Fit Page"),
    FILL("Fill Page")
}

enum class PrintOrientationMode(val label: String) {
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape")
}

enum class PrintColorOption(val label: String) {
    COLOR("Color"),
    MONOCHROME("Monochrome")
}

data class PrintOptions(
    val scaleMode: PrintScaleMode = PrintScaleMode.FIT,
    val orientation: PrintOrientationMode = PrintOrientationMode.PORTRAIT,
    val colorMode: PrintColorOption = PrintColorOption.COLOR,
    val includeCanvasBackground: Boolean = true
)

data class StrokePoint(
    val x: Float,
    val y: Float
)

data class DrawStroke(
    val id: Long,
    val points: List<StrokePoint>,
    val colorArgb: Long,
    val strokeWidth: Float,
    val alpha: Float,
    val brushType: BrushType,
    val shapeTool: ShapeTool = ShapeTool.FREEHAND,
    val spraySeed: Int = 0
)

data class UiCustomization(
    val themePreset: EvoThemePreset = EvoThemePreset.STUDIO_LIGHT,
    val fontOption: EvoFontOption = EvoFontOption.SANS,
    val useCustomAccent: Boolean = false,
    val customAccentArgb: Long = 0xFF5B5CE2L,
    val canvasBackgroundArgb: Long = 0xFFFFFFFFL,
    val canvasPattern: CanvasPattern = CanvasPattern.SOLID,
    val compactFloatingBars: Boolean = false
)

data class SoundAndTouchSettings(
    val drawingSoundsEnabled: Boolean = true,
    val touchSoundsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val touchRippleEnabled: Boolean = true,
    val soundVolume: Float = 0.75f
)

data class TouchRippleEvent(
    val id: Long,
    val x: Float,
    val y: Float,
    val colorArgb: Long
)

data class EvoProjectData(
    val version: Int = 1,
    val canvasBackgroundArgb: Long,
    val canvasPattern: CanvasPattern,
    val strokes: List<DrawStroke>
)
