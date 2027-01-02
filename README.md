# EvoDraw

![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg) ![CI](https://github.com/mexedine/EvoDraw/actions/workflows/build-debug-apk.yml/badge.svg) ![Platform](https://img.shields.io/badge/platform-Android-green.svg) ![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF.svg) ![Version](https://img.shields.io/badge/version-2.0.0--alpha.6-orange.svg)

A customizable drawing app for Android, built entirely with Jetpack Compose. Sketch with expressive brushes, shape tools, and patterned canvases — then export, share, print, or save your work as an editable project.

**Current version:** 2.0.0-alpha.6 · **Package:** `com.evodraw.app`

---

## ⚠️ Important: Alpha Release Notes

**This is an alpha build.** Expect bugs, missing features, and potential data loss.

- **Builds are debug-signed** — not production-signed. You cannot update from Play Store or previous release APKs; you must uninstall first.
- **Export your drawings before reinstalling/upgrading.** `.evodraw` project files, PNG/SVG/PDF exports — save them to a safe location (cloud, PC, external storage). The internal autosave *may not survive* an uninstall or major version bump.
- **File format is evolving.** `.evodraw` v4 is current; v5 is planned for beta. Older files open, but new features may not round-trip perfectly.
- **Report issues on GitHub** — include device, Android version, steps to reproduce, and a sample `.evodraw` file if possible.

---

## Screenshots

*Coming soon.*

## Features

### Drawing
- **72 brush presets in 8 families** — ink, pencil, marker, paint, airbrush, charcoal, texture and FX, all loaded from `assets/brushes/catalog.json` so presets can be added or tuned without code changes. The 8 classic brushes are still there as `builtin.legacy.*` presets
- **Custom brush maker** — every engine parameter (tip shape, hardness, aspect, spacing, taper, scatter, pressure/velocity curves, colour jitter, blend mode, eraser) is editable with a live preview drawn by the same stamp engine the canvas uses
- **Shape tools** — Freehand, Line, Rectangle, and Circle
- Adjustable brush size (2–96 px) and opacity (5–100%)
- **Layers** — add, remove, duplicate, reorder, toggle visibility, and set per-layer opacity; new strokes land on the active layer; structural layer changes are undoable
- **Selection** — marquee-select strokes across layers, drag to move the selection, and delete/duplicate it (all undoable); a tap selects the topmost stroke under the finger
- **Text** — tap to place text stamps (current ink color, brush size drives font size, current UI font style), tap an existing stamp to edit or delete it
- **Pressure sensitivity** — stylus/touch pressure drives stroke width in real time (Pen/Marker) and is stored per point in `.evodraw` files
- **Stroke smoothing & pressure curve** — an adjustable EMA smoothing factor and a pressure-curve exponent shape how raw input becomes stroke width (Settings → Customize UI)
- **Eyedropper** — pick any color straight off the canvas (paper, guides, reference image, or ink); the tool samples the composited artwork and switches back to drawing with that color
- **Selection scale & rotate** — with a selection active, drag the corner handles to scale or the handle above the top edge to rotate around the selection center; the whole gesture is a single undo step
- **Per-layer blend modes** — Normal, Multiply, Screen, Add, Darken, and Lighten, applied live on the canvas and in PNG/JPEG/PDF/GIF exports; SVG export uses CSS `mix-blend-mode`; stored in `.evodraw` format **v4** (older files load as Normal)
- **External keyboard shortcuts** — Ctrl/Cmd+Z / Ctrl+Shift+Z / Ctrl+Y undo & redo, Ctrl/Cmd+S save PNG, `[` / `]` brush size, `B` pen, `E` eraser, `S` select, `F` fill, `T` text, `-` / `=` zoom, Del/Backspace delete selection; arrow keys nudge selection (1px / 10px with Shift)
- **Accessibility** — the canvas exposes a TalkBack description (current tool, stroke count, zoom level, available actions) and all toolbar toggles and color swatches meet the 48 dp touch-target guideline
- **Flood fill (paint bucket)** — tap to fill an enclosed region with the current color; the fill is stored as a vector polygon (filled path), so it stays editable, erasable, and exports to SVG/PDF
- **Undo / redo** with up to 60 history steps, plus one-tap canvas clear (fully undoable, including the reference image)
- **Auto-save** — the drawing is debounce-saved to app-internal storage (with a best-effort flush whenever the app leaves the foreground) and restored on the next launch, so a crash costs at most the last few hundred milliseconds of work; encoding runs off the UI thread
- **Pinch-to-zoom and pan** (0.4×–6×) with viewport reset; double-tap to fit width / 100%
- **Symmetry modes** — mirror horizontally/vertically, quad mirror, or 4-fold radial around the document center (committed as real strokes, so undo/exports just work)
- **Snap to grid & angles** — freehand points snap to the guide grid; shapes align to 15° increments
- **First-run welcome dialog** with interactive cheat sheet (reopenable from Customize → Help); empty-canvas hint
- **Render caching** — each layer and the paper/grid are rasterized once per change on a worker thread (with a memory budget); pan/zoom only blits cached bitmaps instead of re-tracing every stroke path per frame
- **Locales** — English, Español, Filipino (system locale, plus per-app language picker on Android 13+)
- Recent-color swatches (last 8 colors, persisted between sessions)
- **Recently used brushes** — last 5 brushes shown at top of Brush Library

### Canvas & Customization
- Canvas backgrounds: Solid, Dot Grid, Square Grid, or Ruled
- **Import a reference image** to trace over, with adjustable opacity (10–100%)
- **10 theme presets** — Studio Light, Midnight Ink, Solarized Paper, Cyber Neon, Pastel Blossom, High Contrast, Forest, Sunset, Blueprint, **Amber Noir** (dark neutral + amber accent)
- **4 font styles** — Modern Sans, Classic Serif, Studio Mono, Expressive
- Custom accent color and compact floating-bar layout (centered top pill, 680 dp cap)
- **Immersive mode** — hide all chrome for full-bleed canvas; tap floating button to restore (survives rotation)
- **Document size presets** (A4 @150/300 dpi, square, 16:9, 9:16) — strokes live in document coordinates and the view letterboxes to fit, so the drawing looks the same on any screen
- **Tablet layout** — at ≥840 dp width, left rail stays visible with layers docked
- All preferences persist locally via SharedPreferences — no accounts, no cloud

### Languages
- English, **Español** (`values-es`), and **Filipino** (`values-fil`) — all 296+ strings translated; picked automatically from the system locale, with an in-app language picker on Android 13+

### Sound & Touch
- Procedurally generated drawing sounds per brush (no audio assets)
- Touch sounds, haptic feedback, and touch ripples — each individually toggleable
- Stronger haptics on stroke end / undo / redo
- **Shake to undo** (accelerometer, toggleable)
- Master sound volume control

### Stylus & Input
- Stylus-aware input: palm/finger contacts ignored while pen is down (palm rejection)
- Stylus **eraser tip** draws with eraser for that stroke only, without changing selected brush
- **Stylus barrel button** (secondary button) routes stroke to eraser — same as eraser tip

### Updates
- **In-app update check** against GitHub releases (runs silently at startup, or manually from Settings → "Check for updates"); opens the release page to download

### Export, Import & Print
- **Save PNG to gallery** (`Pictures/EvoDraw`; MediaStore on Android 10+, public Pictures + media scan with runtime permission on Android 8.x)
- **Share** artwork as PNG via the system share sheet
- **Export as** PNG (lossless), JPEG (smaller files), **SVG** (vector, editable in other apps), **PDF** (single page), or **animated GIF** (replays the drawing stroke by stroke, looping) to any location — rendered at the full document resolution, independent of the device screen
- **Editable projects** — save and reopen `.evodraw` files; import can replace or merge with the current canvas; open `.evodraw` files directly from a file manager, or share any image into EvoDraw to use it as a tracing reference
- The reference image is embedded (downscaled JPEG, base64) in `.evodraw` projects, so it travels with the file
- **Print** with fit/fill page scaling, portrait/landscape, color or monochrome, paper size (A4, A5, Letter, Legal, Square), and an optional plain-white "save ink" mode; PDF export honors the same paper size and centers the artwork
- **Share the `.evodraw` project file** itself to another app or device via the system share sheet
- **On-device project library** — save current drawing with thumbnail, open/rename/delete from home screen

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

No API keys or external services are needed. The only declared permission is `WRITE_EXTERNAL_STORAGE`, capped at API 28: it is requested at runtime on Android 8.0–8.1 to save PNGs into the public `Pictures/EvoDraw` gallery folder. On Android 10+ saving uses MediaStore and needs no permission; if the permission is denied on 8.x, the PNG falls back to the app-private folder.

## Building

```bash
git clone https://github.com/mexedine/EvoDraw.git
cd EvoDraw

# Run unit tests
./gradlew testDebugUnitTest

# Build the debug APK (debug-signed)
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
│   └── AutoSaveRepository.kt    # Crash-safe session auto-save (app-internal)
├── io/
│   ├── EvoBitmapRenderer.kt     # Stroke-to-bitmap rendering for export/print
│   ├── EvoFileManager.kt        # Gallery saves, sharing, SAF import/export
│   ├── EvoPrintHelper.kt        # Android print framework integration
│   └── EvoProjectSerializer.kt  # .evodraw JSON read/write
├── model/DrawingModels.kt       # Brushes, shapes, themes, strokes, options
│   ├── CanvasHistory.kt         # Pure-Kotlin undo/redo history (unit-tested)
│   ├── ViewportMath.kt          # Pure zoom/pan/fit math (unit-tested)
│   └── Geometry.kt              # Stroke bounds, culling, RDP simplification (unit-tested)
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

Unit tests live in `app/src/test/` — plain JUnit for the pure logic (`.evodraw` serializer, `CanvasHistory`, `ViewportMath`, `Geometry`) and Robolectric for `DrawingViewModel` (stroke lifecycle, undo/clear regression, import rescaling, auto-save round-trip) and `PreferencesRepository`. Instrumented Compose UI tests live in `app/src/androidTest/` (`./gradlew connectedDebugAndroidTest`).

## The `.evodraw` Format

Projects are plain JSON with a versioned schema:

```json
{
  "format": "evodraw",
  "version": 4,
  "canvasBackgroundArgb": 4294967295,
  "canvasPattern": "DOT_GRID",
  "canvasWidth": 1080,
  "canvasHeight": 1920,
  "backgroundImage": "…base64 JPEG, optional…",
  "layers": [
    {
      "id": 1,
      "name": "Layer 1",
      "visible": true,
      "opacity": 1.0,
      "blendMode": "NORMAL",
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
  ]
}
```

Version 3 groups strokes into `layers` (each with `id`, `name`, `visible`, `opacity`) and adds an optional embedded `backgroundImage` (the reference photo as a downscaled base64 JPEG). Version 2 adds `canvasWidth`/`canvasHeight` — the document size in px the strokes were drawn on (since 1.3.0 this is the user-chosen document size, not the screen size), so projects reopen correctly on any device — points and stroke widths are rescaled on import. Version 1/2 files (top-level `strokes`, no `layers`) are still accepted and open as a single implicit layer. Files from a newer app version are rejected loudly instead of being silently truncated.

Version 3 also carries optional per-point pressure (points may be `[x, y]` or `[x, y, pressure]`), a per-stroke `"filled": true` flag for flood-fill polygons, and a per-layer `"texts"` array of text stamps. All are optional — older v3 readers ignore them, and files without them read exactly as before.

Version 4 adds an optional per-layer `"blendMode"` (`NORMAL` — the default — `MULTIPLY`, `SCREEN`, `ADD`, `DARKEN`, `LIGHTEN`) controlling how the layer composites over the layers below it. Version 1–3 files load with `NORMAL`, and unknown values fall back to `NORMAL`, so old files read exactly as before.

The parser is defensive: unknown brush/pattern names fall back to defaults, non-finite points are dropped, strokes with missing/invalid `points` are skipped individually, stroke width/alpha are clamped to valid ranges, and files larger than 10 MB are rejected before being read into memory.

## Continuous Integration

GitHub Actions workflows live in `.github/workflows/`:

- **`build-debug-apk.yml`** — on pushes to `main` and pull requests: runs unit tests, builds the debug APK, and uploads it as a build artifact.
- **`release.yml`** — on `v*` tags: runs unit tests, builds a release APK, and attaches `EvoDraw-<tag>-release.apk` to a GitHub Release. If the release-signing secrets are configured (see [docs/signing.md](docs/signing.md)) the APK is signed with your release key and the tag is published as a full release; otherwise the build falls back to the debug signing key and the tag is published as a pre-release.

## Contributing

Contributions are welcome! See [CONTRIBUTING.md](CONTRIBUTING.md) for how to set up the project, open bug reports or feature requests, and submit pull requests.

## License

Released under the [MIT License](LICENSE).