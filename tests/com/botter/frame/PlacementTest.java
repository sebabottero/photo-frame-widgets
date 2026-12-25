package com.botter.frame;

// Plain JVM test (no framework), run by scripts/test.sh. Exit 1 on the first failure.
// Numbers are roughly Inter on the frame: 167 px clock, 69 px temperature, 28 px warning.
public class PlacementTest {
    static int n;

    static void eq(int exp, int got, String what) {
        n++;
        if (exp != got) {
            System.out.println("FAIL " + what + ": expected <" + exp + "> got <" + got + ">");
            System.exit(1);
        }
    }

    public static void main(String[] a) {
        // margin 16, clock padding 12/6, text 479 wide with 9 px of empty space before its ink, descent 40, digits from -123 to 2, gap 30, window 170, pad 10
        int[] p = Placement.weatherWindow(16, 12, 6, 479f, 40, -123, 2, 55, 170, 10, 9);
        eq(543, p[0], "x: margin + clock padding + text - clock bearing + gap - window right padding");
        eq(38, p[1], "y: window centre on the digit centre (122.5 above the screen bottom)");
        eq(544, Placement.weatherWindow(16, 12, 6, 479.2f, 40, -123, 2, 55, 170, 10, 9)[0],
                "x: text width rounds up, as TextView measures it");
        eq(48, Placement.weatherWindow(16, 12, 6, 479f, 40, -123, 2, 55, 150, 10, 9)[1],
                "y: a shorter window keeps the same centre");

        // the weather follows the current time text: same visible gap whatever its width and first digit
        for (int[] time : new int[][]{{479, 9}, {425, 16}, {320, 16}}) { // {text width, leading bearing}
            int x = Placement.weatherWindow(16, 12, 6, time[0], 40, -123, 2, 55, 170, 10, time[1])[0];
            eq(55, (x + 10) - (16 + 12 + time[0] - time[1]), "visible gap, clock " + time[0] + " px wide");
        }

        // empty space between the last glyph's ink and the end of its advance ("°" at 69 px)
        eq(4, Placement.trailingBearing(31.6f, 27), "weather side bearing");
        eq(0, Placement.trailingBearing(31.6f, 33), "ink past the advance: no negative bearing");

        // bottom padding that centres the visible ink when the warning is the last line
        eq(9, Placement.inkPadBottom(-67, -51, 7), "space above the digits minus space under the warning");
        eq(0, Placement.inkPadBottom(-67, -51, 20), "never negative");

        System.out.println("OK " + n + " placement checks");
    }
}
