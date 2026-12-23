# Roadmap: family messages on the frame (not built)

Status: **planned, nothing implemented.** This is the agreed criteria for the next feature.

## Goal
Family members send text, photos and voice notes to a private Telegram group. The frame shows each message as a card **on top of** the slideshow, then goes back to the photos by itself. Touch exists but is poor.

## Scope
| In | Out |
|---|---|
| Telegram bot via `getUpdates` polling (`HttpURLConnection`, no new libraries) | WhatsApp in any form (no safe API) |
| Text and photo cards (phase 1); voice notes (phase 2) | Replying from the frame, video playback, gallery, admin UI, settings screen |
| One authorized chat id and a list of authorized user ids | Several groups or profiles, read receipts |
| Card buttons: previous, next, close; auto-close; an "unsupported file" card | Face recognition, AI summaries |
| Delete by adb; auto-delete after 7 days | The 3-day family trial (after phase 2 works) |
Do not touch: the factory apps, the clock and weather behaviour, the frame's Display settings.

## Phases
| Phase | Done when |
|---|---|
| 0 Probes | (a) a test screen with three buttons of 96 dp or more: 9 of 10 taps land on each; (b) the frame reaches `api.telegram.org` (`getMe` ok) despite Android 6 TLS; (c) a real Telegram voice note (OGG/Opus) plays through the speaker with `MediaPlayer`. If (c) fails, stop: phase 2 changes. |
| 1 Text + photo | A message from an authorized user shows as a card within 60 s, over the photo, with clock and weather visible. Auto-close after `CARD_SECONDS` (default 120). Prev/next/close work by touch. Unauthorized users and other chats are ignored: never shown, never stored. An unsupported type shows the "unsupported" card and later messages still arrive. Network down: the last content stays, no blank screen. After a reboot it comes back alone. |
| 2 Voice | Play/pause button of 176 px. Audio never starts by itself. It stops when the card closes. |

## Decisions already taken
Telegram, not WhatsApp. Cards go over the photos. No settings screen: constants in code; the authorized ids live in a small file pushed with adb. Visual direction: dark card `rgba(10,10,10,.86)`, radius 36, sender and time in the header, text 76 px, buttons 128 px high, a yellow progress bar for the auto-close.

## Privacy and security (hard rules)
- Never read, print, log or commit the bot token. The owner pushes it to the frame; the code reads it from app storage and copies it to private storage. It never goes in the APK, the source, logs or notes.
- Bot privacy mode must be disabled (`/setprivacy`) and the bot re-added to the group, or it will not see plain messages.
- Media only in the app's private folder, deleted after 7 days. Log no message text.
- Chat and user ids are personal data: keep them out of this repo.

## Technical notes to verify, not assume
- `getUpdates` with `offset`, persisted, to avoid reprocessing.
- Photos and voice: `getFile`, then the file URL on `api.telegram.org`. Voice is OGG/Opus. Pick the largest photo size that fits 800 px wide.
- The overlays do not take touch; the card needs its own touchable window with the same `SYSTEM_ALERT_WINDOW` permission, and it must not block touches to the photo app when closed.
- Android 6 has no modern TLS libraries: keep it simple, wrap `addView` in try/catch with retries like `ClockService`, and retry until the first success (the boot date problem in `gotchas.md`).
- Tests: parsing, the authorization filter, offset handling and expiry get pure-Java tests that run on the Mac.

## Open questions
1. How many authorized senders (the owner provides their ids)?
2. Photo card height: keep or shrink it so it does not reach the clock?
3. Do cards appear immediately, or wait for a tap on a small icon? (default: immediately)
