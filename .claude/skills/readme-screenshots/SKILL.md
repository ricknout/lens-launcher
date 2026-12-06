---
name: readme-screenshots
description: Retake the README screenshots in resources/art/screenshots/ and the Play phone and tablet screenshots in resources/art/play/ on clean emulators, with demo-mode status bar and no personal data. Use when the screenshots are out of date after UI changes.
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

## 4. Play screenshots

`resources/art/play/` holds the five screens above, numbered in that order (`1-home.png` … `5-settings_appearance.png`),
uploaded by hand in Play Console under Store presence → Main store listing:

| Folder | Emulator | Size |
|---|---|---|
| `phone/` | `lens_readme` (Pixel 9), cropped to 2:1 | 1080×2160 |
| `tablet-7/` | `lens_tablet_7_api35`: Nexus 7 2013, `system-images;android-35;google_apis_playstore;arm64-v8a` | 1200×1920 |
| `tablet-10/` | `lens_tablet_10`: `pixel_tablet`, `system-images;android-36.1;google_apis_playstore;arm64-v8a` | 1600×2560 |

- Create a missing tablet AVD with `avdmanager create avd -n <name> -k "<image>" -d "<device>"`.
- Take tablet shots in **portrait**; settings stretches very wide in landscape. The Pixel Tablet is landscape
  by default, so run `adb shell cmd window user-rotation lock 1` first.
- **Icon size** for the home shots: 32dp on the 7-inch tablet, 40dp on the 10-inch one.
- On the lens shot, put the touch on an icon (find it in a screenshot of the grid), or no name label shows.
- Use the Android 15 image for the 7-inch tablet: on the Android 16 Nexus 7 image, every demo-mode or status bar
  change adds a satellite icon. Add `-e fully true` to the demo `network` command if Wi-Fi shows a "!".

## 5. Clean up

Run `adb emu kill`. Keep the AVDs for next time.
