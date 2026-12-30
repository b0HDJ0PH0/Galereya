package ru.hen.tai.screens;

import ru.hen.tai.data.*;
import ru.hen.tai.ui.*;
import ru.hen.tai.screens.*;


import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.util.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;

public class AlbumScreen {
    public static class PageItem {
        public File file;
        public String entryName, sortKey;
        public PageItem(File f, String e, String k) { file = f; entryName = e; sortKey = k; }
    }

    private final Activity act;
    private final ComicRepo repo;
    private final SwipeDeckView deck;
    private final Set<String> favSet;
    private final Runnable onAlbumUpdated;
    private final String albumPath, folderTitle, initialFileName;

    private final List<PageItem> pages = new ArrayList<>();
    private ZipFile cbzZip = null;
    private final LruCache<String, Bitmap> memCache;
    private final ExecutorService pool = Executors.newFixedThreadPool(3);
    private final Handler ui = new Handler(Looper.getMainLooper());

    private FrameLayout gridRoot, readerRoot;
    private GridView gridView;
    private GridAdapter gridAdp;
    private ZoomLayout zoomBox;
    private ListView readerList;
    private ReaderAdapter readerAdp;
    private LinearLayout gridHeader, readerHeader;
    private TextView readerCounter, gridCounter;
    private UiKit.TablerIconView sunIc, cropIc, heartIc;

    private int numCols = 3;
    private boolean maxBright = false, cropBorders = false, isAlbumFav = false, readerOpened = false;
    private final WebView[] avifWebs = new WebView[3];
    private final boolean[] avifReady = new boolean[3], avifBusy = new boolean[3];
    private final AvifTask[] curTasks = new AvifTask[3];
    private final LinkedList<AvifTask> avifQueue = new LinkedList<>();
    private static class AvifTask {
        PageItem item; int tw; ImageView iv; boolean fw; String key;
        AvifTask(PageItem i, int t, ImageView v, boolean f, String k) { item = i; tw = t; iv = v; fw = f; key = k; }
    }

    public AlbumScreen(Activity act, ComicRepo repo, SwipeDeckView deck, String path, String title, String initFile, Set<String> favSet, Runnable onAlbumUpdated) {
        this.act = act; this.repo = repo; this.deck = deck;
        this.albumPath = path; this.folderTitle = title != null ? title : "";
        this.initialFileName = initFile; this.favSet = favSet; this.onAlbumUpdated = onAlbumUpdated;

        SharedPreferences sp = act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE);
        numCols = sp.getInt("gal_cols", 3);
        cropBorders = sp.getBoolean("crop_borders", false);
        isAlbumFav = albumPath != null && favSet.contains(albumPath);

