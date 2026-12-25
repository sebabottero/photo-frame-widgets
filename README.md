# photo-frame-widgets

An Android app that draws three small overlays on top of a digital photo frame's own slideshow, without touching the factory app. Built and tested on a Whale/Zeasn **EPT-105** (Android 6.0.1, 800x1280 portrait). The clock and weather are generic; the photo caption is Zeasn-specific (see [Status](#status-and-disclaimer)):

| Overlay | Where | Shows |
|---|---|---|
| Clock | bottom right | Big `HH:mm`, high contrast (`docs/widgets/clock.md`) |
| Weather | bottom, left of the clock | Drawn icon, temperature, and a one-line warning for rain or cold (`docs/widgets/weather.md`) |
| Photo caption | top right | City and date of the photo on screen, read from its EXIF data (`docs/widgets/caption.md`) |

Everything starts by itself after a reboot. There is no settings screen: tuning knobs are constants in the code.

## Quick start
```sh
echo 'FRAME_LAT=40.4168' >  location.local.env   # your weather location, decimal degrees (gitignored)
echo 'FRAME_LON=-3.7038'  >> location.local.env
scripts/verify.sh        # tests + architecture rules + APK build -> build/photo-frame-widgets.apk
```
The weather location is a build variable (`FRAME_LAT`, `FRAME_LON`), so it is not in the source. It is compiled into the APK you build, so do not share that APK. The values above are an example (Madrid).
Installing on the frame, the two one-time permission grants, and how to undo each change: [`docs/operations.md`](docs/operations.md).
Facts about the device and its quirks: [`docs/frame.md`](docs/frame.md) and [`docs/gotchas.md`](docs/gotchas.md).

## Status and disclaimer
- Tested on one device only: the EPT-105 running Android 6.0.1 with factory app `com.zeasn.frame` 5.1.6. Other frames or firmware may not work.
- Portability, in theory (untested on other devices):

  | Overlay | On other Android 6+ frames or tablets | Why |
  |---|---|---|
  | Clock | Should work | Plain overlay window; needs the overlay permission (`SYSTEM_ALERT_WINDOW`) granted on the device |
  | Weather | Should work | Needs the network, the same overlay permission, and your `FRAME_LAT`/`FRAME_LON` |
  | Photo caption | Zeasn only | Detects the photo change from the factory app's log line (`frame-aml`), which also gives it the photo path. Another frame needs its own photo-change signal |

  Sizes are tuned for 800x1280 at 160 dpi; other screens may need the constants adjusted. Reports and patches for other frames are welcome.
- It relies on a hack: it reads the factory app's lines in the system log (`READ_LOGS`, granted over `adb`) to know which photo is on screen. A firmware update can break it.
- Independent project, not affiliated with or endorsed by Whale or Zeasn. Product and company names belong to their owners and are used only to name the device.
- Provided as is, without warranty (see `LICENSE`). You install it on your own device at your own risk; the undo for every change is in `docs/operations.md`.

## Requirements
- JDK 17, Android SDK build-tools 34 and platform 35 (`scripts/build.sh` documents the env vars). No Gradle.
- `adb` over the network to the frame. The frame's IP changes at every reboot.
- Python 3 only for `tools/exifscan.py` and for the zip step of the build.

## Layout
```
app/        manifest, Java sources (com.botter.frame), the Inter font
scripts/    build.sh, test.sh, verify.sh
tests/      plain-JVM logic tests and architecture rules
tools/      helper scripts outside the app
docs/       device, operations, one page per widget, gotchas, decisions, roadmap
```

## Working on it
Rules for people and agents are in [`AGENTS.md`](AGENTS.md). Rules marked `E:` are enforced by `tests/com/botter/frame/ArchitectureTest.java` and by CI.

## Privacy
- The photo caption sends the photo's coordinates, rounded to two decimals, to OpenStreetMap Nominatim (one request per place, cached on the frame).
- The weather overlay sends a fixed town location to Open-Meteo.
- Nothing else leaves the frame. No analytics, no accounts, no keys.
- To know which photo is on screen, the app reads the factory slideshow app's lines in the system log (`READ_LOGS`, granted once with adb). It reads only that app's tag and stores nothing from the log.

## Security notes
- `ClockService` is `exported=true` on purpose, so `adb shell am startservice` can start it. Another app on the frame can only start it again, which is harmless. `BootReceiver` and `KeepAlive` are not exported (enforced by `ArchitectureTest`).
- The app asks for `SYSTEM_ALERT_WINDOW`, `INTERNET`, `READ_LOGS`, `READ_EXTERNAL_STORAGE` and `RECEIVE_BOOT_COMPLETED`. Read `docs/operations.md` before installing; it also has the undo for each grant.
- Forks: change the `UA` constant in `PhotoCaption.java` to identify your own app (Nominatim usage policy asks for it), and use your own build location.

## Credits
- Place names: © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors, data under the ODbL, served by Nominatim.
- Weather: [Open-Meteo](https://open-meteo.com/), data under CC BY 4.0.
- Font: Inter, licensed under the SIL Open Font License 1.1 (https://openfontlicense.org). Its licence text is in `app/assets/OFL.txt`.

## License
The code is MIT-licensed (`LICENSE`). The bundled Inter font keeps its own licence (`app/assets/OFL.txt`).
