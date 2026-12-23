# 001 · Build with plain javac, no Gradle

Date: 2026-12-23 (recorded when the project became a repo; the choice predates it) · Status: accepted

## Context
The app is about 1000 lines of Java for one device, with no libraries. The author builds on a Mac with the Android command-line tools only.

## Decision
`scripts/build.sh` runs `javac`, `d8`, `aapt2` and `apksigner` directly. Logic tests and architecture rules run on a plain JDK (`scripts/test.sh`).

## Why
- No Gradle, Android Studio or dependency downloads: the build is one readable script and takes seconds.
- Tests need no Android SDK, so CI can run them.

## Alternatives considered
- Gradle: more tooling than a one-module, no-library app needs. Revisit if a library or a second module appears.

## Consequences
No zipalign (it failed on the produced archive), a Python zip step appends `classes.dex` and the font, and CI cannot build the APK without the SDK. The build is verified locally by `scripts/verify.sh`.
