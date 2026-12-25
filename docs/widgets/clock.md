# Clock overlay

A big, high-contrast `HH:mm` at the bottom right of the photo slideshow. Time only: the date was removed on purpose, the caption shows the photo's date instead.

## Where
`app/src/com/botter/frame/ClockService.java`. This class is also the entry point of the whole app: it creates the weather overlay and the caption, and `BootReceiver` and `KeepAlive` start it.

## Values
| What | Value | Constant |
|---|---|---|
| Time size | 167 sp | `ClockService.TIME_SP` |
| Margin to screen edge | 16 dp | `ClockService.MARGIN` |
| Background | none; halo behind the digits | `Halo.java` |
| Panel padding | 12 dp horizontal, 6 dp vertical | `PAD_X`, `PAD_Y` |
| Visible gap to the weather | 55 dp | `WEATHER_GAP` |
| Font | Inter bold (bundled `app/assets/inter.ttf`, bold is synthesized) | in `add()` |
| Width | set from the current time text (the digits are proportional); the weather moves with it | `showWeather()` |

All three overlays share the halo (`Halo.java`) so they look like one family.

## How it behaves
- `addView` is wrapped in try/catch and retried 12 times, every 5 s. `view` is set only after `addView` succeeded, so a later start can retry. Reason: at boot the overlay permission may not be applied yet, and an uncaught `BadTokenException` would kill the process (clock and weather together).
- The window is not touchable and not focusable, so the factory app keeps receiving touches.
- The service is `exported=true` only so that `adb shell am startservice` works. It is `START_STICKY`.
- Survives a reboot: `BootReceiver` (BOOT_COMPLETED, TIME_SET, CONNECTIVITY_CHANGE, USER_PRESENT) and the `KeepAlive` notification listener both start it. Verified twice on the frame.

## Known cosmetic items
- About 40 px of empty space above the digits (Inter's line height). A negative top margin on the time would remove it; not requested yet.
