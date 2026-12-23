package com.botter.frame;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.media.ExifInterface;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Calendar;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Overlay: small chip, top right: "<pin> City" over "Hace 3 años · mayo" for the photo the factory app is showing.
// The current photo comes from the factory app's log (tag frame-aml; needs the READ_LOGS grant). The date and GPS
// come from the photo's EXIF, the city from Nominatim (cached on disk). No data at all = no chip.
// Every failure is swallowed: the caption must never take the clock down. Disk, network and logcat stay off the UI thread.
public class PhotoCaption {
    // Tune here (dp == px at 160 dpi).
    // Top right, between the weather panel (ends at x~205) and the right margin: ~520 dp max, longer cities get "...".
    static final int MARGIN = 16, MAX_W = 520;
    static final int CITY_SP = 30, DATE_SP = 30, PIN_DP = 34, GAP = 6, PAD_L = 12, PAD_R = 16, PAD_V = 9;
    static final long DEBOUNCE_MS = 300, RETRY_MS = 30 * 1000L, MIN_GAP_MS = 1100; // Nominatim: max 1 request/s
    // Forks: change this to identify your own app (Nominatim usage policy asks for a User-Agent that names the app).
    static final String UA = "photo-frame-widgets/1.0";

    private final Context ctx;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private LinearLayout chip, row1;
    private FrameLayout root;
    private LinearLayout.LayoutParams dateLp;
    private TextView city, date;
    private PinView pin;
    private boolean running;
    private volatile Process proc;
    private String curId; // photo on screen (UI thread only)
    private long lastRequest; // worker thread only
    private int gen;

    public PhotoCaption(Context ctx) {
        this.ctx = ctx;
    }

    public void show() {
        if (running) return;
        running = true;
        gen++;
        tryBuild(0);
        startReader(gen);
    }

    public void hide() {
        running = false;
        gen++;
        ui.removeCallbacksAndMessages(null);
        Process p = proc;
        if (p != null) p.destroy();
        try {
            if (root != null) ((WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE)).removeView(root);
        } catch (Throwable ignored) {
        }
        chip = null;
        root = null;
    }

    // addView can fail early at boot: retry a few times, never throw.
    private void tryBuild(final int attempt) {
        if (!running || chip != null) return;
        try {
            build();
        } catch (Throwable t) {
            chip = null;
            if (attempt < 12) {
                ui.postDelayed(new Runnable() {
                    public void run() {
                        tryBuild(attempt + 1);
                    }
                }, 5000);
            } else {
                hide(); // give up cleanly: running=false, so the next show() starts over (as WeatherOverlay does)
            }
        }
    }

    private void build() {
        float d = ctx.getResources().getDisplayMetrics().density;
        Typeface inter = Typeface.createFromAsset(ctx.getAssets(), "inter.ttf");

        pin = new PinView(ctx);
        city = text(CITY_SP, inter, d, 0xFFFFFFFF);
        date = text(DATE_SP, inter, d, 0xFFFFFFFF); // weight set in setChip()
        date.setGravity(Gravity.LEFT);
        city.setGravity(Gravity.LEFT);
        city.setSingleLine(true);
        city.setEllipsize(TextUtils.TruncateAt.END);
        city.setMaxWidth((int) ((MAX_W - PAD_L - PAD_R - PIN_DP - GAP) * d));

        // line 1: pin + city; line 2: date, lined up under the city
        row1 = new LinearLayout(ctx);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams pinLp = new LinearLayout.LayoutParams((int) (PIN_DP * d), (int) (PIN_DP * d));
        pinLp.rightMargin = (int) (GAP * d);
        row1.addView(pin, pinLp);
        row1.addView(city);

        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.LEFT);
        box.setPadding((int) (PAD_L * d), (int) (PAD_V * d), (int) (PAD_R * d), (int) (PAD_V * d));
        box.setClipChildren(false); // no box behind: the halo may reach past each line
        row1.setClipChildren(false);
        box.addView(row1);
        dateLp = new LinearLayout.LayoutParams(-2, -2);
        dateLp.topMargin = (int) (2 * d);
        box.addView(date, dateLp);
        box.setVisibility(View.GONE); // until there is something to say

