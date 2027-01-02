package ru.hen.tai.screens;

import android.app.Activity;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.os.*;
import android.util.LruCache;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import ru.hen.tai.data.ComicRepo;
import ru.hen.tai.ui.*;

public class ExternalViewerScreen {
    private final Activity act;
    private final FrameLayout root, pageBox_ext, nextBox_ext;
    private final View bgLayer;
    private final ImageView pageView_ext, nextView_ext;
    private final ReaderToolbar toolbar;
    private final ZoomBox_ext zoomBox;
    private final List<File> files = new ArrayList<>();
    private final LruCache<String, Bitmap> cache;
    private final ExecutorService pool = Executors.newFixedThreadPool(2);
    private final Handler ui = new Handler(Looper.getMainLooper());
    private int curIdx = 0, prepIdx = -1;
    private boolean maxBright = false, cropBorders = false;

    public ExternalViewerScreen(Activity act, File initFile) {
        this.act = act;
        cropBorders = act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).getBoolean("crop_borders", false);
        int maxMem = (int) (Runtime.getRuntime().maxMemory() / 1024);
        cache = new LruCache<String, Bitmap>(Math.min(maxMem / 4, 65536)) {
            protected int sizeOf(String k, Bitmap b) { return b.getByteCount() / 1024; }
        };
        File par = initFile.getParentFile();
        if (par != null && par.exists()) {
            File[] list = par.listFiles();
            if (list != null) {
                Arrays.sort(list, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
                for (File f : list) if (f.isFile() && ComicRepo.isImg(f.getName())) files.add(f);
            }
        }
        if (files.isEmpty()) files.add(initFile);
        for (int i = 0; i < files.size(); i++) if (files.get(i).getAbsolutePath().equals(initFile.getAbsolutePath())) { curIdx = i; break; }

        root = new FrameLayout(act);
        root.setBackgroundColor(Color.TRANSPARENT);
        bgLayer = new View(act);
        bgLayer.setBackground(ThemeManager.createPatternBg(act));
        root.addView(bgLayer, new FrameLayout.LayoutParams(-1, -1));

        zoomBox = new ZoomBox_ext(act);
        FrameLayout stage = new FrameLayout(act);
        pageBox_ext = new FrameLayout(act); pageView_ext = new ImageView(act);
        pageView_ext.setScaleType(ImageView.ScaleType.FIT_CENTER); pageView_ext.setColorFilter(CoverLoader.CONTRAST);
        pageBox_ext.addView(pageView_ext, new FrameLayout.LayoutParams(-1, -1));
        stage.addView(pageBox_ext, new FrameLayout.LayoutParams(-1, -1));

        nextBox_ext = new FrameLayout(act); nextView_ext = new ImageView(act);
        nextView_ext.setScaleType(ImageView.ScaleType.FIT_CENTER); nextView_ext.setColorFilter(CoverLoader.CONTRAST);
        nextBox_ext.addView(nextView_ext, new FrameLayout.LayoutParams(-1, -1));
        nextBox_ext.setVisibility(View.GONE);
        stage.addView(nextBox_ext, new FrameLayout.LayoutParams(-1, -1));

        zoomBox.addView(stage, new FrameLayout.LayoutParams(-1, -1));
        root.addView(zoomBox, new FrameLayout.LayoutParams(-1, -1));

        toolbar = new ReaderToolbar(act, par != null ? par.getName() : initFile.getName(), false, false, new ReaderToolbar.Callbacks() {
            public void onBack() { closeViewer(); }
            public void onToggleBright(boolean b, boolean s) {}
            public void onToggleCrop(boolean c) {}
            public void onToggleReadMode() {}
            public void onRotate90() { rotateCurrent90(); }
            public void onDelete() { confirmDeleteCurrent(); }
            public void onToggleFav() {}
            public void onExif() {
                if (!files.isEmpty() && curIdx < files.size()) {
                    File f = files.get(curIdx);
                    ExifEditorScreen.show(act, f, null, f.getName());
                }
            }
        });
        toolbar.sunIc.setOnClickListener(v -> {
            toolbar.sunIc.playAnim();
            maxBright = !maxBright;
            WindowManager.LayoutParams lp = act.getWindow().getAttributes();
            lp.screenBrightness = maxBright ? 1.0f : -1f;
            act.getWindow().setAttributes(lp);
            toolbar.sunIc.setState(maxBright ? 0xFFFFD54F : 0xFFDDDDDD, false, false);
        });
        toolbar.cropIc.setState(cropBorders ? ThemeManager.get().accent : 0xFFDDDDDD, false, false);
        toolbar.cropIc.setOnClickListener(v -> {
            toolbar.cropIc.playAnim();
            cropBorders = !cropBorders;
            toolbar.cropIc.setState(cropBorders ? ThemeManager.get().accent : 0xFFDDDDDD, false, false);
            cache.evictAll();
            showPage(curIdx);
        });
        zoomBox.onZoomEnter = () -> {
            if (toolbar.root.getTranslationY() >= -1f)
                toolbar.root.animate().translationY(-toolbar.root.getHeight()).setDuration(140).start();
        };
        root.addView(toolbar.root);
        attachGestures(pageBox_ext); attachGestures(nextBox_ext);
    }

