# Operations: build, install, test on the frame, undo

`ADB` below is the adb binary (on the author's Mac: `/opt/homebrew/share/android-commandlinetools/platform-tools/adb`). `<IP>` is the frame's current IP: it changes at every reboot, so try the last known address, then the next few after it, then ask the owner (if none is known, ask). Package: `com.botter.frame`.

## Ship a change
1. Edit the code (most tuning is a constant, see each page in `docs/widgets/`).
2. `scripts/verify.sh` (the build occasionally fails once with `apksigner: Operation not permitted`; run it again).
3. `ADB -s <IP>:5555 install -r build/photo-frame-widgets.apk`
4. `ADB -s <IP>:5555 shell am startservice -n com.botter.frame/.ClockService`
5. Look at the result: `ADB -s <IP>:5555 exec-out screencap -p > shot.png`, then open the PNG. Do not keep screenshots in the repo: they contain family photos.

## One-time setup on a fresh install
Run once after the first install, and again after any `uninstall` (grants are lost on uninstall, they survive `install -r`):
```sh
ADB -s <IP>:5555 shell appops set com.botter.frame SYSTEM_ALERT_WINDOW allow
ADB -s <IP>:5555 shell pm grant com.botter.frame android.permission.READ_LOGS
ADB -s <IP>:5555 shell pm grant com.botter.frame android.permission.READ_EXTERNAL_STORAGE
ADB -s <IP>:5555 shell settings put secure enabled_notification_listeners com.botter.frame/com.botter.frame.KeepAlive
```
Without the two `pm grant` lines the photo caption never appears (no log access, no EXIF access) and nothing reports an error.

## Changes made to the frame, and how to undo them
| Change | Undo |
|---|---|
| App installed | `ADB -s <IP>:5555 uninstall com.botter.frame` |
| Appop `SYSTEM_ALERT_WINDOW` allow | `ADB -s <IP>:5555 shell appops set com.botter.frame SYSTEM_ALERT_WINDOW default` |
| `READ_LOGS` granted | `ADB -s <IP>:5555 shell pm revoke com.botter.frame android.permission.READ_LOGS` |
| `READ_EXTERNAL_STORAGE` granted | `ADB -s <IP>:5555 shell pm revoke com.botter.frame android.permission.READ_EXTERNAL_STORAGE` |
| Notification listener enabled | `ADB -s <IP>:5555 shell settings delete secure enabled_notification_listeners` |
| Factory "Show weather / time / date" turned off | Frame's own Display settings, on the device |

## Test the caption without waiting for the slideshow
Make the factory log line appear yourself:
```sh
ADB -s <IP>:5555 shell "log -t frame-aml 'showPaletteColor start. res=fileId=<uuid>, path=/storage/emulated/0/ZWhalePhoto/resource/<uuid>.jpg, isVideo=false'"
```
Take the screenshot 1.5 to 3 s later. The factory slideshow changes the photo on its own every few seconds to ~20 s, which can hide the injected one: repeat if the chip belongs to another photo. `tools/exifscan.py <folder>` lists which pulled photos carry a date or GPS, so you can pick one per case (GPS + date, date only, none).

## Reboot test (the criterion that matters most)
1. Ask the owner to reboot the frame. For the new IP, try the last known address, then the next few after it, then ask the owner (if none is known, ask).
2. Without touching anything, wait about 1 minute, then take a screenshot.
3. Expected: clock bottom right, weather just left of it and centred on its digits (within a minute of the date fix), caption top right on the next photo.
4. If something is missing: `ADB logcat -d | grep -i -E "frame|AndroidRuntime"`, `ADB shell dumpsys package com.botter.frame | grep stopped`, `ADB shell appops get com.botter.frame SYSTEM_ALERT_WINDOW`. A nudge: `am startservice` (step 4 above).

## Environment notes
- adb over the network needs to run outside restricted sandboxes (local port binding).
- An antivirus on the author's Mac deleted any APK that contained a dex file. The build folder needs an antivirus exclusion: `<repo>/build`.
- Frame screenshots: `screencap -p` through `exec-out` (no temp file on the frame). If you do write `/sdcard/s.png`, delete it.
