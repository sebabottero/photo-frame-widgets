# 005 · City lookup with Nominatim, coordinates rounded and cached

Date: 2026-12-22 · Status: accepted

## Context
Photos carry GPS, not place names. The owner accepted "city is fine" after being told coordinates leave the frame.

## Decision
Reverse geocode with OpenStreetMap Nominatim (free, no key). Send only coordinates rounded to 2 decimals, at most one request per 1.1 s, with a generic user agent. Cache the answer per rounded coordinate on the frame, including "no city here".

## Why
Free tools only (owner's rule), one request per place instead of per showing, and about 1 km of precision is enough for a city name and is all that is sent.

## Alternatives considered
- A paid geocoding API: not allowed (free tools only).
- Showing only the date: loses the place, which is the point of the feature.

## Consequences
If Nominatim blocks the user agent, the app retries every 30 s per current photo with no backoff (open item, `docs/widgets/caption.md`).
