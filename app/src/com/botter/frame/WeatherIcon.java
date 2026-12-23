package com.botter.frame;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

// Flat white weather glyphs drawn on a 100x100 grid (no image files, same look as the text).
public class WeatherIcon extends View {
    static final int SUN = 0, PARTLY = 1, CLOUD = 2, RAIN = 3, STORM = 4, SNOW = 5, FOG = 6;

    private int kind = CLOUD;
    private boolean night;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    static final int C_SUN = 0xFFFFCA28, C_MOON = 0xFFFFE082, C_RAIN = 0xFF4FC3F7, C_BOLT = 0xFFFFD54F;
    static final int C_CLOUD_WHITE = Color.WHITE, C_CLOUD_GREY = 0xFFC9D0D6;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);

    public WeatherIcon(Context c) {
        super(c);
        setLayerType(LAYER_TYPE_SOFTWARE, null); // needed for shadow on canvas drawing
        fill.setColor(Color.WHITE);
        line.setColor(Color.WHITE);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
    }

    public void set(int kind, boolean night) {
        this.kind = kind;
        this.night = night;
        invalidate();
    }

    // Map an Open-Meteo / WMO weather code to a glyph.
    static int kindFor(int code) {
        if (code == 0) return SUN;
        if (code <= 2) return PARTLY;
        if (code == 3) return CLOUD;
        if (code == 45 || code == 48) return FOG;
        if (code >= 95) return STORM;
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return SNOW;
        return RAIN; // drizzle, rain, freezing rain, showers
    }

    @Override
    protected void onDraw(Canvas cv) {
        try {
            float d = getResources().getDisplayMetrics().density;
            for (int i = 0; i < Halo.PASSES; i++) { // same halo as the text
                Halo.apply(fill, i, d);
                Halo.apply(line, i, d);
                draw2(cv);
            }
        } catch (Throwable ignored) { // an icon bug must not take the clock down (same process)
        }
    }

    private void draw2(Canvas cv) {
        float s = Math.min(getWidth(), getHeight()) / 100f;
        cv.save();
        cv.scale(s, s);
        line.setStrokeWidth(6);
        switch (kind) {
            case SUN: body(cv, 50, 50, 1f); break;
            case PARTLY: body(cv, 36, 36, 0.7f); cloud(cv, 10, 8, C_CLOUD_WHITE); break;
            case CLOUD: cloud(cv, 0, 0, C_CLOUD_GREY); break;
            case RAIN:
                cloud(cv, 0, -12, C_CLOUD_GREY);
                line.setColor(C_RAIN);
                for (int i = 0; i < 3; i++) {
                    float x = 36 + i * 15;
                    cv.drawLine(x, 70, x - 6, 86, line);
                }
                line.setColor(Color.WHITE);
                break;
            case STORM:
                cloud(cv, 0, -12, C_CLOUD_GREY);
                Path b = new Path();
                b.moveTo(54, 62); b.lineTo(40, 82); b.lineTo(50, 82);
                b.lineTo(44, 98); b.lineTo(66, 74); b.lineTo(55, 74); b.close();
                int old = fill.getColor();
                fill.setColor(C_BOLT);
                cv.drawPath(b, fill);
                fill.setColor(old);
                break;
            case SNOW:
                cloud(cv, 0, -12, C_CLOUD_GREY);
                for (int i = 0; i < 3; i++) cv.drawCircle(36 + i * 15, 80, 4.5f, fill);
                break;
            case FOG:
                cv.drawLine(18, 30, 82, 30, line);
                cv.drawLine(28, 48, 90, 48, line);
                cv.drawLine(14, 66, 74, 66, line);
                cv.drawLine(30, 84, 86, 84, line);
                break;
        }
        cv.restore();
    }

    // Sun (with rays) or moon (crescent), centred at cx,cy.
    private void body(Canvas cv, float cx, float cy, float k) {
        if (night) {
            Path moon = new Path();
            moon.addCircle(cx, cy, 26 * k, Path.Direction.CW);
            Path cut = new Path();
            cut.addCircle(cx + 14 * k, cy - 10 * k, 22 * k, Path.Direction.CW);
            moon.op(cut, Path.Op.DIFFERENCE);
            int old = fill.getColor();
            fill.setColor(C_MOON);
            cv.drawPath(moon, fill);
            fill.setColor(old);
        } else {
            int old = fill.getColor();
            fill.setColor(C_SUN);
            cv.drawCircle(cx, cy, 17 * k, fill);
            fill.setColor(old);
            line.setColor(C_SUN);
            line.setStrokeWidth(6 * k);
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                float c = (float) Math.cos(a), sn = (float) Math.sin(a);
                cv.drawLine(cx + c * 26 * k, cy + sn * 26 * k, cx + c * 38 * k, cy + sn * 38 * k, line);
            }
            line.setStrokeWidth(6);
            line.setColor(Color.WHITE);
        }
    }

    // One Path (all shapes same direction = union) so the shadow is cast once: no seams between the puffs.
    private void cloud(Canvas cv, float dx, float dy, int color) {
        Path p = new Path();
        p.addCircle(34, 62, 16, Path.Direction.CW);
        p.addCircle(54, 52, 21, Path.Direction.CW);
        p.addCircle(73, 64, 13, Path.Direction.CW);
        p.addRoundRect(new RectF(30, 60, 76, 78), 9, 9, Path.Direction.CW);
        cv.save();
        cv.translate(dx, dy);
        int old = fill.getColor();
        fill.setColor(color);
        cv.drawPath(p, fill);
        fill.setColor(old);
        cv.restore();
    }
}
