package com.botter.frame;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

// Overlay: small weather box, bottom, just left of the clock. Same font and halo as the clock.
// Shows icon + current temperature, plus one warning line (rain soon / cold night) when there is one.
// Every failure is swallowed: the weather must never take the clock down.
public class WeatherOverlay {
    // Tune here (dp == px at 160 dpi).
    // The location is not in the source: scripts/build.sh generates Location (FRAME_LAT / FRAME_LON) at build time.
    static final double LAT = Location.LAT, LON = Location.LON;
    static final int TEMP_SP = 69, WARN_SP = 28, ICON_DP = 74, TEMP_PAD = 6;
    // Fixed window: fits icon + "-10°" and "Lluvia a las 18", and must fit left of the widest time.
    static final int WIN_W = 250, WIN_H = 170, HALO_PAD = 10; // HALO_PAD: room for the halo at the right edge
    static final int RAIN_PROB = 50;      // % that counts as "rain"
    static final int COLD_MAX = 5;        // night minimum (deg C) that triggers the cold warning
    static final long STALE_MS = 90 * 60 * 1000L; // hide the box if the data is older than this
    static final long TICK_MS = 30 * 1000L, FETCH_DEADLINE_MS = 40 * 1000L;
    static final long REFRESH_MS = 30 * 60 * 1000L, RETRY_MS = 5 * 60 * 1000L;
    static final String URL_STR = "https://api.open-meteo.com/v1/forecast?latitude=" + LAT + "&longitude=" + LON
            + "&current=temperature_2m,weather_code,is_day&hourly=temperature_2m,precipitation_probability"
            + "&forecast_hours=12&timezone=Europe%2FMadrid";

    private final Context ctx;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private View view;
    private WindowManager.LayoutParams lp;
    private int trailing; // empty px after the "°", taken off x so it does not widen the gap
    private LinearLayout box; // hidden with INVISIBLE inside the fixed window
    private int inkPad; // bottom padding while the warning shows (Placement.inkPadBottom)
    private WeatherIcon icon;
    private TextView temp, warn;
    private boolean running;
    private boolean fetching;
    private int gen;
    private long fetchStart, nextDue; // elapsedRealtime
    private volatile HttpURLConnection conn;
    private long lastOk; // elapsedRealtime of the last successful fetch (0 = never)

    public WeatherOverlay(Context ctx) {
        this.ctx = ctx;
    }

    // x, y: window position from the bottom right corner (Placement.weatherWindow), before the "°" correction.
    // Called again whenever the clock text changes: then it only moves the window.
    public void show(int x, int y) {
        if (running) {
            move(x, y);
            return;
        }
        running = true;
        try {
            build(x, y);
        } catch (Throwable t) {
            running = false;
            return;
        }
        nextDue = 0;
        tick();
    }

    private void move(int x, int y) {
        try {
            if (view == null || (lp.x == x - trailing && lp.y == y)) return;
            lp.x = x - trailing;
            lp.y = y;
            ((WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE)).updateViewLayout(view, lp);
        } catch (Throwable ignored) {
        }
    }

    public void hide() {
        running = false;
        ui.removeCallbacksAndMessages(null);
        try {
            if (view != null) ((WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE)).removeView(view);
        } catch (Throwable ignored) {
        }
        view = null;
    }

