# Lens Launcher

An Android home app: every app on one equispaced grid, with a graphical fisheye lens to zoom, pan and launch.
Kotlin, Jetpack Compose, Material 3 Expressive, Hilt, Room, DataStore, Navigation 3. The README covers the modules,
build, test and release commands; this file covers what isn't obvious from it.

## Verify before every commit

```bash
./gradlew spotlessCheck lint testDebugUnitTest verifyRoborazziDebug assembleRelease
```

- `./gradlew spotlessApply` fixes formatting (ktlint, 120 columns, SCREAMING_SNAKE_CASE for private constants).
- Lint runs with `warningsAsErrors`. A resource used only from generated XML needs `tools:keep` in
  `app/src/main/res/raw/keep.xml`.
- After a visual change, run `./gradlew recordRoborazziDebug`, then open the changed PNGs in
  `app/src/test/screenshots/` and look at them before committing. If the change shows in the Play and README
  screenshots, also run `./gradlew :app:recordStoreScreenshots` and look at the changed PNGs in
  `app/src/main/play/listings/en-US/graphics/`. CI checks neither these nor whether they're current.
- If lint stops with "Unexpected failure during lint analysis", run `./gradlew clean` and check again.
- `LicensesScreenTest` sometimes hits its 5s timeout under load. Rerun it before treating a failure as real.
- Screenshots are recorded on macOS and checked on CI's Linux, which blends soft edges (icon shadows) up to 2 of 255
  apart: past Roborazzi's default per-pixel tolerance. If CI fails a screenshot that passes locally, get the run's
  `reports` artifact and look at its `*_compare.png` before changing anything; for differences that small, capture
  with `CrossPlatformOptions` (`app/src/test/.../Screenshots.kt`), as the group screenshots do.

## Conventions

- US English spelling everywhere: strings, identifiers, test names, comments, docs and commit messages.
  Bundled third-party license texts stay as published.
- Commit messages: a short imperative subject, then a body explaining why.
- Call the app "Lens Launcher" in full: in its text, docs, comments, release notes and commit messages. "Lens" on
  its own means the lens.