    public View getView() { return root; }
    public void start() { showPage(curIdx); }
    public void onConfigChanged() { showPage(curIdx); }
    public void cleanup() { pool.shutdownNow(); cache.evictAll(); }
    public void closeViewer() {
        cleanup();
        if (act instanceof ru.hen.tai.ExternalViewActivity) ((ru.hen.tai.ExternalViewActivity) act).closeTask();
        else { act.finish(); act.overridePendingTransition(0, 0); }
    }
    private int screenW() { return root.getWidth() > 0 ? root.getWidth() : act.getResources().getDisplayMetrics().widthPixels; }

    private void showPage(int idx) {
        if (files.isEmpty()) return;
        curIdx = Math.max(0, Math.min(idx, files.size() - 1));
        zoomBox.resetZoom();
        toolbar.counterTv.setText((curIdx + 1) + " / " + files.size());
        loadAsync(files.get(curIdx), pageView_ext);
        preload(curIdx + 1); preload(curIdx + 2); preload(curIdx - 1);
    }

    private void rotateCurrent90() {
        if (files.isEmpty() || !(pageView_ext.getDrawable() instanceof BitmapDrawable)) return;
        Bitmap b = ((BitmapDrawable) pageView_ext.getDrawable()).getBitmap();
        if (b == null || b.isRecycled()) return;
        Matrix m = new Matrix(); m.postRotate(90f);
        Bitmap rot = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
        pageView_ext.setImageBitmap(rot);
        final File f = files.get(curIdx);
        pool.execute(() -> {
            try {
                Bitmap src = BitmapFactory.decodeFile(f.getAbsolutePath());
                if (src == null) return;
                Bitmap r2 = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
                src.recycle();
                boolean isPng = f.getName().toLowerCase().endsWith(".png");
                try (FileOutputStream fos = new FileOutputStream(f)) {
                    r2.compress(isPng ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG, isPng ? 100 : 95, fos);
                }
                r2.recycle();
                cache.evictAll();
            } catch (Exception ignored) {}
        });
    }

    private void confirmDeleteCurrent() {
        if (files.isEmpty()) return;
        final File f = files.get(curIdx);
        UiKit.showConfirmDialog(act, "Удалить изображение", f.getName(), "Удалить", true, () -> {
            if (f.delete()) {
                files.remove(curIdx);
                cache.evictAll();
                if (files.isEmpty()) closeViewer();
                else showPage(Math.min(curIdx, files.size() - 1));
                UiKit.toast(act, "Изображение удалено");
            }
        });
    }

    private void preload(int idx) {
        if (idx < 0 || idx >= files.size() || pool.isShutdown()) return;
        final File f = files.get(idx); final int tw = screenW();
        final String k = f.getAbsolutePath() + "_" + tw + (cropBorders ? "_c" : "");
        if (cache.get(k) != null) return;
        pool.execute(() -> { if (cache.get(k) == null) { Bitmap b = dec(f, tw); if (b != null) cache.put(k, b); } });
    }

