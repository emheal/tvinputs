# TV Inputs (com.emheal.tvinputs)

Full-screen input picker for the Fire TV Edition set: three large glass tiles
over the wallpaper, pink focus highlight, a split bar at the bottom
(`SETTINGS | START WITH`) and power / screen-off buttons stacked in the
top-right corner. START WITH opens a small radio menu that picks which HDMI
input is tuned when the TV wakes from standby; None is the default.

## Build + install

    sh build.sh
    adb connect <TV_IP>:5555
    adb install -r build/app-signed.apk
    adb shell appops set com.emheal.tvinputs SYSTEM_ALERT_WINDOW allow

`SYSTEM_ALERT_WINDOW` must be granted (the appop above) or Android 11 blocks the
app from launching an input from the background when the screen wakes.

Signing: the keystore and password are **not** stored in this repository.
Put the keystore at `~/.config/tvinputs/release.jks` and the password in
`~/.config/tvinputs/keystore.pass` (or set `TVINPUTS_KEYSTORE` and
`TVINPUTS_KS_PASS`). Keep the original key safe: updates to an installed copy
only work with the same signing key.

## How it works

- `InputPickerActivity` - the UI. Three tiles tune HDMI 1/2/3 via `TvView`.
  The split bar opens Settings or the START WITH menu. The top-left shows the
  current time and date (system locale and 12/24-hour setting), refreshed at
  each minute boundary.
- `StartupDialog` - radio menu (None / XBOX / Apple TV / Nintendo Switch 2),
  one choice at a time, stored in SharedPreferences (`tv_inputs`).
- `Hdmi1/2/3Activity` - host one passthrough input
  (`com.mediatek.tis/.HdmiInputService/HW2|HW3|HW4`) in a full-screen `TvView`.
  The session is released in `onStop()` and re-tuned in `onStart()`. The activity
  also finishes when it leaves the screen, so the app's task falls back to the
  picker instead of reopening the last input.
- `StartupService` - foreground service (min-importance notification) that
  listens for `ACTION_SCREEN_ON` and starts the chosen input ~1.2s later.
  Stops itself when the choice is NONE. Ignores the first 90s after a cold boot.
  When the picker is deliberately opened (launcher / remote colour button) the
  pending wake auto-start is cancelled and suppressed, so the picker wins over
  START WITH.
- `AdminReceiver` - device administrator with `force-lock`, used only by the
  power button.
- `ScreenOffActivity` / `DisplayBacklight` - black, key-catching activity that
  switches the panel backlight off, letting background audio keep playing.
- `BootReceiver` - restarts the service after a reboot if a choice is set.
- `SwitchReceiver` - optional automation hook:
  `adb shell am broadcast -a com.emheal.tvinputs.SWITCH --es input hdmi2`

Note: `ACTION_SCREEN_ON` cannot be received from a manifest receiver, hence the
service; `BOOT_COMPLETED` alone does not fire on standby wake.

## Launch behaviour

`InputPickerActivity` is `singleTask` and is the app's only entry point. Any
re-launch - tapping the app icon, a mapped remote button, `am start` - brings
the picker to the front and clears any passthrough activity above it. This is
what makes a mapped button always show the picker instead of the last input.

BACK from the picker returns to the input that was on screen when the picker
was opened (remembered in `HdmiActivity.LAST`). Going Home or leaving an input
with BACK forgets it, so BACK from a picker opened from the home screen simply
closes to the home screen.

## Power button

The top-right power button calls `DevicePolicyManager.lockNow()`. A TV has no
keyguard, so Android treats that as "force the device to sleep" - the same end
state as the remote's power key. It requires the app to be an active device
administrator:

    adb shell dpm set-active-admin com.emheal.tvinputs/.AdminReceiver

If it is not active the button opens the system "add device admin" screen (or
falls back to `PowerManager.goToSleep()` on ROMs that allow it). On this Fire TV
the admin screen is not exposed, so activate it with the command above; the
grant survives `adb install -r` and reboots, but a full uninstall clears it.

## Screen off button

The round button below the power button turns the panel backlight off while
leaving the TV awake, so music from apps with background playback keeps going
in the dark. Volume keys stay live; any other remote key (or a touch) restores
the user's brightness and returns to the app that was underneath the picker.
Power still puts the TV to sleep. The picker finishes and its task is removed
so that waking returns to the previous app, not to the picker.

Android has no public API for this. `DisplayBacklight` uses a local copy of
LSPosed's `HiddenApiBypass` (Apache-2.0, under `src/org/lsposed/hiddenapibypass`)
to bypass hidden-API checks and call the hidden
`SurfaceControl.setDisplayBrightness(token, -1)`; `-1` is the composer's
"backlight off" value. Brightness is restored from
`Settings.System.SCREEN_BRIGHTNESS` (or `screen_brightness_float`). The MediaTek
composer on this TV accepts the call; if a different ROM refuses it, the screen
still stays black (dimmed) and any key brings it back.

Limitation: opening the picker already stops a running HDMI input
(`HdmiActivity` resets its `TvView` session in `onStop()`), so screen off cannot
keep HDMI audio alive. It is meant for Fire TV apps such as Spotify or Amazon
Music that keep playing in the background, not for HDMI sources.

## Troubleshooting

Symptom: an input shows a black / "no signal" screen even though it worked the
first time, and the console is clearly on.

Cause: every `TvView` must release its TvInput session (`TvView.reset()`) when it
leaves the screen. MediaTek hands the video stream to the oldest live session on
that input, so sessions leaked by closing/reopening an input make the next tune
render nothing. Verify with:

    adb shell dumpsys tv_input | grep -c 'HdmiInputService/HW2'

It should be 1 while HDMI 1 is visible and 0 after leaving. The activity resets
in `onStop()` for this reason - do not remove it.
