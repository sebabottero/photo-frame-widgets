# 006 · No boxes behind the overlays: a halo on the text, and relative dates

Date: 2026-12-23 · Status: accepted (updates 003: same position and sizes, different look and second line)

## Context
The three overlays sat on a 30% black box. On bright photos white text on that box is about 2:1 contrast, and a date such as `7 may 2023` says little at a glance.

## Decision
- No background boxes. Every glyph and icon gets the same halo (`Halo.java`): soft glow, drop shadow and a tight dark edge.
- The caption's second line says how long ago: `Hace 3 años · mayo`, `Hoy hace 1 año`, `En agosto` (this year only), `Hoy`. Years are calendar years, so year and month identify the photo. It is regular weight under a city, bold when alone. Text sizes did not change.
- While the frame clock is not set (year before 2026) or the photo is dated in the future, the plain date is shown.
- The rain warning reads `Lluvia a las 18`, in regular weight as the second line.

## Why
The owner does not want darker boxes; legibility on light photos has to come from the text itself.

## Alternatives considered
- Darker boxes: better contrast, rejected by the owner.
- Black outline on each letter: sharper on white, the owner chose the softer halo.
- Dark or light text depending on the photo: fails on busy or mid-grey areas.

## Consequences
On a plain white area the halo is softer to read than an outline would be. Each text is drawn three times.
