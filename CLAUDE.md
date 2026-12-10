# Sayyara: car expense and fuel tracker (UAE, Android-first)

Read this first in every session. Full compressed history, research and pitfalls: `docs/info.md`. Deeper docs:
- `README.md`: modules and build commands.
- `docs/BUILD_BRIEF.md`: architecture, module ownership and the core API contract.
- `docs/DESIGN_BRIEF.md`: screens, users and reference apps.
- `docs/research/roadmap-report.md`: research and the product roadmap.

## What it is
Sayyara is a Fuelio alternative for UAE drivers. It covers:
- fill-ups and charging, with correct fuel economy for partial and missed fills;
- costs: Salik/Darb tolls, parking, Mulkiya, insurance, service and fines;
- exact official monthly UAE fuel prices;
- Mulkiya renewal reminders;
- Fuelio CSV/zip import;
- Arabic and English, including right-to-left layout;
- refuel detection from in-car head units (Android Auto, Android Automotive OS and OBD-II).

## Modules
- `core/`: Kotlin Multiplatform (JVM target now, iOS later) with pure domain logic.
  - Packages: `consumption`, `importer`, `ocr`, `uae` (prices, tolls, parking), `route`, `refuel`, `obd`, `reminders`.
  - `model/Model.kt` is the shared domain model.
  - It has 133 tests: run `./gradlew :core:jvmTest`. It builds without an Android SDK.
- `app/`: phone app plus Android Auto.
  - Built with Compose Material 3, Room, WorkManager, Glance widget, a Quick Settings tile and a Car App Library POI app.
  - `ui/` holds the screens, `data/` the Room repositories, `platform/` the workers, widget, OCR, routing and backup, and `car/` the Android Auto code.
- `automotive/`: the Android Automotive OS build, with refuel detection through `CarPropertyManager`. See `automotive/README.md`.

## Build setup
- `settings.gradle.kts` includes `:app` and `:automotive` only when an Android SDK is present.
- With an SDK, the root build file is `build.android.gradle.kts`, which declares every plugin in one place so AGP and the Kotlin plugin share a classloader. Without one, it is `build.gradle.kts` (core only).
- Gradle 9.9.4 runs through the wrapper. AGP 9.5.3 with built-in Kotlin (no `kotlin-android` plugin), Kotlin 2.5.0, compileSdk 37.2, targetSdk 37.
- JVM target is 21 for both Java and Kotlin.
- Cloud sessions usually cannot download the Android SDK (`dl.google.com` is blocked), so **compile the Android modules on GitHub Actions**:
  - `.github/workflows/build.yml` runs on every push to `main`: core tests plus `assembleDebug` for both apps.
  - Read errors with `gh run view <id> --log-failed`.

## UI conventions (design system "Oasis & Asphalt")
- **Tokens:**
  - `ui/theme/Color.kt`: the palette, plus `FuelGrade.badgeColor()` and `ExpenseCategoryKey.color()`.
  - `Type.kt`: tabular numerals (`tnum`) and the `MetricSize` scale.
  - `Shape.kt`: 24 dp cards, 14 dp nested blocks, 8 dp chips, full pills.
  - `Theme.kt`: `SayyaraTheme.colors` for the extended brand tokens. Brand colours are the default; dynamic colour is opt-in.
- **Components:** `ui/components/`
  - `Common.kt`: `SayyaraCard`, `Overline`, `PillBadge`.
  - `DesignSystem.kt`: `TabularMetricText`, `FuelGradeBadge`, `CategoryIconPill`, `Modifier.autoMirror()`.
  - `CategoryVisuals.kt`: category icons.
- **Figures never wrap.** Use `TabularMetricText`, with `maxLines = 1` and auto-size. Show a unit once, smaller and muted.
- **RTL:** use start/end only, never left/right, and auto-mirrored icons.
- **Strings:** every UI string goes in `res/values/strings.xml` with a matching Arabic entry in `res/values-ar/strings.xml`. Car strings go in `strings_car.xml` and platform strings in `strings_platform.xml`.
- **Touch targets:** at least 48 dp; primary buttons are 56 dp.
- **Previews:** new screens get Light EN, Dark EN and Arabic RTL `@Preview`s, built on a stateless `...Content(state, actions)` composable. The ViewModel implements an `...Actions` interface (examples: `HomeContent`, `FillSheetContent` with `FillActions`, `ExpenseSheetContent` with `ExpenseActions`).
- **Sheets:** add fill-up and add expense are bottom sheets opened from `AppNavHost` (`FillSheetRequest`, `ExpenseSheetRequest`). They are not navigation destinations.

## Releasing
1. Bump `versionCode` and `versionName` in both `app/build.gradle.kts` and `automotive/build.gradle.kts`.
2. Push to `main` and wait for the Build workflow to pass.
3. Run `gh workflow run release.yml -R nikhil914/Car-expense-tracker --ref main -f tag=vX.Y.Z`.
   - Pushing tags from cloud sessions is blocked; the workflow creates the tag itself.
4. The release workflow fails unless the four repository secrets are present:
   - `SAYYARA_KEYSTORE_BASE64`
   - `SAYYARA_KEYSTORE_PASSWORD`
   - `SAYYARA_KEY_ALIAS`
   - `SAYYARA_KEY_PASSWORD`
5. It also verifies that both APKs are signed with the release key, SHA-256 `b13ea40b6b25b1443a92f669da915ee0fc40b23f84a3c63e46e15b18ff71bf55`. Never fall back to a debug key, or updates break.
6. Never commit the keystore or passwords. Cloud sessions cannot set GitHub secrets; the owner does that.

Latest release: v0.2.1 (versionCode 8).

## Known gaps and next work
- **UAE reference data needs checking against official sources.** In `core/.../uae`, verify:
  - the fuel price table (against WAM releases);
  - Salik and Darb gate coordinates;
  - parking tariffs and SMS formats.
- **`PRICE_FEED_URL`** in `app/.../data` is a placeholder; it needs a backend.
- **Not built yet:**
  - custom fonts: Plus Jakarta Sans and IBM Plex Sans Arabic need Google Fonts certs or bundled font files;
  - a map-based trip cost screen, which needs a maps SDK and key;
  - cloud sync with PowerSync and Supabase in the UAE region (roadmap Phase 2);
  - an iOS app on the KMP core (Phase 4).
- **No device testing yet.** Every APK so far has been verified only by CI compilation.
