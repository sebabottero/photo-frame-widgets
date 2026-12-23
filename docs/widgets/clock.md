# Clock overlay

A big, high-contrast `HH:mm` at the bottom right of the photo slideshow. Time only: the date was removed on purpose, the caption shows the photo's date instead.

## Where
`app/src/com/botter/frame/ClockService.java`. This class is also the entry point of the whole app: it creates the weather overlay and the caption, and `BootReceiver` and `KeepAlive` start it.

## Values
| What | Value | Constant |
|---|---|---|
| Time size | 145 sp | `ClockService.TIME_SP` |
| Margin to screen edge | 16 dp | `ClockService.MARGIN` |
| Panel background | 30% black `0x4D000000`, corner radius 36 dp | in `add()` |
| Panel padding | 12 dp horizontal, 6 dp vertical | in `add()` |
| Font | Inter bold (bundled `app/assets/inter.ttf`, bold is synthesized), 8 dp soft shadow | in `add()` |

The weather panel shares the background and shadow so the overlays look like one family.

## How it behaves
- `addView` is wrapped in try/catch and retried 12 times, every 5 s. `view` is set only after `addView` succeeded, so a later start can retry. Reason: at boot the overlay permission may not be applied yet, and an uncaught `BadTokenException` would kill the process (clock and weather together).
- The window is not touchable and not focusable, so the factory app keeps receiving touches.
- The service is `exported=true` only so that `adb shell am startservice` works. It is `START_STICKY`.
- Survives a reboot: `BootReceiver` (BOOT_COMPLETED, TIME_SET, CONNECTIVITY_CHANGE, USER_PRESENT) and the `KeepAlive` notification listener both start it. Verified twice on the frame.

## Known cosmetic items
- About 30 px of empty space above the digits (Inter's line height). A negative top margin on the time would remove it; not requested yet.
- With the date gone the panel is small, and on dark photos the 30% background is barely visible. The owner has not complained.
