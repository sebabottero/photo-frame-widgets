# 004 · Fixed-width overlay window for the caption

Date: 2026-12-23 · Status: accepted

## Context
The city was always cut ("Alcalá…"), even when there was room. The cause was not the width budget: on Android 6 the nested `wrap_content` views of a `wrap_content` overlay window kept the text width of the previous photo.

## Decision
The overlay window is a fixed 520 dp wide, transparent and not touchable. `setChip()` sets explicit widths for the city, the date, the first row and the chip, all from `Paint.measureText`. `ArchitectureTest.captionWindowHasFixedWidth` fails if the window width becomes `WRAP_CONTENT` again.

## Why
It removes the dependence on Android 6's measure pass, which could not be trusted when the text changes.

## Alternatives considered
- None recorded: the fix was found by root-causing the bug, not by comparing options. (Add any you try later.)

## Consequences
The window covers a 520 dp strip at the top right but passes touches through. Do not go back to `wrap_content`.
