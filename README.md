# Lens Launcher

Lens Launcher is a unique, efficient way to browse and launch your apps.

<p>
  <img src="resources/art/screenshots/home.png" width="19%" alt="The equispaced grid of apps on the home screen" />
  <img src="resources/art/screenshots/home_lens.png" width="19%" alt="The fisheye lens magnifying Maps under a finger" />
  <img src="resources/art/screenshots/settings.png" width="19%" alt="Settings" />
  <img src="resources/art/screenshots/settings_lens.png" width="19%" alt="Lens settings with a live preview" />
  <img src="resources/art/screenshots/settings_appearance.png" width="19%" alt="Appearance settings" />
</p>

Instead of scrolling long lists or swiping through multiple pages, Lens Launcher implements two unique features:

<b>• An Equispaced Grid that displays all of your apps, regardless of screen size or app count.</b>

<b>• A Graphical Fisheye Lens to quickly zoom, pan and launch apps using touch gestures.</b>

Lens Launcher also includes a full Settings menu to tweak all aspects of the Lens (distortion, scaling, icon size, animation speed, haptic feedback) along with app hiding, sorting, Pixel-style icon shapes, themes and work-profile support.

The Graphical Fisheye Lens algorithm is derived from methods proposed by Manojit Sarkar and Marc H. Brown. Their original 1993 paper, titled <i>Graphical Fisheye Views</i>, can be found here:
https://drive.google.com/open?id=0B6Nqy9y098RLa2pqNVFUcUhIZXM

Major contributions to Lens Launcher have been made by Rish Bhardwaj (@CreaRo)

You can download Lens Launcher on Google Play:
https://play.google.com/store/apps/details?id=nickrout.lenslauncher

## Architecture

Lens Launcher 4 is written in Kotlin with Jetpack Compose and Material 3 Expressive.

| Module | Contents |
|---|---|
| `:core:lens` | Pure Kotlin grid and fisheye maths (`LensCalculator`, `LensLayout`), verified against the original algorithm |
| `:core:data` | `LauncherApps` app source (all user profiles), Room per-app data, DataStore settings, icon shape masking, app launching, home-role helpers |
| `:app` | `HomeActivity` (the lens, drawn on a Compose `Canvas`) and `SettingsActivity` (Navigation 3, M3 Expressive), Hilt wiring |
| `:baselineprofile` | Baseline Profile generator and Macrobenchmarks |

minSdk 26, targetSdk 37. Dependencies are managed in `gradle/libs.versions.toml`.

## Building

Requirements: the Android SDK (via Android Studio). Gradle runs on Java 21, pinned in `gradle/gradle-daemon-jvm.properties`, and downloads it if it is not installed.

```bash
./gradlew :app:installDebug        # build and install a debug build
./gradlew :app:assembleRelease     # minified, unsigned release APK
```

Debug builds use the package `nickrout.lenslauncher.debug` and appear as "Lens Debug", so they install alongside the
Google Play release.

Release builds are signed only when `UPLOAD_KEYSTORE_PATH`, `UPLOAD_KEYSTORE_PASSWORD`, `UPLOAD_KEY_ALIAS` and
`UPLOAD_KEY_PASSWORD` are set in the environment. `VERSION_CODE` and `VERSION_NAME` override the defaults.

## Testing

```bash
./gradlew spotlessCheck                    # ktlint formatting (spotlessApply to fix)
./gradlew :app:lintDebug :core:data:lintDebug
./gradlew :core:lens:test :core:data:testDebugUnitTest :app:testDebugUnitTest
./gradlew :app:verifyRoborazziDebug        # screenshot tests (recordRoborazziDebug to update)
./gradlew :app:pixel6Api35DebugAndroidTest # instrumented tests on a Gradle Managed Device
```

- Unit tests cover the lens maths, repositories, sorting, icon shape rendering and ViewModels.
- Robolectric Compose tests cover lens gestures and the settings screens.
- Roborazzi screenshots live in `app/src/test/screenshots/`.

### Baseline Profile and benchmarks

The profile is generated on the `pixel6Api35` Gradle Managed Device (no physical device needed):

```bash
./gradlew :app:generateReleaseBaselineProfile   # writes app/src/release/generated/baselineProfiles/
```

Benchmarks (`LensBenchmarks`) need a connected physical device for meaningful numbers:
`./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest`.

Commit the generated profile so it ships with release builds.

## Continuous integration and releases

| Workflow | Trigger | What it does |
|---|---|---|
| `ci.yml` | Pull requests, pushes to `master` | Formatting, lint, unit and screenshot tests, debug and release builds. Instrumented tests run on `master` and on PRs labeled `run-instrumented` |
| `release.yml` | CI succeeds on `master` | Builds a signed App Bundle and uploads it to the Play **internal** track (versionCode `1000 + run number`) |
| `promote.yml` | Tag `vX.Y.Z` pushed | Promotes the latest internal release to **production** as a 10% staged rollout and creates a GitHub release |

Release notes come from `app/src/main/play/release-notes/en-US/default.txt`.

### One-time setup

1. Enroll the app in Play App Signing and create an upload key.
2. Create a Google Cloud service account, enable the Google Play Android Developer API, and invite the account
   in Play Console with permission to release to testing tracks and production.
3. Create the GitHub environments `play-internal` and `play-production` (add required reviewers to
   `play-production`), and add these secrets:

| Secret | Value |
|---|---|
| `UPLOAD_KEYSTORE_BASE64` | `base64 -i upload.jks` |
| `UPLOAD_KEYSTORE_PASSWORD` | Keystore password |
| `UPLOAD_KEY_ALIAS` | Key alias |
| `UPLOAD_KEY_PASSWORD` | Key password |
| `PLAY_SERVICE_ACCOUNT_JSON` | Service account JSON key |

To ship: merge to `master`, test the internal build, then tag that commit, e.g. `git tag v4.0.0 && git push origin v4.0.0`.
Increase the rollout from Play Console.
