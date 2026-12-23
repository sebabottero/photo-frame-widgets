# 003 · Photo caption: top right, two lines, small

Date: 2026-12-23 · Status: accepted (supersedes the first design, a bottom-left one-line chip)

## Context
The first design was a chip at the bottom left: `pin Sevilla · 21 oct 2023`. With a width budget of about 330 px between the left margin and the clock, long cities were always cut.

## Decision
A two-line chip at the top right: pin + city (20 sp) above the date (17 sp, dimmer). A fixed-width transparent window of 520 dp (see 004). Text size was reduced twice at the owner's request: the caption must not have protagonism.

## Why
Two lines give the city the full 520 dp. The top right was free (weather is top left, clock bottom right).

## Alternatives considered
- Bottom left, one line: not enough width, the city was cut.
- Larger text: the owner asked twice for smaller.
- POI names, quotes or sentences: out of scope by the owner's decision (city only).

## Consequences
With neither date nor city the chip is not shown. A date-only photo shows one line without the pin.
