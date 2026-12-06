---
name: launch-app
description: Install the Lens Launcher debug build on a connected device or emulator, open settings or the home grid, tap through screens by label, raise the lens and take screenshots. Use to see a change running in the real app.
---

# Launch and drive Lens Launcher

The debug build is `nickrout.lenslauncher.debug` and installs alongside the Play release.

## Install and open

```bash
adb devices                                   # if several are listed, export ANDROID_SERIAL=<serial>
./gradlew :app:installDebug                   # installs on every connected device
adb shell am start -n nickrout.lenslauncher.debug/nickrout.lenslauncher.ui.SettingsActivity
```

- **Home grid:** press Home (`adb shell input keyevent KEYCODE_HOME`). This only shows Lens if it holds the home
  role. On a test device or emulator, grant it with
  `adb shell cmd role add-role-holder android.app.role.HOME nickrout.lenslauncher.debug`. On someone's own phone,
  ask them first.
- **Settings already open:** if `am start` says the intent went to the running instance, the app stays on the
  current screen. Press Back until you reach the settings home.

## Tap by label, never blind

```bash
.claude/skills/launch-app/scripts/tap.sh "Appearance"   # exact text or content description
.claude/skills/launch-app/scripts/tap.sh "Back"
```

The script reads the screen with `uiautomator dump` and taps the center of the match. A blind coordinate tap
can open the wrong thing; in About, "Rate on Google Play" leaves the app. To find a slider or the preview, dump
the screen and read its `bounds`.

## Raise the lens

On the home grid, hold a touch without lifting:

```bash
adb shell input motionevent DOWN 600 1200
adb shell input motionevent MOVE 640 1240      # past touch slop, so the lens rises
sleep 1 && adb exec-out screencap -p > lens.png
adb shell input motionevent CANCEL 640 1240
```

Lifting or cancelling launches the hovered app, so press Home afterwards.

## Screenshots

```bash
adb exec-out screencap -p > shot.png
sips -Z 800 shot.png --out shot_small.png      # smaller copy to view
```

Save screenshots in the session scratchpad, not the repo. On a real phone they show the person's apps,
wallpaper and notifications, so don't publish them.
