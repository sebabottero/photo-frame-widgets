package com.botter.frame;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

// File-scan guardrails (plain JVM, no framework). Each check enforces one "E:" rule of AGENTS.md
// (the weather window check is not listed there yet).
// Run from the repo root (scripts/test.sh does). Exit 1 and name the rule, the reason and file:line on a violation.
public class ArchitectureTest {
    static final Path SRC = Paths.get("app/src/com/botter/frame");
    static final Path MANIFEST = Paths.get("app/AndroidManifest.xml");
    static int failures;

    static List<String> lines(Path p) throws IOException {
        if (!Files.isRegularFile(p)) { // a moved folder must never turn a check into a silent pass
            System.out.println("FAIL missing file " + p + " (run from the repo root)");
            System.exit(1);
        }
        return Files.readAllLines(p, StandardCharsets.UTF_8);
    }

    static void report(String rule, String why, String fix, List<String> found) {
        if (found.isEmpty()) { System.out.println("ok   " + rule); return; }
        failures++;
        System.out.println("FAIL " + rule + "\n  Why: " + why + "\n  Fix: " + fix);
        for (String f : found) System.out.println("  " + f);
    }

    // E: CaptionLogic stays free of android.* imports.
    static void captionLogicIsPure() throws IOException {
        Path f = SRC.resolve("CaptionLogic.java");
        List<String> found = new ArrayList<>();
        List<String> ls = lines(f);
        for (int i = 0; i < ls.size(); i++) {
            if (ls.get(i).trim().startsWith("import android.")) found.add(f + ":" + (i + 1) + ": " + ls.get(i).trim());
        }
        report("CaptionLogic is pure (no android.* imports)",
                "it runs in plain JVM tests on the Mac, with no device or SDK",
                "move the Android-dependent code into PhotoCaption and pass plain values to CaptionLogic", found);
    }

    // E: the caption window has a fixed width.
    static void captionWindowHasFixedWidth() throws IOException {
        windowHasFixedWidth("PhotoCaption.java", "Caption",
                "on Android 6 a wrap_content window keeps the previous photo's text width and cuts the city",
                "use a fixed dp width (MAX_W) and set explicit widths from Paint.measureText in setChip()");
    }

    static void weatherWindowHasFixedWidth() throws IOException {
        windowHasFixedWidth("WeatherOverlay.java", "Weather",
                "on Android 6 a wrap_content window keeps the previous text width, and it would break the place next to the clock",
                "use a fixed dp width (WIN_W) and set explicit widths from Paint.measureText in apply()");
    }

    static void windowHasFixedWidth(String file, String overlay, String why, String fix) throws IOException {
        Path f = SRC.resolve(file);
        List<String> ls = lines(f);
        List<String> found = new ArrayList<>();
        boolean seen = false;
        for (int i = 0; i < ls.size(); i++) {
            if (!ls.get(i).contains("new WindowManager.LayoutParams(")) continue;
            seen = true;
            String width = ls.get(i + 1);
            if (width.contains("WRAP_CONTENT") || width.trim().startsWith("-2")) found.add(f + ":" + (i + 2) + ": " + width.trim());
        }
        if (!seen) found.add(f + ": no 'new WindowManager.LayoutParams(' found, the check cannot see the window");
        report(overlay + " overlay window has a fixed width (not WRAP_CONTENT)", why, fix, found);
    }

    // E: the caption chip is hidden with INVISIBLE, never GONE.
    static void captionChipIsNeverGone() throws IOException {
        Path f = SRC.resolve("PhotoCaption.java");
        List<String> ls = lines(f);
        List<String> found = new ArrayList<>();
        boolean seen = false;
        for (int i = 0; i < ls.size(); i++) {
            if (!ls.get(i).contains("chip.setVisibility(")) continue;
            seen = true;
            if (ls.get(i).contains("GONE")) found.add(f + ":" + (i + 1) + ": " + ls.get(i).trim());
        }
        if (!seen) found.add(f + ": no 'chip.setVisibility(' found, the check cannot see the chip");
        report("Caption chip is never GONE",
                "on Android 6 the collapsed window is not repainted and the previous photo's caption stays on screen",
                "hide the chip with View.INVISIBLE", found);
    }

    // E: only ClockService is exported.
    static void onlyClockServiceIsExported() throws IOException {
        List<String> ls = lines(MANIFEST);
        List<String> found = new ArrayList<>();
        String[] mustBePrivate = {".BootReceiver", ".KeepAlive"};
        for (String name : mustBePrivate) {
            boolean ok = false, seen = false;
            for (int i = 0; i < ls.size(); i++) {
                if (!ls.get(i).contains("android:name=\"" + name + "\"")) continue;
                seen = true;
                // the exported flag sits on the same line or the next one
                String joined = ls.get(i) + (i + 1 < ls.size() ? ls.get(i + 1) : "");
                ok = joined.contains("android:exported=\"false\"");
            }
            if (!seen) found.add(MANIFEST + ": " + name + " not declared, the check cannot see it");
            else if (!ok) found.add(MANIFEST + ": " + name + " is not android:exported=\"false\"");
        }
        report("BootReceiver and KeepAlive are exported=false",
                "any other app on the frame could otherwise start or stop the overlays",
                "set android:exported=\"false\"; only ClockService stays exported so adb can run am startservice", found);
    }

    public static void main(String[] args) throws IOException {
        captionLogicIsPure();
        captionWindowHasFixedWidth();
        weatherWindowHasFixedWidth();
        captionChipIsNeverGone();
        onlyClockServiceIsExported();
        if (failures > 0) System.exit(1);
        System.out.println("OK architecture checks");
    }
}