    private void loadAsync(final File f, final ImageView iv) {
        final int tw = screenW();
        final String k = f.getAbsolutePath() + "_" + tw + (cropBorders ? "_c" : "");
        iv.setTag(k);
        Bitmap h = cache.get(k);
        if (h != null && !h.isRecycled()) { iv.setImageBitmap(h); return; }
        if (iv != pageView_ext) iv.setImageDrawable(null);
        if (!pool.isShutdown()) pool.execute(() -> {
            if (!k.equals(iv.getTag())) return;
            Bitmap b = dec(f, tw);
            if (b != null) { cache.put(k, b); ui.post(() -> { if (k.equals(iv.getTag())) iv.setImageBitmap(b); }); }
        });
    }

    private Bitmap dec(File f, int tw) {
        try {
            Bitmap tmp;
            if (f.getName().toLowerCase().endsWith(".avif") && AvifNative.isAvailable()) tmp = AvifNative.decodeFile(f, tw);
            else {
                BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(f.getAbsolutePath(), o); if (o.outWidth <= 0) return null;
                int s = 1; while ((o.outWidth / s) > tw * 1.4) s *= 2;
                o.inJustDecodeBounds = false; o.inSampleSize = s;
                o.inPreferredConfig = CoverLoader.use32Bit ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565;
                tmp = BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            }
            if (tmp != null && cropBorders) tmp = autoCrop(tmp);
            return tmp;
        } catch (Exception e) { return null; }
    }

    private Bitmap autoCrop(Bitmap src) {
        try {
            int w = src.getWidth(), h = src.getHeight();
            if (w < 80 || h < 80) return src;
            int bg = src.getPixel(2, 2), br = Color.red(bg), bgc = Color.green(bg), bb = Color.blue(bg);
            int top = 0, bot = h - 1, step = 4, tol = 28;
            for (int y = 0; y < h / 3; y += step) {
                boolean e = true;
                for (int x = 0; x < w; x += step) { int c = src.getPixel(x, y); if (Math.abs(Color.red(c) - br) > tol || Math.abs(Color.green(c) - bgc) > tol || Math.abs(Color.blue(c) - bb) > tol) { e = false; break; } }
                if (!e) break; top = y;
            }
            for (int y = h - 1; y > h * 2 / 3; y -= step) {
                boolean e = true;
                for (int x = 0; x < w; x += step) { int c = src.getPixel(x, y); if (Math.abs(Color.red(c) - br) > tol || Math.abs(Color.green(c) - bgc) > tol || Math.abs(Color.blue(c) - bb) > tol) { e = false; break; } }
                if (!e) break; bot = y;
            }
            int nh = bot - top + 1;
            if (nh > h * 0.5f && nh < h - 8) { Bitmap r = Bitmap.createBitmap(src, 0, top, w, nh); src.recycle(); return r; }
        } catch (Exception ignored) {}
        return src;
    }

    private void prepNext(int idx) {
        if (idx < 0 || idx >= files.size()) { prepIdx = -1; return; }
        if (prepIdx == idx && nextBox_ext.getVisibility() == View.VISIBLE) return;
        prepIdx = idx; nextBox_ext.setVisibility(View.VISIBLE); loadAsync(files.get(idx), nextView_ext);
    }

    private void finishRibbon(final int idx, boolean fromRight) {
        final float w = Math.max(1f, screenW());
        if (idx < 0 || idx >= files.size() || idx == curIdx) {
            pageBox_ext.animate().translationX(0f).setDuration(140).start();
            if (nextBox_ext.getVisibility() == View.VISIBLE)
                nextBox_ext.animate().translationX(fromRight ? w : -w).setDuration(140).withEndAction(() -> { nextBox_ext.setVisibility(View.GONE); prepIdx = -1; }).start();
            return;
        }
        prepNext(idx);
        pageBox_ext.animate().translationX(fromRight ? -w : w).setDuration(165).start();
        nextBox_ext.animate().translationX(0f).setDuration(165).withEndAction(() -> {
            curIdx = idx; zoomBox.resetZoom(); toolbar.counterTv.setText((curIdx + 1) + " / " + files.size());
            if (nextView_ext.getDrawable() instanceof BitmapDrawable) pageView_ext.setImageBitmap(((BitmapDrawable) nextView_ext.getDrawable()).getBitmap());
            pageBox_ext.setTranslationX(0f); nextBox_ext.setVisibility(View.GONE); nextBox_ext.setTranslationX(0f); prepIdx = -1;
            preload(curIdx + 1); preload(curIdx + 2); preload(curIdx - 1);
        }).start();
    }

