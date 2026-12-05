---
name: readme-screenshots
description: Retake the README screenshots in resources/art/screenshots/ on a clean emulator, with demo-mode status bar and no personal data. Use when the README screenshots are out of date after UI changes.
---

# Refresh the README screenshots

Take them on an emulator, never on someone's phone, so the README shows stock apps and the default wallpaper.

## 1. Start a clean emulator

```bash
SDK=~/Library/Android/sdk
$SDK/emulator/emulator -list-avds | grep -q lens_readme || \
  echo no | $SDK/cmdline-tools/latest/bin/avdmanager create avd -n lens_readme \
    -k "system-images;android-36.1;google_apis_playstore;arm64-v8a" -d pixel_9
$SDK/emulator/emulator -avd lens_readme -no-snapshot -no-audio -no-boot-anim   # run in the background
```

Wait until `adb -s emulator-5554 shell getprop sys.boot_completed` prints `1`, then
`export ANDROID_SERIAL=emulator-5554`.

## 2. Install, make Lens the home app, enable demo mode

```bash
./gradlew :app:assembleDebug && adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell cmd role add-role-holder android.app.role.HOME nickrout.lenslauncher.debug
adb shell settings put global sysui_demo_allowed 1
demo() { adb shell am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null; }
demo enter
demo clock -e hhmm 1200
demo battery -e level 100 -e plugged false
demo network -e wifi show -e level 4 -e mobile show -e datatype none -e level 4
demo notifications -e visible false
```

## 3. Prepare and capture

Drive the app with `.claude/skills/launch-app/scripts/tap.sh`.

- **Feedback & display:** turn off "Show new app tag", since every app on a fresh emulator counts as new.
- **Icon size:** for the two home shots, set it to 32dp in Lens settings, because the emulator has only about 20 apps.
- **Settings shots:** tap "Reset to defaults" in Lens settings first and wait for the snackbar to clear.

| File | Screen |
|---|---|
| `home.png` | Home grid at rest |
| `home_lens.png` | Home grid with the lens raised over an app (see `launch-app`) |
| `settings.png` | Settings home |
| `settings_lens.png` | Lens settings, preview at rest |
| `settings_appearance.png` | Appearance |

Capture with `adb exec-out screencap -p`. Save at half resolution with
`sips -Z 1212 in.png --out resources/art/screenshots/<file>.png`, and look at each image before committing.

## 4. Clean up

Run `adb emu kill`. Keep the `lens_readme` AVD for next time.