- Release notes (`app/src/main/play/release-notes/en-US/default.txt`, which is also the GitHub release's text) list
  free and Pro changes separately, under "Free" and "Pro" headings, from the release that introduces Pro onwards.
  Leave out a heading with nothing under it. That first Pro release alone opens with an "Introducing Lens Launcher
  Pro" intro. Play allows 500 characters, so check the length.
- Debug builds use the `nickrout.lenslauncher.debug` package and the label "Lens Debug". Robolectric tests run
  the debug variant, so version strings in screenshots end in `-debug`.

## Settings design system

Settings is deliberately minimal. Keep new UI within these rules. Tokens live in
`settings/components/SettingsComponents.kt`, `theme/Theme.kt` and `theme/Type.kt`.

- **Three colors only**, from `LensPalette`: background, primary (very high contrast) and secondary (lower contrast,
  still readable). They come from the system's `system_accent1`/`system_neutral1` tones on Android 12+, with
  Android's default blue (its palette with no wallpaper colors) below that. Every Material color role maps onto
  these three, so use `MaterialTheme.colorScheme` roles and never hard-code another color. The one exception is the
  dark theme's menu shade (see Menus).
- **Two text styles**, in Inter, as on ricknout.dev: `TitleStyle` (semi-bold at Inter's display optical size,
  40/48sp, tracked −0.02em) for page titles, and `BodyStyle` (medium, 18/24sp, tracked −0.01em) for everything
  else. Display and headline roles map to Title; every other role maps to Body. Titles and subtitles keep their
  normal case: only the website sets titles in lowercase.
- **8dp grid.** The page margin is 24dp, icons are 24dp with a 16dp gap to their text, rows have 16dp vertical
  padding, and groups have a 40dp gap above them. Trailing buttons are inset so their content lands on the margin.
- **No containers** except buttons and chips. Rows sit directly on the background (`SettingRow`,
  `NavigationItem`, `SwitchItem`, `SliderItem`, `ChoiceItem`).
- **Fills and strokes.** Use solid primary for selected and solid secondary for unselected, with the background
  color on top. Strokes are always 2dp (`StrokeWidth`). Rounded corners are always full pills (`CircleShape`),
  except menus and an open group on home, which use `MenuShape` (24dp corners).
  Groups on home, their icons and open panels, are filled with the background, their text in primary, whatever
  the wallpaper.
  A component is filled or stroked, never both. Color swatches are the exception: they always show their own color,
  outlined too when it's close to the background.
- **Menus** aren't outlined. In the light theme they're filled with the background and set apart by a 3dp shadow
  (`MenuElevation`). In the dark theme, where a shadow can't be seen, they're filled 8% from the background toward
  primary: the one shade outside the three colors (`menuColor()`). Build dropdown menus with `LensDropdownMenu`.
- **Monochrome icons** (Appearance) are the other exception: Pixel Launcher's themed-icon tones (`IconTones`), a
  tinted fill and symbol from the system's accent, so they stand apart from groups' neutral fill. They replace only an
  app's own icon: icon pack and custom icons stay as chosen. `IconRenderer.renderMonochrome` uses the icon's monochrome
  layer (Android 13+) or generates a symbol from how its colors differ from its background, fitted to half the icon.
  `ThemeIconTones` follows the theme setting, night mode and new system colors, and icons re-render when they change.
- **App icons** (the home grid, the Apps list, About's Lens Launcher icon) keep Pixel Launcher's soft shadow,
  from `IconRenderer.renderShaped(..., shadow = true)`. Besides menus, it is the only shadow in settings. Icon pack
  icons that aren't adaptive keep the pack's own shape, and `renderPackIcon` casts the shadow from their outline.
- **Icons** are Material Symbols Outlined (weight 400) vector drawables in `res/drawable/ic_*.xml`, drawn with
  `Symbol(...)`. To add one, download
  `symbols/android/<name>/materialsymbolsoutlined/<name>_24px.xml` from github.com/google/material-design-icons
  and delete its `android:tint` attribute.
- **App shortcut icons** (`ic_shortcut_*.xml`) are adaptive icons: a symbol's path in `ic_shortcut_*_glyph.xml`
  (36dp on the 108dp canvas, `shortcut_foreground`) over `shortcut_background`, the settings primary and background.
- Bottom sheets use `LensBottomSheet`: it stops beneath the status bar over a scrim, so the status bar keeps the
  page's icon colors even for a sheet in another theme. Its drag handle is drawn over the content, over a strip that
  keeps touches from the content beneath so they drag the sheet, and nothing pads the content for the handle or system
  bars, so scrolling lists aren't clipped short of them: content pads itself by `sheetContentPadding`, a list inside
  its scroll.
- A search field in a list is pinned: a `stickyHeader` with `Modifier.pinnedBelowPadding` (a lazy list would pin it
  behind the top bar or handle), and `ResultsFromTop` so a new query shows the best matches under it, as on home.
- **Screen readers.** Page, sheet and group titles are headings. Anything done by holding or dragging also needs a
  way TalkBack can reach: a long-click action (the lens's app menu) or custom actions (moving rows, editing widgets).
  Content that isn't showing (the other home page, home behind search) is hidden from the accessibility tree.
- Each page opens with its title as the first list item. `LensTopBar` shows the title in body text once that
  item has scrolled away.

## Lens behavior worth knowing

- `:core:lens` is pure Kotlin and matches the legacy algorithm, checked by golden tests against
  `LegacyLensOracle.java`. Don't change `shiftPoint` or `scalePoint`.
- Two lens types (`LensType`). The full-screen lens (free) is Sarkar & Brown's cartesian transformation
  (`resources/graphical_fisheye_views.pdf`): `shiftPoint` and `scalePoint`, x and y each distorted out to the screen's
  edges. The bubble lens (Pro, `LensLayout.polarLayout`) is their polar transformation (equation 11) bounded to a
  radius: `polarShift` spreads points along each ray from the finger by a cubic that magnifies the middle and meets the
  still grid around it with the same position and slope, so nothing outside moves and nothing near the rim is crushed.
  Items are sized by the bubble's least enlargement across them (`polarMagnification`), not from their far corner as
  the paper does: around a bubble, the corner mixes the outward squeeze with the sideways stretch and shrank icons to
  nothing near the rim. An item is sized so while any of it is within the bubble, not just its center, or it jumps
  back to its own size as its center crosses the rim. The scale factor fades to none at the rim. It has its own size
  and magnification settings in place of Distortion; magnification stops at 3, where icons two thirds of the way out
  are a third of their size.
  Movement is proportional to magnification beyond 1, so `LensEngine` grows it with progress directly. The paper's own
  polar lens, out to the screen's edges, was tried first and dropped: it bent every row on screen, crushed icons far
  from the finger, and its reach turned sharply past the corners, making icons jump in size. Without Pro a chosen
  bubble stays saved but the lens is full screen.
- The home lens animates a **visual progress** value, not raw strength. `LensEngine.compute` converts it with
  `LensCalculator.distortionForProgress`, so the largest icon shift is proportional to progress. Springs are in
  `lens/LensMotion.kt`:
  - `lensSpring` first arrives at its target after exactly the configured duration.
  - The home grow uses `LENS_GROWTH_DAMPING_RATIO` (medium bouncy).
  - The settings preview uses `LENS_DAMPING_RATIO` (low bouncy).
- Two-finger swipes (search, notifications, Google) count only when the second finger lands within
  `TWO_FINGER_WINDOW_MS` of the first and before the lens rises; any other second finger is ignored as before, so they never take a lens
  drag. `TwoFingerGesture` locks them to an axis at touch slop: up or down swipes, sideways drags home's pager
  (`PageDrag`) through the pager's own overscroll effect, so it stretches at the ends like a one-finger drag. On the widgets page, `twoFingerSwipes` (`lens/TwoFingerSwipe.kt`) watches touches before the widgets do,
  and takes the touch from them once two fingers land together. The notification shade opens through a hidden API by reflection (`NotificationShade`), and its setting hides
  where Android blocks it. `adb shell input` can't send two fingers: on an emulator that allows root, write
  multi-touch events with `sendevent`, including a pressure value, or a finger doesn't count as down. On a Play Store
  image, which doesn't, SELinux blocks `sendevent` and the emulator console's `event send` doesn't reach the
  touchscreen: inject `MotionEvent`s through `UiAutomation.injectInputEvent` from an instrumented test, installed
  with `installDebug installDebugAndroidTest` and run with `adb shell am instrument -w -e class ...`, since
  `connectedDebugAndroidTest` uninstalls the app afterwards.
- **Google** (Pro): a Google button before the page tabs, and a two-finger swipe right on the lens (`PagerDrag`: a
  fling right, or a pull past a third of the screen, from the lens), open the Google app, whose home is Discover
  (`home/GoogleApp.kt`). Pixel Launcher shows Discover as a page, but there's no public API: other launchers used a
  sideloaded "debuggable" companion app, which Play doesn't accept and Google app 17.82 blocked. The button's G is the
  Google app's own monochrome icon layer, tinted like the other symbols, so Lens Launcher bundles no Google logo; below
  Android 13 it's the app's icon. Both hide when the Google app isn't installed. Android ignores a launcher's custom
  animation for another app's task, so Google opens as any app does rather than sliding in from the left.
- Anything drawn straight on home's background (the widgets page's own controls) uses `OnWallpaper` and
  `OnWallpaperFill`, never plain white: `LocalWallpaperContent` takes them from the current theme's background and
  primary: the light one of the two, or, over a light background color or a wallpaper Android says suits dark text,
  the dark one, with the other on fills (primary is the light one in the dark theme, background in the light). The status bar icons follow it. In home's bottom menu, the current page's pill follows
  Lens Launcher's own theme (the settings background, with its symbol in primary) where the background is as light
  or dark as the theme. Elsewhere, and on a background color set to match the theme, it's filled with `OnWallpaper`,
  its symbol in `OnWallpaperFill`, so it matches the other symbols.
- **Groups.** `AppGrouper` (`:core:data`) gathers the sorted, visible apps into `HomeNode`s by the grouping setting:
  first letter is free; category, work profile and folders need Pro, and without it the setting groups nothing while
  it and the folders stay stored. A group sits where its first app would. An automatic group of one app shows the app
  loose unless "Group single apps" is on; a folder is always a folder. On the lens a group is a `LensItem` with
  `children`, drawn as a Pixel Launcher style folder (`IconRenderer.renderFolder`, filled with the background).
  - Resting on a group for the hold delay opens its panel (`groupPanel`): a Pixel Launcher style grid with every
    app's name (body style at 14sp, so four fit across), under the same finger. A group too big for that fills the
    lens, in the columns that keep its icons largest. The app under the finger grows slightly, lifting launches it,
    and holding opens its menu, but not until the finger has moved after the panel opened. Dragging out of the panel,
    or resting on its back target, returns to the lens; lifting on a group, or tapping it, keeps the panel open.
  - The hold delay times both groups and the app menu. Its slider always shows, with the same summary.
  - The app menu closes the same way (`withinMenu`): moving out of both the held app and its menu, past the touch
    slop as out of a panel, closes it. The lens doesn't jump to the finger: it moves with it at once and closes the
    distance left quickly, as the menu fades (`catchUpAfterMenu`).
  - Compose pauses animations while home is stopped, so they're ended on `ON_STOP`: otherwise a panel closing as an
    app opens from it plays out when home shows again.
  - "Names on the lens" (Feedback & display) shows groups' names, or every name, beneath the icons, measured once
    at rest and scaled with each icon, up to 18sp. Each is drawn once into a bitmap at 18sp, shadow and all
    (`nameImage`), since laying out and drawing that much text every frame slows the lens on a dense grid. A touch on a name's text counts as its icon, but only where it's
    on no icon at all, so names never take a touch from a neighbor in a dense grid.
  - In Settings → Apps, groups show as headings. In the custom order an app moves only within its group, and the
    drag stops at the group's edge: rows elsewhere are disabled for the reorder library, which otherwise expects every
    move it asks for to happen. In Folders mode an app crosses headings, into or out of a folder.
- **Notification indicators.** `LensNotificationListener` counts each app's notifications into `NotificationBadges`
  (`:core:data`), as Pixel Launcher's dots count them (`NotificationBadges.count`), once the user gives Lens Launcher
  notification access; grant it on an emulator with `adb shell cmd notification allow_listener <component>`. Dots
  (free) sit on the icon shape's outline toward its top right (`IconRenderer.topRightPoint`), never smaller than the
  new-app tag; counts (Pro, falling back to dots) are pills there, never shorter than 8dp so the number stays readable.
  Their numbers are drawn once into bitmaps, as names are. A group shows its apps' total.
- Icons load once at 72dp (`LauncherAppsSource.ICON_SIZE_DP`), but the lens can draw them several times that. Past
  that size, `SharpIcons` draws them from copies rendered again at the size shown (`AppRepository.renderIcon`), in the
  background and kept in a cache of limited memory, with the loaded icon standing in until each is ready.
- The settings preview shows as many items for its area as home shows on the whole screen (`homeItemCount`, from
  `AppRepository.homeNodes`), so icon size, scale and the bubble look as they do on home; a fixed, denser grid
  crowded large icons into a solid mass. It uses `LensCalculator.fullGridCount`, so its grid is always a full rectangle.
  The store screenshots set the count to `TYPICAL_HOME_ITEM_COUNT` through `LensPreviewDensity`, since their emulators
  have too few apps for a typical preview. It clips to
  its bounds, because outer items spill past the edge when the lens is near it.

## Gotchas

- Static shortcut intents need a literal package name, so `res/xml/shortcuts.xml` is generated per variant
  from `app/src/main/shortcuts/shortcuts.xml` by `GenerateShortcutsTask` in `app/build.gradle.kts`.
- To list assets that aren't Gradle dependencies (the font, Material Symbols) on the licenses screen, add
  them under `config/aboutlibraries/libraries/`.
- In the settings back stack, only the top entry accepts touches (`TouchableWhen` in `SettingsApp.kt`), so taps
  can't land on a screen that's fading out.
- GitHub strips `target="_blank"` from README links.
- The Play and README screenshots come from `StoreScreenshots`, an instrumented test that `recordStoreScreenshots`
  runs on three Gradle Managed Devices with Play Store images, one per Play size, whose screens are exactly that size.
  It sets Lens Launcher up as home through a debug-only Hilt entry point (`StoreScreenshotsEntryPoint`: settings, the
  debug Pro switch, widgets), then drives the real app with UiAutomator and captures the whole screen: the emulator's
  own Google apps, wallpaper and widgets, and the status bar in demo mode. Widgets that need an account or a setup
  screen show nothing useful, so it picks ones that don't. Home's apps aren't in the accessibility tree unless TalkBack
  is on, so it finds one on the lens with `LensEngine`, as home lays it out. It saves through the test storage service
  and the task copies the images into `app/src/main/play/listings/en-US/graphics/`, but only if every device passed.
  Other instrumented runs leave the `store` package out. Play allows up to eight per device; keep the README in the
  same order.
  promote.yml uploads them with `publishReleaseListing`, which skips unchanged sets.
- The Play listing's text is managed from the repo: `title.txt`, `short-description.txt` and `full-description.txt`
  in `app/src/main/play/listings/en-US/`, which promote.yml uploads with the screenshots, overwriting edits made in
  Play Console. Play allows 30, 80 and 4000 characters. Keep the description's features and Pro list in step with
  the README, and change them when a release adds or changes a feature.
- Widgets are hosted with `WidgetHost.HOST_ID` (1024). Never change it: every placed widget belongs to that host,
  and the restore broadcast (`WidgetRestoreReceiver`) names it. In widget gestures, read `positionChange()` before
  consuming a change, since a consumed change reports no movement.
  An app's widgets are removed only when it's uninstalled (`WidgetCleanup`), never because it isn't installed: after
  a restore, Play installs apps after Lens Launcher's data returns, and their widgets wait as "Tap to add again".
- Every way Lens Launcher opens an app (the lens, the Apps screen, app shortcuts, search, and the Google button and
  swipe) must go through `AppGate.mayOpen` (`apps/AppLock.kt`), or a locked app opens without asking. The gate's
  prompt is a `BiometricPrompt`, which is why both activities are `FragmentActivity`. It asks on every open.
- Pro is sold through Play as the one-time product `pro_lifetime` (`PlayProRepository.PRODUCT_ID`). Never change the
  ID: Play can't rename or reuse it, and past purchases are under it. `PRO_FOR_SALE` in `app/build.gradle.kts` turns
  Pro off in release builds (nothing mentions it, and it's never unlocked); debug builds always show it, unlocked
  from a switch in About.
- Icon packs are found by the intents in `AndroidIconPackRepository.ICON_PACK_INTENTS`. Each one also needs a
  `<queries>` entry in the manifest, or Android 11+ hides the packs; `IconPackQueriesTest` checks this.

## Working with a device

Use the `launch-app` skill to install, open and tap through the app. Never tap blind: find an element's bounds with
`uiautomator dump` first.
