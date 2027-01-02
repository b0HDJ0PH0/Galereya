package ru.hen.tai.ui;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.util.LruCache;
import android.widget.ImageView;
import java.io.*;
import java.util.concurrent.*;

public class CoverLoader {
    public static boolean use32Bit = true;
    public static boolean useDiskCache = false;
    public static void clearMem() { cache.evictAll(); }
    private static final LruCache<String, Bitmap> cache;
    private static final ExecutorService pool = new ThreadPoolExecutor(
        2, 2, 0L, TimeUnit.MILLISECONDS,
        new LinkedBlockingDeque<Runnable>() {
            @Override public boolean offer(Runnable r) { return super.offerFirst(r); }
        },
        r -> {
            Thread t = new Thread(r, "CoverLoader");
            t.setPriority(Thread.NORM_PRIORITY - 1);
            return t;
        }
    );
    private static final Handler ui = new Handler(Looper.getMainLooper());
    public static final ColorMatrixColorFilter CONTRAST = new ColorMatrixColorFilter(new ColorMatrix(new float[]{1.08f,0,0,0,-8f, 0,1.08f,0,0,-8f, 0,0,1.08f,0,-8f, 0,0,0,1,0}));

    static {
        int maxMem = (int)(Runtime.getRuntime().maxMemory() / 1024);
        cache = new LruCache<String, Bitmap>(Math.min(maxMem / 2, 131072)) {
            @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount() / 1024; }
        };
    }

    public static void evict(String path) { if (path != null) cache.remove(path); }

    private static File getDiskThumb(Context ctx, String key) {
        if (!useDiskCache || ctx == null) return null;
        try {
            File dir = new File(ctx.getCacheDir(), "cov_disk");
            if (!dir.exists()) dir.mkdirs();
            return new File(dir, Integer.toHexString(key.hashCode()) + ".jpg");
        } catch (Exception e) { return null; }
    }

    public static void load(final String uri, final String fallbackUri, final ImageView iv, final Runnable onFail) {
        final String key = (uri != null && !uri.isEmpty()) ? uri : fallbackUri;
        Object oldTag = iv.getTag();
        iv.setTag(key);
        if (key == null || key.isEmpty()) {
            if (oldTag != null) iv.setImageDrawable(null);
            if (onFail != null) onFail.run();
            return;
        }
        Bitmap hit = cache.get(key);
        if (hit != null && !hit.isRecycled()) {
            iv.setColorFilter(CONTRAST);
            iv.setImageBitmap(hit);
            return;
        }
        if (oldTag != null) iv.setImageDrawable(null);
        final File diskFile = getDiskThumb(iv.getContext(), key);

        pool.execute(() -> {
            if (!key.equals(iv.getTag())) return;
            Bitmap bmp = null;
            if (diskFile != null && diskFile.exists() && diskFile.length() > 0) {
                bmp = BitmapFactory.decodeFile(diskFile.getAbsolutePath());
            }
            if (bmp == null) {
                bmp = decodeUri(key);
                if (bmp == null && fallbackUri != null && !fallbackUri.isEmpty() && !fallbackUri.equals(key)) {
                    bmp = decodeUri(fallbackUri);
                }
                if (bmp != null && diskFile != null) {
                    try (FileOutputStream fos = new FileOutputStream(diskFile)) {
                        bmp.compress(Bitmap.CompressFormat.JPEG, 85, fos);
                    } catch (Exception ignored) {}
                }
            }
            final Bitmap res = bmp;
            if (res != null) {
                cache.put(key, res);
                ui.post(() -> { if (key.equals(iv.getTag())) { iv.setColorFilter(CONTRAST); iv.setImageBitmap(res); } });
            } else if (onFail != null) {
                ui.post(() -> { if (key.equals(iv.getTag())) onFail.run(); });
            }
        });
    }

    private static Bitmap decodeUri(String u) {
        if (u != null && u.startsWith("dir://")) {
            String real = ru.hen.tai.data.FastFileEngine.findDirCoverFast(new File(u.substring(6)));
            if (real == null) return null;
            u = real;
        }
        try {
            if (u.startsWith("cbz://")) {
                String raw = u.substring(6);
                int sep = raw.indexOf("::");
                if (sep == -1) return null;
                File cbz = new File(raw.substring(0, sep));
                String entry = raw.substring(sep + 2);
                if (!cbz.exists()) return null;
                try (java.util.zip.ZipFile zf = new java.util.zip.ZipFile(cbz)) {
                    java.util.zip.ZipEntry ze = zf.getEntry(entry);
                    if (ze == null) return null;
                    if (entry.toLowerCase().endsWith(".avif") && AvifNative.isAvailable()) {
                        try (java.io.InputStream is = zf.getInputStream(ze)) { return AvifNative.decodeStream(is, 340); }
                    }
                    BitmapFactory.Options o = new BitmapFactory.Options();
                    o.inJustDecodeBounds = true;
                    try (java.io.InputStream is1 = zf.getInputStream(ze)) { BitmapFactory.decodeStream(is1, null, o); }
                    int s = 1;
                    while ((o.outWidth / s) > 360 || (o.outHeight / s) > 540) s *= 2;
                    o.inJustDecodeBounds = false; o.inSampleSize = s;
                    o.inPreferredConfig = use32Bit ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565;
                    try (java.io.InputStream is2 = zf.getInputStream(ze)) { return BitmapFactory.decodeStream(is2, null, o); }
                }
            }
            String p = u.startsWith("file://") ? u.substring(7) : u;
            int q = p.indexOf('?'); if (q != -1) p = p.substring(0, q);
            File f = new File(p); if (!f.exists()) return null;
            if (f.getName().toLowerCase().endsWith(".avif") && AvifNative.isAvailable()) return AvifNative.decodeFile(f, 340);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            int s = 1;
            while ((o.outWidth / s) > 360 || (o.outHeight / s) > 540) s *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = s;
            o.inPreferredConfig = use32Bit ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565;
            return BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        } catch (Exception e) { return null; }
    }
}
