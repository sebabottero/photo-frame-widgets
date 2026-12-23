# 002 · No settings screen, tuning knobs are constants

Date: 2026-12-22 · Status: accepted

## Context
The frame has a poor touchscreen.

## Decision
No settings UI and no touch configuration. Sizes, margins, thresholds and the weather location are constants in code (`TIME_SP`, `CITY_SP`, `RAIN_PROB`, `LAT`, `LON` ...). The owner asked for it ("leave it unconfigured").

## Why
The owner chose it; the device is meant to run untouched.

## Alternatives considered
- Config file pushed with adb: only worth it for the Telegram ids (see `docs/roadmap-telegram.md`).

## Consequences
Every tweak is edit, `scripts/verify.sh`, `install -r` (`docs/operations.md`).
