# Contributing to EvoDraw

Thanks for your interest in contributing! This guide covers everything you need to get started.

## Ways to contribute

- **Bug reports** — open an issue using the bug report template
- **Feature requests** — describe the problem you're trying to solve; concrete proposals are much easier to evaluate
- **Code** — bug fixes, new features, refactors, and tests
- **Docs** — README improvements, screenshots, better explanations

## Development setup

1. Install **JDK 17** and **Android Studio (Ladybug or newer)**
2. Clone and build:

```bash
git clone https://github.com/mexedine/EvoDraw.git
cd EvoDraw
./gradlew assembleDebug
```

3. Run the unit tests:

```bash
./gradlew testDebugUnitTest
```

On Windows, use `gradlew.bat` instead of `./gradlew`.

Key toolchain versions are listed in the README under **Requirements**.

## Project layout

See the **Project Structure** section of the [README](README.md) for a map of the source tree:

- Drawing state and history live in `viewmodel/DrawingViewModel.kt`
- Per-brush rendering is in `ui/StrokeRenderer.kt`
- File I/O (gallery, SAF, print, project files) is under `io/`

## Code style

- Follow the official [Kotlin coding conventions](https://kotlinlang.org/docs/coding-conventions.html)
- Prefer idiomatic Jetpack Compose: keep composables stateless where possible and hoist state into the ViewModel
- Match the existing naming and file organization patterns
- Do not introduce new permissions or network dependencies — the app is fully offline by design

## The `.evodraw` project format

Project files are versioned JSON (see README). If your change affects the format:

- Bump the schema `version`
- Keep the parser defensive: unknown enum names must fall back to defaults, invalid values must be clamped or dropped
- Add or update serializer tests in `app/src/test/`

## Pull requests

1. Fork or create a branch from `main`
2. Keep changes focused — one feature or fix per PR
3. Make sure `./gradlew testDebugUnitTest` passes
4. For UI changes, attach screenshots or a short GIF
5. Open the PR using the provided template

CI runs unit tests and a debug build on every push and PR, so check the checks tab after opening.

## Reporting security issues

Please do not open public issues for security problems. Contact the maintainer directly first.

## License

By contributing, you agree that your contributions will be released under the [MIT License](LICENSE) that covers this project.