        // Fixed-width, transparent window (not touchable): the chip grows inside it, so a longer city never
        // gets cut by a window that was measured when the chip held less text.
        FrameLayout rootView = new FrameLayout(ctx);
        rootView.setClipChildren(false);
        rootView.addView(box, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.RIGHT));

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                (int) (MAX_W * d),
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.RIGHT;
        lp.x = (int) (MARGIN * d);
        lp.y = (int) (MARGIN * d);

        ((WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE)).addView(rootView, lp);
        root = rootView;
        chip = box; // only after addView succeeded
        if (curId != null) onPhoto(curId, lastDate, lastCity); // photo arrived before the chip existed
    }

    private TextView text(int sp, Typeface f, float d, int color) {
        TextView t = new Halo.Text(ctx);
        t.setTextSize(sp);
        t.setTypeface(f);
        t.getPaint().setFakeBoldText(true);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    // ---- reading the current photo from the factory app's log (own thread, restarts if logcat dies) ----

    private void startReader(final int myGen) {
        Thread t = new Thread(new Runnable() {
            public void run() {
                while (running && myGen == gen) {
                    try {
                        Process p = new ProcessBuilder("logcat", "-v", "brief", "frame-aml:D", "*:S")
                                .redirectErrorStream(true).start();
                        proc = p;
                        BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"));
                        String line;
                        while ((line = r.readLine()) != null) {
                            final CaptionLogic.Photo ph = CaptionLogic.parseLog(line);
                            if (ph != null && myGen == gen) {
                                ui.post(new Runnable() {
                                    public void run() {
                                        queue(ph);
                                    }
                                });
                            }
                        }
                        p.destroy();
                    } catch (Throwable ignored) {
                    }
                    try {
                        Thread.sleep(5000);
                    } catch (InterruptedException e) {
                        return;
                    }
                }
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private final Runnable[] pending = new Runnable[1];

    // Debounce: the app logs each photo twice, and logcat replays its buffer on start; only the last line counts.
    private void queue(final CaptionLogic.Photo ph) {
        if (!running) return;
        if (pending[0] != null) ui.removeCallbacks(pending[0]);
        pending[0] = new Runnable() {
            public void run() {
                pending[0] = null;
                if (ph.id.equals(curId)) return; // same photo again: no flicker, no new work
                curId = ph.id;
                lastDate = null;
                lastCity = null;
                setChip(null, null); // old caption must not stay on a new photo
                resolve(ph, gen);
            }
        };
        ui.postDelayed(pending[0], DEBOUNCE_MS);
    }

    // ---- EXIF + city (worker thread) ----

    private String lastDate, lastCity; // UI thread only

    private void resolve(final CaptionLogic.Photo ph, final int myGen) {
        worker.execute(new Runnable() {
            public void run() {
                String d = null;
                double[] ll = null;
                if (!ph.video) {
                    try {
                        ExifInterface ex = new ExifInterface(ph.path);
                        d = when(ex.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL));
                        if (d == null) d = when(ex.getAttribute(ExifInterface.TAG_DATETIME));
                        float[] f = new float[2];
                        if (ex.getLatLong(f) && !(f[0] == 0 && f[1] == 0)) ll = new double[]{f[0], f[1]};
                    } catch (Throwable ignored) {
                    }
                }
                lookup(ph.id, d, ll, myGen);
            }
        });
    }

    private static String when(String exif) {
        Calendar now = Calendar.getInstance();
        return CaptionLogic.whenText(exif, now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1,
                now.get(Calendar.DAY_OF_MONTH));
    }

    private void lookup(final String id, final String d, final double[] ll, final int myGen) {
        String c = null;
        if (ll != null) {
            String key = CaptionLogic.geoKey(ll[0], ll[1]);
            SharedPreferences sp = ctx.getSharedPreferences("caption_geo", Context.MODE_PRIVATE);
            c = sp.getString(key, null);
            if (c == null) {
                // show the date now, the city when it arrives
                post(id, d, null, myGen);
                c = fetchCity(ll[0], ll[1]);
                if (c != null) sp.edit().putString(key, c).apply();
                else {
                    ui.postDelayed(new Runnable() { // retry later, as the weather does (TLS fails until the clock is right)
                        public void run() {
                            if (running && myGen == gen && id.equals(curId)) {
                                worker.execute(new Runnable() {
                                    public void run() {
                                        lookup(id, d, ll, myGen);
                                    }
                                });
                            }
                        }
                    }, RETRY_MS);
                    return;
                }
            }
        }
        post(id, d, c != null && c.length() == 0 ? null : c, myGen); // "" (cached: no city here) = date only
    }

    private void post(final String id, final String d, final String c, final int myGen) {
        ui.post(new Runnable() {
            public void run() {
                if (!running || myGen != gen || !id.equals(curId)) return; // photo already changed
                onPhoto(id, d, c);
            }
        });
    }

    // Worker thread. Returns the city, "" when the answer has no city, null on failure (retry). Rounded coordinates (same as the cache key): the only thing sent besides the User-Agent.
    private String fetchCity(double lat, double lon) {
        try {
            long wait = lastRequest + MIN_GAP_MS - System.currentTimeMillis();
            if (wait > 0) Thread.sleep(wait);
            lastRequest = System.currentTimeMillis();
            String key = CaptionLogic.geoKey(lat, lon);
            String url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=10&accept-language=es&lat="
                    + key.substring(0, key.indexOf(',')) + "&lon=" + key.substring(key.indexOf(',') + 1);
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(15000);
            c.setRequestProperty("User-Agent", UA);
            try {
                InputStream in = c.getInputStream();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                JSONObject a = new JSONObject(out.toString("UTF-8")).optJSONObject("address");
                if (a == null) return ""; // answered, but there is no place there (sea, desert): not a failure
                String name = CaptionLogic.pickCity(a.optString("city", null), a.optString("town", null),
                        a.optString("village", null), a.optString("municipality", null));
                return name == null ? "" : name;
            } finally {
                c.disconnect();
            }
        } catch (Throwable t) {
            return null;
        }
    }

    // ---- showing ----

    private void onPhoto(String id, String d, String c) {
        lastDate = d;
        lastCity = c;
        setChip(d, c);
    }

    // UI thread. Neither date nor city: chip hidden, not an empty box.
    private void setChip(String d, String c) {
        try {
            if (chip == null) return;
            if (d == null && c == null) {
                // INVISIBLE, not GONE: with GONE the wrap_content window collapses and Android 6 does not repaint it,
                // so the previous photo's caption stayed on screen.
                chip.setVisibility(View.INVISIBLE);
                return;
            }
            float dp = ctx.getResources().getDisplayMetrics().density;
            row1.setVisibility(c != null ? View.VISIBLE : View.GONE);
            date.setVisibility(d != null ? View.VISIBLE : View.GONE);
            // Every width is set explicitly from the measured text. On this device (Android 6) the wrap_content
            // parents kept the width of the previous photo's text and cut the new city ("Alcalá…").
            int pad = (int) (6 * dp), pinGap = (int) ((PIN_DP + GAP) * dp);
            int cap = (int) ((MAX_W - PAD_L - PAD_R) * dp) - pinGap; // room for the city text
            int cityW = 0, dateW = 0;
            if (c != null) {
                city.setText(c);
                cityW = Math.min(cap, (int) Math.ceil(city.getPaint().measureText(c)) + pad);
                city.setLayoutParams(new LinearLayout.LayoutParams(cityW, -2));
                row1.setLayoutParams(new LinearLayout.LayoutParams(pinGap + cityW, -2));
            }
            if (d != null) {
                date.setText(d);
                date.getPaint().setFakeBoldText(c == null); // regular under the city, bold when it is all there is
                dateW = (int) Math.ceil(date.getPaint().measureText(d)) + pad;
                dateLp.width = dateW;
                dateLp.leftMargin = c != null ? pinGap : 0; // under the city, not under the pin
                dateLp.topMargin = c != null ? (int) (2 * dp) : 0;
                date.setLayoutParams(dateLp);
            }
            int content = Math.max(c != null ? pinGap + cityW : 0, (c != null ? pinGap : 0) + dateW);
            chip.setLayoutParams(new FrameLayout.LayoutParams(
                    content + (int) ((PAD_L + PAD_R) * dp), -2, Gravity.TOP | Gravity.RIGHT));
            chip.setVisibility(View.VISIBLE);
        } catch (Throwable ignored) {
        }
    }

    // Orange pin drawn with a Path (24x24 box scaled to the view), white dot inside.
    static class PinView extends View {
        private final Paint orange = new Paint(Paint.ANTI_ALIAS_FLAG), white = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        PinView(Context c) {
            super(c);
            setLayerType(LAYER_TYPE_SOFTWARE, null); // needed for shadow on canvas drawing
            orange.setColor(0xFFFF7043);
            white.setColor(Color.WHITE);
            path.moveTo(12, 2);
            path.cubicTo(8.1f, 2, 5, 5.1f, 5, 9);
            path.cubicTo(5, 14.2f, 12, 22, 12, 22);
            path.cubicTo(12, 22, 19, 14.2f, 19, 9);
            path.cubicTo(19, 5.1f, 15.9f, 2, 12, 2);
            path.close();
        }

        @Override
        protected void onDraw(Canvas cv) {
            try {
                float s = Math.min(getWidth(), getHeight()) / 24f;
                cv.save();
                cv.scale(s, s);
                float d = getResources().getDisplayMetrics().density;
                for (int i = 0; i < Halo.PASSES; i++) {
                    Halo.apply(orange, i, d);
                    cv.drawPath(path, orange);
                }
                cv.drawCircle(12, 9, 2.6f, white);
                cv.restore();
            } catch (Throwable ignored) {
            }
        }
    }
}
