package com.botter.frame;

import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.IBinder;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextClock;

// Overlay: big high-contrast clock (time only), bottom right. Covers the frame app's own small clock.
// shortcut: always visible (also over Settings); upgrade = show only while com.zeasn.frame is foreground.
public class ClockService extends Service {
    // Tune here. Sizes are dp (the frame runs at 160 dpi, so dp == px).
    static final int TIME_SP = 167;
    static final int MARGIN = 16, PAD_X = 12, PAD_Y = 6, WEATHER_GAP = 55; // visible px, ink to ink

    private View view;
    private TextClock clock; // measured to size its window and place the weather
    private WindowManager.LayoutParams clockLp;
    private final android.os.Handler retry = new android.os.Handler(android.os.Looper.getMainLooper());
    private final WeatherOverlay weather = new WeatherOverlay(this);
    private final PhotoCaption caption = new PhotoCaption(this);

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        tryAdd(0);
        return START_STICKY;
    }

    // addView can fail early at boot (window manager / appop not ready): never crash, retry a few times.
    private void tryAdd(final int attempt) {
        if (view != null) {
            showWeather();
            showCaption();
            return;
        }
        try {
            add();
            showWeather();
            showCaption();
        } catch (Throwable t) {
            view = null;
            if (attempt < 12) {
                retry.postDelayed(new Runnable() {
                    public void run() {
                        tryAdd(attempt + 1);
                    }
                }, 5000);
            }
        }
    }

    // Runs at start and on every change of the time text: the digits are proportional, so the clock's width and
    // the weather's place change with them. The weather must never take the clock down.
    private void showWeather() {
        try {
            followClock();
        } catch (Throwable ignored) { // also called from the clock's text watcher: nothing may escape
        }
    }

    private void followClock() {
        float d = getResources().getDisplayMetrics().density;
        Paint p = clock.getPaint();
        String now = clock.getText().toString();
        if (now.length() == 0) return;
        float textW = p.measureText(now);
        try {
            // Explicit widths: on Android 6 a wrap_content overlay keeps the previous text's width.
            int w = (int) Math.ceil(textW);
            clock.setLayoutParams(new LinearLayout.LayoutParams(w, LinearLayout.LayoutParams.WRAP_CONTENT));
            clockLp.width = w + 2 * (int) (PAD_X * d);
            ((WindowManager) getSystemService(WINDOW_SERVICE)).updateViewLayout(view, clockLp);
        } catch (Throwable ignored) {
        }
        try {
            // next to the clock, centred on its digits; the gap is measured from the first digit's ink
            Rect first = new Rect(), digits = new Rect();
            p.getTextBounds(now, 0, 1, first);
            p.getTextBounds("0123456789", 0, 10, digits);
            int[] at = Placement.weatherWindow((int) (MARGIN * d), (int) (PAD_X * d), (int) (PAD_Y * d), textW,
                    p.getFontMetricsInt().descent, digits.top, digits.bottom, (int) (WEATHER_GAP * d),
                    (int) (WeatherOverlay.WIN_H * d), (int) (WeatherOverlay.HALO_PAD * d), first.left);
            weather.show(at[0], at[1]); // moves it when already on screen
        } catch (Throwable ignored) {
        }
    }

    private void showCaption() {
        try {
            caption.show();
        } catch (Throwable ignored) {
        }
    }

    private void add() {
        float d = getResources().getDisplayMetrics().density;

        TextClock time = new Halo.Clock(this);
        time.setFormat24Hour("HH:mm");
        time.setFormat12Hour("HH:mm");
        time.setTextSize(TIME_SP);
        time.setTypeface(Typeface.createFromAsset(getAssets(), "inter.ttf"));
        time.getPaint().setFakeBoldText(true); // Inter ships as regular weight; fake bold for contrast
        time.setTextColor(Color.WHITE);
        time.setSingleLine(true); // its width is set explicitly: never wrap
        time.setIncludeFontPadding(false);
        time.setGravity(Gravity.CENTER);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding((int) (PAD_X * d), (int) (PAD_Y * d), (int) (PAD_X * d), (int) (PAD_Y * d));
        box.setClipChildren(false); // no box behind: the halo may reach past the digits
        box.addView(time);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.BOTTOM | Gravity.RIGHT;
        lp.x = (int) (MARGIN * d);
        lp.y = (int) (MARGIN * d);

        ((WindowManager) getSystemService(WINDOW_SERVICE)).addView(box, lp);
        view = box; // only after addView succeeded
        clock = time;
        clockLp = lp;
        time.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            public void afterTextChanged(Editable s) {
                showWeather();
            }
        });
    }

    @Override
    public void onDestroy() {
        retry.removeCallbacksAndMessages(null);
        weather.hide();
        caption.hide();
        try {
            if (view != null) ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(view);
        } catch (Throwable ignored) {
        }
        view = null;
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }
}