    private void attachGestures(View v) {
        final long[] unzoom = {0L};
        final GestureDetector gd = new GestureDetector(act, new GestureDetector.SimpleOnGestureListener() {
            public boolean onSingleTapConfirmed(MotionEvent e) {
                if (zoomBox.isZoomed()) return false;
                float w = Math.max(1f, v.getWidth());
                if (e.getX() >= w * 0.25f && e.getX() <= w * 0.75f) {
                    boolean vis = toolbar.root.getTranslationY() >= -1f;
                    toolbar.root.animate().translationY(vis ? -toolbar.root.getHeight() : 0f).setDuration(180).start();
                }
                return true;
            }
            public boolean onDoubleTap(MotionEvent e) {
                if (zoomBox.isZoomed()) { zoomBox.resetZoom(); unzoom[0] = System.currentTimeMillis(); return true; }
                float w = Math.max(1f, v.getWidth());
                if (e.getX() >= w * 0.25f && e.getX() <= w * 0.75f) {
                    toolbar.root.animate().translationY(-toolbar.root.getHeight()).setDuration(140).start();
                    zoomBox.toggleDoubleTap(e.getRawX(), e.getRawY());
                }
                return true;
            }
        });
        v.setOnTouchListener(new View.OnTouchListener() {
            float sx = 0f, sy = 0f; long st = 0L; boolean dragV = false, dragH = false, moved = false;
            public boolean onTouch(View view, MotionEvent ev) {
                gd.onTouchEvent(ev);
                if (zoomBox.isZoomed() || ev.getPointerCount() > 1) return true;
                float w = Math.max(1f, screenW()), slop = UiKit.dp(act, 18); int ac = ev.getActionMasked();
                if (ac == MotionEvent.ACTION_DOWN) { sx = ev.getRawX(); sy = ev.getRawY(); st = System.currentTimeMillis(); dragV = dragH = moved = false; return true; }
                if (ac == MotionEvent.ACTION_MOVE) {
                    float dx = ev.getRawX() - sx, dy = ev.getRawY() - sy;
                    if (Math.abs(dx) > UiKit.dp(act, 10) || Math.abs(dy) > UiKit.dp(act, 10)) moved = true;
                    if (!dragV && !dragH) {
                        if (Math.abs(dy) > slop && Math.abs(dy) > Math.abs(dx) * 1.25f) { dragV = true; toolbar.root.animate().translationY(-toolbar.root.getHeight()).setDuration(100).start(); }
                        else if (Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.15f) dragH = true;
                    }
                    if (dragV) {
                        float h = Math.max(1f, root.getHeight()), prog = Math.min(1f, Math.abs(dy) / (h * 0.22f));
                        pageBox_ext.setTranslationY(dy); float k = 1f - 0.14f * prog; pageBox_ext.setScaleX(k); pageBox_ext.setScaleY(k); bgLayer.setAlpha(1f - prog);
                        return true;
                    }
                    if (dragH) {
                        pageBox_ext.setTranslationX(dx);
                        if (dx < 0 && curIdx + 1 < files.size()) { prepNext(curIdx + 1); nextBox_ext.setTranslationX(w + dx); }
                        else if (dx > 0 && curIdx - 1 >= 0) { prepNext(curIdx - 1); nextBox_ext.setTranslationX(-w + dx); }
                        else nextBox_ext.setVisibility(View.GONE);
                        return true;
                    }
                }
                if (ac == MotionEvent.ACTION_UP || ac == MotionEvent.ACTION_CANCEL) {
                    float dx = ev.getRawX() - sx, dy = ev.getRawY() - sy;
                    if (dragV) {
                        dragV = false; float h = Math.max(1f, root.getHeight());
                        if (ac == MotionEvent.ACTION_UP && Math.abs(dy) > h * 0.16f) {
                            bgLayer.animate().alpha(0f).setDuration(120).start();
                            pageBox_ext.animate().translationY(dy > 0 ? h : -h).alpha(0f).setDuration(130).withEndAction(() -> closeViewer()).start();
                        } else { bgLayer.animate().alpha(1f).setDuration(150).start(); pageBox_ext.animate().translationY(0f).scaleX(1f).scaleY(1f).setDuration(150).start(); }
                        return true;
                    }
                    if (dragH) {
                        dragH = false; float tr = UiKit.dp(act, 40);
                        if (ac == MotionEvent.ACTION_UP && dx < -tr && curIdx + 1 < files.size()) finishRibbon(curIdx + 1, true);
                        else if (ac == MotionEvent.ACTION_UP && dx > tr && curIdx - 1 >= 0) finishRibbon(curIdx - 1, false);
                        else finishRibbon(curIdx, dx < 0);
                        return true;
                    }
                    boolean inC = (ev.getX() >= w * 0.25f && ev.getX() <= w * 0.75f);
                    if (ac == MotionEvent.ACTION_UP && !moved && System.currentTimeMillis() - st < 320 && System.currentTimeMillis() - unzoom[0] > 350 && !inC) {
                        if (ev.getX() > w * 0.75f && curIdx + 1 < files.size()) showPage(curIdx + 1);
                        else if (ev.getX() < w * 0.25f && curIdx - 1 >= 0) showPage(curIdx - 1);
                    }
                    return true;
                }
                return false;
            }
        });
    }

