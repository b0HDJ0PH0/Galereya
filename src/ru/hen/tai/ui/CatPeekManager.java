package ru.hen.tai.ui;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.FrameLayout;
import java.text.SimpleDateFormat;
import java.util.*;

public class CatPeekManager {
    private static final List<String> LOGS = Collections.synchronizedList(new ArrayList<>());
    private final Activity act;
    private final FrameLayout host;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private long lastTickMs = 0L;
    private boolean running = false;
    private PeekHeadView activeHead;

    public static void logEvent(Context ctx, String msg) {
        String ts = new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date());
        SharedPreferences sp = ctx.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE);
        long acc = sp.getLong("cat_usage_ms", 0L);
        boolean dbg = sp.getBoolean("debug_cat_30s", false);
        LOGS.add(ts + " | acc=" + (acc / 1000) + "s | dbg10s=" + dbg + " | " + msg);
        if (LOGS.size() > 60) LOGS.remove(0);
    }

    public static String getDumpLog(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE);
        StringBuilder sb = new StringBuilder();
        sb.append("CURRENT: acc=").append(sp.getLong("cat_usage_ms", 0L)).append("ms, dbg10s=").append(sp.getBoolean("debug_cat_30s", false)).append("\n");
        synchronized (LOGS) {
            for (String s : LOGS) sb.append(s).append("\n");
        }
        return sb.toString();
    }

    public CatPeekManager(Activity act, FrameLayout host) {
        this.act = act;
        this.host = host;
        SharedPreferences spInit = act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE);
        if (!spInit.getBoolean("cat_timer_clean_v1", false)) {
            spInit.edit().putLong("cat_usage_ms", 0L).putBoolean("cat_timer_clean_v1", true).commit();
        }
        logEvent(act, "init");
    }

    public void onResume() {
        if (running) return;
        running = true;
        lastTickMs = SystemClock.uptimeMillis();
        logEvent(act, "onResume");
        ui.removeCallbacks(ticker);
        ui.postDelayed(ticker, 1500L);
    }

    public void onPause() {
        flushElapsed("onPause");
        running = false;
        ui.removeCallbacks(ticker);
    }

    private void flushElapsed(String reason) {
        long now = SystemClock.uptimeMillis();
        if (running && lastTickMs > 0L) {
            long delta = Math.max(0L, Math.min(5000L, now - lastTickMs));
            SharedPreferences sp = act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE);
            long next = sp.getLong("cat_usage_ms", 0L) + delta;
            sp.edit().putLong("cat_usage_ms", next).commit();
        }
        lastTickMs = now;
    }

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (!running) return;
            flushElapsed("tick");
            SharedPreferences sp = act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE);
            boolean test10s = sp.getBoolean("debug_cat_30s", false);
            long interval = test10s ? 10_000L : 3_600_000L;
            long acc = sp.getLong("cat_usage_ms", 0L);
            if (acc >= interval && activeHead == null) {
                logEvent(act, "TRIGGER! acc=" + acc + " >= " + interval);
                sp.edit().putLong("cat_usage_ms", 0L).commit();
                triggerPeekNow();
            }
            ui.postDelayed(this, 1500L);
        }
    };

    public void triggerPeekNow() {
        if (activeHead != null || host == null) return;
        activeHead = new PeekHeadView(act, () -> {
            if (activeHead != null && activeHead.getParent() == host) host.removeView(activeHead);
            activeHead = null;
        });
        host.addView(activeHead, new FrameLayout.LayoutParams(-1, -1));
        activeHead.bringToFront();
    }

    private static class PeekHeadView extends View {
        private final Runnable onFinish;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path p = new Path();
        private final Random rnd = new Random();
        private final int edge;
        private final float edgeRatio;
        private final long startMs = SystemClock.uptimeMillis();
        private final long durMs = 3600L;
        private float hitX = -1f, hitY = -1f, hitR = 0f;
        private boolean caught = false;

        PeekHeadView(Context c, Runnable onFinish) {
            super(c);
            this.onFinish = onFinish;
            this.edge = rnd.nextInt(3);
            this.edgeRatio = 0.25f + rnd.nextFloat() * 0.50f;
        }

        @Override public boolean onTouchEvent(MotionEvent ev) {
            if (ev.getActionMasked() == MotionEvent.ACTION_DOWN && !caught && hitR > 0f) {
                float dx = ev.getX() - hitX, dy = ev.getY() - hitY;
                if (dx * dx + dy * dy <= hitR * hitR * 1.6f) {
                    caught = true;
                    UiKit.softVibrate(getContext());
                    CatFacts.addTap(getContext());
                    String fact = CatFacts.unlockRandomFact(getContext());
                    UiKit.showLongToast(getContext(), "🐱 " + fact, 15000);
                    postDelayed(onFinish, 180);
                    return true;
                }
            }
            return false;
        }

        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) { postInvalidateOnAnimation(); return; }
            long el = SystemClock.uptimeMillis() - startMs;
            if (el >= durMs) { post(onFinish); return; }
            float t = el / (float) durMs;
            float basePeek = (t < 0.22f) ? ease(t / 0.22f) : ((t > 0.78f) ? ease((1f - t) / 0.22f) : 1f);
            float peek = basePeek * 0.50f;
            float s = (w * 0.24f) / 671.2f;
            float headH = 993.1f * s;
            float offset = (1f - peek) * (headH + 12f * s);
            c.save();
            if (edge == 0) c.translate(w * edgeRatio, h + offset);
            else if (edge == 1) { c.translate(-offset, h * edgeRatio); c.rotate(90f); }
            else { c.translate(w + offset, h * edgeRatio); c.rotate(-90f); }
            drawHead(c, s);
            c.restore();
            float visDepth = peek * headH;
            hitR = Math.max(UiKit.dp(getContext(), 54), visDepth * 0.75f);
            if (edge == 0) { hitX = w * edgeRatio; hitY = h - visDepth * 0.5f; }
            else if (edge == 1) { hitX = visDepth * 0.5f; hitY = h * edgeRatio; }
            else { hitX = w - visDepth * 0.5f; hitY = h * edgeRatio; }
            postInvalidateOnAnimation();
        }

        private float ease(float x) { x = Math.max(0f, Math.min(1f, x)); return x < 0.5f ? 4f * x * x * x : 1f - (float) Math.pow(-2f * x + 2f, 3) / 2f; }

        private void drawHead(Canvas c, float s) {
            p.reset();
            p.moveTo(335.61f*s,-962.58f*s);p.cubicTo(335.66f*s,-997.37f*s,294.48f*s,-1015.79f*s,268.57f*s,-992.55f*s);p.lineTo(156.9f*s,-892.38f*s);p.lineTo(-1.8f*s,-892.6f*s);p.lineTo(-113.19f*s,-993.1f*s);p.cubicTo(-139.03f*s,-1016.4f*s,-180.26f*s,-998.1f*s,-180.31f*s,-963.31f*s);p.lineTo(-181.3f*s,-450f*s);p.lineTo(334.92f*s,-450f*s);p.close();
            paint.setStyle(Paint.Style.FILL); paint.setColor(0xFF1A1A1E); c.drawPath(p, paint);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(7f * s); paint.setColor(0x66FFD54F); c.drawPath(p, paint);
            paint.setStyle(Paint.Style.FILL); paint.setColor(0xFFFFD214);
            c.drawCircle(-36.8f * s, -687.42f * s, 67f * s, paint);
            c.drawCircle(180.11f * s, -687.42f * s, 67f * s, paint);
            paint.setColor(0xFF1A1A1E);
            c.drawCircle(-36.8f * s, -687.42f * s, 44f * s, paint);
            c.drawCircle(180.11f * s, -687.42f * s, 44f * s, paint);
        }
    }
}
