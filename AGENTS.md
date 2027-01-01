# AGENTS.md

Guidance for anyone (human or agent) changing this repository.

## Standing instruction: UI changes ship with a headless UI test

**Whenever a Kotlin UI file is created or modified, write or update its Robolectric UI test and run
`./gradlew testDebugUnitTest` to confirm everything passes before finishing.** Do not report a UI
change as done while that suite is red.

- UI tests live in `app/src/test/java/com/evodraw/app/ui/` and drive the real composables through
  `createComposeRule()` (see `ToolRailLayoutTest`).
- Required class annotations: `@RunWith(RobolectricTestRunner::class)`,
  `@GraphicsMode(GraphicsMode.Mode.NATIVE)`, `@Config(sdk = [34], qualifiers = "w561dp-h1000dp-xhdpi")`.
  - `NATIVE` is mandatory: the legacy graphics shadows corrupt text rendering (`ShadowLineBreaker`
    registry) and the run dies with OOM / `ArrayIndexOutOfBoundsException`.
  - Without `qualifiers` the Robolectric window is tiny and `assertIsDisplayed()` fails for nodes
    that are on screen on a real device.
- In `@Before`, call `AutoSaveRepository(app).clear()`, `viewModel.hideHome()` and
  `viewModel.dismissOnboarding()`; the onboarding dialog is a second Compose root and breaks
  assertions on the screen underneath.
- Never mutate a list held in `DrawingUiState` in place: `MutableStateFlow` conflates equal values,
  so an in-place append never emits and the live preview freezes.
- Robolectric fetches its `android-all` jar at test time. `repo1.maven.org` returns HTTP 429 for CI
  runners when several jobs fetch it at once and every Robolectric test then fails inside
  `MavenArtifactFetcher`, so `app/build.gradle.kts` points `robolectric.dependency.repo.url` at the
  Google Maven Central mirror. Keep that in place.
- `captureToImage()` does not work under Robolectric (it waits for a window redraw that never
  happens). Use `printToString()` for the pixel bounds of the whole semantics tree when debugging a
  layout, and assert **bounds**, not just presence, for anything size related.

## Compose layout traps

- **Material3 `HorizontalDivider` / `VerticalDivider` add `fillMaxWidth()` / `fillMaxHeight()` to the
  modifier you pass.** Inside a container that sizes to its content (the workspace tool rail is a
  bare `Column` in a `Surface`) the divider stretches the whole container. This shipped in
  `v2.0.0-alpha.2`: the rail became a full-width card over the canvas with its tools centred. Pin
  the size first (`Modifier.width(22.dp)`, `.height(27.dp)`) — modifier order matters, a size
  applied before the internal `fill*` bounds it. `WDivider()` in `EvoDrawWorkspace.kt` is the
  correct pattern.
- Compose UI is 100% Compose here; there are no XML layouts to test with Espresso.

## Versioning and releases

- `VERSION` at the repository root is the single source of truth; `app/build.gradle.kts` derives
  `versionCode = major*10000 + minor*100 + patch`.
- `.github/workflows/release.yml` publishes any `VERSION` that has no release yet (push to `main`,
  `v*` tag, hourly cron, or manual dispatch). It accepts `MAJOR.MINOR.PATCH` and
  `MAJOR.MINOR.PATCH-prerelease`; pre-release versions are published with `prerelease: true` and
  without claiming "latest". Anything else fails the version guard, and the run also fails if
  `./gradlew testDebugUnitTest` or `assembleDebug` fails — so a broken `main` blocks the release
  silently.
- Keep `res/values-es/strings.xml` and `res/values-fil/strings.xml` in exact parity with
  `res/values/strings.xml` (a string used from Kotlin but missing from `values/` is a compile
  error, not a lint warning).