    private static class ZoomBox_ext extends FrameLayout {
        private float sc = 1f, px = 0f, py = 0f, lx = 0f, ly = 0f; private boolean scaling = false;
        public Runnable onZoomEnter;
        private final ScaleGestureDetector sgd;
        public ZoomBox_ext(Context c) {
            super(c);
            sgd = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                public boolean onScaleBegin(ScaleGestureDetector d) { scaling = true; if (onZoomEnter != null) onZoomEnter.run(); return true; }
                public boolean onScale(ScaleGestureDetector d) {
                    float p = sc; sc = Math.max(1f, Math.min(3.5f, sc * d.getScaleFactor()));
                    if (sc <= 1.01f) { sc = 1f; px = py = 0f; } else { float f = sc / p; px = d.getFocusX() - (d.getFocusX() - px) * f; py = d.getFocusY() - (d.getFocusY() - py) * f; clamp(); }
                    invalidate(); return true;
                }
                public void onScaleEnd(ScaleGestureDetector d) { scaling = false; }
            });
        }
        public boolean isZoomed() { return sc > 1.05f; }
        public void resetZoom() { sc = 1f; px = py = 0f; scaling = false; invalidate(); }
        public void toggleDoubleTap(float x, float y) { if (sc > 1.05f) resetZoom(); else { sc = 2.2f; px = x * (1f - sc); py = y * (1f - sc); clamp(); if (onZoomEnter != null) onZoomEnter.run(); invalidate(); } }
        private void clamp() { px = Math.max(getWidth() * (1f - sc), Math.min(0f, px)); py = Math.max(getHeight() * (1f - sc), Math.min(0f, py)); }
        public boolean dispatchTouchEvent(MotionEvent ev) {
            sgd.onTouchEvent(ev); int a = ev.getActionMasked();
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) scaling = false;
            if (a == MotionEvent.ACTION_DOWN) { lx = ev.getX(); ly = ev.getY(); }
            else if (a == MotionEvent.ACTION_MOVE && sc > 1.01f && !scaling && ev.getPointerCount() == 1) {
                px += (ev.getX() - lx) * 1.45f; py += (ev.getY() - ly) * 1.45f; clamp(); lx = ev.getX(); ly = ev.getY(); invalidate(); return true;
            }
            if (scaling || ev.getPointerCount() > 1) return true;
            MotionEvent tr = MotionEvent.obtain(ev); tr.setLocation((ev.getX() - px) / sc, (ev.getY() - py) / sc);
            boolean r = super.dispatchTouchEvent(tr); tr.recycle(); return r;
        }
        protected void dispatchDraw(Canvas c) { c.save(); c.translate(px, py); c.scale(sc, sc); super.dispatchDraw(c); c.restore(); }
    }
}