        int maxMem = (int) (Runtime.getRuntime().maxMemory() / 1024);
        memCache = new LruCache<String, Bitmap>(Math.min(maxMem / 3, 98304)) {
            @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount() / 1024; }
        };
    }
    public void openStandaloneReader() {
        if (albumPath != null) {
            File target = new File(albumPath);
            if (target.isFile() && target.getName().toLowerCase().endsWith(".cbz")) loadCbz(target);
            else loadFiles(target, false);
        }
        Collections.sort(pages, (x, y) -> x.sortKey.compareToIgnoreCase(y.sortKey));
        if (Build.VERSION.SDK_INT < 31) {
            gridRoot = new FrameLayout(act);
            initAvifDecoder();
            deck.addView(gridRoot, 0, new FrameLayout.LayoutParams(1, 1));
        }
        int idx = 0;
        if (initialFileName != null) {
            for (int i = 0; i < pages.size(); i++) if (pages.get(i).sortKey.equalsIgnoreCase(initialFileName)) { idx = i; break; }
        }
        openReaderScreen(idx, false);
    }

    public void open(boolean animate) {
        buildGridScreen();
        if (Build.VERSION.SDK_INT < 31) initAvifDecoder();
        deck.push(gridRoot, animate);
        if (!pool.isShutdown()) pool.execute(() -> {
            final List<PageItem> loaded = new ArrayList<>();
            if (albumPath != null) {
                File target = new File(albumPath);
                if (target.isFile() && target.getName().toLowerCase().endsWith(".cbz")) loadCbzInto(target, loaded);
                else loadFilesInto(target, false, loaded);
            }
            Collections.sort(loaded, (x, y) -> x.sortKey.compareToIgnoreCase(y.sortKey));
            ui.post(() -> {
                if (pool.isShutdown()) return;
                pages.clear();
                pages.addAll(loaded);
                if (gridCounter != null) gridCounter.setText(String.valueOf(pages.size()));
                if (gridAdp != null) gridAdp.notifyDataSetChanged();
                if (initialFileName != null && !pages.isEmpty()) {
                    int idx = 0;
                    for (int i = 0; i < pages.size(); i++) if (pages.get(i).sortKey.equalsIgnoreCase(initialFileName)) { idx = i; break; }
                    openReaderScreen(idx, false);
                }
            });
        });
    }

    public boolean isReaderTop() { return readerOpened; }
    public boolean canSwipeBack() { return !isReaderTop() || (zoomBox != null && !zoomBox.isZoomed()); }

    public void cleanup() {
        avifQueue.clear();
        for (int i = 0; i < 3; i++) { if (avifWebs[i] != null) { avifWebs[i].destroy(); avifWebs[i] = null; } }
        pool.shutdownNow();
        memCache.evictAll();
        if (cbzZip != null) try { cbzZip.close(); } catch (Exception ignored) {}
        ComicRepo.cleanDir(new File(act.getCacheDir(), "avif_tmp"));
    }

    private void loadCbz(File cbz) { loadCbzInto(cbz, pages); }
    private void loadCbzInto(File cbz, List<PageItem> dst) {
        try {
            cbzZip = new ZipFile(cbz);
            Enumeration<? extends ZipEntry> en = cbzZip.entries();
            while (en.hasMoreElements()) {
                ZipEntry ze = en.nextElement();
                if (!ze.isDirectory() && ComicRepo.isImg(ze.getName())) {
                    String n = ze.getName(), base = n.contains("/") ? n.substring(n.lastIndexOf('/') + 1) : n;
                    dst.add(new PageItem(cbz, n, base));
                }
            }
        } catch (Exception ignored) {}
    }

    private void loadFiles(File dir, boolean rec) { loadFilesInto(dir, rec, pages); }
    private void loadFilesInto(File dir, boolean rec, List<PageItem> dst) {
        File[] fs = dir.listFiles(); if (fs == null) return;
        Arrays.sort(fs, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        List<File> subs = new ArrayList<>();
        for (File f : fs) {
            if (f.isDirectory()) subs.add(f);
            else if (f.isFile() && ComicRepo.isImg(f.getName())) dst.add(new PageItem(f, null, f.getName()));
        }
        if (dst.isEmpty() && !rec) for (File s : subs) loadFilesInto(s, true, dst);
    }

    private void buildGridScreen() {
        gridRoot = new FrameLayout(act);
        int topIn = UiKit.getTopInset(act), hh = UiKit.dp(act, 46) + topIn;
        gridView = new GridView(act);
        gridView.setNumColumns(numCols);
        gridView.setHorizontalSpacing(UiKit.dp(act, 1));
        gridView.setVerticalSpacing(UiKit.dp(act, 1));
        gridView.setPadding(UiKit.dp(act, 1), hh, UiKit.dp(act, 1), UiKit.dp(act, 4) + UiKit.getBottomInset(act));
        gridView.setClipToPadding(false);
        gridView.setBackgroundColor(Color.TRANSPARENT);
        gridView.setCacheColorHint(Color.TRANSPARENT);
        gridView.setSelector(new ColorDrawable(Color.TRANSPARENT));
        gridAdp = new GridAdapter();
        gridView.setAdapter(gridAdp);
        gridView.setOnItemClickListener((p, v, pos, id) -> openReaderScreen(pos, true));
        gridView.setOnTouchListener((v, ev) -> { if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) { SwipeDeckView.lastTouchX = ev.getRawX(); SwipeDeckView.lastTouchY = ev.getRawY(); } return false; });
        gridView.setOnItemLongClickListener((p, v, pos, id) -> {
            UiKit.softVibrate(act);
            showPageMenu(v, pos);
            return true;
        });
        gridView.setOnScrollListener(new AbsListView.OnScrollListener() { public void onScrollStateChanged(AbsListView v, int s) { for (int i = 0; i < v.getChildCount(); i++) { View c = v.getChildAt(i); c.animate().cancel(); c.setScaleX(1f); c.setScaleY(1f); } } public void onScroll(AbsListView v, int f, int vis, int t) {} });
        gridRoot.addView(gridView, new FrameLayout.LayoutParams(-1, -1));

        gridHeader = new LinearLayout(act);
        gridHeader.setGravity(Gravity.CENTER_VERTICAL);
        gridHeader.setBackgroundColor(ThemeManager.get().panelBg);
        gridHeader.setPadding(UiKit.dp(act, 8), topIn, UiKit.dp(act, 8), 0);

        UiKit.TablerIconView backIc = new UiKit.TablerIconView(act, UiKit.TablerIconView.BACK);
        backIc.setState(Color.WHITE, false, false);
        backIc.setOnClickListener(v -> deck.pop(true));
        gridHeader.addView(backIc, new LinearLayout.LayoutParams(UiKit.dp(act, 36), UiKit.dp(act, 36)));

        TextView title = new TextView(act); title.setText(folderTitle); title.setTextColor(Color.WHITE);
        title.setTextSize(14f); title.setSingleLine(true); title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        gridHeader.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

        final TextView colsBtn = new TextView(act);
        colsBtn.setText(numCols + " ▾"); colsBtn.setTextColor(0xFFDDDDDD); colsBtn.setTextSize(12f);
        colsBtn.setBackground(UiKit.boxBg(0xFF1E1E1E, 0xFF444444, 1, UiKit.dp(act, 4)));
        colsBtn.setPadding(UiKit.dp(act, 8), UiKit.dp(act, 4), UiKit.dp(act, 8), UiKit.dp(act, 4));
        colsBtn.setOnClickListener(v -> showColsPopup(colsBtn));
        gridHeader.addView(colsBtn);

        gridCounter = new TextView(act); gridCounter.setText(String.valueOf(pages.size()));
        gridCounter.setTextColor(0xFFBBBBBB); gridCounter.setTextSize(12f);
        gridCounter.setPadding(UiKit.dp(act, 8), 0, UiKit.dp(act, 4), 0);
        gridHeader.addView(gridCounter);

        gridRoot.addView(gridHeader, new FrameLayout.LayoutParams(-1, hh));
        attachScrollHide(gridView, gridHeader);
    }
    private void openReaderScreen(int pos, boolean animate) {
        int topIn = UiKit.getTopInset(act), hh = UiKit.dp(act, 46) + topIn;
        readerRoot = new FrameLayout(act);
        zoomBox = new ZoomLayout(act);
        readerList = new ListView(act);
        readerList.setDivider(null);
        readerList.setDividerHeight(0);
        readerList.setBackgroundColor(Color.TRANSPARENT);
        readerList.setCacheColorHint(Color.TRANSPARENT);
        readerList.setSelector(new ColorDrawable(Color.TRANSPARENT));
        readerAdp = new ReaderAdapter();
        readerList.setAdapter(readerAdp);
        readerList.setOnScrollListener(new AbsListView.OnScrollListener() {
            public void onScrollStateChanged(AbsListView v, int s) {}
            public void onScroll(AbsListView v, int f, int vis, int tot) {
                if (tot > 0 && readerCounter != null) readerCounter.setText((f + 1) + " / " + tot);
            }
        });
        zoomBox.addView(readerList, new FrameLayout.LayoutParams(-1, -1));
        readerRoot.addView(zoomBox, new FrameLayout.LayoutParams(-1, -1));

        readerHeader = new LinearLayout(act);
        readerHeader.setGravity(Gravity.CENTER_VERTICAL);
        readerHeader.setBackgroundColor(ThemeManager.get().panelBg);
        readerHeader.setPadding(UiKit.dp(act, 8), topIn, UiKit.dp(act, 8), 0);

        UiKit.TablerIconView backIc = new UiKit.TablerIconView(act, UiKit.TablerIconView.BACK);
        backIc.setState(Color.WHITE, false, false);
        backIc.setOnClickListener(v -> deck.pop(true));
        readerHeader.addView(backIc, new LinearLayout.LayoutParams(UiKit.dp(act, 36), UiKit.dp(act, 36)));

        TextView title = new TextView(act); title.setText(folderTitle); title.setTextColor(Color.WHITE);
        title.setTextSize(14f); title.setSingleLine(true); title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        readerHeader.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

        int bsz = UiKit.dp(act, 34);
        sunIc = new UiKit.TablerIconView(act, UiKit.TablerIconView.SUN);
        sunIc.setState(maxBright ? 0xFFFFD54F : 0xFFDDDDDD, false, false);
        sunIc.setOnClickListener(v -> {
            maxBright = !maxBright;
            WindowManager.LayoutParams lp = act.getWindow().getAttributes();
            lp.screenBrightness = maxBright ? 1.0f : -1.0f;
            act.getWindow().setAttributes(lp);
            sunIc.setState(maxBright ? 0xFFFFD54F : 0xFFDDDDDD, false, false);
        });
        readerHeader.addView(sunIc, new LinearLayout.LayoutParams(bsz, bsz));

        cropIc = new UiKit.TablerIconView(act, UiKit.TablerIconView.CROP);
        cropIc.setState(cropBorders ? ThemeManager.get().accent : 0xFFDDDDDD, false, false);
        cropIc.setOnClickListener(v -> {
            cropBorders = !cropBorders;
            act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).edit().putBoolean("crop_borders", cropBorders).apply();
            cropIc.setState(cropBorders ? ThemeManager.get().accent : 0xFFDDDDDD, false, false);
            memCache.evictAll();
            readerAdp.notifyDataSetChanged();
        });
        readerHeader.addView(cropIc, new LinearLayout.LayoutParams(bsz, bsz));

        heartIc = new UiKit.TablerIconView(act, UiKit.TablerIconView.HEART);
        heartIc.setState(isAlbumFav ? 0xFFFF1744 : 0xFFDDDDDD, isAlbumFav, false);
        heartIc.setOnClickListener(v -> {
            if (albumPath == null || albumPath.isEmpty()) return;
            if (isAlbumFav) favSet.remove(albumPath); else favSet.add(albumPath);
            isAlbumFav = !isAlbumFav;
            repo.saveStringSetPref("favorites_json", favSet);
            heartIc.setState(isAlbumFav ? 0xFFFF1744 : 0xFFDDDDDD, isAlbumFav, false);
            if (onAlbumUpdated != null) onAlbumUpdated.run();
            Toast.makeText(act, isAlbumFav ? "Добавлено в избранное" : "Убрано из избранного", Toast.LENGTH_SHORT).show();
        });
        readerHeader.addView(heartIc, new LinearLayout.LayoutParams(bsz, bsz));

        readerCounter = new TextView(act); readerCounter.setText((pos + 1) + " / " + pages.size());
        readerCounter.setTextColor(0xFFBBBBBB); readerCounter.setTextSize(12f);
        readerCounter.setPadding(UiKit.dp(act, 6), 0, UiKit.dp(act, 4), 0);
        readerHeader.addView(readerCounter);

        readerRoot.addView(readerHeader, new FrameLayout.LayoutParams(-1, hh));
        attachScrollHide(readerList, readerHeader);
        readerOpened = true;
        deck.push(readerRoot, animate);
        readerList.setSelection(pos);
    }
    public void onReaderPopped() {
        if (maxBright) {
            maxBright = false;
            WindowManager.LayoutParams lp = act.getWindow().getAttributes();
            lp.screenBrightness = -1.0f;
            act.getWindow().setAttributes(lp);
        }
        readerOpened = false; readerRoot = null; zoomBox = null; readerList = null;
    }

    private void showColsPopup(final TextView btn) {
        PopupWindow pw = new PopupWindow(act); LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL); box.setBackground(UiKit.boxBg(0xFF1E1E1E, 0xFF444444, 1, UiKit.dp(act, 6)));
        for (int c = 3; c <= 6; c++) {
            final int val = c; TextView it = new TextView(act);
            it.setText(val + " в ряд"); it.setTextColor(val == numCols ? ThemeManager.get().accent : Color.WHITE); it.setTextSize(13f);
            it.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 9), UiKit.dp(act, 14), UiKit.dp(act, 9));
            it.setOnClickListener(v -> {
                pw.dismiss(); numCols = val; btn.setText(numCols + " ▾");
                act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).edit().putInt("gal_cols", numCols).apply();
                gridView.setNumColumns(numCols); gridAdp.updateCellSize(); gridAdp.notifyDataSetChanged();
            });
            box.addView(it);
        }
        pw.setContentView(box); pw.setWidth(-2); pw.setHeight(-2); pw.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        if (Build.VERSION.SDK_INT >= 21) pw.setElevation(UiKit.dp(act, 10)); pw.setOutsideTouchable(true); pw.setFocusable(true);
        pw.showAsDropDown(btn, 0, UiKit.dp(act, 4));
    }

    private void showPageMenu(View anchor, final int pos) {
        if (anchor != null) { anchor.animate().cancel(); anchor.setScaleX(1f); anchor.setScaleY(1f); }
        if (pos < 0 || pos >= pages.size()) return;
        final PageItem item = pages.get(pos);
        PopupWindow pw = new PopupWindow(act); LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL); box.setBackground(UiKit.boxBg(0xFF1E1E1E, 0xFF444444, 1, UiKit.dp(act, 6)));
        box.setPadding(0, UiKit.dp(act, 4), 0, UiKit.dp(act, 4));
        TextView tCov = new TextView(act); tCov.setText("На обложку"); tCov.setTextColor(Color.WHITE); tCov.setTextSize(13f);
        tCov.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 9), UiKit.dp(act, 18), UiKit.dp(act, 9));
        tCov.setOnClickListener(v -> { pw.dismiss(); setAsAlbumCover(item); });
        box.addView(tCov);
        if (item.entryName == null) {
            TextView tDel = new TextView(act); tDel.setText("Удалить"); tDel.setTextColor(0xFFFF6B6B); tDel.setTextSize(13f);
            tDel.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 9), UiKit.dp(act, 18), UiKit.dp(act, 9));
            tDel.setOnClickListener(v -> { pw.dismiss(); confirmDeletePage(pos); });
            box.addView(tDel);
        }
        pw.setContentView(box); pw.setWidth(-2); pw.setHeight(-2); pw.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        if (Build.VERSION.SDK_INT >= 21) pw.setElevation(UiKit.dp(act, 12)); pw.setOutsideTouchable(true); pw.setFocusable(true);
        UiKit.showMenuAtTouch(pw, box, anchor.getRootView(), SwipeDeckView.lastTouchX, SwipeDeckView.lastTouchY);
    }

    private void setAsAlbumCover(final PageItem item) {
        if (albumPath == null || albumPath.isEmpty()) return;
        if (!pool.isShutdown()) pool.execute(() -> {
            try {
                File dir = new File(act.getCacheDir(), "custom_cov"); if (!dir.exists()) dir.mkdirs();
                String pref = Math.abs(albumPath.hashCode()) + "_";
                File[] old = dir.listFiles(); if (old != null) for (File f : old) if (f.getName().startsWith(pref)) f.delete();
                File out = new File(dir, pref + System.currentTimeMillis() + ".jpg");
                BitmapFactory.Options o = new BitmapFactory.Options(); o.inSampleSize = 2;
                Bitmap bmp;
                if (item.entryName != null && cbzZip != null) {
                    InputStream is = cbzZip.getInputStream(cbzZip.getEntry(item.entryName));
                    bmp = BitmapFactory.decodeStream(is, null, o); is.close();
                } else bmp = BitmapFactory.decodeFile(item.file.getAbsolutePath(), o);
                if (bmp != null) {
                    FileOutputStream fos = new FileOutputStream(out); bmp.compress(Bitmap.CompressFormat.JPEG, 85, fos); fos.close(); bmp.recycle();
                    String uri = "file://" + out.getAbsolutePath();
                    repo.setCustomCover(albumPath, uri);
                    CoverLoader.evict(uri);
                    ui.post(() -> {
                        if (onAlbumUpdated != null) onAlbumUpdated.run();
                        Toast.makeText(act, "Обложка установлена", Toast.LENGTH_SHORT).show();
                    });
                }
            } catch (Exception ignored) {}
        });
    }

    private void confirmDeletePage(final int pos) {
        final PageItem item = pages.get(pos);
        new AlertDialog.Builder(act, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Удалить страницу?").setMessage(item.sortKey).setNegativeButton("Отмена", null)
            .setPositiveButton("Удалить", (d, w) -> {
                if (item.file != null && item.file.delete()) {
                    pages.remove(pos); memCache.evictAll();
                    gridAdp.notifyDataSetChanged();
                    if (readerAdp != null) readerAdp.notifyDataSetChanged();
                    gridCounter.setText(String.valueOf(pages.size()));
                }
            }).show();
    }
    private void attachScrollHide(View v, final View hdr) {
        final boolean[] hidden = {false};
        v.setOnTouchListener(new View.OnTouchListener() {
            float lastY = 0f;
            public boolean onTouch(View view, MotionEvent ev) {
                if (ev.getPointerCount() > 1) return false;
                int a = ev.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) lastY = ev.getY();
                else if (a == MotionEvent.ACTION_MOVE) {
                    float dy = ev.getY() - lastY;
                    if (dy < -UiKit.dp(act, 12) && !hidden[0]) { hidden[0] = true; hdr.animate().translationY(-hdr.getHeight()).setDuration(180).start(); }
                    else if (dy > UiKit.dp(act, 12) && hidden[0]) { hidden[0] = false; hdr.animate().translationY(0f).setDuration(180).start(); }
                    lastY = ev.getY();
                }
                return false;
            }
        });
    }

    private void initAvifDecoder() {
        String html = "<html><body><img id='im'/><canvas id='cv'></canvas><script>function dec(u,tw,q){var i=document.getElementById('im');i.onload=function(){var sc=Math.min(1,tw/i.naturalWidth),w=Math.max(1,Math.round(i.naturalWidth*sc)),h=Math.max(1,Math.round(i.naturalHeight*sc));var c=document.getElementById('cv');c.width=w;c.height=h;c.getContext('2d').drawImage(i,0,0,w,h);AvifBridge.onDecoded(c.toDataURL('image/jpeg',q));};i.onerror=function(){AvifBridge.onDecoded('');};i.src=u;}</script></body></html>";
        for (int idx = 0; idx < 3; idx++) {
            final int slot = idx;
            WebView wv = new WebView(act);
            wv.getSettings().setJavaScriptEnabled(true); wv.getSettings().setAllowFileAccess(true);
            wv.getSettings().setAllowFileAccessFromFileURLs(true); wv.getSettings().setAllowUniversalAccessFromFileURLs(true);
            wv.addJavascriptInterface(new Object() {
                @JavascriptInterface public void onDecoded(final String b64) {
                    ui.post(() -> {
                        final AvifTask t = curTasks[slot]; curTasks[slot] = null; avifBusy[slot] = false;
                        if (t != null && b64 != null && b64.contains(",")) {
                            if (!pool.isShutdown()) pool.execute(() -> {
                                try {
                                    byte[] raw = android.util.Base64.decode(b64.substring(b64.indexOf(",") + 1), android.util.Base64.DEFAULT);
                                    if (!t.fw) {
                                        File cd = new File(act.getCacheDir(), "avif_t"); if (!cd.exists()) cd.mkdirs();
                                        FileOutputStream fos = new FileOutputStream(new File(cd, Math.abs(t.key.hashCode()) + ".jpg"));
                                        fos.write(raw); fos.close(); trimAvifCache(cd);
                                    }
                                    BitmapFactory.Options o = new BitmapFactory.Options(); o.inPreferredConfig = CoverLoader.use32Bit ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565;
                                    Bitmap dec = BitmapFactory.decodeByteArray(raw, 0, raw.length, o);
                                    final Bitmap bmp = (dec != null && t.fw && cropBorders) ? autoCropBitmap(dec) : dec;
                                    if (bmp != null) { memCache.put(t.key, bmp); ui.post(() -> { if (t.key.equals(t.iv.getTag())) applyBitmap(t.iv, bmp, t.fw); }); }
                                } catch (Exception ignored) {}
                            });
                        }
                        pumpSlot(slot);
                    });
                }
            }, "AvifBridge");
            wv.setWebViewClient(new WebViewClient() { public void onPageFinished(WebView v, String u) { avifReady[slot] = true; pumpSlot(slot); } });
            wv.loadDataWithBaseURL("file:///", html, "text/html", "UTF-8", null);
            avifWebs[slot] = wv;
            gridRoot.addView(wv, new FrameLayout.LayoutParams(1, 1));
        }
    }

    private void pumpSlot(final int slot) {
        if (!avifReady[slot] || avifBusy[slot]) return;
        AvifTask t = null;
        while (!avifQueue.isEmpty()) { AvifTask c = avifQueue.pollLast(); if (c != null && c.key.equals(c.iv.getTag())) { t = c; break; } }
        if (t == null) return;
        Bitmap cached = memCache.get(t.key);
        if (cached != null) { applyBitmap(t.iv, cached, t.fw); pumpSlot(slot); return; }
        avifBusy[slot] = true; curTasks[slot] = t; final AvifTask task = t;
        if (!pool.isShutdown()) pool.execute(() -> {
            try {
                String uri;
                if (task.item.entryName != null && cbzZip != null) {
                    File td = new File(act.getCacheDir(), "avif_tmp"); if (!td.exists()) td.mkdirs();
                    File out = new File(td, Math.abs(task.item.entryName.hashCode()) + ".avif");
                    if (!out.exists()) {
                        InputStream is = cbzZip.getInputStream(cbzZip.getEntry(task.item.entryName));
                        FileOutputStream fos = new FileOutputStream(out); byte[] buf = new byte[8192]; int r;
                        while ((r = is.read(buf)) != -1) fos.write(buf, 0, r); fos.close(); is.close();
                    }
                    uri = "file://" + out.getAbsolutePath();
                } else uri = "file://" + task.item.file.getAbsolutePath();
                final String fUri = uri.replace("'", "\\'"), q = task.fw ? "0.90" : "0.70";
                ui.post(() -> { if (avifWebs[slot] != null) avifWebs[slot].evaluateJavascript("dec('" + fUri + "'," + task.tw + "," + q + ")", null); });
            } catch (Exception e) { ui.post(() -> { avifBusy[slot] = false; pumpSlot(slot); }); }
        });
    }

    private void trimAvifCache(File dir) {
        File[] fs = dir.listFiles(); if (fs == null) return; long tot = 0; for (File f : fs) tot += f.length();
        if (tot <= 100L * 1024L * 1024L) return;
        Arrays.sort(fs, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
        for (File f : fs) { long l = f.length(); if (f.delete()) tot -= l; if (tot <= 100L * 1024L * 1024L) break; }
    }
    private void loadPageAsync(final PageItem item, final int tw, final ImageView iv, final boolean fw) {
        final String key = (item.entryName != null ? item.entryName : item.file.getAbsolutePath()) + "_" + tw + (fw && cropBorders ? "_c" : "");
        iv.setTag(key);
        Bitmap c = memCache.get(key);
        if (c != null) { applyBitmap(iv, c, fw); return; }
        iv.setImageDrawable(null);
        if (item.sortKey.toLowerCase().endsWith(".avif") && Build.VERSION.SDK_INT < 31) {
            final File disk = new File(new File(act.getCacheDir(), "avif_t"), Math.abs(key.hashCode()) + ".jpg");
            if (!fw && disk.exists() && disk.length() > 0) {
                if (!pool.isShutdown()) pool.execute(() -> {
                    Bitmap b = BitmapFactory.decodeFile(disk.getAbsolutePath());
                    if (b != null) { memCache.put(key, b); ui.post(() -> { if (key.equals(iv.getTag())) applyBitmap(iv, b, false); }); }
                });
                return;
            }
            avifQueue.addLast(new AvifTask(item, tw, iv, fw, key));
            for (int i = 0; i < 3; i++) pumpSlot(i);
            return;
        }
        if (!pool.isShutdown()) pool.execute(() -> {
            if (!key.equals(iv.getTag())) return;
            try {
                BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
                if (item.entryName != null && cbzZip != null) { InputStream is = cbzZip.getInputStream(cbzZip.getEntry(item.entryName)); BitmapFactory.decodeStream(is, null, o); is.close(); }
                else BitmapFactory.decodeFile(item.file.getAbsolutePath(), o);
                if (o.outWidth <= 0 || o.outHeight <= 0) return;
                int s = 1; while ((o.outWidth / s) > tw * 1.4) s *= 2;
                o.inJustDecodeBounds = false; o.inSampleSize = s; o.inPreferredConfig = CoverLoader.use32Bit ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565;
                Bitmap tmp = (item.entryName != null && cbzZip != null) ? decodeZip(item.entryName, o) : BitmapFactory.decodeFile(item.file.getAbsolutePath(), o);
                if (tmp == null && s > 1) { o.inSampleSize = 1; tmp = (item.entryName != null && cbzZip != null) ? decodeZip(item.entryName, o) : BitmapFactory.decodeFile(item.file.getAbsolutePath(), o); }
                if (tmp != null && fw && cropBorders) tmp = autoCropBitmap(tmp);
                final Bitmap bmp = tmp;
                if (bmp != null) { memCache.put(key, bmp); ui.post(() -> { if (key.equals(iv.getTag())) applyBitmap(iv, bmp, fw); }); }
            } catch (Exception ignored) {}
        });
    }

    private Bitmap decodeZip(String entry, BitmapFactory.Options o) throws Exception {
        InputStream is = cbzZip.getInputStream(cbzZip.getEntry(entry)); Bitmap b = BitmapFactory.decodeStream(is, null, o); is.close(); return b;
    }

    private void applyBitmap(ImageView iv, Bitmap bmp, boolean fw) {
        if (fw) {
            int sw = act.getResources().getDisplayMetrics().widthPixels;
            int h = (int) ((float) sw * bmp.getHeight() / bmp.getWidth());
            ViewGroup.LayoutParams lp = iv.getLayoutParams();
            if (lp != null && (lp.width != sw || lp.height != h)) { lp.width = sw; lp.height = h; iv.setLayoutParams(lp); }
            iv.setColorFilter(CoverLoader.CONTRAST);
        }
        iv.setImageBitmap(bmp);
    }

    private Bitmap autoCropBitmap(Bitmap src) {
        try {
            int w = src.getWidth(), h = src.getHeight(); if (w < 80 || h < 80) return src;
            int bg = src.getPixel(2, 2), br = Color.red(bg), bgc = Color.green(bg), bb = Color.blue(bg);
            int top = 0, bot = h - 1, left = 0, right = w - 1, step = 4, tol = 28;
            for (int y = 0; y < h / 3; y += step) { boolean e = true; for (int x = 0; x < w; x += step) { int c = src.getPixel(x, y); if (Math.abs(Color.red(c) - br) > tol || Math.abs(Color.green(c) - bgc) > tol || Math.abs(Color.blue(c) - bb) > tol) { e = false; break; } } if (!e) break; top = y; }
            for (int y = h - 1; y > h * 2 / 3; y -= step) { boolean e = true; for (int x = 0; x < w; x += step) { int c = src.getPixel(x, y); if (Math.abs(Color.red(c) - br) > tol || Math.abs(Color.green(c) - bgc) > tol || Math.abs(Color.blue(c) - bb) > tol) { e = false; break; } } if (!e) break; bot = y; }
            for (int x = 0; x < w / 4; x += step) { boolean e = true; for (int y = top; y <= bot; y += step) { int c = src.getPixel(x, y); if (Math.abs(Color.red(c) - br) > tol || Math.abs(Color.green(c) - bgc) > tol || Math.abs(Color.blue(c) - bb) > tol) { e = false; break; } } if (!e) break; left = x; }
            for (int x = w - 1; x > w * 3 / 4; x -= step) { boolean e = true; for (int y = top; y <= bot; y += step) { int c = src.getPixel(x, y); if (Math.abs(Color.red(c) - br) > tol || Math.abs(Color.green(c) - bgc) > tol || Math.abs(Color.blue(c) - bb) > tol) { e = false; break; } } if (!e) break; right = x; }
            int nw = right - left + 1, nh = bot - top + 1;
            if (nw > w * 0.5f && nh > h * 0.5f && (nw < w - 8 || nh < h - 8)) { Bitmap r = Bitmap.createBitmap(src, left, top, nw, nh); src.recycle(); return r; }
        } catch (Exception ignored) {}
        return src;
    }
    private class GridAdapter extends BaseAdapter {
        private int cw, ch;
        GridAdapter() { updateCellSize(); }
        void updateCellSize() { int sw = act.getResources().getDisplayMetrics().widthPixels; cw = Math.max(1, (sw - UiKit.dp(act, numCols + 1)) / numCols); ch = (int)(cw * 1.45f); }
        public int getCount() { return pages.size(); }
        public Object getItem(int i) { return pages.get(i); }
        public long getItemId(int i) { return i; }
        public View getView(int pos, View cv, ViewGroup p) {
            FrameLayout cell; ImageView iv; TextView num;
            if (cv == null) {
                cell = new FrameLayout(act); cell.setBackground(UiKit.boxBg(0x66181818, 0x22FFFFFF, 1, UiKit.dp(act, 4))); cell.setClipToOutline(true);
                iv = new ImageView(act); iv.setScaleType(ImageView.ScaleType.CENTER_CROP); cell.addView(iv, new FrameLayout.LayoutParams(-1, -1));
                num = new TextView(act); num.setBackgroundColor(0xB8000000); num.setTextColor(0xFFCCCCCC); num.setTextSize(10f);
                num.setPadding(UiKit.dp(act, 4), UiKit.dp(act, 1), UiKit.dp(act, 4), UiKit.dp(act, 1));
                cell.setOnTouchListener((v, ev) -> {
                    int ac = ev.getActionMasked();
                    if (ac == MotionEvent.ACTION_DOWN) { v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(100).start(); v.postDelayed(() -> { v.animate().cancel(); v.setScaleX(1f); v.setScaleY(1f); }, 160); }
                    else if (ac == MotionEvent.ACTION_UP || ac == MotionEvent.ACTION_CANCEL) { v.animate().cancel(); v.setScaleX(1f); v.setScaleY(1f); }
                    return false;
                });
                FrameLayout.LayoutParams nlp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END); nlp.setMargins(0, 0, UiKit.dp(act, 2), UiKit.dp(act, 2));
                cell.addView(num, nlp);
            } else { cell = (FrameLayout) cv; cell.animate().cancel(); cell.setScaleX(1f); cell.setScaleY(1f); iv = (ImageView) cell.getChildAt(0); num = (TextView) cell.getChildAt(1); }
            ViewGroup.LayoutParams lp = cell.getLayoutParams();
            if (lp == null) cell.setLayoutParams(new AbsListView.LayoutParams(cw, ch));
            else if (lp.width != cw || lp.height != ch) { lp.width = cw; lp.height = ch; cell.setLayoutParams(lp); }
            num.setText(String.valueOf(pos + 1)); loadPageAsync(pages.get(pos), cw, iv, false); return cell;
        }
    }

    private class ReaderAdapter extends BaseAdapter {
        public int getCount() { return pages.size(); }
        public Object getItem(int i) { return pages.get(i); }
        public long getItemId(int i) { return i; }
        public View getView(int pos, View cv, ViewGroup p) {
            int sw = act.getResources().getDisplayMetrics().widthPixels;
            ImageView iv = (cv instanceof ImageView) ? (ImageView) cv : new ImageView(act);
            iv.setScaleType(ImageView.ScaleType.FIT_XY);
            ViewGroup.LayoutParams lp = iv.getLayoutParams();
            if (lp == null) iv.setLayoutParams(new AbsListView.LayoutParams(sw, (int)(sw * 1.4f)));
            loadPageAsync(pages.get(pos), sw, iv, true); return iv;
        }
    }

    private static class ZoomLayout extends FrameLayout {
        private float scale = 1f, posX = 0f, posY = 0f, lastX = 0f, lastY = 0f;
        private boolean isScaling = false;
        private final ScaleGestureDetector sgd;
        private final GestureDetector gd;
        public ZoomLayout(Context ctx) {
            super(ctx);
            sgd = new ScaleGestureDetector(ctx, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                public boolean onScaleBegin(ScaleGestureDetector d) { isScaling = true; return true; }
                public boolean onScale(ScaleGestureDetector d) {
                    float prev = scale; scale = Math.max(1f, Math.min(3.5f, scale * d.getScaleFactor()));
                    if (scale == 1f) { posX = 0f; posY = 0f; }
                    else { float f = scale / prev; posX = d.getFocusX() - (d.getFocusX() - posX) * f; posY = d.getFocusY() - (d.getFocusY() - posY) * f; clamp(); }
                    invalidate(); return true;
                }
                public void onScaleEnd(ScaleGestureDetector d) { isScaling = false; }
            });
            gd = new GestureDetector(ctx, new GestureDetector.SimpleOnGestureListener() {
                public boolean onDoubleTap(MotionEvent e) {
                    if (scale > 1.05f) { scale = 1f; posX = 0f; posY = 0f; }
                    else { scale = 2.2f; posX = e.getX() * (1f - scale); posY = e.getY() * (1f - scale); clamp(); }
                    invalidate(); return true;
                }
            });
        }
        public boolean isZoomed() { return scale > 1.05f; }
        private void clamp() { posX = Math.max(getWidth() * (1f - scale), Math.min(0f, posX)); posY = Math.max(getHeight() * (1f - scale), Math.min(0f, posY)); }
        @Override public boolean dispatchTouchEvent(MotionEvent ev) {
            sgd.onTouchEvent(ev); gd.onTouchEvent(ev); int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) { lastX = ev.getX(); lastY = ev.getY(); }
            else if (act == MotionEvent.ACTION_MOVE && scale > 1.01f && !isScaling && ev.getPointerCount() == 1) {
                posX += ev.getX() - lastX; posY += ev.getY() - lastY; clamp(); lastX = ev.getX(); lastY = ev.getY(); invalidate(); return true;
            }
            if (isScaling || ev.getPointerCount() > 1) return true;
            MotionEvent tr = MotionEvent.obtain(ev); tr.setLocation((ev.getX() - posX) / scale, (ev.getY() - posY) / scale);
            boolean r = super.dispatchTouchEvent(tr); tr.recycle(); return r;
        }
        @Override protected void dispatchDraw(Canvas c) { c.save(); c.translate(posX, posY); c.scale(scale, scale); super.dispatchDraw(c); c.restore(); }
    }
}
