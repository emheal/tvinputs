# AGENTS.md - TV Inputs

Persistent notes for anyone (human or agent) working on this project or
controlling the TV it runs on. Read this before changing code or touching the
device.

## Maintaining this file

- Every new chat in this workspace should read this file automatically, but it
  will not be edited automatically unless asked. Treat keeping it up to date as
  part of finishing any task here.
- Update `AGENTS.md` when a durable fact changes: new release/version, changed
  build or install steps, new TV/OS quirks, behavioral changes, new commands,
  or new design conventions. Only add stable facts useful to future chats -
  not transient task state. Never commit passwords, keys, or other secrets.
  Never include personal details: LAN IPs, local home paths/usernames, serial
  numbers, MAC addresses, or tokens. Use placeholders like `<TV_IP>`.
- If the user gives you a new fact about the TV or project that belongs here,
  add it to the relevant section and commit it with the other changes.

## Project

- **What it is:** Full-screen HDMI input picker + power/date-time/screen-off
  controls for the owner's Fire TV Edition set. Android app package
  `com.emheal.tvinputs`.
- **Workspace:** local repo checkout (previously `<REPO>`; `build.sh` is
  path-relative).
- **Git:** `origin` = private GitHub repo (see `git remote -v`), branch `main`.
- **Current release:** 1.8 (versionCode 9). Bump both in `AndroidManifest.xml`
  for user-visible changes.
- **Approach:** Keep it simple, GUI-friendly on a TV with a D-pad, and
  privacy-sensitive (no telemetry, no network calls in the app).

## The TV / test device

- **Hardware:** Fire TV Edition smart TV, model `AFTBR92D74`, MediaTek `merak`
  SoC. 1920x1080 panel at 320 dpi (xhdpi, density 2.0 = 960x540 dp).
- **OS:** Fire OS 8 / Android 11 (SDK 30), non-rooted (`ro.debuggable=0`).
  Do not rely on root, `/sys` writes, or system private storage.
- **Locale:** `en_GB`, 24-hour time currently enabled.
- **ADB:** wireless at `<TV_IP>:5555` (ask the owner or check the TV's network
  screen; do not commit the real IP). Authorize prompt was accepted on this
  Mac; if offline/sleeping, wake the TV and check `adb devices -l`, or
  `adb connect <TV_IP>:5555`. Don't assume a new IP without checking.
- **Audio output:** HDMI 2 (eARC) + optical only; no 3.5 mm/headphone output.
  Owner's speakers are Logitech Z407 2.1 (3.5 mm AUX on the subwoofer,
  Bluetooth, micro-USB, wireless control dial). Preferred wired path: TV
  optical -> FiiO D03K optical DAC -> Z407 AUX; set TV Digital Audio Format
  to PCM (D03K does not decode Dolby/DTS).
- **USB audio out is disabled on this TV:** `/vendor/lib/hw/audio.usb.default.so`
  exists, but the `usb_audio_policy_configuration.xml` include is commented out
  in `/vendor/etc/audio_policy_configuration.xml`, and `dumpsys media.audio_policy`
  exposes no USB output. A Z407 plugged into the TV USB port does enumerate
  (Logitech 1133:2636, ALSA card 4 `USB-Audio - Logi Z407`), but AudioPolicy
  still lists only Bluetooth/HDMI/SPDIF/speaker — no USB route. Z407 USB audio
  therefore cannot be selected on stock firmware (non-rooted).
- **It is the owner's real TV in their home.** Do not reboot, change system
  settings/timezone/locale, uninstall user apps, or leave it on a test screen
  without a good reason. Prefer silent/zero-volume test audio and uninstall any
  temporary test APK afterwards. Close the picker with BACK when done.
- **Installed apps useful for background-audio checks:** YouTube
  (`com.amazon.firetv.youtube`), Spotify
  (`com.amazon.spotify.mediabrowserservice`), Amazon Music
  (`com.amazon.bueller.music`). They may be signed out; a temporary muted
  MediaPlayer test app was previously used and removed.

### One-time / persistent device setup

Commands (from the repo root):

```sh
adb connect <TV_IP>:5555
adb install -r build/app-signed.apk
adb shell appops set com.emheal.tvinputs SYSTEM_ALERT_WINDOW allow
adb shell dpm set-active-admin com.emheal.tvinputs/.AdminReceiver
```

- `SYSTEM_ALERT_WINDOW` must be granted or Android 11 blocks background
  launches of inputs from `StartupService` when the screen wakes.
- `AdminReceiver` is a device administrator with `force-lock`; the power
  button uses it to call `lockNow()` (the TV has no keyguard, so this sleeps
  it). The grant survives `adb install -r` and reboots, but a full uninstall
  clears it. On this Fire TV the admin UI is not exposed, so use the `dpm`
  command above.

