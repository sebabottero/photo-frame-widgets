package com.botter.frame;

// Pure arithmetic (px) that puts the weather next to the clock. Both windows use gravity BOTTOM | RIGHT,
// so x counts from the right screen edge and y from the bottom one.
final class Placement {
    // Returns {x, y} of the weather window.
    // x: `gap` px from the clock ink, clockInkLeft px inside its text box, to the end of the weather text box
    // (the window keeps windowPadRight px for the halo). The caller still subtracts trailingBearing().
    // y: the window centre lands on the centre of the digit ink. inkTop / inkBottom are glyph bounds relative to
    // the baseline (negative = above it); descent is the clock font's, which lifts the baseline off the box bottom.
    static int[] weatherWindow(int margin, int clockPadX, int clockPadY, float clockTextW, int descent,
            int inkTop, int inkBottom, int gap, int windowH, int windowPadRight, int clockInkLeft) {
        int x = margin + clockPadX + (int) Math.ceil(clockTextW) - clockInkLeft + gap - windowPadRight;
        float digitCentre = margin + clockPadY + descent - (inkTop + inkBottom) / 2f;
        return new int[]{x, Math.round(digitCentre - windowH / 2f)};
    }

    // Empty px between a glyph's ink and the end of its advance; it would widen the visible gap.
    static int trailingBearing(float advance, int inkRight) {
        return Math.max(0, (int) (advance - inkRight));
    }

    // With the warning line, the block has more empty space above the temperature digits (ascent - digit height)
    // than below the warning (its descent), so centred layout boxes leave the ink low. This bottom padding
    // evens them out. tempAscent and tempInkTop are negative (above the baseline).
    static int inkPadBottom(int tempAscent, int tempInkTop, int warnDescent) {
        return Math.max(0, tempInkTop - tempAscent - warnDescent);
    }
}
