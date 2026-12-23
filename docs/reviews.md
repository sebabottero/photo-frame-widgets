# Independent reviews

Two read-only reviews were done by a reviewer that did not write the code. Both were made before this repo existed, so they carry no commit id. The original reports are in the author's notes, not here; this is the useful part.

## Clock and weather (static review, before the fixes)
Verdict then: fix first. Status now:
| Finding | Status |
|---|---|
| HIGH: unguarded `addView` in `ClockService`, and `view` set before it succeeded | Fixed: try/catch, 12 retries every 5 s, `view` set only after success |
| MED: weather stale check only ran in the failure path; a hung fetch froze the old data | Fixed: one 30 s `tick()` on `elapsedRealtime`, 40 s fetch deadline |
| LOW: unguarded `WeatherIcon.onDraw` | Fixed: wrapped in try/catch |
| LOW: `BootReceiver` and `KeepAlive` exported | Fixed: `exported=false`, now an architecture test |
| LOW: `ClockService.onDestroy` `removeView` unguarded | Fixed: wrapped in try/catch |
| LOW: weather waits up to 5 min after TIME_SET or connectivity back | Open (the tick retries every 30 s until the first success) |
| Real reboot never evidenced at review time | Done twice since: clock and weather return alone |

## Photo caption (before the final design)
Verdict then: needs changes. Majors, all fixed:
- The chip could stay absent for good after a boot-time build failure (`running` stayed true): a failed build now resets it.
- City truncation too aggressive: fixed by the fixed-width window and explicit widths (`docs/widgets/caption.md`).
- Undo not documented: now in `docs/operations.md`.

Minors deferred, still open: logcat process race in `hide()`, executor never shut down, one worker for EXIF and network, no backoff on HTTP 429/5xx, the chip keeps the last photo's caption when the factory app leaves photo mode, `caption.show()` shares a try/catch with the clock's `add()`, width fitting not unit-tested, `formatDate` accepts impossible dates.

## How to review next time
Give the reviewer `AGENTS.md`, the criteria of the change, and the diff; ask for a verdict, then findings by severity. Put the report path in the PR template.
