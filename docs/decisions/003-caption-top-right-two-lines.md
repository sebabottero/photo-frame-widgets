# 003 · Photo caption: top right, two lines

Date: 2026-12-23 · Status: accepted (supersedes the first design, a bottom-left one-line chip)

## Context
The first design was a chip at the bottom left: `pin Sevilla · 21 oct 2023`. With a width budget of about 330 px between the left margin and the clock, long cities were always cut.

## Decision
A two-line chip at the top right: pin + city (35 sp) above the date (35 sp, 95% white; opaque when alone). A fixed-width transparent window of 520 dp (see 004). Text size history: first 20 sp / 17 sp (the owner asked twice for less protagonism), then 26 sp / 22 sp, then 32 sp / 27 sp on 2026-12-23 because the earlier sizes were still too small to read from across the room. Later the same day: 30 sp for both lines, with a brighter date. With the boxes gone, all three overlays grew 15%: 35 sp.

## Why
Two lines give the city the full 520 dp. The top right was free (at the time the weather was top left and the clock bottom right; the weather has since moved, see 007).

## Alternatives considered
- Bottom left, one line: not enough width, the city was cut.
- Smaller text (20 sp / 17 sp, then 26 sp / 22 sp): rejected on 2026-12-23, too hard to read.
- POI names, quotes or sentences: out of scope by the owner's decision (city only).

## Consequences
With neither date nor city the chip is not shown. A date-only photo shows one line without the pin.
