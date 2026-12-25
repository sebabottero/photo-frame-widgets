# Weather overlay

A small panel at the bottom, just left of the clock: a drawn icon, the current temperature, and, only when it matters, a one-line warning.

## Code
`WeatherOverlay.java` (fetch, timers, layout) and `WeatherIcon.java` (the icons, drawn with `Canvas` and `Path`, no image assets, no emoji).

## Position
Bottom right window, fixed 250 x 170 dp. `ClockService.showWeather()` measures the current time text and `Placement.weatherWindow` (pure, covered by `PlacementTest`) returns the position. It runs at start and on every change of the time, so the weather follows the clock, whose width depends on its digits.
- Horizontal: 55 dp (`ClockService.WEATHER_GAP`) of visible gap between the "°" and the clock's first digit, measured from glyph bounds so the side bearings do not add to it.
- Vertical: centred on the clock digits. Content is right aligned, toward the clock.
- With a warning, `Placement.inkPadBottom` adds bottom padding so the visible ink, not the text boxes, stays centred.

The window never uses `wrap_content` (Android 6 keeps the previous text width); the temperature gets an explicit width from `Paint.measureText`. `ArchitectureTest.weatherWindowHasFixedWidth` checks the window.

## What it shows
- Icon: sun or moon (by day or night), partly cloudy, cloud, rain, storm, snow, fog. WMO weather codes map in `WeatherIcon.kindFor`: 0 clear, 1-2 partly cloudy, 3 cloud, 45/48 fog, 71-77 and 85-86 snow, 95+ storm, and every other code (drizzle, rain, freezing rain, showers) is rain.
- Temperature: current, in degrees C.
- Warning line, never two at once, rain wins over cold:
  - `Lluvia a las 18` (`a la 1`): precipitation probability of at least 50% (`RAIN_PROB`) in the next 12 hours, with the first hour that reaches it.
  - `Mín 4°`: no rain, and the 12-hour minimum is 5 C or lower (`COLD_MAX`).
- Icon colors: sun `#FFCA28`, moon `#FFE082`, rain drops `#4FC3F7`, bolt yellow, clouds grey `#C9D0D6` (white only in "partly cloudy"), snow and fog white. A cloud is one `Path` so there are no shadow seams.

## Values
| What | Value | Constant |
|---|---|---|
| Location | Build variables `FRAME_LAT`, `FRAME_LON` (env, or `location.local.env`, gitignored). Not in the repo | `Location.LAT`, `Location.LON` (generated) |
| Sizes | temperature 69 sp, warning 28 sp, icon 74 dp | `TEMP_SP`, `WARN_SP`, `ICON_DP` |
| Window | 250 x 170 dp, 10 dp right padding for the halo | `WIN_W`, `WIN_H`, `HALO_PAD` |
| Refresh | every 30 min; retry every 5 min after a failure | `REFRESH_MS`, `RETRY_MS` |
| Stale data | hidden when older than 90 min | `STALE_MS` |
| Timer | one 30 s `tick()` on `elapsedRealtime`; kills a fetch hung longer than 40 s | `TICK_MS`, `FETCH_DEADLINE_MS` |
| Data source | Open-Meteo forecast API, free, no key | `URL_STR` |

## How it behaves
- Hidden until the first successful fetch (the box starts `INVISIBLE`). After a failure the last data stays up to 90 minutes, then the box hides again.
- Until the first success it retries on every tick. The frame boots with the date 2023-02-03, so TLS fails until the clock jumps; expect the weather within about a minute after the date fix.
- The icon `onDraw` and the layout code are wrapped so that a weather bug can never take the clock down (same process).

## Review history
An independent review found the unguarded `addView`, the stale check living only in the failure path, and the unguarded `onDraw`. All were fixed; see [`../reviews.md`](../reviews.md).

## Open items
| Item | State |
|---|---|
| Night, storm, snow and fog icons on the real frame | Only seen in an HTML preview. Confirm when the weather changes |
| Warning cosmetics (`Lluvia a las 16` for an hour already begun, `a las 0` at midnight) | Not fixed, low |
| Refresh on TIME_SET and connectivity | Not done; the 30 s tick already retries until the first success |
| Trust store | Android 6 lacks the ISRG Root X1; works today. If Open-Meteo changes CA the fetch fails silently and the box hides after 90 min |
| Halo on the pin and on the storm, fog and sun icons | Their layer is only as big as the icon, so the outer glow may be cut; not seen on the frame yet |
| `a la 1` / `a las N`, and drawing errors in `Halo` | No test for the wording; errors are swallowed without a log |
