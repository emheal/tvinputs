# TV Inputs (com.emheal.tvinputs)

Full-screen input picker for the Fire TV Edition set: three large glass tiles
over the wallpaper, pink focus highlight, and a split bar at the bottom
(`SETTINGS | START WITH`). START WITH opens a small radio menu that picks which
HDMI input is tuned when the TV wakes from standby; None is the default.

## Build + install

    sh <REPO>/build.sh
    adb connect <TV_IP>:5555
    adb install -r <REPO>/build/app-signed.apk
    adb shell appops set com.emheal.tvinputs SYSTEM_ALERT_WINDOW allow

`SYSTEM_ALERT_WINDOW` must be granted (the appop above) or Android 11 blocks the
app from launching an input from the background when the screen wakes.

Keystore: `<REPO>/release.jks`, alias `tvinputs`, store/key password
`tvinputs`. Keep it - updates only work with this exact key.

## How it works

- `InputPickerActivity` - the UI. Three tiles tune HDMI 1/2/3 via `TvView`.
  The split bar opens Settings or the START WITH menu.
- `StartupDialog` - radio menu (None / XBOX / Apple TV / Nintendo Switch 2),
  one choice at a time, stored in SharedPreferences (`tv_inputs`).
- `Hdmi1/2/3Activity` - host one passthrough input
  (`com.mediatek.tis/.HdmiInputService/HW2|HW3|HW4`) in a full-screen `TvView`.
- `StartupService` - foreground service (min-importance notification) that
  listens for `ACTION_SCREEN_ON` and starts the chosen input ~1.2s later.
  Stops itself when the choice is NONE. Ignores the first 90s after a cold boot.
- `BootReceiver` - restarts the service after a reboot if a choice is set.
- `SwitchReceiver` - optional automation hook:
  `adb shell am broadcast -a com.emheal.tvinputs.SWITCH --es input hdmi2`

Note: `ACTION_SCREEN_ON` cannot be received from a manifest receiver, hence the
service; `BOOT_COMPLETED` alone does not fire on standby wake.
