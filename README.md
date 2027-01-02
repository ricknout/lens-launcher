# Lens Launcher

A unique, efficient way to browse and launch your apps.

<p>
  <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/1-home.png" width="24%" alt="The equispaced grid of apps on the home screen" />
  <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/2-home_lens.png" width="24%" alt="The fisheye lens magnifying Maps under a finger" />
  <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/3-home_group.png" width="24%" alt="Apps grouped by first letter in monochrome icons, with the C group open under a finger on Chrome" />
  <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/4-settings_lens.png" width="24%" alt="Lens settings with a live preview" />
  <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/5-settings_appearance.png" width="24%" alt="Appearance settings" />
  <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/6-home_widgets.png" width="24%" alt="The widgets page beside the lens, with Google and YouTube search, the Chrome dino and screen time" />
  <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/7-home_app_menu.png" width="24%" alt="Holding on Chrome in the lens opens its shortcuts and actions, with notification counts on Chrome and the apps around it" />
  <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/8-home_search.png" width="24%" alt="Searching apps from home" />
</p>

Instead of scrolling long lists or swiping through pages, Lens Launcher shows every app on one equispaced grid, with a graphical fisheye lens to zoom, pan and launch them with a single gesture.

With a long list of apps, group them by first letter: each group sits on the lens as a folder, and holding on it opens its apps, still in the same gesture.

The fisheye lens is derived from methods proposed by Manojit Sarkar and Marc H. Brown in their 1993 paper, [Graphical Fisheye Views](resources/graphical_fisheye_views.pdf).

Featured on [Experiments with Google](https://experiments.withgoogle.com/lens-launcher) in the Android Experiments collection since May 2016.

Written by Nick Rout, with major contributions from Rish Bhardwaj.

<a href="https://play.google.com/store/apps/details?id=nickrout.lenslauncher" target="_blank" rel="noopener noreferrer"><img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" alt="Get it on Google Play" height="80" /></a>

## Lens Launcher Pro

Everything above is free. Lens Launcher Pro is a one-time in-app purchase that adds more and funds Lens Launcher's
development:

- **Widgets page**: a second home page for widgets, one tap away from the lens
- **Custom order**: drag apps into exactly the order you want
- **Names and icons**: rename any app, or give it an icon from your photos
- **App menu on the lens**: hold on an app in the lens for its shortcuts and actions
- **Locked apps**: open chosen apps only with your fingerprint, face or PIN
- **Gestures, search and Google**: two-finger swipes for notifications, search and Google, without touching the lens
- **Folders and groups**: group apps by category or work profile, or into folders of your own
- **Notification counts**: see how many notifications each app has, not just a dot
- **Bubble lens**: magnify a bubble around your finger, and leave the rest of your apps still

Lens Launcher stays open source under the [Apache License 2.0](LICENSE.md), Pro included. The license doesn't grant
use of the Lens Launcher name or icon (section 6), so a published fork needs its own name and icon.

## Architecture

Lens Launcher 5 is written in Kotlin with Jetpack Compose and Material 3 Expressive.

| Module | Contents |
|---|---|
| `:core:lens` | Pure Kotlin grid and fisheye maths (`LensCalculator`, `LensLayout`), verified against the original algorithm |
| `:core:data` | `LauncherApps` app source (all user profiles), Room per-app data, DataStore settings, icon packs, icon shape masking, app launching, home-role helpers |
| `:core:billing` | Google Play Billing for Lens Launcher Pro (`PlayProRepository`) |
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
./gradlew :app:recordStoreScreenshots      # the Play and README screenshots, on emulators
```

- Unit tests cover the lens maths, repositories, sorting, icon pack parsing, icon shape rendering and ViewModels.
- Robolectric Compose tests cover lens gestures and the settings screens.
- Roborazzi screenshots live in `app/src/test/screenshots/`.
- The Google Play screenshots, also shown above, are taken of Lens Launcher running as home on emulators, with the
  apps and widgets those come with: `StoreScreenshots` runs on one Gradle Managed Device each for phone, 7-inch and
  10-inch tablet, and `./gradlew :app:recordStoreScreenshots` writes them into
  `app/src/main/play/listings/en-US/graphics/`. They show the time they were taken, so CI doesn't check them: record
  them again after a change they show, and look at them before committing.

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
| `ci.yml` | Pull requests, pushes to `main` (except docs-, art- or `.claude`-only changes) | Formatting, lint, unit and screenshot tests, debug and release builds. Instrumented tests run on `main` and on PRs labeled `run-instrumented` |
| `release.yml` | CI succeeds on `main` | Builds a signed App Bundle and uploads it to the Play **internal** track (versionCode `1000 + run number`) |
| `promote.yml` | Tag `vX.Y.Z` pushed | Promotes the latest internal release to **production** as a 10% staged rollout, creates a GitHub release and uploads any changed Play screenshots |

Release notes come from `app/src/main/play/release-notes/en-US/default.txt`.

To ship: merge to `main`, test the internal build, then tag that commit, e.g. `git tag v5.4.1 && git push origin v5.4.1`.
Increase the rollout from Play Console.
