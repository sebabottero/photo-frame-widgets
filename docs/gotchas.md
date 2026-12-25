# Gotchas and learnings

Facts that cost time. Each line says what happened and what to do.

## The frame
- **Wrong date at boot.** The EPT-105 boots with the date 2023-02-03, so TLS fails ("certificate not valid until") until the clock jumps. Do not read it as a network failure: retry every ~30 s until the first success. The weather and the caption both do.
- **The IP changes at every reboot.** It has been seen going up by one each time: try the last known address, then the next few after it, then ask the owner (if none is known, ask); port 5555.
- **Permissions are lost on uninstall.** After `adb uninstall`, re-run the one-time setup in `operations.md`. Without `READ_LOGS` and `READ_EXTERNAL_STORAGE` the caption fails silently.
- **targetSdk is 23.** On Android 6 that makes `READ_EXTERNAL_STORAGE` a runtime permission: installing does not grant it, `pm grant` does.
- **No zipalign.** It failed on the archive the build produces; the APK installs fine without it.

## Android 6 layout
- **`wrap_content` keeps the old text width.** Nested `wrap_content` views inside a `wrap_content` overlay window keep the width of the previous text when the text changes. Use a fixed-width window and explicit widths from `Paint.measureText`. This is enforced by an architecture test.
- **A `GONE` chip stays painted.** In a `wrap_content` overlay window, `GONE` collapses the window and Android 6 does not repaint it, so the previous photo's caption stayed on screen. Hide the chip with `INVISIBLE`. This is enforced by an architecture test.
- **Process-wide crashes.** The three overlays live in one process. An uncaught exception in any timer, `addView` or `onDraw` takes all three down. Our working hypothesis (from AOSP, not verified on the device): two crashes within about a minute make Android mark the process "bad" and refuse broadcasts to it. Wrap each risky path.

## Testing on the frame
- **Simulate a photo change** without waiting: `adb shell log -t frame-aml '<the factory start line>'` (exact line in `operations.md`). Screenshot 1.5-3 s later; the factory slideshow can replace the photo within seconds, so repeat if the chip belongs to another photo.
- **Screenshots contain family photos.** Keep them out of the repo and delete them when done.

## Tooling
- **Antivirus deletes APKs with a dex.** On the author's Mac it removed any APK containing a dex file; the build folder needs an exclusion.
- **`apksigner` fails once in a while** with `Operation not permitted`. Run the build again.
- **Local port binding.** adb over the network does not work inside sandboxes that block binding local ports.
- **Android SDK paths.** `scripts/build.sh` defaults to the Homebrew command-line-tools layout; set `ANDROID_SDK`, `BUILD_TOOLS`, `ANDROID_JAR` elsewhere.

## Working preferences (owner)
- Overlay text is unobtrusive but must be readable from across the room: the owner first asked twice for smaller caption text, then found it too small and asked for larger (now 35/35 sp, after all three overlays grew 15%). Do not change the sizes without asking.
- No settings screen and no touch configuration: constants in code.
