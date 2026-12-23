package com.botter.frame;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.TextClock;
import android.widget.TextView;

// The legibility of every overlay over the photo, with no box behind: each glyph is drawn several times with a
// different shadow (soft glow, drop, tight dark edge). Android allows one shadow per paint, hence the passes.
final class Halo {
    private static final float[] RADIUS = {8, 4, 2}, DY = {0, 2, 0}; // dp
    private static final int[] COLOR = {0xBF000000, 0xCC000000, 0xF2000000};
    static final int PASSES = 3;
    private static final float REACH = 10; // dp the widest pass can reach outside the glyph

    static void apply(Paint p, int pass, float density) {
        p.setShadowLayer(RADIUS[pass] * density, 0, DY[pass] * density, COLOR[pass]);
    }

    // TextView reads its own shadow fields to size the clip, so declare the widest reach there.
    private static void reserve(TextView v) {
        v.setShadowLayer(REACH * v.getResources().getDisplayMetrics().density, 0, 0, COLOR[0]);
    }

    static class Text extends TextView {
        Text(Context c) {
            super(c);
            reserve(this);
        }

        @Override
        protected void onDraw(Canvas cv) {
            try {
                float d = getResources().getDisplayMetrics().density;
                for (int i = 0; i < PASSES; i++) {
                    Halo.apply(getPaint(), i, d); // on the paint, not the view: no invalidate loop
                    super.onDraw(cv);
                }
            } catch (Throwable ignored) { // a drawing bug must not take the three overlays down
            }
        }
    }

    static class Clock extends TextClock {
        Clock(Context c) {
            super(c);
            reserve(this);
        }

        @Override
        protected void onDraw(Canvas cv) {
            try {
                float d = getResources().getDisplayMetrics().density;
                for (int i = 0; i < PASSES; i++) {
                    Halo.apply(getPaint(), i, d);
                    super.onDraw(cv);
                }
            } catch (Throwable ignored) {
            }
        }
    }
}
