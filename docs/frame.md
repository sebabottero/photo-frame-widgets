# The frame (Whale/Zeasn EPT-105)

| Fact | Value |
|---|---|
| Hardware | Rockchip rk312x, touchscreen (poor quality), no Google services |
| OS | Android 6.0.1 (API 23) |
| Screen | 800x1280 portrait, 160 dpi (1 dp = 1 px) |
| Factory app | `com.zeasn.frame` (5.1.6). Foreground screen while showing photos: `.base.ui.old.activity.ClockScreenActivity` |
| Photos | `/sdcard/ZWhalePhoto/resource/<uuid>.jpg` plus `<uuid>_thumbnail.jpg`; files are `rw-rw---- root sdcard_rw` |
| Network | Wi-Fi. adb over network on port 5555. **The IP changes at every reboot.** |
| Clock after boot | Starts at 2023-02-03, then jumps to the real date once NTP answers. TLS fails until then |

## What the app relies on
- The factory app writes a log line each time the photo changes (tag `frame-aml`):
  `showPaletteColor start. res=fileId=<uuid>, path=/storage/emulated/0/ZWhalePhoto/resource/<uuid>.jpg, isVideo=false`.
  It appears twice per photo. This is the only "photo changed" signal the caption has (`docs/widgets/caption.md`).
- A boot or connectivity broadcast starts the service (`BootReceiver`); a notification listener (`KeepAlive`) keeps the process alive and also restarts it.
- `SYSTEM_ALERT_WINDOW` (appop) lets the three overlays draw over the factory app.

## State of the frame we changed
The full list with the undo for each is in [`operations.md`](operations.md#changes-made-to-the-frame-and-how-to-undo-them).
In short: the app is installed, one appop and two runtime permissions are granted, one notification listener is enabled, and the owner turned off "Show weather / time / date" in the frame's own Display settings.

## Left alone on purpose
The factory app and the factory test apps (DeviceTest, StressTest, wallpapers and so on). A backup of the factory APK and the settings dumps was taken before any change; it is kept outside this repo (vendor binaries).

## Facts that surprised us
See [`gotchas.md`](gotchas.md): the wrong boot date, the Android 6 wrap_content width bug, the antivirus deleting APKs.
