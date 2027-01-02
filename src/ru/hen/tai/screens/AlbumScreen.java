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
    private final ComicRepo repo; private final DbStore dbStore; private final Set<String> favPics = new HashSet<>();
    private final SwipeDeckView deck;
    private final Set<String> favSet;
    private final Runnable onAlbumUpdated;
    private final String albumPath, folderTitle, initialFileName;

    private final List<PageItem> pages = new ArrayList<>();
    private ZipFile cbzZip = null;
    private final LruCache<String, Bitmap> memCache;
    private final ExecutorService pool = Executors.newFixedThreadPool(3);
    private final Handler ui = new Handler(Looper.getMainLooper());

    private FrameLayout gridRoot, readerRoot; private FrameLayout rtlPageBox, rtlNextBox; private View readerBgLayer;
    private GridView gridView;
    private GridAdapter gridAdp;
    private ZoomLayout zoomBox;
    private ListView readerList; private ImageView rtlPageView, rtlNextView; private int curPage = 0, pendingRotDeg = 0, preparedNextIdx = -1, pendingWtTarget = -1;
    private ReaderAdapter readerAdp;
    private LinearLayout gridHeader, readerHeader;
    private TextView readerCounter, gridCounter, colsBtn;
    private UiKit.TablerIconView sunIc, cropIc, heartIc;

    private UiKit.TablerIconView modeIc, rotIc, trashIc, rtlFavBadge, rtlNextBadge; private FlashHeartView flashHeart; private boolean rtlMode = false; public static boolean stickyBright = false; private static android.database.ContentObserver brightObs; private int numCols = 3;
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
        this.act = act; this.repo = repo; this.dbStore = new DbStore(act); if (path != null) favPics.addAll(dbStore.getAlbumFavPics(path)); this.deck = deck;
        this.albumPath = path; this.folderTitle = title != null ? title : "";
        this.initialFileName = initFile; this.favSet = favSet; this.onAlbumUpdated = onAlbumUpdated;

        SharedPreferences sp = act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE);
        numCols = activeGalCols();
        cropBorders = sp.getBoolean("crop_borders", false); rtlMode = sp.getBoolean("rtl_page_mode", false);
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
        if (false) initAvifDecoder();
        UiKit.applyGlobalPressAnim(gridRoot); deck.push(gridRoot, animate);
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

    private String pageFavKey(PageItem it) { return it.entryName != null ? (it.file.getAbsolutePath() + "::" + it.entryName) : it.file.getAbsolutePath(); }
    private boolean isPageFav(PageItem it) { return favPics.contains(pageFavKey(it)); }
    private void updateRtlBadgePosition() {
        if (rtlFavBadge == null || rtlPageView == null) return;
        if (pages.isEmpty() || curPage < 0 || curPage >= pages.size() || !isPageFav(pages.get(curPage))) { rtlFavBadge.setVisibility(View.GONE); return; }
        android.graphics.drawable.Drawable d = rtlPageView.getDrawable();
        int dw = d != null ? d.getIntrinsicWidth() : 0, dh = d != null ? d.getIntrinsicHeight() : 0;
        int vw = rtlPageView.getWidth() > 0 ? rtlPageView.getWidth() : screenW();
        int vh = rtlPageView.getHeight() > 0 ? rtlPageView.getHeight() : act.getResources().getDisplayMetrics().heightPixels;
        if (dw > 0 && dh > 0 && vw > 0 && vh > 0) {
            float sc = Math.min((float) vw / dw, (float) vh / dh);
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) rtlFavBadge.getLayoutParams();
            lp.leftMargin = Math.max(0, Math.round((vw - dw * sc) * 0.5f)) + UiKit.dp(act, 6);
            lp.topMargin = Math.max(0, Math.round((vh - dh * sc) * 0.5f)) + UiKit.dp(act, 6);
            rtlFavBadge.setLayoutParams(lp); rtlFavBadge.setVisibility(View.VISIBLE); rtlFavBadge.bringToFront();
        } else { rtlPageView.post(this::updateRtlBadgePosition); }
    }
    private void togglePageFav(int idx, boolean showFlash) {
        if (idx < 0 || idx >= pages.size()) return;
        final PageItem it = pages.get(idx); final String k = pageFavKey(it); final boolean next = !favPics.contains(k);
        if (next) favPics.add(k); else favPics.remove(k);
        final long mt = it.file != null ? it.file.lastModified() : System.currentTimeMillis();
        final String fPath = it.file.getAbsolutePath(), ent = it.entryName;
        if (!pool.isShutdown()) pool.execute(() -> dbStore.setPicFav(fPath, ent, next, mt));
        if (gridAdp != null) gridAdp.notifyDataSetChanged();
        if (readerAdp != null) readerAdp.notifyDataSetChanged();
        if (idx == curPage) updateRtlBadgePosition();
        if (showFlash && flashHeart != null) {
            flashHeart.bringToFront();
            flashHeart.trigger(next);
        }
    }
    public boolean isReaderTop() { return readerOpened; }
    public boolean canSwipeBack() { if (!isReaderTop()) return true; if (rtlMode) return false; if (zoomBox != null && zoomBox.isZoomed()) return false; return true; }

    private boolean isLand(){return act.getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;} private int activeGalCols(){SharedPreferences sp = act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE); return isLand() ? sp.getInt("gal_cols_land", 5) : sp.getInt("gal_cols", 3);} private int screenW(){return (deck != null && deck.getWidth() > 0) ? deck.getWidth() : act.getResources().getDisplayMetrics().widthPixels;} public void onConfigChanged(){numCols = activeGalCols(); if(colsBtn != null) colsBtn.setText(numCols + " ▾"); if(gridView != null && gridAdp != null){gridView.setNumColumns(numCols); gridAdp.updateCellSize(); gridAdp.notifyDataSetChanged();} if (readerAdp != null) readerAdp.notifyDataSetChanged(); if (rtlMode && rtlPageView != null) showRtlPage(curPage);} public void cleanup() {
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

        colsBtn = new TextView(act);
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
        UiKit.attachFastScrollHandle(gridView, gridRoot, hh + UiKit.dp(act, 4), UiKit.getBottomInset(act) + UiKit.dp(act, 6), (target, tot) -> gridView.setSelection(target));
    }
    private void openReaderScreen(int pos, boolean animate) {
        curPage = Math.max(0, Math.min(pos, Math.max(0, pages.size() - 1)));
        if (stickyBright) maxBright = true;
        int topIn = UiKit.getTopInset(act), hh = UiKit.dp(act, 46) + topIn;
        readerRoot = new FrameLayout(act); readerRoot.setBackgroundColor(Color.TRANSPARENT); readerBgLayer = new View(act); readerBgLayer.setBackground(ThemeManager.createPatternBg(act)); readerRoot.addView(readerBgLayer, new FrameLayout.LayoutParams(-1, -1)); zoomBox = new ZoomLayout(act);
        FrameLayout stage = new FrameLayout(act);
        readerList = new ListView(act); readerList.setDivider(null); readerList.setDividerHeight(0); readerList.setPadding(0, hh, 0, UiKit.getBottomInset(act)); readerList.setClipToPadding(false); readerList.setPadding(0, hh, 0, UiKit.getBottomInset(act)); readerList.setClipToPadding(false);
        readerList.setBackgroundColor(Color.TRANSPARENT); readerList.setCacheColorHint(Color.TRANSPARENT);
        readerList.setSelector(new ColorDrawable(Color.TRANSPARENT));
        // [РЕЖИМЫ ОКНА 4] *_wt = Вебтун (вертикальная лента), *_hg = Постраничный просмотр (Horizontal Gallery)
        final GestureDetector wtDetector_wt = new GestureDetector(act, new GestureDetector.SimpleOnGestureListener() {
            @Override public void onLongPress(MotionEvent e) {
                if (rtlMode || (zoomBox != null && (zoomBox.isZoomed() || zoomBox.isScaling || zoomBox.isPanning)) || e.getPointerCount() > 1) return;
                int pIdx = readerList.pointToPosition((int) e.getX(), (int) e.getY());
                if (pIdx >= 0 && pIdx < pages.size()) { UiKit.softVibrate(act); togglePageFav(pIdx, true); }
            }
            @Override public boolean onDoubleTap(MotionEvent e) {
                if (rtlMode || zoomBox == null) return false;
                zoomBox.toggleDoubleTap(e.getRawX(), e.getRawY());
                return true;
            }
        });
        readerList.setPadding(0, hh, 0, UiKit.getBottomInset(act)); readerList.setClipToPadding(false); readerAdp = new ReaderAdapter(); readerList.setAdapter(readerAdp);
        final TextView wtHandle_wt = new TextView(act);
        wtHandle_wt.setText("⋮");
        wtHandle_wt.setTextColor(Color.BLACK);
        wtHandle_wt.setTextSize(18f);
        wtHandle_wt.setTypeface(null, Typeface.BOLD);
        wtHandle_wt.setGravity(Gravity.CENTER);
        wtHandle_wt.setBackground(UiKit.boxBg(ThemeManager.get().accent, 0x66000000, UiKit.dp(act, 1), UiKit.dp(act, 14)));
        wtHandle_wt.setAlpha(0f);
        wtHandle_wt.setVisibility(View.GONE);
        final boolean[] draggingHandle_wt = {false};
        final Runnable hideHandle_wt = () -> {
            if (!draggingHandle_wt[0]) wtHandle_wt.animate().alpha(0f).setDuration(220).withEndAction(() -> {
                if (!draggingHandle_wt[0] && wtHandle_wt.getAlpha() <= 0.05f) wtHandle_wt.setVisibility(View.GONE);
            }).start();
        };
        wtHandle_wt.setOnTouchListener((hv, ev) -> {
            if (rtlMode || pages.isEmpty()) return false;
            int ac = ev.getActionMasked();
            float topLim = UiKit.getTopInset(act) + UiKit.dp(act, 52);
            float botLim = Math.max(topLim + 1f, readerRoot.getHeight() - UiKit.getBottomInset(act) - UiKit.dp(act, 60));
            if (ac == MotionEvent.ACTION_DOWN) { pendingWtTarget = -1;
                draggingHandle_wt[0] = true;
                wtHandle_wt.animate().cancel();
                wtHandle_wt.setAlpha(1f);
                return true;
            } else if (ac == MotionEvent.ACTION_MOVE) {
                float ny = Math.max(topLim, Math.min(botLim, ev.getRawY() - UiKit.dp(act, 27)));
                wtHandle_wt.setTranslationY(ny);
                float ratio = (ny - topLim) / Math.max(1f, botLim - topLim);
                int target = Math.max(0, Math.min(pages.size() - 1, Math.round(ratio * (pages.size() - 1))));
                curPage = target;
                readerList.setSelectionFromTop(target, UiKit.getTopInset(act) + UiKit.dp(act, 46));
                if (readerCounter != null) readerCounter.setText((target + 1) + " / " + pages.size());
                return true;
            } else if (ac == MotionEvent.ACTION_UP || ac == MotionEvent.ACTION_CANCEL) {
                draggingHandle_wt[0] = false;
                ui.removeCallbacks(hideHandle_wt);
                ui.postDelayed(hideHandle_wt, 1100);
                return true;
            }
            return false;
        });
        readerList.setOnScrollListener(new AbsListView.OnScrollListener() {
            public void onScrollStateChanged(AbsListView v, int s) {
                if (rtlMode || pages.size() <= 1) return;
                if (s != SCROLL_STATE_IDLE) {
                    ui.removeCallbacks(hideHandle_wt);
                    if (wtHandle_wt.getVisibility() != View.VISIBLE) { wtHandle_wt.setVisibility(View.VISIBLE); wtHandle_wt.bringToFront(); }
                    wtHandle_wt.animate().cancel();
                    wtHandle_wt.setAlpha(0.95f);
                } else {
                    ui.removeCallbacks(hideHandle_wt);
                    ui.postDelayed(hideHandle_wt, 1000);
                }
            }
            public void onScroll(AbsListView v, int f, int vis, int tot) {
                if (!rtlMode && tot > 0) {
                    curPage = f;
                    if (readerCounter != null) readerCounter.setText((f + 1) + " / " + tot);
                    if (!draggingHandle_wt[0] && tot > 1 && readerRoot != null && readerRoot.getHeight() > 0) {
                        float topLim = UiKit.getTopInset(act) + UiKit.dp(act, 52);
                        float botLim = Math.max(topLim + 1f, readerRoot.getHeight() - UiKit.getBottomInset(act) - UiKit.dp(act, 60));
                        float ratio = (float) f / Math.max(1, tot - 1);
                        wtHandle_wt.setTranslationY(topLim + ratio * (botLim - topLim));
                    }
                }
            }
        });
        stage.addView(readerList, new FrameLayout.LayoutParams(-1, -1));
        rtlPageBox = new FrameLayout(act);
        rtlPageView = new ImageView(act); rtlPageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        rtlPageView.setColorFilter(CoverLoader.CONTRAST);
        rtlPageBox.addView(rtlPageView, new FrameLayout.LayoutParams(-1, -1));
        rtlFavBadge = new UiKit.TablerIconView(act, UiKit.TablerIconView.HEART);
        rtlFavBadge.setState(0xFFFF1744, true, true);
        rtlFavBadge.setVisibility(View.GONE);
        rtlPageBox.addView(rtlFavBadge, new FrameLayout.LayoutParams(UiKit.dp(act, 17), UiKit.dp(act, 17), Gravity.TOP | Gravity.START));
        stage.addView(rtlPageBox, new FrameLayout.LayoutParams(-1, -1));
        rtlNextBox = new FrameLayout(act);
        rtlNextView = new ImageView(act); rtlNextView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        rtlNextView.setColorFilter(CoverLoader.CONTRAST);
        rtlNextBox.addView(rtlNextView, new FrameLayout.LayoutParams(-1, -1));
        rtlNextBadge = new UiKit.TablerIconView(act, UiKit.TablerIconView.HEART);
        rtlNextBadge.setState(0xFFFF1744, true, true);
        rtlNextBadge.setVisibility(View.GONE);
        rtlNextBox.addView(rtlNextBadge, new FrameLayout.LayoutParams(UiKit.dp(act, 17), UiKit.dp(act, 17), Gravity.TOP | Gravity.START));
        rtlNextBox.setVisibility(View.GONE);
        stage.addView(rtlNextBox, new FrameLayout.LayoutParams(-1, -1));
        flashHeart = new FlashHeartView(act);
        readerRoot.addView(flashHeart, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams hlp_wt = new FrameLayout.LayoutParams(UiKit.dp(act, 30), UiKit.dp(act, 54), Gravity.TOP | Gravity.END);
        hlp_wt.rightMargin = UiKit.dp(act, 4);
        readerRoot.addView(wtHandle_wt, hlp_wt);
        zoomBox.addView(stage, new FrameLayout.LayoutParams(-1, -1));
        readerRoot.addView(zoomBox, new FrameLayout.LayoutParams(-1, -1));
        readerHeader = new LinearLayout(act); readerHeader.setGravity(Gravity.CENTER_VERTICAL);
        readerHeader.setBackgroundColor(ThemeManager.get().panelBg);
        readerHeader.setPadding(UiKit.dp(act, 8), topIn, UiKit.dp(act, 8), 0);
        UiKit.TablerIconView backIc = new UiKit.TablerIconView(act, UiKit.TablerIconView.BACK);
        backIc.setState(Color.WHITE, false, false); backIc.setOnClickListener(v -> deck.pop(true));
        readerHeader.addView(backIc, new LinearLayout.LayoutParams(UiKit.dp(act, 36), UiKit.dp(act, 36)));
        TextView title = new TextView(act); title.setText(folderTitle); title.setTextColor(Color.WHITE);
        title.setTextSize(14f); title.setSingleLine(true); title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        readerHeader.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        int bsz = UiKit.dp(act, 36), padIc = UiKit.dp(act, 7);
        sunIc = new UiKit.TablerIconView(act, UiKit.TablerIconView.SUN); sunIc.setPadding(padIc, padIc, padIc, padIc);
        sunIc.setState(maxBright ? (stickyBright ? 0xFFFF9100 : 0xFFFFD54F) : 0xFFDDDDDD, false, false);
        sunIc.setOnClickListener(v -> { sunIc.playAnim(); applyBright(!maxBright, false); });
        sunIc.setOnLongClickListener(v -> { UiKit.softVibrate(act); sunIc.playAnim(); applyBright(true, true); Toast.makeText(act, "Яркость 100% закреплена", Toast.LENGTH_SHORT).show(); return true; });
        readerHeader.addView(sunIc, new LinearLayout.LayoutParams(bsz, bsz));
        cropIc = new UiKit.TablerIconView(act, UiKit.TablerIconView.CROP); cropIc.setPadding(padIc, padIc, padIc, padIc);
        cropIc.setState(cropBorders ? ThemeManager.get().accent : 0xFFDDDDDD, false, false);
        cropIc.setOnClickListener(v -> { cropIc.playAnim(); cropBorders = !cropBorders; act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).edit().putBoolean("crop_borders", cropBorders).apply(); cropIc.setState(cropBorders ? ThemeManager.get().accent : 0xFFDDDDDD, false, false); memCache.evictAll(); readerAdp.notifyDataSetChanged(); if (rtlMode) showRtlPage(curPage); });
        readerHeader.addView(cropIc, new LinearLayout.LayoutParams(bsz, bsz));
        modeIc = new UiKit.TablerIconView(act, UiKit.TablerIconView.READ_MODE); modeIc.setPadding(padIc, padIc, padIc, padIc);
        modeIc.setState(rtlMode ? ThemeManager.get().accent : 0xFFDDDDDD, false, false);
        modeIc.setOnClickListener(v -> { modeIc.playAnim(); rtlMode = !rtlMode; act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).edit().putBoolean("rtl_page_mode", rtlMode).apply(); modeIc.setState(rtlMode ? ThemeManager.get().accent : 0xFFDDDDDD, false, false); rotIc.setVisibility(rtlMode ? View.VISIBLE : View.GONE); if (trashIc != null) trashIc.setVisibility(rtlMode ? View.VISIBLE : View.GONE); applyReaderMode(curPage); });
        readerHeader.addView(modeIc, new LinearLayout.LayoutParams(bsz, bsz));
        rotIc = new UiKit.TablerIconView(act, UiKit.TablerIconView.ROTATE); rotIc.setPadding(padIc, padIc, padIc, padIc);
        rotIc.setState(0xFFDDDDDD, false, false); rotIc.setVisibility(rtlMode ? View.VISIBLE : View.GONE); if (trashIc != null) trashIc.setVisibility(rtlMode ? View.VISIBLE : View.GONE);
        rotIc.setOnClickListener(v -> { rotIc.playAnim(); rotateCurrentPage90(); });
        readerHeader.addView(rotIc, new LinearLayout.LayoutParams(bsz, bsz)); trashIc = new UiKit.TablerIconView(act, UiKit.TablerIconView.TRASH); trashIc.setPadding(padIc, padIc, padIc, padIc); trashIc.setState(0xFFFF6B6B, false, false); trashIc.setVisibility(rtlMode ? View.VISIBLE : View.GONE); trashIc.setOnClickListener(v -> { trashIc.playAnim(); confirmDeletePage(curPage); }); readerHeader.addView(trashIc, new LinearLayout.LayoutParams(bsz, bsz));
        heartIc = new UiKit.TablerIconView(act, UiKit.TablerIconView.HEART); heartIc.setPadding(padIc, padIc, padIc, padIc);
        heartIc.setState(isAlbumFav ? 0xFFFF1744 : 0xFFDDDDDD, isAlbumFav, false);
        heartIc.setOnClickListener(v -> {
            if (albumPath == null || albumPath.isEmpty()) return;
            if (isAlbumFav) favSet.remove(albumPath); else favSet.add(albumPath);
            isAlbumFav = !isAlbumFav;
            repo.saveStringSetPref("favorites_json", favSet); dbStore.setItemFlags(albumPath, isAlbumFav, repo.getStringSetPref("todo_json").contains(albumPath));
            heartIc.setState(isAlbumFav ? 0xFFFF1744 : 0xFFDDDDDD, isAlbumFav, false);
            heartIc.playAnim();
            if (onAlbumUpdated != null) onAlbumUpdated.run();
            Toast.makeText(act, isAlbumFav ? "Добавлено в избранное" : "Убрано из избранного", Toast.LENGTH_SHORT).show();
        });
        readerHeader.addView(heartIc, new LinearLayout.LayoutParams(bsz, bsz));
        readerCounter = new TextView(act); readerCounter.setText((curPage + 1) + " / " + pages.size()); readerCounter.setTextColor(0xFFBBBBBB); readerCounter.setTextSize(12f); readerCounter.setPadding(UiKit.dp(act, 6), 0, UiKit.dp(act, 4), 0);
        readerHeader.addView(readerCounter); readerRoot.addView(readerHeader, new FrameLayout.LayoutParams(-1, hh));
        attachScrollHide(readerList, readerHeader, wtDetector_wt); attachRtlGestures(rtlPageBox); attachRtlGestures(rtlNextBox); UiKit.attachFastScrollHandle(readerList, readerRoot, hh + UiKit.dp(act, 4), UiKit.getBottomInset(act) + UiKit.dp(act, 6), (target, tot) -> {
            if (!rtlMode) {
                pendingWtTarget = -1;
                curPage = target;
                readerList.setSelectionFromTop(target, hh);
                if (readerCounter != null) readerCounter.setText((target + 1) + " / " + tot);
            }
        });
        readerList.getViewTreeObserver().addOnScrollChangedListener(() -> {
            if (!rtlMode && readerList != null && readerList.getVisibility() == View.VISIBLE && !pages.isEmpty()) {
                int f = readerList.getFirstVisiblePosition();
                if (pendingWtTarget >= 0) {
                    if (f == pendingWtTarget) pendingWtTarget = -1;
                    else { readerList.setSelectionFromTop(pendingWtTarget, hh); return; }
                }
                curPage = f;
                if (readerCounter != null) readerCounter.setText((f + 1) + " / " + pages.size());
            }
        });
        UiKit.applyGlobalPressAnim(readerRoot);
        readerOpened = true;
        deck.push(readerRoot, animate); applyReaderMode(curPage);
    }
    public static void clearStickyBright(Activity act) {
        stickyBright = false;
        if (brightObs != null) { try { act.getContentResolver().unregisterContentObserver(brightObs); } catch (Exception ignored) {} brightObs = null; }
        WindowManager.LayoutParams lp = act.getWindow().getAttributes();
        if (lp.screenBrightness > 0f) { lp.screenBrightness = -1f; act.getWindow().setAttributes(lp); }
    }
    private void applyBright(boolean on, boolean sticky) {
        maxBright = on;
        if (!on) { clearStickyBright(act); }
        else {
            stickyBright = sticky;
            WindowManager.LayoutParams lp = act.getWindow().getAttributes();
            lp.screenBrightness = 1.0f; act.getWindow().setAttributes(lp);
            if (sticky && brightObs == null) {
                brightObs = new android.database.ContentObserver(ui) {
                    @Override public void onChange(boolean self) { clearStickyBright(act); maxBright = false; if (sunIc != null) sunIc.setState(0xFFDDDDDD, false, false); }
                };
                act.getContentResolver().registerContentObserver(android.provider.Settings.System.getUriFor(android.provider.Settings.System.SCREEN_BRIGHTNESS), false, brightObs);
            }
        }
        if (sunIc != null) sunIc.setState(maxBright ? (stickyBright ? 0xFFFF9100 : 0xFFFFD54F) : 0xFFDDDDDD, false, false);
    }
    private void applyReaderMode(int p) {
        curPage = Math.max(0, Math.min(p, Math.max(0, pages.size() - 1)));
        if (zoomBox != null) zoomBox.resetZoom();
        if (rtlMode) { readerList.setVisibility(View.GONE); rtlPageBox.setVisibility(View.VISIBLE); showRtlPage(curPage); }
        else { rtlPageBox.setVisibility(View.GONE); if (rtlNextBox != null) rtlNextBox.setVisibility(View.GONE); if (rtlFavBadge != null) rtlFavBadge.setVisibility(View.GONE); readerList.setVisibility(View.VISIBLE);
            readerList.setAdapter(readerAdp);
            final int tp = curPage, to = UiKit.getTopInset(act) + UiKit.dp(act, 46);
            pendingWtTarget = tp > 0 ? tp : -1;
            readerList.setSelectionFromTop(tp, to);
            final Runnable jumpWt = () -> {
                if (readerList != null && !rtlMode && tp >= 0 && tp < pages.size()) {
                    readerList.setSelectionFromTop(tp, to);
                    curPage = tp;
                    if (readerCounter != null) readerCounter.setText((curPage + 1) + " / " + pages.size());
                }
            };
            readerList.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                @Override public void onGlobalLayout() {
                    if (readerList != null && readerList.getHeight() > 0) {
                        readerList.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                        jumpWt.run();
                        readerList.postDelayed(jumpWt, 140);
                    }
                }
            });
            readerList.post(jumpWt); if (readerCounter != null && !pages.isEmpty()) readerCounter.setText((curPage + 1) + " / " + pages.size()); }
    }
    private void preloadPage(int idx) {
        if (idx < 0 || idx >= pages.size() || pool.isShutdown()) return;
        final PageItem item = pages.get(idx);
        final int tw = screenW();
        final String key = (item.entryName != null ? item.entryName : item.file.getAbsolutePath()) + "_" + tw + (cropBorders ? "_c" : "");
        if (memCache.get(key) != null) return;
        pool.execute(() -> {
            if (memCache.get(key) != null) return;
            try {
                if (item.sortKey.toLowerCase().endsWith(".avif") && AvifNative.isAvailable()) { Bitmap tmp; if (item.entryName != null && cbzZip != null) { InputStream is = cbzZip.getInputStream(cbzZip.getEntry(item.entryName)); tmp = AvifNative.decodeStream(is, tw); is.close(); } else tmp = AvifNative.decodeFile(item.file, tw); if (tmp != null && cropBorders) tmp = autoCropBitmap(tmp); if (tmp != null) memCache.put(key, tmp); return; }
                BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
                if (item.entryName != null && cbzZip != null) { InputStream is = cbzZip.getInputStream(cbzZip.getEntry(item.entryName)); BitmapFactory.decodeStream(is, null, o); is.close(); }
                else BitmapFactory.decodeFile(item.file.getAbsolutePath(), o);
                if (o.outWidth <= 0 || o.outHeight <= 0) return;
                int s = 1; while ((o.outWidth / s) > tw * 1.4) s *= 2;
                o.inJustDecodeBounds = false; o.inSampleSize = s;
                o.inPreferredConfig = CoverLoader.use32Bit ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565;
                Bitmap tmp = (item.entryName != null && cbzZip != null) ? decodeZip(item.entryName, o) : BitmapFactory.decodeFile(item.file.getAbsolutePath(), o);
                if (tmp != null && cropBorders) tmp = autoCropBitmap(tmp);
                if (tmp != null) memCache.put(key, tmp);
            } catch (Exception ignored) {}
        });
    }
    private void showRtlPage(int idx) {
        if (pages.isEmpty()) return;
        if (pendingRotDeg != 0 && idx != curPage) flushPendingRotation();
        curPage = Math.max(0, Math.min(idx, pages.size() - 1));
        if (zoomBox != null) zoomBox.resetZoom();
        if (readerCounter != null) readerCounter.setText((curPage + 1) + " / " + pages.size());
        loadPageAsync(pages.get(curPage), screenW(), rtlPageView, false); updateRtlBadgePosition();
        preloadPage(curPage + 1);
        preloadPage(curPage - 1);
    }
    private void positionBadgeFor(ImageView iv, UiKit.TablerIconView badge, int pageIdx) {
        if (badge == null || iv == null) return;
        if (pageIdx < 0 || pageIdx >= pages.size() || !isPageFav(pages.get(pageIdx))) { badge.setVisibility(View.GONE); return; }
        android.graphics.drawable.Drawable d = iv.getDrawable();
        int dw = d != null ? d.getIntrinsicWidth() : 0, dh = d != null ? d.getIntrinsicHeight() : 0;
        int vw = iv.getWidth() > 0 ? iv.getWidth() : screenW();
        int vh = iv.getHeight() > 0 ? iv.getHeight() : act.getResources().getDisplayMetrics().heightPixels;
        if (dw > 0 && dh > 0 && vw > 0 && vh > 0) {
            float sc = Math.min((float) vw / dw, (float) vh / dh);
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) badge.getLayoutParams();
            lp.leftMargin = Math.max(0, Math.round((vw - dw * sc) * 0.5f)) + UiKit.dp(act, 6);
            lp.topMargin = Math.max(0, Math.round((vh - dh * sc) * 0.5f)) + UiKit.dp(act, 6);
            badge.setLayoutParams(lp); badge.setVisibility(View.VISIBLE); badge.bringToFront();
        } else { iv.post(() -> positionBadgeFor(iv, badge, pageIdx)); }
    }
    private void prepareNextSlot(int targetIdx) {
        if (targetIdx < 0 || targetIdx >= pages.size() || rtlNextBox == null || rtlNextView == null) { preparedNextIdx = -1; return; }
        if (preparedNextIdx == targetIdx && rtlNextBox.getVisibility() == View.VISIBLE) return;
        preparedNextIdx = targetIdx;
        rtlNextBox.setVisibility(View.VISIBLE);
        loadPageAsync(pages.get(targetIdx), screenW(), rtlNextView, false);
        positionBadgeFor(rtlNextView, rtlNextBadge, targetIdx);
    }
    private void finishHorizontalRibbon(final int targetIdx, boolean fromRight) {
        final float w = Math.max(1f, screenW());
        if (targetIdx < 0 || targetIdx >= pages.size() || targetIdx == curPage || rtlNextBox == null) {
            rtlPageBox.animate().translationX(0f).setDuration(140).start();
            if (rtlNextBox != null && rtlNextBox.getVisibility() == View.VISIBLE) {
                float backX = fromRight ? w : -w;
                rtlNextBox.animate().translationX(backX).setDuration(140).withEndAction(() -> { rtlNextBox.setVisibility(View.GONE); preparedNextIdx = -1; }).start();
            }
            return;
        }
        prepareNextSlot(targetIdx);
        float outX = fromRight ? -w : w;
        rtlPageBox.animate().translationX(outX).setDuration(165).setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f)).start();
        rtlNextBox.animate().translationX(0f).setDuration(165).setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f)).withEndAction(() -> {
            if (pendingRotDeg != 0) flushPendingRotation();
            curPage = targetIdx;
            if (zoomBox != null) zoomBox.resetZoom();
            if (readerCounter != null) readerCounter.setText((curPage + 1) + " / " + pages.size());
            FrameLayout tmpBox = rtlPageBox; rtlPageBox = rtlNextBox; rtlNextBox = tmpBox;
            ImageView tmpIv = rtlPageView; rtlPageView = rtlNextView; rtlNextView = tmpIv;
            UiKit.TablerIconView tmpB = rtlFavBadge; rtlFavBadge = rtlNextBadge; rtlNextBadge = tmpB;
            rtlNextBox.setVisibility(View.GONE); rtlNextBox.setTranslationX(0f);
            preparedNextIdx = -1;
            positionBadgeFor(rtlPageView, rtlFavBadge, curPage);
            preloadPage(curPage + 1); preloadPage(curPage - 1);
        }).start();
    }
    private void attachRtlGestures(View v) {
        final long[] unzoomTime = {0L};
        final GestureDetector gd = new GestureDetector(act, new GestureDetector.SimpleOnGestureListener() {
            @Override public void onLongPress(MotionEvent e) {
                if (!rtlMode || (zoomBox != null && (zoomBox.isZoomed() || zoomBox.isPanning))) return;
                UiKit.softVibrate(act); togglePageFav(curPage, true);
            }
            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                if (!rtlMode) return false;
                float w = Math.max(1f, v.getWidth());
                if (e.getX() >= w * 0.25f && e.getX() <= w * 0.75f) {
                    boolean vis = readerHeader.getTranslationY() >= -1f;
                    readerHeader.animate().translationY(vis ? -readerHeader.getHeight() : 0f).setDuration(180).start();
                }
                return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) {
                if (!rtlMode || zoomBox == null) return false;
                if (zoomBox.isZoomed()) { zoomBox.resetZoom(); unzoomTime[0] = System.currentTimeMillis(); return true; }
                float w = Math.max(1f, v.getWidth());
                if (e.getX() >= w * 0.25f && e.getX() <= w * 0.75f) {
                    if (readerHeader != null) readerHeader.animate().translationY(-readerHeader.getHeight()).setDuration(140).start();
                    zoomBox.toggleDoubleTap(e.getRawX(), e.getRawY());
                }
                return true;
            }
        });
        v.setOnTouchListener(new View.OnTouchListener() {
            float sx = 0f, sy = 0f; long st = 0L; boolean dragV = false, dragH = false, moved = false;
            public boolean onTouch(View view, MotionEvent ev) {
                if (!rtlMode) return false;
                gd.onTouchEvent(ev);
                if ((zoomBox != null && zoomBox.isZoomed()) || ev.getPointerCount() > 1) return true;
                float w = Math.max(1f, screenW()), slop = UiKit.dp(act, 18);
                int ac = ev.getActionMasked();
                if (ac == MotionEvent.ACTION_DOWN) {
                    sx = ev.getRawX(); sy = ev.getRawY(); st = System.currentTimeMillis();
                    dragV = false; dragH = false; moved = false;
                    return true;
                }
                if (ac == MotionEvent.ACTION_MOVE) {
                    float dx = ev.getRawX() - sx, dy = ev.getRawY() - sy;
                    if (Math.abs(dx) > UiKit.dp(act, 10) || Math.abs(dy) > UiKit.dp(act, 10)) moved = true;
                    if (!dragV && !dragH) {
                        if (Math.abs(dy) > slop && Math.abs(dy) > Math.abs(dx) * 1.25f) {
                            dragV = true;
                            if (readerHeader != null) readerHeader.animate().translationY(-readerHeader.getHeight()).setDuration(100).start();
                            if (gridRoot != null) { gridRoot.setVisibility(View.VISIBLE); gridRoot.setTranslationX(0f); }
                        } else if (Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.15f) {
                            dragH = true;
                        }
                    }
                    if (dragV && rtlPageBox != null) {
                        float h = Math.max(1f, readerRoot.getHeight()), prog = Math.min(1f, Math.abs(dy) / (h * 0.22f));
                        rtlPageBox.setTranslationY(dy); float k = 1f - 0.14f * prog;
                        rtlPageBox.setScaleX(k); rtlPageBox.setScaleY(k);
                        if (readerBgLayer != null) readerBgLayer.setAlpha(1f - prog);
                        return true;
                    }
                    if (dragH && rtlPageBox != null) {
                        rtlPageBox.setTranslationX(dx);
                        if (dx < 0 && curPage + 1 < pages.size()) {
                            prepareNextSlot(curPage + 1);
                            rtlNextBox.setTranslationX(w + dx);
                        } else if (dx > 0 && curPage - 1 >= 0) {
                            prepareNextSlot(curPage - 1);
                            rtlNextBox.setTranslationX(-w + dx);
                        } else if (rtlNextBox != null) {
                            rtlNextBox.setVisibility(View.GONE);
                        }
                        return true;
                    }
                }
                if (ac == MotionEvent.ACTION_UP || ac == MotionEvent.ACTION_CANCEL) {
                    float dx = ev.getRawX() - sx, dy = ev.getRawY() - sy;
                    if (dragV && rtlPageBox != null) {
                        dragV = false; float h = Math.max(1f, readerRoot.getHeight());
                        if (ac == MotionEvent.ACTION_UP && Math.abs(dy) > h * 0.16f) {
                            if (readerBgLayer != null) readerBgLayer.animate().alpha(0f).setDuration(120).start();
                            rtlPageBox.animate().translationY(dy > 0 ? h : -h).alpha(0f).setDuration(130).withEndAction(() -> deck.pop(false)).start();
                        } else {
                            if (readerBgLayer != null) readerBgLayer.animate().alpha(1f).setDuration(150).start();
                            rtlPageBox.animate().translationY(0f).scaleX(1f).scaleY(1f).setDuration(150).withEndAction(() -> { if (gridRoot != null) gridRoot.setVisibility(View.GONE); }).start();
                        }
                        return true;
                    }
                    if (dragH && rtlPageBox != null) {
                        dragH = false;
                        float thresh = UiKit.dp(act, 40);
                        if (ac == MotionEvent.ACTION_UP && dx < -thresh && curPage + 1 < pages.size()) finishHorizontalRibbon(curPage + 1, true);
                        else if (ac == MotionEvent.ACTION_UP && dx > thresh && curPage - 1 >= 0) finishHorizontalRibbon(curPage - 1, false);
                        else finishHorizontalRibbon(curPage, dx < 0);
                        return true;
                    }
                    boolean inCenter = (ev.getX() >= w * 0.25f && ev.getX() <= w * 0.75f);
                    if (ac == MotionEvent.ACTION_UP && !moved && System.currentTimeMillis() - st < 320 && System.currentTimeMillis() - unzoomTime[0] > 350 && !inCenter) {
                        if (ev.getX() > w * 0.75f && curPage + 1 < pages.size()) showRtlPage(curPage + 1);
                        else if (ev.getX() < w * 0.25f && curPage - 1 >= 0) showRtlPage(curPage - 1);
                    }
                    return true;
                }
                return false;
            }
        });
    }
    private void flushPendingRotation() {
        final int deg = pendingRotDeg;
        pendingRotDeg = 0;
        if (deg == 0 || pages.isEmpty() || curPage < 0 || curPage >= pages.size() || pool.isShutdown()) return;
        final PageItem item = pages.get(curPage);
        pool.execute(() -> {
            try {
                Bitmap src = (item.entryName != null && cbzZip != null) ? decodeZip(item.entryName, null) : BitmapFactory.decodeFile(item.file.getAbsolutePath());
                if (src == null) return;
                Matrix m = new Matrix(); m.postRotate(deg);
                Bitmap rot = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true); src.recycle();
                boolean isPng = item.sortKey.toLowerCase().endsWith(".png");
                Bitmap.CompressFormat fmt = isPng ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG; int q = isPng ? 100 : 95;
                if (item.entryName != null && cbzZip != null) {
                    ByteArrayOutputStream baos = new ByteArrayOutputStream(); rot.compress(fmt, q, baos); rot.recycle();
                    cbzZip.close(); cbzZip = null;
                    boolean ok = repo.replaceCbzEntry(item.file, item.entryName, baos.toByteArray()); cbzZip = new ZipFile(item.file);
                    if (!ok) return;
                } else { FileOutputStream fos = new FileOutputStream(item.file); rot.compress(fmt, q, fos); fos.close(); rot.recycle(); }
                memCache.evictAll(); if (item.file != null) CoverLoader.evict("file://" + item.file.getAbsolutePath());
                ComicRepo.cleanDir(new File(act.getCacheDir(), "thumbs2"));
                ui.post(() -> { if (gridAdp != null) gridAdp.notifyDataSetChanged(); if (readerAdp != null) readerAdp.notifyDataSetChanged(); if (onAlbumUpdated != null) onAlbumUpdated.run(); });
            } catch (Exception ignored) {}
        });
    }
    private void rotateCurrentPage90() {
        if (rtlPageView == null || !(rtlPageView.getDrawable() instanceof BitmapDrawable)) return;
        Bitmap b = ((BitmapDrawable) rtlPageView.getDrawable()).getBitmap();
        if (b == null || b.isRecycled()) return;
        Matrix m = new Matrix(); m.postRotate(90f);
        Bitmap rot = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
        rtlPageView.setImageBitmap(rot);
        pendingRotDeg = (pendingRotDeg + 90) % 360;
    }
    public void onReaderPopped() { if (pendingRotDeg != 0) flushPendingRotation(); if (!stickyBright) applyBright(false, false); readerOpened = false; readerRoot = null; readerBgLayer = null; rtlPageBox = null; rtlNextBox = null; rtlPageView = null; rtlNextView = null; zoomBox = null; readerList = null; }
    private void showColsPopup(final TextView btn) {
        PopupWindow pw = new PopupWindow(act); LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL); box.setBackground(UiKit.boxBg(0xFF1E1E1E, 0xFF444444, 1, UiKit.dp(act, 6)));
        boolean land = isLand(); int minC = land ? 4 : 3, maxC = land ? 8 : 6; for (int c = minC; c <= maxC; c++) {
            final int val = c; TextView it = new TextView(act);
            it.setText(val + " в ряд"); it.setTextColor(val == numCols ? ThemeManager.get().accent : Color.WHITE); it.setTextSize(13f);
            it.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 9), UiKit.dp(act, 14), UiKit.dp(act, 9));
            it.setOnClickListener(v -> {
                pw.dismiss(); numCols = val; btn.setText(numCols + " ▾");
                act.getSharedPreferences("ComicPrefs", Context.MODE_PRIVATE).edit().putInt(land ? "gal_cols_land" : "gal_cols", numCols).apply();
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
        boolean pFav = isPageFav(item); TextView tFav = new TextView(act); tFav.setText(pFav ? "Убрать из избранного" : "В избранное"); tFav.setTextColor(Color.WHITE); tFav.setTextSize(13f); tFav.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 9), UiKit.dp(act, 18), UiKit.dp(act, 9)); tFav.setOnClickListener(v -> { pw.dismiss(); togglePageFav(pos, false); }); box.addView(tFav); box.addView(tCov);
        if (true) {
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
        if (pos < 0 || pos >= pages.size()) return;
        final PageItem item = pages.get(pos);
        UiKit.showConfirmDialog(act, "Удалить изображение", item.sortKey, "Удалить", true, () -> pool.execute(() -> {
            boolean ok = false;
            if (item.entryName != null && cbzZip != null) {
                try { cbzZip.close(); cbzZip = null; ok = repo.deleteCbzEntry(item.file, item.entryName); cbzZip = new ZipFile(item.file); } catch (Exception ignored) {}
            } else if (item.file != null) ok = item.file.delete();
            if (ok) {
                dbStore.setPicFav(item.file.getAbsolutePath(), item.entryName, false, 0);
                favPics.remove(pageFavKey(item));
                ui.post(() -> {
                    if (pos < pages.size()) pages.remove(pos);
                    memCache.evictAll();
                    if (gridAdp != null) gridAdp.notifyDataSetChanged();
                    if (readerAdp != null) readerAdp.notifyDataSetChanged();
                    if (gridCounter != null) gridCounter.setText(String.valueOf(pages.size()));
                    if (rtlMode) { if (pages.isEmpty()) deck.pop(true); else showRtlPage(Math.min(pos, pages.size() - 1)); }
                    if (onAlbumUpdated != null) onAlbumUpdated.run();
                    UiKit.toast(act, "Изображение удалено");
                });
            }
        }));
    }
    private void attachScrollHide(View v, final View hdr) { attachScrollHide(v, hdr, null); }
    private void attachScrollHide(View v, final View hdr, final GestureDetector extraGd) {
        final boolean[] hidden = {false};
        v.setOnTouchListener(new View.OnTouchListener() {
            float lastY = 0f;
            public boolean onTouch(View view, MotionEvent ev) {
                if (extraGd != null && ev.getPointerCount() == 1 && (zoomBox == null || !zoomBox.isScaling)) extraGd.onTouchEvent(ev);
                if (ev.getPointerCount() > 1) return false;
                if (view == gridView && !gridView.canScrollVertically(1) && !gridView.canScrollVertically(-1)) {
                    if (hidden[0]) { hidden[0] = false; hdr.animate().translationY(0f).setDuration(150).start(); }
                    return false;
                }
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
        if (c != null) { applyBitmap(iv, c, fw); if (iv == rtlPageView) updateRtlBadgePosition(); else if (iv == rtlNextView && preparedNextIdx >= 0) positionBadgeFor(rtlNextView, rtlNextBadge, preparedNextIdx); return; }
        if (iv != rtlPageView) iv.setImageDrawable(null);
        if (item.sortKey.toLowerCase().endsWith(".avif") && AvifNative.isAvailable()) {
            if (!pool.isShutdown()) pool.execute(() -> {
                if (!key.equals(iv.getTag())) return;
                try {
                    Bitmap tmp;
                    if (item.entryName != null && cbzZip != null) {
                        InputStream is = cbzZip.getInputStream(cbzZip.getEntry(item.entryName));
                        tmp = AvifNative.decodeStream(is, tw);
                        is.close();
                    } else {
                        tmp = AvifNative.decodeFile(item.file, tw);
                    }
                    if (tmp != null && fw && cropBorders) tmp = autoCropBitmap(tmp);
                    final Bitmap bmp = tmp;
                    if (bmp != null) {
                        memCache.put(key, bmp);
                        ui.post(() -> { if (key.equals(iv.getTag())) applyBitmap(iv, bmp, fw); if (iv == rtlPageView) updateRtlBadgePosition(); else if (iv == rtlNextView && preparedNextIdx >= 0) positionBadgeFor(rtlNextView, rtlNextBadge, preparedNextIdx); });
                    }
                } catch (Exception ignored) {}
            });
            return;
        }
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
                if (item.sortKey.toLowerCase().endsWith(".avif") && AvifNative.isAvailable()) { Bitmap tmp; if (item.entryName != null && cbzZip != null) { InputStream is = cbzZip.getInputStream(cbzZip.getEntry(item.entryName)); tmp = AvifNative.decodeStream(is, tw); is.close(); } else tmp = AvifNative.decodeFile(item.file, tw); if (tmp != null && cropBorders) tmp = autoCropBitmap(tmp); if (tmp != null) memCache.put(key, tmp); return; }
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
            int sw = screenW();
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
    private String pageExtBadge(PageItem it) {
        if (!TileView.showBadges || it == null || it.sortKey == null) return "";
        int dot = it.sortKey.lastIndexOf('.');
        if (dot != -1 && dot < it.sortKey.length() - 1) {
            String ext = it.sortKey.substring(dot + 1).toUpperCase();
            if ("JPEG".equals(ext)) ext = "JPG";
            if (ext.length() <= 5) return ext;
        }
        return "";
    }
    private class GridAdapter extends BaseAdapter {
        private int cw, ch;
        GridAdapter() { updateCellSize(); }
        void updateCellSize() { int sw = screenW(); cw = Math.max(1, (sw - UiKit.dp(act, numCols + 1)) / numCols); ch = (int)(cw * 1.45f); }
        public int getCount() { return pages.size(); }
        public Object getItem(int i) { return pages.get(i); }
        public long getItemId(int i) { return i; }
        public View getView(int pos, View cv, ViewGroup p) {
            if (pendingWtTarget > 0 && pos == 0 && readerList != null) {
                final int jumpTo = pendingWtTarget;
                final int topOff = UiKit.getTopInset(act) + UiKit.dp(act, 46);
                readerList.post(() -> {
                    if (readerList != null && !rtlMode && pendingWtTarget == jumpTo) {
                        readerList.setSelectionFromTop(jumpTo, topOff);
                        curPage = jumpTo;
                        if (readerCounter != null) readerCounter.setText((jumpTo + 1) + " / " + pages.size());
                    }
                });
            }
            FrameLayout cell; ImageView iv; TextView num;
            if (cv == null) {
                cell = new FrameLayout(act); cell.setBackground(UiKit.boxBg(0x66181818, 0x22FFFFFF, 1, UiKit.dp(act, 4))); cell.setClipToOutline(true);
                iv = new ImageView(act); iv.setScaleType(ImageView.ScaleType.CENTER_CROP); cell.addView(iv, new FrameLayout.LayoutParams(-1, -1));
                num = new TextView(act); num.setBackgroundColor(0xB8000000); num.setTextColor(0xFFCCCCCC); num.setTextSize(10f);
                num.setPadding(UiKit.dp(act, 4), UiKit.dp(act, 1), UiKit.dp(act, 4), UiKit.dp(act, 1));
                
            cell.setOnTouchListener((v, ev) -> {
                int ac = ev.getActionMasked();
                View g = ((FrameLayout) v).getChildAt(3);
                Runnable rel = () -> { v.animate().cancel(); v.animate().scaleX(1f).scaleY(1f).setDuration(110).start(); g.animate().cancel(); g.animate().alpha(0f).setDuration(110).start(); };
                if (ac == MotionEvent.ACTION_DOWN) {
                    v.animate().cancel(); v.animate().scaleX(0.965f).scaleY(0.965f).setDuration(85).start();
                    g.animate().cancel(); g.animate().alpha(1f).setDuration(85).start();
                    v.postDelayed(rel, 150);
                } else if (ac == MotionEvent.ACTION_MOVE) {
                    if (ev.getX() < 0 || ev.getY() < 0 || ev.getX() > v.getWidth() || ev.getY() > v.getHeight()) rel.run();
                } else if (ac == MotionEvent.ACTION_UP || ac == MotionEvent.ACTION_CANCEL) {
                    rel.run();
                }
                return false;
            });
                FrameLayout.LayoutParams nlp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END); nlp.setMargins(0, 0, UiKit.dp(act, 2), UiKit.dp(act, 2));
                cell.addView(num, nlp); UiKit.TablerIconView hb = new UiKit.TablerIconView(act, UiKit.TablerIconView.HEART); hb.setState(0xFFFF1744, true, true); FrameLayout.LayoutParams hblp = new FrameLayout.LayoutParams(UiKit.dp(act, 17), UiKit.dp(act, 17), Gravity.TOP | Gravity.START); hblp.setMargins(UiKit.dp(act, 4), UiKit.dp(act, 4), 0, 0); cell.addView(hb, hblp);
             View gl = new View(act); GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0x68FFFFFF, 0x24FFFFFF, 0x08FFFFFF}); gd.setStroke(UiKit.dp(act, 1), 0x55FFFFFF); gl.setBackground(gd); gl.setAlpha(0f); cell.addView(gl, new FrameLayout.LayoutParams(-1, -1));
            } else { cell = (FrameLayout) cv; cell.animate().cancel(); cell.setScaleX(1f); cell.setScaleY(1f); iv = (ImageView) cell.getChildAt(0); num = (TextView) cell.getChildAt(1); }
            ViewGroup.LayoutParams lp = cell.getLayoutParams();
            if (lp == null) cell.setLayoutParams(new AbsListView.LayoutParams(cw, ch));
            else if (lp.width != cw || lp.height != ch) { lp.width = cw; lp.height = ch; cell.setLayoutParams(lp); }
            num.setText(String.valueOf(pos + 1)); if (cell.getChildCount() > 2) cell.getChildAt(2).setVisibility(isPageFav(pages.get(pos)) ? View.VISIBLE : View.GONE);
            loadPageAsync(pages.get(pos), cw, iv, false); return cell;
        }
    }

    private class ReaderAdapter extends BaseAdapter {
        public int getCount() { return pages.size(); }
        public Object getItem(int i) { return pages.get(i); }
        public long getItemId(int i) { return i; }
        public View getView(int pos, View cv, ViewGroup p) {
            int sw = screenW();
            FrameLayout row; ImageView iv; UiKit.TablerIconView hb;
            if (cv instanceof FrameLayout) {
                row = (FrameLayout) cv; iv = (ImageView) row.getChildAt(0); hb = (UiKit.TablerIconView) row.getChildAt(1);
            } else {
                row = new FrameLayout(act);
                iv = new ImageView(act); iv.setScaleType(ImageView.ScaleType.FIT_XY);
                row.addView(iv, new FrameLayout.LayoutParams(sw, (int)(sw * 1.4f)));
                hb = new UiKit.TablerIconView(act, UiKit.TablerIconView.HEART); hb.setState(0xFFFF1744, true, true);
                FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(UiKit.dp(act, 17), UiKit.dp(act, 17), Gravity.TOP | Gravity.START);
                hlp.setMargins(UiKit.dp(act, 6), UiKit.dp(act, 6), 0, 0);
                row.addView(hb, hlp);
            }
            ViewGroup.LayoutParams lp = iv.getLayoutParams();
            if (lp != null && lp.width != sw) { lp.width = sw; lp.height = (int)(sw * 1.4f); iv.setLayoutParams(lp); }
            hb.setVisibility(isPageFav(pages.get(pos)) ? View.VISIBLE : View.GONE);
            loadPageAsync(pages.get(pos), sw, iv, true);
            return row;
        }
    }
    private static class ZoomLayout extends FrameLayout {
        private float scale = 1f, posX = 0f, posY = 0f, lastX = 0f, lastY = 0f;
        private boolean isScaling = false; public boolean isPanning = false;
        private final ScaleGestureDetector sgd;
        public Runnable onCenterTap;

        public ZoomLayout(Context ctx) {
            super(ctx);
            sgd = new ScaleGestureDetector(ctx, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                public boolean onScaleBegin(ScaleGestureDetector d) { isScaling = true; return true; }
                public boolean onScale(ScaleGestureDetector d) {
                    float prev = scale;
                    scale = Math.max(1f, Math.min(3.5f, scale * d.getScaleFactor()));
                    if (scale <= 1.01f) { scale = 1f; posX = 0f; posY = 0f; }
                    else { float f = scale / prev; posX = d.getFocusX() - (d.getFocusX() - posX) * f; posY = d.getFocusY() - (d.getFocusY() - posY) * f; clamp(); }
                    invalidate();
                    return true;
                }
                public void onScaleEnd(ScaleGestureDetector d) { isScaling = false; }
            });
        }

        public boolean isZoomed() { return scale > 1.05f; }
        public void resetZoom() { scale = 1f; posX = 0f; posY = 0f; isScaling = false; invalidate(); }
        public void toggleDoubleTap(float x, float y) {
            if (scale > 1.05f) { resetZoom(); }
            else { scale = 2.2f; posX = x * (1f - scale); posY = y * (1f - scale); clamp(); invalidate(); }
        }

        private void clamp() {
            posX = Math.max(getWidth() * (1f - scale), Math.min(0f, posX));
            posY = Math.max(getHeight() * (1f - scale), Math.min(0f, posY));
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent ev) {
            sgd.onTouchEvent(ev);
            int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) { isScaling = false; isPanning = false; }
            if (act == MotionEvent.ACTION_DOWN) { lastX = ev.getX(); lastY = ev.getY(); }
            else if (act == MotionEvent.ACTION_MOVE && scale > 1.01f && !isScaling && ev.getPointerCount() == 1) {
                isPanning = true; posX += (ev.getX() - lastX) * 1.45f; posY += (ev.getY() - lastY) * 1.45f; clamp();
                lastX = ev.getX(); lastY = ev.getY(); invalidate(); return true;
            }
            if (isScaling || ev.getPointerCount() > 1) return true;
            MotionEvent tr = MotionEvent.obtain(ev);
            tr.setLocation((ev.getX() - posX) / scale, (ev.getY() - posY) / scale);
            boolean r = super.dispatchTouchEvent(tr);
            tr.recycle();
            return r;
        }

        @Override
        protected void dispatchDraw(Canvas c) {
            c.save(); c.translate(posX, posY); c.scale(scale, scale);
            super.dispatchDraw(c); c.restore();
        }
    }

    private static class FlashHeartView extends View {
        private long startMs = 0L; private boolean isFav = true;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final Path path = new Path();
        public FlashHeartView(Context c) { super(c); setWillNotDraw(false); }
        public void trigger(boolean fav) { isFav = fav; startMs = android.os.SystemClock.uptimeMillis(); postInvalidateOnAnimation(); }
        @Override protected void onDraw(Canvas c) {
            if (startMs == 0L) return;
            float el = (android.os.SystemClock.uptimeMillis() - startMs) / 520f;
            if (el >= 1f) { startMs = 0L; return; }
            float sc = el < 0.3f ? (0.4f + 0.85f * (el / 0.3f)) : (1.25f - 0.15f * ((el - 0.3f) / 0.7f));
            int alpha = el < 0.45f ? 245 : (int)(245f * (1f - (el - 0.45f) / 0.55f));
            float cx = getWidth() * 0.5f, cy = getHeight() * 0.5f, s = UiKit.dp(getContext(), 4.2f) * sc;
            c.save(); c.translate(cx - 12f * s, cy - 12f * s); path.reset();
            path.moveTo(12f * s, 20.2f * s); path.lineTo(4.2f * s, 12.5f * s);
            path.cubicTo(1.5f * s, 9.7f * s, 3.6f * s, 4.8f * s, 7.6f * s, 4.8f * s);
            path.cubicTo(9.8f * s, 4.8f * s, 11.2f * s, 6.0f * s, 12f * s, 7.3f * s);
            path.cubicTo(12.8f * s, 6.0f * s, 14.2f * s, 4.8f * s, 16.4f * s, 4.8f * s);
            path.cubicTo(20.4f * s, 4.8f * s, 22.5f * s, 9.7f * s, 19.8f * s, 12.5f * s); path.close();
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.5f * s); p.setColor(Color.argb(alpha, 0, 0, 0)); c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL); p.setColor(isFav ? Color.argb(alpha, 255, 23, 68) : Color.argb(alpha, 210, 210, 210)); c.drawPath(path, p);
            c.restore(); postInvalidateOnAnimation();
        }
    }
}