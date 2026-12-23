# Photo caption overlay

A chip at the top right with the city and the date of the photo that is on screen. Two lines: pin + city (35 sp), then how long ago it was taken (35 sp, regular weight; bold when there is no city). No box behind: a halo on the text (`docs/decisions/006-text-halo-no-boxes.md`). Kept modest: the photo is the protagonist, but it must be readable from across the room.

## Where
- `PhotoCaption.java`: the overlay, the log reader, EXIF, the city lookup and its cache, retries.
- `CaptionLogic.java`: pure functions (log-line regex, date format, relative date, city pick, cache key). Covered by `tests/com/botter/frame/CaptionLogicTest.java`.
- `ClockService.showCaption()` starts it next to the weather overlay; `onDestroy` hides it.

## What it shows
| Photo has | Chip |
|---|---|
| GPS and date | pin + city, date below: `Alcalá de los Gazules` / `Hace 3 años · mayo` |
| Date only | the date alone, one line, no pin |
| Neither | no chip at all (view `INVISIBLE`, not `GONE`: a collapsed `wrap_content` window is not repainted on Android 6 and the old caption stayed) |
The second line, seen from today: `Hace 3 años · mayo`; `Hoy hace 1 año` on the anniversary; `En agosto` for this year; `Hoy`. Years are calendar years: a 2023 photo seen in 2026 is `Hace 3 años`. The plain date (`7 may 2023`, Spanish month) is shown while the frame clock is not set (before 2026) or for a photo dated in the future. The text is computed when the photo appears. Only the city is used: no museum or street names.

## How it works
1. The factory app logs one line per photo change (tag `frame-aml`, twice per photo, see `docs/frame.md`). The app runs `logcat -v brief frame-aml:D *:S` in a thread, with a 300 ms debounce; the same id twice is a no-op. This needs the `READ_LOGS` grant.
2. On a new photo, a worker reads EXIF with `android.media.ExifInterface`: `DateTimeOriginal`, else `DateTime`; GPS through `getLatLong`. Videos have no EXIF. This needs the `READ_EXTERNAL_STORAGE` grant (targetSdk 23 means a runtime permission).
3. City lookup: OpenStreetMap Nominatim reverse geocoding (zoom 10, Spanish names). Only the coordinates rounded to 2 decimals are sent (about 1 km), at most one request per 1.1 s, user agent `photo-frame-widgets/1.0`. The city is the first non-empty of `city`, `town`, `village`, `municipality`.
4. Cache: `SharedPreferences` `caption_geo`, key = the rounded `lat,lon`. An empty string is cached too, meaning "answered, no city here" (open sea), so it is not asked again.
5. Failure (offline, the wrong boot date breaking TLS): the date shows alone, and the lookup is retried every 30 s while that photo is still on screen.

## Layout: the rule that cost a bug
On Android 6 the nested `wrap_content` views of a `wrap_content` overlay window kept the text width of the **previous** photo, so a longer city was always cut ("Alcalá…"). The fix, enforced by `ArchitectureTest.captionWindowHasFixedWidth`:
- The overlay window is a fixed 520 dp wide, transparent and not touchable (`MAX_W`). The chip grows inside it.
- `setChip()` gives explicit widths, computed with `Paint.measureText`, to the city, the date, the first row and the chip.
- Never go back to `wrap_content` for these widths.
Cities longer than the window end with an ellipsis. `Alcalá de los Gazules` fits whole. The chip is top right and the weather panel is top left, so they do not collide at the current sizes.

## Values
| What | Value | Constant |
|---|---|---|
| Text | city 35 sp, date 35 sp, pin 39 dp | `CITY_SP`, `DATE_SP`, `PIN_DP` |
| Text color | white; second line regular under a city, bold alone | in `build()` and `setChip()` |
| Padding | left 12, right 16, vertical 9 dp; gap 7 dp | `PAD_L`, `PAD_R`, `PAD_V`, `GAP` |
| Chip | No background; halo from `Halo.java`; pin color `#FF7043` drawn with `Path` | in `build()` |
| Window | 16 dp margin, 520 dp wide | `MARGIN`, `MAX_W` |
| Timing | debounce 300 ms, retry 30 s, 1.1 s between Nominatim calls | `DEBOUNCE_MS`, `RETRY_MS`, `MIN_GAP_MS` |

## Frame permissions
Needs the two `pm grant` lines of `docs/operations.md`. After an uninstall they are lost and the chip silently never shows.

## Design history
The first design was a bottom-left chip on one line (`Sevilla · 21 oct 2023`). The owner then moved it to the top right on two lines, and twice asked for smaller text (20 sp / 17 sp). On 2026-12-23 that was too small to read, so it went to 26 sp / 22 sp and then to 32 sp / 27 sp. It then moved to 30 sp for both lines, with a brighter date (95% with a city, opaque alone; before, 85% and 95%). Without the boxes the text covers less of the photo, so all three overlays grew 15% (35 sp here). The final sizes are the table above. Decision record: `docs/decisions/003-caption-top-right-two-lines.md`.

## Open items
| Item | State |
|---|---|
| Reboot test of the chip | Pending: do it with the procedure in `docs/operations.md` |
| "No data = no chip" re-check after the layout rewrite | Checked on the frame on 2026-12-23 with a simulated photo without EXIF: with `GONE` the old caption stayed, with `INVISIBLE` it cleared |
| The chip keeps the last logged photo while the factory app shows the clock face | Accepted: the log has no "photo mode" signal |
| Photos with a wrong date (for example the download date) | Not measured |
| Minors from the review, not fixed | Logcat process race in `hide()`; the executor is never shut down; one worker serves both EXIF and network; no backoff on HTTP 429/5xx; the offline and TLS retry path was never exercised on the frame |
| Width fitting lives in an Android class | Moving the fit decision into `CaptionLogic` with an injected measure function would make it testable |
| `captionWindowHasFixedWidth` is a line scan | It reads only the line after `new WindowManager.LayoutParams(`: a one-line constructor gives a false fail, and a width held in a constant set to `WRAP_CONTENT` gives a false pass. Tighten it if the code is reshaped |
| Halo and relative date on the frame | Checked on 2026-12-23: city + date, date only, long city, photo change. `Hoy hace 1 año` and `En agosto` are covered by tests only |
| A simulated photo can seem to show no text | The factory changes photo about every 20 s: a real line right after the injected one wins, and an undated photo shows nothing. Confirmed in the log on 2026-12-23 |
