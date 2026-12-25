#!/bin/bash
# Plain-JVM checks: architecture rules first, then logic tests. Needs only a JDK (no Android SDK), so CI can run it.
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@17}"
[ -x "$JAVA_HOME/bin/javac" ] || JAVA_HOME="" # CI: use the javac on PATH
JAVAC="${JAVA_HOME:+$JAVA_HOME/bin/}javac"; JAVA="${JAVA_HOME:+$JAVA_HOME/bin/}java"
OUT=build/test-classes
rm -rf "$OUT"; mkdir -p "$OUT"
# Architecture first and compiled alone: a rule violation must fail as a rule, not as a compile error.
"$JAVAC" -d "$OUT" tests/com/botter/frame/ArchitectureTest.java
"$JAVA" -cp "$OUT" com.botter.frame.ArchitectureTest
# Only the pure-Java classes are compiled here; anything importing android.* is covered by ArchitectureTest.
"$JAVAC" -d "$OUT" app/src/com/botter/frame/CaptionLogic.java tests/com/botter/frame/CaptionLogicTest.java
"$JAVA" -cp "$OUT" com.botter.frame.CaptionLogicTest
"$JAVAC" -d "$OUT" app/src/com/botter/frame/Placement.java tests/com/botter/frame/PlacementTest.java
"$JAVA" -cp "$OUT" com.botter.frame.PlacementTest
