# 007 · Weather next to the clock

Date: 2026-12-25 · Status: accepted

## Context
The weather was at the top left and the clock at the bottom right.

## Decision
The weather sits at the bottom, just left of the clock: about 55 px of visible gap, centred on the clock digits. It follows the clock's width, which changes with the time because the digits are proportional.

## Why
Clock and weather read as one group.

## Alternatives considered
- Tabular figures, so the clock keeps one width: they changed the glyphs, rejected by the owner.

## Consequences
The position is computed from the current time text, at start and on every change (`Placement.weatherWindow`, covered by `PlacementTest`). Details in `../widgets/weather.md`.