## Build and release

- **No Gradle.** Custom script: `sh build.sh` (works from any directory).
- Uses Homebrew OpenJDK 17 and Android SDK `build-tools/34.0.0` +
  `platforms/android-34/android.jar`. `minSdkVersion=26`, `targetSdkVersion=30`.
- **Keystore (local only):** `~/.config/tvinputs/release.jks`, alias
  `tvinputs`; password in `~/.config/tvinputs/keystore.pass` (or
  `TVINPUTS_KEYSTORE` / `TVINPUTS_KS_PASS`). Never commit the keystore or
  password. Keep it safe; updates only work with the same key.
- `build.sh` compiles everything in `src/`, deletes the compile-time stub
  classes `build/classes/dalvik/system/VMRuntime.class` and
  `build/classes/sun/misc/Unsafe.class` (they shadow boot-classpath classes),
  dexes with `d8`, zipaligns and signs.
- **Output:** `build/app-signed.apk`.
- **Workflow after any code change:** build, install on the TV, verify the
  actual behavior over ADB, then commit and push to `origin main` with a
  concise imperative commit message. Bump `versionCode`/`versionName` for
  user-visible changes and update `README.md` when behavior changes.

## Verification recipes

```sh
# Launch the picker and inspect the UI tree
adb shell am start -n com.emheal.tvinputs/.InputPickerActivity
adb shell uiautomator dump /sdcard/ui.xml >/dev/null
adb shell cat /sdcard/ui.xml | tr '>' '\n' | grep -E 'focused="true"|text="[^"]+"'
adb shell input keyevent KEYCODE_DPAD_UP      # move focus
adb shell input keyevent KEYCODE_DPAD_CENTER  # select
adb shell input keyevent KEYCODE_DPAD_DOWN    # wake screen-off / move focus

# Screenshot for visual checks
adb exec-out screencap -p > /tmp/tvprobe/shot.png

# Foreground activity and task stack
adb shell dumpsys activity activities | grep -E 'ResumedActivity|Activities='

# App + composer brightness logs
adb logcat -d -t 300 | grep -E 'TVInputs|hwcomposer.*setDisplayBrightness'

# Check audio playback survives screen-off
adb shell dumpsys audio | grep 'AudioPlaybackConfiguration'

# HDMI input session count (1 while shown, 0 after leaving)
adb shell dumpsys tv_input | grep -c 'HdmiInputService/HW2'
```

### Screen-off verification notes

- `DisplayBacklight` calls hidden `SurfaceControl.getInternalDisplayToken()`
  and `setDisplayBrightness(token, -1.0f)`. Success logs:
  `TVInputs: display brightness -1.0 ok=true` followed by
  `hwcomposer: HWComposerMiRenderWrapper::setDisplayBrightness:
  setDisplayBrightness success, brightness = 0 (-1.000000)`.
- `vendor.mtk.screen.state`, `dumpsys power` and `dumpsys display` stay
  awake/ON during this mode by design; they cannot prove the backlight is off.
  Use the HWC log above and the owner's eyes for the physical panel check.
- Restore logs brightness `1.0` (from `screen_brightness_float` / 255 in
  `SCREEN_BRIGHTNESS`).
- Test cleanly: force-stop the app and launch from a foreground audio app;
  check the picker task contains only the picker; press screen-off; verify the
  picker task is removed, `ScreenOffActivity` is alone in its own task, audio
  remains `state:started`, volume keys do not wake, and another key restores
  brightness and returns to the audio app.
- Avoid the legacy stale-task trap: if a Fire TV `MainSettingsActivity` is
  left at the root of the picker task (from old experiments), BACK from it
  clears the task; otherwise wake can return to Settings instead of the app.

## Architecture / behavior

- **`InputPickerActivity`** (singleTask, only entry point): translucent rows
  over full-screen wallpaper; top-left live clock/date; top-right stacked
  power + screen-off buttons. D-pad order: first row -> UP screen-off -> UP
  power; DOWN reverses. BACK returns to the last HDMI via `HdmiActivity.LAST`
  if one is set.
- **Date/time:** `28sp` medium white time + `13sp` 65%-white date, system
  locale and 12/24-hour format via `DateFormat.getTimeFormat`, refreshed just
  after each minute boundary; comma removed from date to match the mockup
  (`Sun 27 Dec`). Stops updating in `onPause`.
- **`Hdmi1/2/3Activity` / `HdmiActivity`:** full-screen `TvView` on MediaTek
  TIS inputs `com.mediatek.tis/.HdmiInputService/HW2|HW3|HW4` (XBOX / Apple TV
  / Nintendo Switch 2). `onStop()` calls `tv.reset()` - **do not remove**;
  MediaTek gives the stream to leaked older sessions otherwise. The activity
  finishes when it leaves the screen.
