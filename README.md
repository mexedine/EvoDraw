# EvoDraw

![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg) ![CI](https://github.com/mexedine/EvoDraw/actions/workflows/build-debug-apk.yml/badge.svg) ![Platform](https://img.shields.io/badge/platform-Android-green.svg) ![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF.svg)

A customizable drawing app for Android, built entirely with Jetpack Compose. Sketch with expressive brushes, shape tools, and patterned canvases — then export, share, print, or save your work as an editable project.

**Current version:** 1.1.0 · **Package:** `com.evodraw.app`

## Screenshots

<!-- Drop screenshots/GIFs into docs/screenshots/ and uncomment the table below.
| Canvas | Brushes | Customize |
|---|---|---|
| ![](docs/screenshots/canvas.png) | ![](docs/screenshots/brushes.png) | ![](docs/screenshots/customize.png) |
-->

*Coming soon.*

## Features

### Drawing
- **7 brushes** — Pen, Marker, Calligraphy, Spray, Dashed, Glow, and Eraser
- **Shape tools** — Freehand, Line, Rectangle, and Circle
- Adjustable brush size (2–96 px) and opacity (5–100%)
- **Undo / redo** with up to 60 history steps, plus one-tap canvas clear
- **Pinch-to-zoom and pan** (0.4×–6×) with viewport reset
- Recent-color swatches (last 8 colors, persisted between sessions)

### Canvas & Customization
- Canvas backgrounds: Solid, Dot Grid, Square Grid, or Ruled
- **Import a reference image** to trace over, with adjustable opacity (10–100%)
- **6 theme presets** — Studio Light, Midnight Ink, Solarized Paper, Cyber Neon, Pastel Blossom, High Contrast
- **4 font styles** — Modern Sans, Classic Serif, Studio Mono, Expressive
- Custom accent color and compact floating-bar layout
- All preferences persist locally via SharedPreferences — no accounts, no cloud

### Sound & Touch
- Procedurally generated drawing sounds per brush (no audio assets)
- Touch sounds, haptic feedback, and touch ripples — each individually toggleable
- Master sound volume control

### Export, Import & Print
- **Save PNG to gallery** (`Pictures/EvoDraw`, MediaStore on Android 10+)
- **Share** artwork as PNG via the system share sheet
- **Export as** PNG (lossless) or JPEG (smaller files) to any location
- **Editable projects** — save and reopen `.evodraw` files; import can replace or merge with the current canvas
- **Print** with fit/fill page scaling, portrait/landscape, color or monochrome, and an optional plain-white "save ink" mode

## Requirements

| | |
|---|---|
| Minimum Android | 8.0 Oreo (API 26) |
| Target / compile SDK | 35 |
| JDK | 17 |
| Gradle | 8.9 (wrapper included) |
| Kotlin | 2.0.21 |
| Android Gradle Plugin | 8.7.3 |
| Jetpack Compose BOM | 2024.12.01 |

No API keys or external services are needed. The only declared permission is `WRITE_EXTERNAL_STORAGE`, capped at API 28 for legacy gallery saves.

## Building

```bash
git clone https://github.com/mexedine/EvoDraw.git
cd EvoDraw

# Run unit tests
./gradlew testDebugUnitTest

# Build the debug APK
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk

# Install on a connected device
./gradlew installDebug
```

On Windows, use `gradlew.bat` instead of `./gradlew`. Open the project in Android Studio (Ladybug or newer) for IDE builds.

## Project Structure

```
app/src/main/java/com/evodraw/app/
├── MainActivity.kt              # Entry point
├── audio/EvoSoundEngine.kt      # Procedural drawing & UI sounds
├── data/PreferencesRepository.kt# SharedPreferences persistence
├── io/
│   ├── EvoBitmapRenderer.kt     # Stroke-to-bitmap rendering for export/print
│   ├── EvoFileManager.kt        # Gallery saves, sharing, SAF import/export
│   ├── EvoPrintHelper.kt        # Android print framework integration
│   └── EvoProjectSerializer.kt  # .evodraw JSON read/write
├── model/DrawingModels.kt       # Brushes, shapes, themes, strokes, options
├── ui/
│   ├── DrawingScreen.kt         # Main screen & floating toolbars
│   ├── DrawingCanvas.kt         # Gesture handling & canvas surface
│   ├── StrokeRenderer.kt        # Per-brush stroke rendering
│   ├── BrushAndColorSheets.kt   # Brush & color pickers
│   ├── CustomizeUiSheet.kt      # Theme, font, sound & canvas settings
│   ├── ExportImportPrintDialogs.kt
│   └── theme/EvoTheme.kt        # Theme presets & typography
└── viewmodel/DrawingViewModel.kt# State, history, zoom/pan, import logic
```

Unit tests live in `app/src/test/` (currently covering the project serializer).

## The `.evodraw` Format

Projects are plain JSON with a versioned schema:

```json
{
  "format": "evodraw",
  "version": 1,
  "canvasBackgroundArgb": 4294967295,
  "canvasPattern": "DOT_GRID",
  "strokes": [
    {
      "id": 1,
      "colorArgb": 4279308327,
      "strokeWidth": 12.0,
      "alpha": 1.0,
      "brushType": "PEN",
      "shapeTool": "FREEHAND",
      "spraySeed": 0,
      "points": [[100.0, 200.0], [101.5, 202.0]]
    }
  ]
}
```

The parser is defensive: unknown brush/pattern names fall back to defaults, non-finite points are dropped, and stroke width/alpha are clamped to valid ranges.

## Continuous Integration

GitHub Actions workflows live in `.github/workflows/`:

- **`build-debug-apk.yml`** — on pushes to `main` and pull requests: runs unit tests, builds the debug APK, and uploads it as a build artifact.
- **`release.yml`** — on `v*` tags: runs unit tests, builds a release APK, and attaches `EvoDraw-<tag>-release.apk` to a GitHub Release. If the release-signing secrets are configured (see [docs/signing.md](docs/signing.md)) the APK is signed with your release key and the tag is published as a full release; otherwise the build falls back to the debug signing key and the tag is published as a pre-release.

## Contributing

Contributions are welcome! See [CONTRIBUTING.md](CONTRIBUTING.md) for how to set up the project, open bug reports or feature requests, and submit pull requests.

## License

Released under the [MIT License](LICENSE).
