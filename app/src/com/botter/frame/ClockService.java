package com.botter.frame;

import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.IBinder;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextClock;

// Overlay: big high-contrast clock (time only), bottom right. Covers the frame app's own small clock.
// shortcut: always visible (also over Settings); upgrade = show only while com.zeasn.frame is foreground.
public class ClockService extends Service {
    // Tune here. Sizes are dp (the frame runs at 160 dpi, so dp == px).
    static final int TIME_SP = 145;
    static final int MARGIN = 16;

    private View view;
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
            weather.show(); // no-op if already running; never throws
            showCaption();
            return;
        }
        try {
            add();
            weather.show();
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

    private void showCaption() {
        try {
            caption.show();
        } catch (Throwable ignored) {
        }
    }

    private void add() {
        float d = getResources().getDisplayMetrics().density;

        TextClock time = new TextClock(this);
        time.setFormat24Hour("HH:mm");
        time.setFormat12Hour("HH:mm");
        time.setTextSize(TIME_SP);
        time.setTypeface(Typeface.createFromAsset(getAssets(), "inter.ttf"));
        time.getPaint().setFakeBoldText(true); // Inter ships as regular weight; fake bold for contrast
        time.setTextColor(Color.WHITE);
        time.setIncludeFontPadding(false);
        time.setShadowLayer(8 * d, 0, 2 * d, Color.BLACK);
        time.setGravity(Gravity.CENTER);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding((int) (12 * d), (int) (6 * d), (int) (12 * d), (int) (6 * d));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x4D000000); // ~30% black, only for contrast (original clock is off in the frame settings)
        bg.setCornerRadius(36 * d);
        box.setBackground(bg);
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