- **`StartupService`:** foreground service (min-importance notification)
  listening for `ACTION_SCREEN_ON`, starts the selected input ~1.2 s after
  wake; stops itself when choice is NONE; ignores first 90 s after cold boot.
  `pickerOpened()` suppresses wake auto-start when the picker is deliberately
  opened. `ACTION_SCREEN_ON` cannot be received by a manifest receiver.
- **`AdminReceiver`:** device admin (force-lock) for the power button.
- **`ScreenOffActivity` + `DisplayBacklight`:** black fullscreen activity with
  `FLAG_KEEP_SCREEN_ON` in its own task
  (`taskAffinity=com.emheal.tvinputs.screenoff`, `excludeFromRecents`). Picker
  launches it with `NEW_TASK | CLEAR_TASK` and calls `finishAndRemoveTask()`,
  so wake returns to the previous app. Any non-volume key/touch wakes, restores
  brightness and closes it; volume keys pass through; power/sleep pass to the
  system. `onStop`/`onDestroy` also restore brightness as a safety net.
- **Hidden API access:** local Apache-2.0 copy of LSPosed `HiddenApiBypass`
  under `src/org/lsposed/hiddenapibypass/` (`LICENSE` included), with
  compile-time `src/dalvik/system/VMRuntime.java` and `src/sun/misc/Unsafe.java`
  stubs. `DisplayBacklight` calls `HiddenApiBypass.setHiddenApiExemptions("")`
  before reflecting `SurfaceControl`. Meta-reflection alone was not reliable.
- **Limitation:** opening the picker already stops any running HDMI input, so
  screen-off cannot preserve HDMI audio; it is for Fire TV apps with
  background audio (Spotify/Amazon Music). There is no built-in Fire TV
  audio-only/screen-off setting on this model.
- **`SwitchReceiver`:** automation hook:
  `adb shell am broadcast -a com.emheal.tvinputs.SWITCH --es input hdmi2`.
- **`Prefs`:** SharedPreferences `tv_inputs`, key `startup_input`
  (`none|hdmi1|hdmi2|hdmi3`).

## UI / design conventions

- Screen is 1920x1080 at density 2.0: **1 dp = 2 px**. Existing layout:
  row width 540 dp (1080 px), row height 74 dp (148 px), row radius 20 dp
  (40 px), 14 dp gaps, split row top margin 34 dp; corner buttons 56 dp
  circles at 26 dp from top/right, 12 dp gap; row title 24 sp / split 21 sp,
  subtitle 12 sp at 70% white, chevron 22 dp at 60% white.
- Colors: focus pink `#FF4FA3`, focus fill `#24FFFFFF`, focus stroke 3 dp;
  normal fill `#12FFFFFF`, normal stroke 1.25 dp `#3DFFFFFF`; row normal
  fill `#12FFFFFF` / stroke `#3DFFFFFF`; hint `#59FFFFFF`; START WITH active
  subtitle `#FF7DBB`; title `#E6FFFFFF`.
- Fonts: Android `sans-serif` / `sans-serif-medium` (Roboto); SVG uses Roboto
  with Arial/Helvetica fallback.
- Design sources: `design/picker-datetime.svg` (1920x1080 editable mockup,
  grouped layers, embedded wallpaper) and `docs/design-reference.jpg`.
  Wallpaper: `res/drawable-nodpi/wallpaper.jpg` (1920x1080).
- Keep the picker calm and legible over the wallpaper; no extra chrome unless
  asked.

## File map

- `app-icon.svg` - square project logo matching the app's launcher icon
  (`res/drawable/ic_input.xml`); also used as the OpenCode/Rune project icon.
- `AndroidManifest.xml` - activities, permissions, device admin, version.
- `src/com/emheal/tvinputs/InputPickerActivity.java` - picker UI, clock,
  focus, power/screen-off actions, settings/startup dialog launch.
- `src/com/emheal/tvinputs/ScreenOffActivity.java`,
  `DisplayBacklight.java` - dark screen + backlight control.
- `src/com/emheal/tvinputs/HdmiActivity.java` + `Hdmi1/2/3Activity.java` -
  passthrough host.
- `src/com/emheal/tvinputs/StartupService.java`, `StartupDialog.java`,
  `Prefs.java`, `AdminReceiver.java`, `BootReceiver.java`,
  `SwitchReceiver.java` - startup/hook plumbing.
- `src/org/lsposed/hiddenapibypass/` - third-party hidden-API bypass
  (Apache-2.0).
- `res/drawable*`, `res/xml`, `res/values` - UI assets/styles.
- `design/`, `docs/` - SVG mockup and design reference.
- `build.sh`, `README.md`.