    private void build(int x, int y) {
        float d = ctx.getResources().getDisplayMetrics().density;
        Typeface inter = Typeface.createFromAsset(ctx.getAssets(), "inter.ttf");

        icon = new WeatherIcon(ctx);
        temp = text(TEMP_SP, inter, d);
        temp.setPadding((int) (TEMP_PAD * d), 0, 0, 0);
        temp.setGravity(Gravity.RIGHT); // the rounding slack of its width goes left, not into the gap
        warn = text(WARN_SP, inter, d);
        warn.getPaint().setFakeBoldText(false);
        warn.setGravity(Gravity.RIGHT);
        warn.setVisibility(View.GONE);
        Rect ink = new Rect();
        temp.getPaint().getTextBounds("0123456789", 0, 10, ink);
        inkPad = Placement.inkPadBottom(temp.getPaint().getFontMetricsInt().ascent, ink.top,
                warn.getPaint().getFontMetricsInt().descent);

        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        row.addView(icon, new LinearLayout.LayoutParams((int) (ICON_DP * d), (int) (ICON_DP * d)));
        row.addView(temp);

        box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        box.setClipChildren(false); // no box behind: the halo may reach past each line
        box.setClipToPadding(false); // or the halo is cut at the padding edge
        row.setClipChildren(false);
        // MATCH_PARENT lines: on Android 6 wrap_content parents keep the previous text's width.
        box.addView(row, new LinearLayout.LayoutParams(-1, -2));
        box.addView(warn, new LinearLayout.LayoutParams(-1, -2));
        box.setPadding(0, 0, (int) (HALO_PAD * d), 0);
        box.setVisibility(View.INVISIBLE); // until the first data arrives

        FrameLayout root = new FrameLayout(ctx);
        root.setClipChildren(false);
        root.addView(box, new FrameLayout.LayoutParams(-1, -1));

        lp = new WindowManager.LayoutParams(
                (int) (WIN_W * d),
                (int) (WIN_H * d),
                WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.BOTTOM | Gravity.RIGHT;
        // the temperature ends in "°", whose side bearing would add to the visible gap
        temp.getPaint().getTextBounds("°", 0, 1, ink);
        trailing = Placement.trailingBearing(temp.getPaint().measureText("°"), ink.right);
        lp.x = x - trailing;
        lp.y = y;

        view = root;
        ((WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE)).addView(view, lp);
    }

    private TextView text(int sp, Typeface f, float d) {
        TextView t = new Halo.Text(ctx);
        t.setTextSize(sp);
        t.setTypeface(f);
        t.getPaint().setFakeBoldText(true);
        t.setTextColor(Color.WHITE);
        t.setIncludeFontPadding(false);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    // One 30 s tick drives everything (uptime timers pause while the CPU sleeps, so compare elapsedRealtime):
    // hide stale data, kill a hung fetch, start a fetch when one is due.
    private void tick() {
        if (!running) return;
        long now = SystemClock.elapsedRealtime();
        if (view != null && lastOk != 0 && now - lastOk > STALE_MS) box.setVisibility(View.INVISIBLE);
        if (fetching && now - fetchStart > FETCH_DEADLINE_MS) {
            HttpURLConnection c = conn;
            if (c != null) c.disconnect();
            gen++; // ignore whatever the hung thread delivers later
            fetching = false;
        }
        if (!fetching && now >= nextDue) refresh();
        ui.postDelayed(new Runnable() {
            public void run() {
                tick();
            }
        }, TICK_MS);
    }

    private void refresh() {
        fetching = true;
        fetchStart = SystemClock.elapsedRealtime();
        final int myGen = ++gen;
        new Thread(new Runnable() {
            public void run() {
                String[] res = null;
                try {
                    res = fetch();
                } catch (Throwable ignored) {
                }
                final String[] r = res;
                ui.post(new Runnable() {
                    public void run() {
                        if (!running || myGen != gen) return;
                        fetching = false;
                        if (r != null) {
                            apply(r);
                            nextDue = SystemClock.elapsedRealtime() + REFRESH_MS;
                        } else {
                            // never succeeded yet (boot with a wrong date makes TLS fail): retry every tick, not every 5 min
                            nextDue = SystemClock.elapsedRealtime() + (lastOk == 0 ? TICK_MS : RETRY_MS);
                        }
                    }
                });
            }
        }).start();
    }

    // Returns {tempText, kind, night(0/1), warningOrEmpty}.
    private String[] fetch() throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(URL_STR).openConnection();
        conn = c;
        c.setConnectTimeout(15000);
        c.setReadTimeout(15000);
        try {
            InputStream in = c.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            JSONObject j = new JSONObject(out.toString("UTF-8"));
            JSONObject cur = j.getJSONObject("current");
            int t = (int) Math.round(cur.getDouble("temperature_2m"));
            int kind = WeatherIcon.kindFor(cur.getInt("weather_code"));
            int night = cur.getInt("is_day") == 0 ? 1 : 0;

            JSONObject h = j.getJSONObject("hourly");
            JSONArray times = h.getJSONArray("time");
            JSONArray prob = h.getJSONArray("precipitation_probability");
            JSONArray temps = h.getJSONArray("temperature_2m");
            String warning = "";
            for (int i = 0; i < prob.length(); i++) {
                if (!prob.isNull(i) && prob.getInt(i) >= RAIN_PROB) {
                    int hour = Integer.parseInt(times.getString(i).substring(11, 13));
                    warning = "Lluvia a " + (hour == 1 ? "la " : "las ") + hour;
                    break;
                }
            }
            if (warning.length() == 0) {
                double min = 99;
                for (int i = 0; i < temps.length(); i++) if (!temps.isNull(i)) min = Math.min(min, temps.getDouble(i));
                if (min <= COLD_MAX) warning = "Mín " + Math.round(min) + "°";
            }
            return new String[]{t + "°", String.valueOf(kind), String.valueOf(night), warning};
        } finally {
            c.disconnect();
        }
    }

    private void apply(String[] r) {
        try {
            if (view == null) return;
            temp.setText(r[0]);
            // explicit width: see the Android 6 note in build(); +2 px so rounding never wraps the "°"
            float d = ctx.getResources().getDisplayMetrics().density;
            temp.setLayoutParams(new LinearLayout.LayoutParams(
                    (int) Math.ceil(temp.getPaint().measureText(r[0])) + (int) (TEMP_PAD * d) + 2, -2));
            icon.set(Integer.parseInt(r[1]), "1".equals(r[2]));
            warn.setText(r[3]);
            warn.setVisibility(r[3].length() == 0 ? View.GONE : View.VISIBLE);
            box.setPadding(0, 0, box.getPaddingRight(), r[3].length() == 0 ? 0 : inkPad);
            box.setVisibility(View.VISIBLE);
            lastOk = SystemClock.elapsedRealtime();
        } catch (Throwable ignored) {
        }
    }
}
