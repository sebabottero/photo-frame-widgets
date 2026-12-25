# AGENTS.md

Three always-on overlays (clock, weather, photo caption) in one Android 6 app, drawn over the factory photo slideshow of a Whale/Zeasn EPT-105 digital frame (the only device tested). Clock and weather are device-generic; the caption depends on the Zeasn log line `frame-aml`. Plain Java, no Gradle, no libraries.

## Commands
- Done = this is green: `scripts/verify.sh` (architecture rules, logic tests, then the real APK build).
- `scripts/test.sh`: JDK only, no Android SDK. This is what CI runs.
- `scripts/build.sh`: needs JDK 17 and Android build-tools 34 + platform 35 (override with `ANDROID_SDK`, `BUILD_TOOLS`, `ANDROID_JAR`). Writes `build/photo-frame-widgets.apk`.
- Device work (`adb install`, screenshots, grants) is in `docs/operations.md`. adb needs to run outside the agent sandbox, and the frame IP changes at every reboot: try the last known address, then the next few after it, then ask the owner (if none is known, ask).

## Layout
- `app/src/com/botter/frame/`: `ClockService` (starts everything), `WeatherOverlay` + `WeatherIcon`, `PhotoCaption` + `CaptionLogic` (pure), `Placement` (pure, puts the weather next to the clock), `BootReceiver`, `KeepAlive`, `Halo` (the text shadow they share).
- `tests/`: plain-JVM `CaptionLogicTest`, `PlacementTest` and `ArchitectureTest` (no framework).
- `docs/`: `frame.md` (the device), `operations.md` (ship, grants, undo), `widgets/` (one page per overlay), `gotchas.md`, `decisions/`, `roadmap-telegram.md`.
- `tools/`: helper scripts that are not part of the app (`exifscan.py`).

## Rules
Every rule is either `E:` (a test fails CI when it breaks) or ends with `(until YYYY-MM-DD)`: by that date, test it or delete it.
- E: `CaptionLogic` imports nothing from `android.*`. Why: it is tested on the JVM with no device. Test: `ArchitectureTest.captionLogicIsPure`.
- E: the caption window has a fixed width, never `WRAP_CONTENT`. Why: on Android 6 it keeps the previous photo's width and cuts the city. Test: `ArchitectureTest.captionWindowHasFixedWidth`.
- E: the weather window has a fixed width, never `WRAP_CONTENT`. Why: on Android 6 it keeps the previous text's width and breaks its place next to the clock. Test: `ArchitectureTest.weatherWindowHasFixedWidth`.
- E: the caption chip is hidden with `INVISIBLE`, never `GONE`. Why: on Android 6 the collapsed window is not repainted and the old caption stays. Test: `ArchitectureTest.captionChipIsNeverGone`.
- E: `BootReceiver` and `KeepAlive` are `exported=false`. Why: other apps on the frame could start or stop the overlays. Test: `ArchitectureTest.onlyClockServiceIsExported`.
- Every `WindowManager.addView` is wrapped in try/catch with a retry. Why: at boot the window may not be ready and an uncaught exception kills the clock and weather too. (until 2027-03-31)
- Network and EXIF work never run on the main thread, and failures never throw out of a timer. Why: the three overlays share one process; one crash takes all down. (until 2027-03-31)
- Nothing secret or personal in the repo (no bot token, no keystore, no APK, no chat or user ids, no home location: it is the build variables `FRAME_LAT`/`FRAME_LON`, no personal email in commits). Why: the repo is public. `.gitignore` covers files; the rest is review. (until 2027-03-31)
- Code, comments and docs are in English. The strings the frame shows to the family (Spanish month names, "Lluvia", "Mín") stay Spanish on purpose. Why: the owner asked for English repo, Spanish display. (until 2027-03-31)
- Never turn a red test green by loosening the assertion or skipping the test. (standing rule, not testable)

## Risk tiers
| Tier | Examples | Review before merge |
|---|---|---|
| Low | Docs, a size constant such as `TIME_SP`, a test-only change | Independent reviewer report (a short one is fine) |
| Medium | A change inside one overlay, a new icon, a layout fix | Reviewer report checked against the criteria; install on the frame and look at a screenshot |
| High | Manifest permissions, anything that sends data out, boot path, a new overlay, >400 lines | Reviewer report + the human reads the diff; test a real reboot on the frame |

Product decisions go in `docs/decisions/NNN-<topic>.md` (copy `000-template.md`).

## Boundaries
- Do not touch the factory app `com.zeasn.frame` or the factory test apps on the frame; the app only draws on top of them.
- Do not read, print or store the Telegram bot token if it is ever added (`docs/roadmap-telegram.md`).
- No settings screen and no touch configuration unless asked: tuning knobs are constants in code.
- No new dependencies without asking.
- Always give the user the undo for any change made to the frame (`docs/operations.md`).
