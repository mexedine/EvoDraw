# Contributing to EvoDraw

Thanks for taking an interest in EvoDraw! This is a small, dependency-light Jetpack
Compose app — keep PRs focused and the diff easy to review.

## Getting started

```bash
git clone https://github.com/mexedine/EvoDraw.git
cd EvoDraw
./gradlew testDebugUnitTest   # unit tests
./gradlew lintDebug           # Android lint
./gradlew assembleDebug       # debug APK -> app/build/outputs/apk/debug/app-debug.apk
```

Requirements: JDK 17, Gradle 8.9 (wrapper included), Android SDK with platform 35.
Open the project in Android Studio (Ladybug or newer) for IDE builds; on Windows use
`gradlew.bat`.

## Code style

- Kotlin, `official` code style (configured in `gradle.properties`).
- Compose UI lives in `app/src/main/java/com/evodraw/app/ui/`; keep Composables
  stateless and push logic into `DrawingViewModel`.
- New user-facing strings go into `app/src/main/res/values/strings.xml`
  (use `stringResource(...)`), so the app stays localizable and lint-clean.
- Heavy work (bitmap rendering, file IO) must not run on the main thread.

## Tests

- Unit tests live in `app/src/test/` and run on the JVM with
  `./gradlew testDebugUnitTest`. Keep business logic (serialization, undo/redo
  history, zoom math) free of Android imports so it stays unit-testable —
  see `CanvasHistory` and `EvoProjectSerializer` for the pattern.
- CI (`.github/workflows/build-debug-apk.yml`) runs unit tests, `lintDebug`, and
  builds the debug APK on every push/PR to `main`.

## The `.evodraw` format

`EvoProjectSerializer` is the single source of truth for the file format. Bump
`CURRENT_VERSION` when adding fields, keep older versions readable, and reject
newer versions loudly. See the README for the schema.

## Pull requests

- One logical change per PR, with a short description of the *why*.
- Make sure `./gradlew testDebugUnitTest lintDebug assembleDebug` passes locally.
- PRs to `main` trigger CI; tag releases with `v*` (see `.github/workflows/release.yml`).

## Project layout

See the **Project Structure** section of the [README](README.md) for a map of the source tree:

- Drawing state and history live in `viewmodel/DrawingViewModel.kt`
- Per-brush rendering is in `ui/StrokeRenderer.kt`
- File I/O (gallery, SAF, print, project files) is under `io/`

## Reporting security issues

Please do not open public issues for security problems. Contact the maintainer directly first.

## License

By contributing, you agree that your contributions will be released under the [MIT License](LICENSE) that covers this project.

